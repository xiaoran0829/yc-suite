package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaForum;
import com.huisong.oa.entity.OaForumReply;
import com.huisong.oa.mapper.OaForumMapper;
import com.huisong.oa.mapper.OaForumReplyMapper;
import com.huisong.oa.service.ForumService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 论坛实现。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class ForumServiceImpl implements ForumService {

    private final OaForumMapper postMapper;
    private final OaForumReplyMapper replyMapper;

    public ForumServiceImpl(OaForumMapper postMapper, OaForumReplyMapper replyMapper) {
        this.postMapper = postMapper;
        this.replyMapper = replyMapper;
    }

    @Override
    public PageResult<OaForum> page(String keyword, int pageNum, int pageSize) {
        LambdaQueryWrapper<OaForum> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            w.and(x -> x.like(OaForum::getTitle, keyword).or().like(OaForum::getContent, keyword));
        }
        w.orderByDesc(OaForum::getTopFlag).orderByDesc(OaForum::getLastReplyAt).orderByDesc(OaForum::getId);
        Page<OaForum> p = postMapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public OaForum detail(Long id) {
        OaForum f = postMapper.selectById(id);
        if (f == null) {
            throw new BizException(404, "帖子不存在");
        }
        OaForum upd = new OaForum();
        upd.setId(id);
        upd.setViewCount((f.getViewCount() == null ? 0 : f.getViewCount()) + 1);
        postMapper.updateById(upd);
        return f;
    }

    @Override
    public List<OaForumReply> replies(Long postId) {
        return replyMapper.selectList(new LambdaQueryWrapper<OaForumReply>()
                .eq(OaForumReply::getPostId, postId)
                .orderByAsc(OaForumReply::getId));
    }

    @Override
    public Long create(OaForum post, Long operatorId) {
        if (!StringUtils.hasText(post.getTitle())) {
            throw new BizException(400, "标题不能为空");
        }
        post.setAuthorId(operatorId);
        post.setTopFlag(0);
        post.setReplyCount(0);
        post.setViewCount(0);
        post.setLastReplyAt(LocalDateTime.now());
        post.setTenantId(0L);
        post.setCreateTime(LocalDateTime.now());
        post.setDelFlag(0);
        postMapper.insert(post);
        return post.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reply(Long postId, String content, Long operatorId) {
        OaForum f = postMapper.selectById(postId);
        if (f == null) {
            throw new BizException(404, "帖子不存在");
        }
        if (!StringUtils.hasText(content)) {
            throw new BizException(400, "回复内容不能为空");
        }
        OaForumReply r = new OaForumReply();
        r.setPostId(postId);
        r.setContent(content);
        r.setAuthorId(operatorId);
        r.setCreateTime(LocalDateTime.now());
        r.setDelFlag(0);
        replyMapper.insert(r);

        OaForum upd = new OaForum();
        upd.setId(postId);
        upd.setReplyCount((f.getReplyCount() == null ? 0 : f.getReplyCount()) + 1);
        upd.setLastReplyAt(LocalDateTime.now());
        postMapper.updateById(upd);
        return r.getId();
    }

    @Override
    public void remove(Long id, Long operatorId) {
        OaForum f = postMapper.selectById(id);
        if (f == null) {
            throw new BizException(404, "帖子不存在");
        }
        postMapper.deleteById(id);
    }
}
