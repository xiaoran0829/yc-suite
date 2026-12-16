package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.framework.security.PermissionProvider;
import com.huisong.oa.dto.NoticeQuery;
import com.huisong.oa.entity.OaNotice;
import com.huisong.oa.entity.OaNoticeRead;
import com.huisong.oa.mapper.OaNoticeMapper;
import com.huisong.oa.mapper.OaNoticeReadMapper;
import com.huisong.oa.service.NoticeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 公告业务实现。
 *
 * @author 小林
 * @since 2026-10-18
 */
@Service
public class NoticeServiceImpl implements NoticeService {

    private static final Logger log = LoggerFactory.getLogger(NoticeServiceImpl.class);

    private static final int STATUS_DRAFT = 0;
    private static final int STATUS_PUBLISHED = 1;
    private static final int STATUS_REVOKED = 2;

    private final OaNoticeMapper noticeMapper;
    private final OaNoticeReadMapper readMapper;
    private final PermissionProvider permissionProvider;

    public NoticeServiceImpl(OaNoticeMapper noticeMapper, OaNoticeReadMapper readMapper,
                             PermissionProvider permissionProvider) {
        this.noticeMapper = noticeMapper;
        this.readMapper = readMapper;
        this.permissionProvider = permissionProvider;
    }

    /**
     * 对象级归属校验：只有发布人本人或管理员能改/删/发布/撤回。
     *
     * <p>之前这几个写方法只按 id 取数据，没校验归属 —— 任何有「公告编辑」权限的人
     * 都能改别人的草稿、撤别人的公告（对象级越权，菜单权限拦不住）。</p>
     */
    private void requireOwnerOrAdmin(OaNotice db) {
        Long uid = currentUserId();
        Long owner = db.getPublishBy();
        if (owner != null && owner.equals(uid)) {
            return;
        }
        if (uid != null && permissionProvider.isAdmin(uid)) {
            return;
        }
        throw new BizException(403, "只能操作本人发布的公告");
    }

    @Override
    public PageResult<OaNotice> pageNotices(NoticeQuery query) {
        LambdaQueryWrapper<OaNotice> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(OaNotice::getTitle, query.getKeyword());
        }
        if (query.getNoticeType() != null) {
            wrapper.eq(OaNotice::getNoticeType, query.getNoticeType());
        }
        if (query.getStatus() != null) {
            wrapper.eq(OaNotice::getStatus, query.getStatus());
        }
        // 列表按发布时间倒序，草稿没发布时间，按创建时间兜底排序
        wrapper.orderByDesc(OaNotice::getPublishTime).orderByDesc(OaNotice::getCreateTime);
        Page<OaNotice> page = noticeMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), page.getRecords());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OaNotice getDetail(Long id, Long userId) {
        OaNotice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new BizException(404, "公告不存在或已删除");
        }
        // 草稿只有发公告的人自己能看，别把没发布的漏给全员
        if (notice.getStatus() == STATUS_DRAFT && userId != null && !userId.equals(notice.getPublishBy())) {
            throw new BizException(403, "草稿未发布，无权查看");
        }
        if (notice.getStatus() == STATUS_PUBLISHED && userId != null) {
            markRead(id, userId);
        }
        return notice;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(OaNotice notice) {
        notice.setStatus(STATUS_DRAFT);
        notice.setPublishBy(currentUserId());
        noticeMapper.insert(notice);
        log.info("新建公告草稿 id={} title={}", notice.getId(), notice.getTitle());
        return notice.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(OaNotice notice) {
        OaNotice db = mustGet(notice.getId());
        requireOwnerOrAdmin(db);
        if (db.getStatus() != STATUS_DRAFT) {
            throw new BizException(409, "公告已发布，请先撤回再编辑");
        }
        // 归属字段不允许被前端改写（否则可把自己的公告"送"给别人）
        notice.setPublishBy(null);
        noticeMapper.updateById(notice);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id) {
        OaNotice db = mustGet(id);
        requireOwnerOrAdmin(db);
        if (db.getStatus() == STATUS_PUBLISHED) {
            // 重复点发布不做处理，前端偶发双击
            return;
        }
        db.setStatus(STATUS_PUBLISHED);
        db.setPublishBy(currentUserId());
        db.setPublishTime(LocalDateTime.now());
        noticeMapper.updateById(db);
        log.info("公告发布 id={} title={}", id, db.getTitle());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long id) {
        OaNotice db = mustGet(id);
        requireOwnerOrAdmin(db);
        if (db.getStatus() != STATUS_PUBLISHED) {
            throw new BizException(409, "仅已发布公告可撤回");
        }
        db.setStatus(STATUS_REVOKED);
        noticeMapper.updateById(db);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        OaNotice db = mustGet(id);
        requireOwnerOrAdmin(db);
        if (db.getStatus() == STATUS_PUBLISHED) {
            throw new BizException(409, "已发布公告请先撤回再删除");
        }
        noticeMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public long markRead(Long id, Long userId) {
        if (userId == null) {
            return readCount(id);
        }
        LambdaQueryWrapper<OaNoticeRead> wrapper = new LambdaQueryWrapper<OaNoticeRead>()
                .eq(OaNoticeRead::getNoticeId, id)
                .eq(OaNoticeRead::getUserId, userId);
        Long exists = readMapper.selectCount(wrapper);
        if (exists != null && exists > 0) {
            // 已经读过，直接返回，不重复插
            return readCount(id);
        }
        OaNoticeRead record = new OaNoticeRead();
        record.setNoticeId(id);
        record.setUserId(userId);
        record.setReadTime(LocalDateTime.now());
        readMapper.insert(record);
        return readCount(id);
    }

    @Override
    public long readCount(Long id) {
        Long count = readMapper.selectCount(new LambdaQueryWrapper<OaNoticeRead>().eq(OaNoticeRead::getNoticeId, id));
        return count == null ? 0L : count;
    }

    private OaNotice mustGet(Long id) {
        OaNotice db = noticeMapper.selectById(id);
        if (db == null) {
            throw new BizException(404, "公告不存在或已删除");
        }
        return db;
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        // 定时任务等无登录态场景落 0，表示系统操作
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? 0L : (Long) auth.getPrincipal();
    }
}
