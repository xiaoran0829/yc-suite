package com.huisong.common.core;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 分页返回结构。
 *
 * 字段名沿用前端约定的 total/rows（Element Plus 表格直接对接），
 * 别再改成 list/records，前端要改一堆。
 *
 * @author 老周
 * @since 2026-10-06
 */
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 总记录数 */
    private long total;

    /** 当前页码，从 1 开始 */
    private int pageNum;

    /** 每页条数 */
    private int pageSize;

    /** 当前页数据 */
    private List<T> rows;

    public PageResult() {
    }

    public PageResult(long total, int pageNum, int pageSize, List<T> rows) {
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
        this.rows = rows == null ? Collections.emptyList() : rows;
    }

    public static <T> PageResult<T> of(long total, int pageNum, int pageSize, List<T> rows) {
        return new PageResult<>(total, pageNum, pageSize, rows);
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public int getPageNum() {
        return pageNum;
    }

    public void setPageNum(int pageNum) {
        this.pageNum = pageNum;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }

    public List<T> getRows() {
        return rows;
    }

    public void setRows(List<T> rows) {
        this.rows = rows;
    }
}
