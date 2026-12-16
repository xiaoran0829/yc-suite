package com.huisong.workflow.dto;

import java.io.Serializable;

/**
 * 只读「id + 姓名」对（详情页处理人/发起人展示用）。
 *
 * <p>不引 mod-system 的 SysUser，也不改 {@code WfUserMapper}——U3（BE-M3-04）另有 VO 口径，
 * 这里只做批量取名的载体，禁逐条查（卡 §14.1「禁 N+1」）。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
public class IdName implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    public IdName() {
    }

    public IdName(Long id, String name) {
        this.id = id;
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
