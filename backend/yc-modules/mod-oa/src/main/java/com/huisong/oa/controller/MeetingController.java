package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.entity.OaMeeting;
import com.huisong.oa.entity.OaMeetingRoom;
import com.huisong.oa.dto.MeetingForm;
import com.huisong.oa.service.MeetingService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 会议管理接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/meetings")
public class MeetingController {

    private final MeetingService meetingService;

    public MeetingController(MeetingService meetingService) {
        this.meetingService = meetingService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:meeting:list')")
    public R<PageResult<OaMeeting>> page(@RequestParam(required = false) String title,
                                         @RequestParam(required = false) Integer status,
                                         @RequestParam(required = false)
                                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                         @RequestParam(defaultValue = "1") int pageNum,
                                         @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(meetingService.page(title, status, date, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:meeting:list')")
    public R<OaMeeting> detail(@PathVariable Long id) {
        return R.ok(meetingService.detail(id));
    }

    @GetMapping("/{id}/attendees")
    @PreAuthorize("@ss.hasPermi('oa:meeting:list')")
    public R<List<Long>> attendees(@PathVariable Long id) {
        return R.ok(meetingService.attendees(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:meeting:add')")
    public R<Long> save(@RequestBody MeetingForm form) {
        return R.ok(meetingService.save(form.getMeeting(), form.getAttendeeIds(),
                SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/minutes")
    @PreAuthorize("@ss.hasPermi('oa:meeting:edit')")
    public R<Void> minutes(@PathVariable Long id, @RequestBody Map<String, String> body) {
        meetingService.saveMinutes(id, body.get("minutes"), body.get("resolution"));
        return R.ok();
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@ss.hasPermi('oa:meeting:cancel')")
    public R<Void> cancel(@PathVariable Long id) {
        meetingService.cancel(id);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:meeting:cancel')")
    public R<Void> remove(@PathVariable Long id) {
        meetingService.remove(id);
        return R.ok();
    }

    @GetMapping("/mine")
    public R<List<OaMeeting>> mine() {
        return R.ok(meetingService.mine(SecurityUtils.currentUserId()));
    }

    @GetMapping("/rooms")
    public R<List<OaMeetingRoom>> rooms() {
        return R.ok(meetingService.rooms());
    }

    @PostMapping("/rooms")
    @PreAuthorize("@ss.hasPermi('oa:room:list')")
    public R<Long> saveRoom(@RequestBody OaMeetingRoom room) {
        return R.ok(meetingService.saveRoom(room));
    }

    @GetMapping("/rooms/{id}/schedule")
    @PreAuthorize("@ss.hasPermi('oa:meeting:list')")
    public R<List<Map<String, Object>>> schedule(@PathVariable Long id,
                                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(meetingService.roomSchedule(id, from, to));
    }
}
