package com.huisong.system.dto;

/**
 * 操作日志查询条件。
 *
 * @author 老周
 * @since 2026-10-06
 */
public class OperLogQuery {

    /** 模块标题 / 操作人 模糊 */
    private String keyword;

    /** INSERT/UPDATE/DELETE */
    private String businessType;

    /** 0失败 1成功 */
    private Integer status;

    /** 操作人（模糊匹配） */
    private String operName;
    /** 时间范围（yyyy-MM-dd） */
    private String startDate;
    private String endDate;

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public String getOperName() { return operName; }
    public void setOperName(String operName) { this.operName = operName; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }
    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }
}
