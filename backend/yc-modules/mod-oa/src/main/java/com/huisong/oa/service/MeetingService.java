package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.entity.OaMeeting;
import com.huisong.oa.entity.OaMeetingRoom;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 会议服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface MeetingService {

    PageResult<OaMeeting> page(String title, Integer status, LocalDate date, int pageNum, int pageSize);

    OaMeeting detail(Long id);

    /** 新建/修改会议；roomId 非空时校验时间冲突 */
    Long save(OaMeeting meeting, List<Long> attendeeIds, Long operatorId);

    /** 保存纪要 */
    void saveMinutes(Long id, String minutes, String resolution);

    void cancel(Long id);

    void remove(Long id);

    /** 我的会议（我组织或我参会） */
    List<OaMeeting> mine(Long userId);

    /** 会议室列表 */
    List<OaMeetingRoom> rooms();

    Long saveRoom(OaMeetingRoom room);

    /** 某会议室的占用情况（日历用） */
    List<Map<String, Object>> roomSchedule(Long roomId, LocalDate from, LocalDate to);

    /** 参会人 id 列表 */
    List<Long> attendees(Long meetingId);
}
