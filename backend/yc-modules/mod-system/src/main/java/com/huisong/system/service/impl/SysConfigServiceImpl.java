package com.huisong.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.common.exception.BizException;
import com.huisong.system.entity.SysConfig;
import com.huisong.system.mapper.SysConfigMapper;
import com.huisong.system.service.SysConfigService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 系统配置实现。
 *
 * <p>敏感项（is_public=0，如 SMTP 密码）返回时打码为 `******`，保存时若值仍是打码串则跳过不覆盖。</p>
 *
 * @author 技术线
 * @since 2026-12-11
 */
@Service
public class SysConfigServiceImpl implements SysConfigService {

    /** 打码占位：前端原样提交时表示"未修改" */
    private static final String MASK = "******";

    private final SysConfigMapper configMapper;

    public SysConfigServiceImpl(SysConfigMapper configMapper) {
        this.configMapper = configMapper;
    }

    @Override
    public List<SysConfig> listAll(String group) {
        LambdaQueryWrapper<SysConfig> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(group)) {
            w.eq(SysConfig::getConfigGroup, group);
        }
        w.orderByAsc(SysConfig::getConfigGroup).orderByAsc(SysConfig::getSort);
        List<SysConfig> list = configMapper.selectList(w);
        for (SysConfig c : list) {
            if (Integer.valueOf(0).equals(c.getIsPublic()) && StringUtils.hasText(c.getConfigValue())) {
                c.setConfigValue(MASK);
            }
        }
        return list;
    }

    @Override
    public Map<String, String> publicMap() {
        List<SysConfig> list = configMapper.selectList(new LambdaQueryWrapper<SysConfig>()
                .eq(SysConfig::getIsPublic, 1)
                .orderByAsc(SysConfig::getSort));
        Map<String, String> map = new LinkedHashMap<>();
        for (SysConfig c : list) {
            map.put(c.getConfigKey(), c.getConfigValue() == null ? "" : c.getConfigValue());
        }
        return map;
    }

    @Override
    public String get(String key, String defaultValue) {
        SysConfig c = configMapper.selectOne(new LambdaQueryWrapper<SysConfig>()
                .eq(SysConfig::getConfigKey, key).last("LIMIT 1"));
        if (c == null || !StringUtils.hasText(c.getConfigValue())) {
            return defaultValue;
        }
        return c.getConfigValue();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveBatch(Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            throw new BizException(400, "没有要保存的配置项");
        }
        for (Map.Entry<String, String> e : values.entrySet()) {
            String key = e.getKey();
            String val = e.getValue();
            // 打码值表示未修改，跳过
            if (MASK.equals(val)) {
                continue;
            }
            SysConfig old = configMapper.selectOne(new LambdaQueryWrapper<SysConfig>()
                    .eq(SysConfig::getConfigKey, key).last("LIMIT 1"));
            if (old == null) {
                SysConfig c = new SysConfig();
                c.setConfigKey(key);
                c.setConfigValue(val);
                c.setConfigGroup("site");
                c.setIsPublic(1);
                c.setSort(999);
                configMapper.insert(c);
            } else {
                SysConfig upd = new SysConfig();
                upd.setId(old.getId());
                upd.setConfigValue(val);
                configMapper.updateById(upd);
            }
        }
    }

    @Override
    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    @Override
    public boolean getBool(String key) {
        return "true".equalsIgnoreCase(get(key, "false"));
    }

    @Override
    public Set<String> allowedExtensions() {
        String raw = get("upload.allow_ext", "jpg,png,pdf,zip");
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(String::toLowerCase)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
