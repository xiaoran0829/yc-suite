package com.huisong.system.service;

import com.huisong.system.entity.SysConfig;

import java.util.List;
import java.util.Map;

/**
 * 系统配置服务。
 *
 * @author 技术线
 * @since 2026-12-11
 */
public interface SysConfigService {

    /** 全部配置（管理员用，敏感值打码） */
    List<SysConfig> listAll(String group);

    /** 公开配置（前端启动读取，敏感项不返回） */
    Map<String, String> publicMap();

    /** 按 key 取值 */
    String get(String key, String defaultValue);

    /** 批量保存 */
    void saveBatch(Map<String, String> values);

    int getInt(String key, int defaultValue);

    boolean getBool(String key);

    /** 允许上传的扩展名集合（小写） */
    java.util.Set<String> allowedExtensions();
}
