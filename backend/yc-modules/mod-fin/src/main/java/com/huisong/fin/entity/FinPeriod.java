package com.huisong.fin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会计期间。
 *
 * <p>对应表 {@code yc_fin_period}，与 V20261216030000__fin_voucher.sql 的建表一致。
 * status 语义：0 开放 / 1 已结转 / 2 已结账。只有 2 才禁止新增、修改凭证。</p>
 *
 * @author 技术线
 * @since 2026-12-14
 */
@TableName("yc_fin_period")
public class FinPeriod implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 期间已结账：禁止新增/修改凭证 */
    public static final int STATUS_CLOSED = 2;
    /** 期间已结转：损益已结转，但仍可调整 */
    public static final int STATUS_SETTLED = 1;
    /** 期间开放 */
    public static final int STATUS_OPEN = 0;

    @TableId(type = IdType.AUTO)
    private Long id;
    /** yyyy-MM，如 2026-12 */
    private String period;
    private Integer status;
    private Long closeBy;
    private LocalDateTime closeTime;
    private Long tenantId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Long getCloseBy() { return closeBy; }
    public void setCloseBy(Long closeBy) { this.closeBy = closeBy; }
    public LocalDateTime getCloseTime() { return closeTime; }
    public void setCloseTime(LocalDateTime closeTime) { this.closeTime = closeTime; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
}
