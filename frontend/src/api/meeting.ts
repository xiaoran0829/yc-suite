import { del, get, post } from './request'

/** 会议 */
export interface Meeting {
  id?: number
  meetingNo?: string
  title?: string
  roomId?: number
  roomName?: string
  location?: string
  startTime?: string
  endTime?: string
  organizerId?: number
  organizerName?: string
  deptId?: number
  meetingType?: string
  /** 0待开 1进行中 2已结束 3已取消 */
  status?: number
  minutes?: string
  resolution?: string
  attendeeCount?: number
}

/** 会议室 */
export interface MeetingRoom {
  id?: number
  roomName?: string
  location?: string
  capacity?: number
  equipment?: string
  status?: number
}

export function pageMeetings(params: Record<string, unknown>) {
  return get<{ total: number; rows: Meeting[] }>('/oa/meetings', params)
}

export function getMeeting(id: number) {
  return get<Meeting>('/oa/meetings/' + id)
}

export function meetingAttendees(id: number) {
  return get<number[]>('/oa/meetings/' + id + '/attendees')
}

export function saveMeeting(data: { meeting: Partial<Meeting>; attendeeIds?: number[] }) {
  return post<number>('/oa/meetings', data)
}

export function saveMinutes(id: number, minutes: string, resolution: string) {
  return post<void>('/oa/meetings/' + id + '/minutes', { minutes, resolution })
}

export function cancelMeeting(id: number) {
  return post<void>('/oa/meetings/' + id + '/cancel')
}

export function removeMeeting(id: number) {
  return del<void>('/oa/meetings/' + id)
}

export function myMeetings() {
  return get<Meeting[]>('/oa/meetings/mine')
}

export function meetingRooms() {
  return get<MeetingRoom[]>('/oa/meetings/rooms')
}

export function saveMeetingRoom(data: Partial<MeetingRoom>) {
  return post<number>('/oa/meetings/rooms', data)
}
