package com.huisong.framework.util;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * CSV 导出工具（不引第三方库，Excel/WPS 可直接打开）。
 *
 * <p>要点：
 * <ul>
 *   <li>写 UTF-8 BOM，否则 Excel 打开中文乱码；</li>
 *   <li>字段做转义：含逗号/引号/换行的值加双引号并翻倍内部引号；</li>
 *   <li>文件名 RFC 5987 编码，中文文件名在各浏览器都能落盘。</li>
 * </ul>
 *
 * @author 技术线
 * @since 2026-12-10
 */
public final class CsvExportUtil {

    private CsvExportUtil() {
    }

    /** 发起下载：headers + 表头 + 数据行 */
    public static void write(HttpServletResponse response, String fileName,
                             List<String> headers, List<List<Object>> rows) throws IOException {
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("text/csv;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"" + encoded + "\"; filename*=UTF-8''" + encoded);
        PrintWriter writer = response.getWriter();
        writer.write('\uFEFF');
        writer.println(join(headers));
        for (List<Object> row : rows) {
            writer.println(join(row));
        }
        writer.flush();
    }

    private static String join(List<?> cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escape(cells.get(i)));
        }
        return sb.toString();
    }

    private static String escape(Object value) {
        if (value == null) {
            return "";
        }
        String s = String.valueOf(value);
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}