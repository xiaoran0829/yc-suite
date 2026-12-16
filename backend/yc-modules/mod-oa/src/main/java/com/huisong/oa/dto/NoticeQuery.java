package com.huisong.oa.dto;

/**
 * 公告分页查询条件。
 *
 * @author 小林
 * @since 2026-10-18
 */
public class NoticeQuery {

    /** 关键字：标题 */
    private String keyword;

    /** 公告类型：1通知 2公告 */
    private Integer noticeType;

    /** 0草稿 1已发布 2已撤回；不传=全部（管理端） */
    private Integer status;

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Integer getNoticeType() {
        return noticeType;
    }

    public void setNoticeType(Integer noticeType) {
        this.noticeType = noticeType;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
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
