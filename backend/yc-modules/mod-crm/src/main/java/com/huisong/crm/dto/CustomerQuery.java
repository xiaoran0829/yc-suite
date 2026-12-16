package com.huisong.crm.dto;

/**
 * 客户列表查询条件。
 *
 * @author 小林
 * @since 2026-10-19
 */
public class CustomerQuery {

    /** 客户名/编号模糊匹配 */
    private String keyword;

    private String industry;

    /** 客户等级 1~5 */
    private Integer level;

    private String source;

    /** 0私有 1公海，不传查全部 */
    private Integer inSea;

    /** 按归属人过滤，销售看自己的客户 */
    private Long ownerId;

    /** 业务视图：all 全部 / my 我的 / sub 下属 / today 今日跟进（私有客户 tab 用） */
    private String view;

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public String getIndustry() {
        return industry;
    }

    public void setIndustry(String industry) {
        this.industry = industry;
    }

    public Integer getLevel() {
        return level;
    }

    public void setLevel(Integer level) {
        this.level = level;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public Integer getInSea() {
        return inSea;
    }

    public void setInSea(Integer inSea) {
        this.inSea = inSea;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }

    public String getView() {
        return view;
    }

    public void setView(String view) {
        this.view = view;
    }

    public Integer getPageNum() {
        return pageNum;
    }

    public void setPageNum(Integer pageNum) {
        this.pageNum = pageNum;
    }

    public Integer getPageSize() {
        return pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }
}
