package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.entity.OaArchive;
import com.huisong.oa.entity.OaArchiveBorrow;
import com.huisong.oa.entity.OaArchiveItem;

import java.util.List;

/**
 * 档案服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface ArchiveService {

    PageResult<OaArchive> page(String title, String category, Integer year, Integer status,
                               int pageNum, int pageSize);

    OaArchive detail(Long id);

    List<OaArchiveItem> items(Long archiveId);

    /** 归档立卷（可同时带卷内文件） */
    Long save(OaArchive archive, List<OaArchiveItem> items, Long operatorId);

    void remove(Long id);

    /** 借阅（在库才能借） */
    Long borrow(Long archiveId, Integer days, String reason, Long operatorId);

    /** 归还 */
    void returnBack(Long borrowId, Long operatorId);

    /** 借阅记录（按档案或借阅人） */
    List<OaArchiveBorrow> borrows(Long archiveId, Long borrowerId, Integer status);

    /** 到期应归还（逾期） */
    List<OaArchiveBorrow> overdueBorrows();

    /** 销毁（需在库且无在借） */
    void destroy(Long id, String reason, Long operatorId);
}
