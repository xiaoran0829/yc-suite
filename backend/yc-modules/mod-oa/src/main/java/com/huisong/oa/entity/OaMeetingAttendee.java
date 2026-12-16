package com.huisong.oa.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;

/**
 * 会议参会人。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@TableName("yc_meeting_attendee")
public class OaMeetingAttendee implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long meetingId;
    private Long userId;
    /** HOST 主持 / ATTEND 参会 / RECORD 记录 */
    private String role;
    private Integer joined;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Integer getJoined() { return joined; }
    public void setJoined(Integer joined) { this.joined = joined; }
}
