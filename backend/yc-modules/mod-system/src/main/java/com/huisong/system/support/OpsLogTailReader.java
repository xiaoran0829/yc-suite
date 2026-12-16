package com.huisong.system.support;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 运维台·日志尾部读取（只读，失败降级为提示字符串，绝不抛异常）。
 *
 * 只按行读文本，不关心日志格式；用于健康总览页展示最近日志。
 *
 * @author 技术主管
 * @since 2026-10-07
 */
public final class OpsLogTailReader {

    /** 读取不到的兜底文案前缀。 */
    static final String UNAVAILABLE_PREFIX = "（日志不可读：";

    /** 噪音行：探活/静态资源探测，不代表真实故障 */
    private static final java.util.regex.Pattern NOISE = java.util.regex.Pattern.compile(
            "No static resource (actuator|favicon)|__probe__");

    private OpsLogTailReader() {
    }

    /**
     * 读取文件最后 {@code maxLines} 行。
     *
     * @param path     日志路径，可空
     * @param maxLines 最多行数，<=0 时按 1 处理
     * @return 尾部内容（行间以 \n 连接）；路径为空/文件不存在/读取异常时返回提示字符串，不抛异常
     */
    public static String tail(Path path, int maxLines) {
        int limit = maxLines <= 0 ? 1 : maxLines;
        if (path == null) {
            return UNAVAILABLE_PREFIX + "未配置日志路径）";
        }
        if (!Files.exists(path)) {
            return UNAVAILABLE_PREFIX + "文件不存在：" + path + "）";
        }
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            // 过滤探活噪音：部署脚本/监控每次轮询都会打 "No static resource actuator/health"，
            // 不清掉的话日志卡片 50 行全是这条，真正要看的报错被埋了。
            List<String> useful = lines.stream()
                    .filter(l -> !NOISE.matcher(l).find())
                    .collect(java.util.stream.Collectors.toList());
            int from = Math.max(0, useful.size() - limit);
            return String.join("\n", useful.subList(from, useful.size()));
        } catch (IOException | RuntimeException e) {
            return UNAVAILABLE_PREFIX + e.getMessage() + "）";
        }
    }
}
