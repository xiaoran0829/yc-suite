package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaMeeting;
import com.huisong.oa.entity.OaMeetingAttendee;
import com.huisong.oa.entity.OaMeetingRoom;
import com.huisong.oa.mapper.OaMeetingAttendeeMapper;
import com.huisong.oa.mapper.OaMeetingMapper;
import com.huisong.oa.mapper.OaMeetingRoomMapper;
import com.huisong.oa.service.MeetingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 会议服务实现。
 *
 * <p>核心校验：同一会议室在时间上不能重叠。判定 `existing.start < new.end AND existing.end > new.start`，
 * 边界相接（前一场 10:00 结束、后一场 10:00 开始）允许。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class MeetingServiceImpl implements MeetingService {

    private static final int ST_WAIT = 0;
    private static final int ST_DONE = 2;
    private static final int ST_CANCELED = 3;

    private final OaMeetingMapper meetingMapper;
    private final OaMeetingRoomMapper roomMapper;
    private final OaMeetingAttendeeMapper attendeeMapper;

    public MeetingServiceImpl(OaMeetingMapper meetingMapper, OaMeetingRoomMapper roomMapper,
                              OaMeetingAttendeeMapper attendeeMapper) {
        this.meetingMapper = meetingMapper;
        this.roomMapper = roomMapper;
        this.attendeeMapper = attendeeMapper;
    }

    @Override
    public PageResult<OaMeeting> page(String title, Integer status, LocalDate date, int pageNum, int pageSize) {
        LambdaQueryWrapper<OaMeeting> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(title)) {
            w.like(OaMeeting::getTitle, title);
        }
        if (status != null) {
            w.eq(OaMeeting::getStatus, status);
        }
        if (date != null) {
            w.ge(OaMeeting::getStartTime, date.atStartOfDay())
                    .lt(OaMeeting::getStartTime, date.plusDays(1).atStartOfDay());
        }
        w.orderByDesc(OaMeeting::getStartTime);
        Page<OaMeeting> p = meetingMapper.selectPage(new Page<>(pageNum, pageSize), w);
        fillNames(p.getRecords());
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public OaMeeting detail(Long id) {
        OaMeeting m = mustGet(id);
        fillNames(List.of(m));
        return m;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(OaMeeting meeting, List<Long> attendeeIds, Long operatorId) {
        if (!StringUtils.hasText(meeting.getTitle())) {
            throw new BizException(400, "会议主题不能为空");
        }
        if (meeting.getStartTime() == null || meeting.getEndTime() == null) {
            throw new BizException(400, "请选择会议时间");
        }
        if (!meeting.getEndTime().isAfter(meeting.getStartTime())) {
            throw new BizException(400, "结束时间必须晚于开始时间");
        }
        // 会议室时间冲突
        if (meeting.getRoomId() != null) {
            LambdaQueryWrapper<OaMeeting> w = new LambdaQueryWrapper<OaMeeting>()
                    .eq(OaMeeting::getRoomId, meeting.getRoomId())
                    .ne(OaMeeting::getStatus, ST_CANCELED)
                    .lt(OaMeeting::getStartTime, meeting.getEndTime())
                    .gt(OaMeeting::getEndTime, meeting.getStartTime());
            if (meeting.getId() != null) {
                w.ne(OaMeeting::getId, meeting.getId());
            }
            Long conflict = meetingMapper.selectCount(w);
            if (conflict != null && conflict > 0) {
                throw new BizException(409, "该会议室在这个时段已被占用，请换个时间或换会议室");
            }
        }

        Long id;
        if (meeting.getId() == null) {
            meeting.setMeetingNo(nextNo());
            meeting.setStatus(ST_WAIT);
            if (meeting.getOrganizerId() == null) {
                meeting.setOrganizerId(operatorId);
            }
            meeting.setCreateBy(operatorId);
            meeting.setCreateTime(LocalDateTime.now());
            meeting.setTenantId(0L);
            meeting.setDelFlag(0);
            meetingMapper.insert(meeting);
            id = meeting.getId();
        } else {
            OaMeeting old = mustGet(meeting.getId());
            if (Integer.valueOf(ST_DONE).equals(old.getStatus())) {
                throw new BizException(409, "会议已结束，不能再修改");
            }
            OaMeeting upd = new OaMeeting();
            upd.setId(old.getId());
            upd.setTitle(meeting.getTitle());
            upd.setRoomId(meeting.getRoomId());
            upd.setLocation(meeting.getLocation());
            upd.setStartTime(meeting.getStartTime());
            upd.setEndTime(meeting.getEndTime());
            upd.setMeetingType(meeting.getMeetingType());
            upd.setDeptId(meeting.getDeptId());
            upd.setUpdateTime(LocalDateTime.now());
            meetingMapper.updateById(upd);
            id = old.getId();
        }
        // 参会人：全量覆盖
        if (attendeeIds != null) {
            attendeeMapper.delete(new LambdaQueryWrapper<OaMeetingAttendee>()
                    .eq(OaMeetingAttendee::getMeetingId, id));
            for (Long uid : attendeeIds) {
                OaMeetingAttendee a = new OaMeetingAttendee();
                a.setMeetingId(id);
                a.setUserId(uid);
                a.setRole(uid.equals(meeting.getOrganizerId()) ? "HOST" : "ATTEND");
                a.setJoined(0);
                attendeeMapper.insert(a);
            }
        }
        return id;
    }

    @Override
    public void saveMinutes(Long id, String minutes, String resolution) {
        OaMeeting m = mustGet(id);
        if (Integer.valueOf(ST_CANCELED).equals(m.getStatus())) {
            throw new BizException(409, "已取消的会议不能录纪要");
        }
        OaMeeting upd = new OaMeeting();
        upd.setId(id);
        upd.setMinutes(minutes);
        upd.setResolution(resolution);
        upd.setStatus(ST_DONE);
        upd.setUpdateTime(LocalDateTime.now());
        meetingMapper.updateById(upd);
    }

    @Override
    public void cancel(Long id) {
        OaMeeting m = mustGet(id);
        if (Integer.valueOf(ST_DONE).equals(m.getStatus())) {
            throw new BizException(409, "已结束的会议不能取消");
        }
        OaMeeting upd = new OaMeeting();
        upd.setId(id);
        upd.setStatus(ST_CANCELED);
        upd.setUpdateTime(LocalDateTime.now());
        meetingMapper.updateById(upd);
    }

    @Override
    public void remove(Long id) {
        mustGet(id);
        meetingMapper.deleteById(id);
        attendeeMapper.delete(new LambdaQueryWrapper<OaMeetingAttendee>()
                .eq(OaMeetingAttendee::getMeetingId, id));
    }

    @Override
    public List<OaMeeting> mine(Long userId) {
        List<OaMeetingAttendee> rel = attendeeMapper.selectList(new LambdaQueryWrapper<OaMeetingAttendee>()
                .eq(OaMeetingAttendee::getUserId, userId));
        List<Long> ids = rel.stream().map(OaMeetingAttendee::getMeetingId).collect(Collectors.toList());
        LambdaQueryWrapper<OaMeeting> w = new LambdaQueryWrapper<OaMeeting>()
                .ne(OaMeeting::getStatus, ST_CANCELED)
                .and(x -> {
                    x.eq(OaMeeting::getOrganizerId, userId);
                    if (!ids.isEmpty()) {
                        x.or().in(OaMeeting::getId, ids);
                    }
                })
                .orderByAsc(OaMeeting::getStartTime);
        List<OaMeeting> list = meetingMapper.selectList(w);
        fillNames(list);
        return list;
    }

    @Override
    public List<OaMeetingRoom> rooms() {
        return roomMapper.selectList(new LambdaQueryWrapper<OaMeetingRoom>()
                .orderByAsc(OaMeetingRoom::getId));
    }

    @Override
    public Long saveRoom(OaMeetingRoom room) {
        if (!StringUtils.hasText(room.getRoomName())) {
            throw new BizException(400, "会议室名称不能为空");
        }
        if (room.getId() == null) {
            room.setStatus(1);
            room.setTenantId(0L);
            room.setCreateTime(LocalDateTime.now());
            roomMapper.insert(room);
            return room.getId();
        }
        roomMapper.updateById(room);
        return room.getId();
    }

    @Override
    public List<Map<String, Object>> roomSchedule(Long roomId, LocalDate from, LocalDate to) {
        List<OaMeeting> list = meetingMapper.selectList(new LambdaQueryWrapper<OaMeeting>()
                .eq(OaMeeting::getRoomId, roomId)
                .ne(OaMeeting::getStatus, ST_CANCELED)
                .ge(OaMeeting::getStartTime, from.atStartOfDay())
                .lt(OaMeeting::getStartTime, to.plusDays(1).atStartOfDay())
                .orderByAsc(OaMeeting::getStartTime));
        List<Map<String, Object>> out = new ArrayList<>();
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        for (OaMeeting m : list) {
            Map<String, Object> row = new HashMap<>();
            row.put("id", m.getId());
            row.put("title", m.getTitle());
            row.put("start", f.format(m.getStartTime()));
            row.put("end", f.format(m.getEndTime()));
            out.add(row);
        }
        return out;
    }

    @Override
    public List<Long> attendees(Long meetingId) {
        return attendeeMapper.selectList(new LambdaQueryWrapper<OaMeetingAttendee>()
                        .eq(OaMeetingAttendee::getMeetingId, meetingId))
                .stream().map(OaMeetingAttendee::getUserId).collect(Collectors.toList());
    }

    // ---------- 内部 ----------

    private void fillNames(List<OaMeeting> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        List<OaMeetingRoom> rooms = rooms();
        Map<Long, String> roomMap = rooms.stream()
                .collect(Collectors.toMap(OaMeetingRoom::getId, OaMeetingRoom::getRoomName));
        for (OaMeeting m : list) {
            if (m.getRoomId() != null) {
                m.setRoomName(roomMap.get(m.getRoomId()));
            }
            Long c = attendeeMapper.selectCount(new LambdaQueryWrapper<OaMeetingAttendee>()
                    .eq(OaMeetingAttendee::getMeetingId, m.getId()));
            m.setAttendeeCount(c == null ? 0 : c.intValue());
        }
    }

    private OaMeeting mustGet(Long id) {
        OaMeeting m = meetingMapper.selectById(id);
        if (m == null) {
            throw new BizException(404, "会议不存在");
        }
        return m;
    }

    private String nextNo() {
        String prefix = "HY" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM")) + "-";
        Long n = meetingMapper.selectCount(new LambdaQueryWrapper<OaMeeting>()
                .likeRight(OaMeeting::getMeetingNo, prefix));
        return prefix + String.format("%04d", (n == null ? 0 : n) + 1);
    }
}
