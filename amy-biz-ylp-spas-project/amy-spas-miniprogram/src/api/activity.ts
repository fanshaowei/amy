/**
 * 项目/活动接口
 *
 * 后端：MinaAppController
 *  - GET /spas/mina/app/homepage/project                       首页可预约项目列表
 *  - GET /spas/mina/app/project/reservation/info/{projectId}    预约须知 + 各日期号源明细
 */

import type { Activity, ReservationInfo, TimeSlot } from '@/types'
import { request, requestPage } from '@/utils/request'
import { hmsToHm, slotIntervalMinutes } from '@/utils'
import { resolveFileSrc, resolveRichText } from '@/utils/fileUrl'

/** 后端首页项目列表项（MinaHomePageProjectResp） */
interface MinaHomePageProjectResp {
  projectId: number
  projectName: string
  coverArtUrl: string
  reservationStartDate: string
  reservationStartTime: string
  reservationEndDate: string
  reservationEndTime: string
  remainingReservationCount: number
  totalReservationCount: number
  cutOffTime: string
  reservationStatus: number
  travelerCount: number
  reservationStaySecond: number
  reservationCount: number
  totalNum: number
}

/** 默认下单倒计时（秒），后端未配置时兜底 */
const DEFAULT_STAY_SECOND = 180
/** 默认参观时长（分钟），无法推导时兜底 */
const DEFAULT_INTERVAL_MINUTES = 30

/** 首页项目列表缓存，供详情页复用，避免重复请求 */
let cachedProjects: Activity[] = []
/** 最近一次详情缓存，供 getSlots 复用 */
let cachedInfoProjectId = 0
let cachedInfo: ReservationInfo | null = null

function toActivity(raw: MinaHomePageProjectResp): Activity {
  
  return {
    projectId: raw.projectId,
    projectName: raw.projectName || '',
    coverArtUrl: resolveFileSrc(raw.coverArtUrl),
    reservationStartDate: raw.reservationStartDate || '',
    reservationEndDate: raw.reservationEndDate || '',
    reservationStartTime: raw.reservationStartTime || '',
    reservationEndTime: raw.reservationEndTime || '',
    remainingReservationCount: raw.remainingReservationCount || 0,
    totalReservationCount: raw.totalReservationCount || 0,
    cutOffTime: raw.cutOffTime || '',
    reservationStatus: raw.reservationStatus || 1,
    travelerCount: raw.travelerCount || 0,
    reservationStaySecond: raw.reservationStaySecond || DEFAULT_STAY_SECOND,
    reservationCount: raw.reservationCount||0,
    totalNum: (new Date(raw.reservationStartDate + ' ' + raw.reservationEndTime).getTime() - new Date(raw.reservationStartDate + ' ' + raw.reservationStartTime).getTime())/1800000 * raw.reservationCount
  }
}

/**
 * 首页可预约项目列表（公开接口，游客可见）
 * GET /spas/mina/app/homepage/project
 *
 * 后端该接口未加 @MinaApiAuth；必须显式 auth:false，
 * 否则 request() 默认需要登录态，游客连请求都发不出，还会被误判为「登录过期」跳登录页。
 */
export async function getActivities(): Promise<Activity[]> {
  const page = await requestPage<MinaHomePageProjectResp>({
    url: '/spas/mina/app/homepage/project',
    pageNum: 1,
    pageSize: 100,
    auth: false,
    skipAuthRedirect: true,
    silent: true,
  })
  cachedProjects = (page.rows || []).map(toActivity)
  return cachedProjects
}

/**
 * 项目预约信息（预约须知 + 各日期号源明细）
 * GET /spas/mina/app/project/reservation/info/{projectId}
 */
export async function getReservationInfo(projectId: number): Promise<ReservationInfo> {
  const info = await request<ReservationInfo>({
    url: `/spas/mina/app/project/reservation/info/${projectId}`,
  })
  cachedInfoProjectId = projectId
  cachedInfo = {
    reservationNotes: resolveRichText(info?.reservationNotes),
    reservationDetails: info?.reservationDetails || [],
    reservationCount: info?.reservationCount||0
  }
  return cachedInfo
}

/** 从缓存或接口中获取项目基本信息 */
async function findProject(projectId: number): Promise<Activity> {
  let base = cachedProjects.find((item) => item.projectId === projectId)
  if (!base) {
    await getActivities()
    base = cachedProjects.find((item) => item.projectId === projectId)
  }
  if (!base) throw new Error('项目不存在或已下架')
  return base
}

/**
 * 项目详情（预约页所需：项目基本信息 + 预约须知 + 可预约日期）
 * 说明：后端未提供小程序版项目详情接口，此处由「列表 + 预约信息」组合而成
 */
export async function getActivityDetail(projectId: number): Promise<Activity> {
  const info = await getReservationInfo(projectId)
  const base = await findProject(projectId)

  const details = info.reservationDetails || []
  
  const times = (details[0]?.reservationTimeDetails || []).map((item) => item.reservationTime)
  const intervalMinutes = slotIntervalMinutes(times) || DEFAULT_INTERVAL_MINUTES
  let per = info.reservationCount
  console.log(info)
  debugger
  base.totalReservationCount = times.length * per
  const perSlotCount = per|| base.totalReservationCount

  return {
    ...base,
    reservationNotes: info.reservationNotes,
    reservationDates: details.map((item) => item.reservationDate),
    intervalMinutes,
    desc: `开放时间 ${hmsToHm(base.reservationStartTime) == hmsToHm(base.reservationEndTime) ? hmsToHm(base.reservationStartTime): (hmsToHm(base.reservationStartTime) + '-' + hmsToHm(base.reservationEndTime)) }，每时段 ${perSlotCount} 人，每日 ${base.totalReservationCount} 人`,
  }
}

/**
 * 指定日期的可预约时段号源
 * （数据来源于项目预约信息接口）
 */
export async function getSlots(projectId: number, date: string): Promise<TimeSlot[]> {
  let info = cachedInfoProjectId === projectId ? cachedInfo : null
  if (!info) {
    info = await getReservationInfo(projectId)
  }
  const detail = (info.reservationDetails || []).find((item) => item.reservationDate === date)
  return (detail?.reservationTimeDetails || []).map((item) => {
    const remain = item.remainingReservationCount || 0
    // 4 = ReservationStatusEnum.CLOSED：后台关闭该时段（已过可预约时间 / 手动设为不可预约），
    // 与「号被约完」(3) 语义不同，只在文案上区分，两者都不可选
    const closed = item.reservationStatus === 4
    return {
      time: item.reservationTime,
      remain,
      status: item.reservationStatus,
      closed,
      full: closed || item.reservationStatus === 3 || remain <= 0,
    }
  })
}
