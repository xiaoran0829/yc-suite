package com.huisong.system.dto;

import java.io.Serializable;

/**
 * 运维台·库统计（只读，information_schema + 元数据表计数）。
 *
 * 全部为 SELECT COUNT，不含任何 DDL/DML。
 *
 * @author 技术主管
 * @since 2026-10-07
 */
public class OpsDbStats implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 当前库的表数量（information_schema.tables，BASE TABLE） */
    private long tableCount;

    /** flyway_schema_history 已应用迁移行数 */
    private long flywayCount;

    /** yc_sys_attachment 附件行数 */
    private long attachmentCount;

    public long getTableCount() {
        return tableCount;
    }

    public void setTableCount(long tableCount) {
        this.tableCount = tableCount;
    }

    public long getFlywayCount() {
        return flywayCount;
    }

    public void setFlywayCount(long flywayCount) {
        this.flywayCount = flywayCount;
    }

    public long getAttachmentCount() {
        return attachmentCount;
    }

    public void setAttachmentCount(long attachmentCount) {
        this.attachmentCount = attachmentCount;
    }
}
