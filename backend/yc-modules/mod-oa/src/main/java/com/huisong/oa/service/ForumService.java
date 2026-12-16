package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.entity.OaForum;
import com.huisong.oa.entity.OaForumReply;

import java.util.List;

/**
 * 论坛服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface ForumService {

    PageResult<OaForum> page(String keyword, int pageNum, int pageSize);

    OaForum detail(Long id);

    List<OaForumReply> replies(Long postId);

    Long create(OaForum post, Long operatorId);

    Long reply(Long postId, String content, Long operatorId);

    void remove(Long id, Long operatorId);
}
