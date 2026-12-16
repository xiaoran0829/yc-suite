package com.huisong.workflow.dto;

import java.io.Serializable;

/**
 * 发布命令。
 *
 * {@code version} 为空时发布该 def_key 下最高的草稿版本；
 * 指定时发布指定版本（必须是草稿，已发布版本不可重复发布）。
 *
 * @author 老周
 * @since 2026-10-14
 */
public class WfDefPublishCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 待发布的草稿版本号，可空 */
    private Integer version;

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }
}
