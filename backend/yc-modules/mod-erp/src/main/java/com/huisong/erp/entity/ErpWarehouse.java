package com.huisong.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;

/**
 * 仓库。
 *
 * @author 技术线
 * @since 2026-12-10
 */
@TableName("yc_erp_warehouse")
public class ErpWarehouse implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String whName;

    private String whCode;

    private String address;

    /** 0停用 1启用 */
    private Integer status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getWhName() { return whName; }
    public void setWhName(String whName) { this.whName = whName; }
    public String getWhCode() { return whCode; }
    public void setWhCode(String whCode) { this.whCode = whCode; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
