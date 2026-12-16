package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.dto.NoticeQuery;
import com.huisong.oa.entity.OaNotice;

/**
 * 公告业务接口。
 *
 * @author 小林
 * @since 2026-10-18
 */
public interface NoticeService {

    PageResult<OaNotice> pageNotices(NoticeQuery query);

    /** 详情；打开详情同时记一条已读（幂等） */
    OaNotice getDetail(Long id, Long userId);

    /** 新增（草稿） */
    Long create(OaNotice notice);

    /** 修改，仅草稿可改 */
    void update(OaNotice notice);

    /** 发布：草稿→已发布，记录发布人与发布时间 */
    void publish(Long id);

    /** 撤回：已发布→已撤回 */
    void revoke(Long id);

    /** 逻辑删除，仅草稿/已撤回可删 */
    void delete(Long id);

    /** 标记已读，返回该公告当前已读人数 */
    long markRead(Long id, Long userId);

    /** 已读人数统计 */
    long readCount(Long id);
}
