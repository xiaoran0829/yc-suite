package com.huisong.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户偏好（桌面布局、主题等）。
 *
 * <p>主键是 user_id + pref_key 的组合，MyBatis-Plus 不支持复合主键自动映射，
 * 因此这里按普通表使用，读写都走自定义 SQL（见 SysUserPrefMapper）。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@TableName("yc_sys_user_pref")
public class SysUserPref implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;

    private String prefKey;

    private String prefValue;

    private LocalDateTime updateTime;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getPrefKey() { return prefKey; }
    public void setPrefKey(String prefKey) { this.prefKey = prefKey; }
    public String getPrefValue() { return prefValue; }
    public void setPrefValue(String prefValue) { this.prefValue = prefValue; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
