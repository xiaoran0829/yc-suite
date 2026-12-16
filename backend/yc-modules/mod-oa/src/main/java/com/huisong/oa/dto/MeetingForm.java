package com.huisong.oa.dto;

import com.huisong.oa.entity.OaMeeting;

import java.util.List;

/**
 * 会议提交表单：会议主体 + 参会人。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public class MeetingForm {

    private OaMeeting meeting;
    private List<Long> attendeeIds;

    public OaMeeting getMeeting() { return meeting; }
    public void setMeeting(OaMeeting meeting) { this.meeting = meeting; }
    public List<Long> getAttendeeIds() { return attendeeIds; }
    public void setAttendeeIds(List<Long> attendeeIds) { this.attendeeIds = attendeeIds; }
}
