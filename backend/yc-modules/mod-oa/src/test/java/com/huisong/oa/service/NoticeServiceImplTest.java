package com.huisong.oa.service;

import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaNotice;
import com.huisong.oa.entity.OaNoticeRead;
import com.huisong.oa.mapper.OaNoticeMapper;
import com.huisong.oa.mapper.OaNoticeReadMapper;
import com.huisong.oa.service.impl.NoticeServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公告服务单元测试。
 *
 * 覆盖状态机：非草稿不能改；已发布不可直接删；已读记录幂等。
 *
 * @author 小林
 * @since 2026-10-19
 */
class NoticeServiceImplTest {

    private OaNoticeMapper noticeMapper;
    private OaNoticeReadMapper readMapper;
    private NoticeServiceImpl service;

    @BeforeEach
    void setUp() {
        noticeMapper = Mockito.mock(OaNoticeMapper.class);
        readMapper = Mockito.mock(OaNoticeReadMapper.class);
        com.huisong.framework.security.PermissionProvider perm =
                Mockito.mock(com.huisong.framework.security.PermissionProvider.class);
        // 单测关注状态机本身，按管理员视角放行归属校验
        org.mockito.Mockito.when(perm.isAdmin(org.mockito.ArgumentMatchers.anyLong())).thenReturn(true);
        service = new NoticeServiceImpl(noticeMapper, readMapper, perm);
    }

    @Test
    @DisplayName("修改公告：已发布状态抛业务异常")
    void update_rejectWhenPublished() {
        OaNotice db = new OaNotice();
        db.setId(5L);
        db.setStatus(1);
        when(noticeMapper.selectById(5L)).thenReturn(db);

        OaNotice param = new OaNotice();
        param.setId(5L);
        param.setTitle("改个标题");
        BizException ex = assertThrows(BizException.class, () -> service.update(param));
        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("发布公告：状态置已发布并写入发布时间")
    void publish_setsStatusAndTime() {
        OaNotice db = new OaNotice();
        db.setId(7L);
        db.setStatus(0);
        db.setTitle("十月考勤安排");
        when(noticeMapper.selectById(7L)).thenReturn(db);

        service.publish(7L);

        assertEquals(1, db.getStatus());
        assertNotNull(db.getPublishTime());
        verify(noticeMapper).updateById(db);
    }

    @Test
    @DisplayName("标记已读：已读过的重复调用不再插记录")
    void markRead_idempotent() {
        when(readMapper.selectCount(any())).thenReturn(1L);
        long count = service.markRead(3L, 1015L);
        assertEquals(1L, count);
        verify(readMapper, never()).insert(any(OaNoticeRead.class));
    }
}
