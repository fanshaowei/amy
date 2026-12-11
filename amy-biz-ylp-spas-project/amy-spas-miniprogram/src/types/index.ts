/**
 * 全局类型定义
 *
 * 字段命名与后端 amy-biz-modules/amy-biz-sun-palace-art-space 的小程序接口保持一致，
 * 接口原始结构见：
 *  - MinaHomePageProjectResp / MinaProjectReservationInfoResp / MinaReservationUserInfoResp
 *  - ReservationOrderReq / ReservationOrderVO
 */

/** AppIcon 支持的线性图标名（纯 CSS 绘制，见 components/AppIcon.vue） */
export type IconName =
  | 'location'
  | 'calendar'
  | 'clock'
  | 'search'
  | 'ticket'
  | 'bell'
  | 'user'
  | 'shield'
  | 'list'
  | 'arrow'
  | 'next'
  | 'sparkle'
  | 'scan'
  | 'info'
  | 'trash'
  | 'check'
  | 'plus'
  | 'close'
  | 'note'
  | 'sun'
  | 'feather'
  | 'phone'
  | 'horn'
  | 'appointment'

/** 证件类型（与后端 IdType 枚举一致：1身份证 2护照 3港澳通行证 4台湾通行证 5军官证） */
export type CardType = 1 | 2 | 3 | 4 | 5

export interface CardTypeOption {
  id: CardType
  title: string
  enabled: boolean
}

/** 证件类型选项 */
export const CARD_TYPES: CardTypeOption[] = [
  { id: 1, title: '第二代居民身份证', enabled: true },
  { id: 2, title: '护照', enabled: true },
  { id: 3, title: '港澳通行证', enabled: true },
  { id: 4, title: '台湾通行证', enabled: true },
  { id: 5, title: '军官证', enabled: true },
]

/** 证件类型展示文案 */
export function cardTypeTitle(id: CardType | number): string {
  return CARD_TYPES.find((c) => c.id === id)?.title || '未知证件'
}

/**
 * 证件类型 -> 后端订单 idType 编码（1~5，与后端 IdType 枚举一致）。
 * 未知值兜底为身份证，避免后端校验失败阻塞下单。
 */
export function cardTypeToIdType(id: CardType | number): CardType {
  return CARD_TYPES.some((c) => c.id === id) ? (id as CardType) : 1
}

/**
 * 预约订单状态（与后端 ReservationOrderStatus 一致）
 * -1预约失败 0待核销 1已核销 2已过期 3已取消 4预约中
 */
export type ReserveStatus = -1 | 0 | 1 | 2 | 3 | 4

export const RESERVE_STATUS: Record<number, { text: string; type: string }> = {
  [-1]: { text: '预约失败', type: 'fail' },
  0: { text: '待核销', type: 'pending' },
  1: { text: '已核销', type: 'done' },
  2: { text: '已过期', type: 'expired' },
  3: { text: '已取消', type: 'cancel' },
  4: { text: '预约中', type: 'booking' },
}

/**
 * 号源状态（与后端 ReservationStatusEnum 一致）
 * 1充足 2紧张 3已满 4不可预约
 */
export type RemainStatus = 1 | 2 | 3 | 4

export const REMAIN_STATUS: Record<number, { text: string; type: string }> = {
  1: { text: '充足号源', type: 'plenty' },
  2: { text: '号源紧张', type: 'tight' },
  3: { text: '已约满', type: 'soldout' },
  4: { text: '不可预约', type: 'closed' },
}

/** 会员身份（与后端 UserTypeEnum 一致：1用户 2核销员） */
export type UserType = 1 | 2

/** 项目/活动（对应后端 MinaHomePageProjectResp） */
export interface Activity {
  reservationCount: number
  projectId: number
  projectName: string
  /** 封面图 */
  coverArtUrl: string
  /** 可预约开始日期 yyyy-MM-dd */
  reservationStartDate: string
  /** 可预约结束日期 yyyy-MM-dd */
  reservationEndDate: string
  /** 每日预约开始时间 HH:mm:ss */
  reservationStartTime: string
  /** 每日预约结束时间 HH:mm:ss */
  reservationEndTime: string
  /** 剩余预约号数 */
  remainingReservationCount: number
  /** 总预约号数 */
  totalReservationCount: number
  /** 每日预约截止时间 HH:mm:ss */
  cutOffTime: string
  /** 号源状态 1充足 2紧张 3已满 */
  reservationStatus: number
  /** 可随行人数（对应 Projects.travelerCount） */
  travelerCount: number
  /** 预约界面停留秒数（下单倒计时） */
  reservationStaySecond: number
  /** 预约须知（详情接口返回） */
  reservationNotes?: string
  /** 可预约日期列表（详情接口返回） */
  reservationDates?: string[]
  /** 时段间隔（分钟），由号源明细推导，用于展示参观时长 */
  intervalMinutes?: number
  /** 概览文案（前端根据开放时间规则生成） */
  desc?: string
}

/** 时间段号源（对应后端 ReservationTimeDetails） */
export interface TimeSlot {
  /** 时段 HH:mm:ss */
  time: string
  /** 剩余号数 */
  remain: number
  /** 号源状态 1充足 2紧张 3已满 4不可预约 */
  status: number
  /** 不可选择（约满或不可预约） */
  full: boolean
  /**
   * 后台关闭该时段（已过可预约时间 / 手动设为不可预约），与「号被约完」语义不同。
   * 对应 ReservationStatusEnum.CLOSED(4)。
   */
  closed: boolean
}

/** 随行人身份信息（对应后端 UserIdentity 快照） */
export interface ReservePerson {
  name: string
  /** 证件类型 1身份证 2护照 3港澳通行证 4台湾通行证 5军官证 */
  idType: number
  idNum: string
  phone?: string
  /** 性别 0女 1男 */
  gender?: number
}

/** 某日期的可预约时段（对应后端 ReservationDetails） */
export interface ReservationDateDetail {
  /** 预约日期 yyyy-MM-dd */
  reservationDate: string
  reservationTimeDetails: {
    /** 时段 HH:mm:ss */
    reservationTime: string
    remainingReservationCount: number
    /** 号源状态 1充足 2紧张 3已满 */
    reservationStatus: number
  }[]
}

/** 项目预约信息（对应后端 MinaProjectReservationInfoResp） */
export interface ReservationInfo {
  /** 预约须知 */
  reservationNotes: string
  reservationDetails: ReservationDateDetail[]
  reservationCount: number
}

/** 预约记录（对应后端 ReservationOrderVO） */
export interface ReserveRecord {
  reservationOrderId: number
  /** 预约单号（核销/详情查询以此为准） */
  reservationNum: string
  projectId: number
  projectName: string
  reservationUserId: number
  /** 会员编号 */
  reservationUserNumber: string
  reservationUserName: string
  /** 预约人姓名 */
  name: string
  /** 预约人手机号 */
  phone: string
  /** 证件类型编码（1身份证 2护照 3港澳通行证 4台湾通行证 5军官证） */
  idType: number
  idNum: string
  /** 预约人数（含本人） */
  guestsNum: number
  /** 预约时间 yyyy-MM-dd HH:mm:ss */
  reservationTime: string
  /** 状态 -1预约失败 0待核销 1已核销 2已过期 3已取消 4预约中 */
  reservationStatus: number
  reservationStatusName: string
  /** 预约状态说明（状态流转时写入的原因/补充说明，可为空） */
  statusMsg?: string
  /** 核销人 */
  verifyBy: string
  /** 核销时间 */
  verifyTime: string
  createTime: string
  /** 随行人员（后端为 JSON 字符串列表，已在 api 层解析） */
  compUsers: ReservePerson[],
  verifyCode: string
  /**
   * 核销码有效持续时长（分钟），来自后端 spas.verifyCodeEffectiveDuration。
   * 仅「待核销」订单返回；详情页用它倒计时，归零时重新取码。
   */
  verifyCodeEffectiveDuration?: number
}

/**
 * 预约动态订单（对应后端 NextDayReservationOrderResp
 * 用于首页「预约动态」公开信息滚动展示
 */
export interface NextDayReservation {
  /** 预约人姓名 */
  name: string
  /** 联系电话（后端已脱敏，形如 138****1234） */
  phone: string
  /** 预约时间 yyyy-MM-dd HH:mm:ss */
  reservationTime: string
}

/**
 * 通知公告列表项（对应后端 MinaNoticeItemResp）
 * 数据源为后台管理的 sys_notice 表（只读）
 */
export interface NoticeItem {
  noticeId: number
  noticeTitle: string
  /** 公告类型 1通知 2公告 */
  noticeType: string
  /** 封面图展示地址（接口适配层已解析；未设置时为空串） */
  coverImage?: string
  /** 是否在首页轮播显示标题（0否 1是；未返回时按显示处理） */
  showTitle?: string
  /** 发布时间 yyyy-MM-dd HH:mm:ss */
  createTime: string
}

/** 通知公告详情（对应后端 MinaNoticeDetailResp，正文为 HTML 富文本） */
export interface NoticeDetail extends NoticeItem {
  noticeContent: string
}

/** 会员信息（对应后端 MinaReservationUserInfoResp） */
export interface User {
  reservationUserId: number
  nickname: string
  avatarImgUrl: string
  phone: string
  /** 1用户 2核销员 */
  type: UserType
  /** 是否已实名 */
  isVerified?: boolean
  /** 证件号码（实名后返回） */
  idNum?: string
  /** 实名姓名（实名后返回） */
  name?: string
  /** 证件类型 1身份证 2护照 3港澳通行证 4台湾通行证 5军官证 */
  idType?: number
}

/** 随行人/实名身份记录（对应后端 UserIdentityVO） */
export interface UserIdentity {
  /** 记录ID（修改/删除时使用） */
  userIdentityId: number
  /** 所属会员ID */
  reservationUserId: number
  name: string
  /** 证件类型 1身份证 2护照 3港澳通行证 4台湾通行证 5军官证 */
  idType: number
  idNum: string
  /** 性别 0女 1男 */
  gender?: number
  phone: string
  /** 是否随行人 */
  isFollower: boolean
  createTime?: string
}

/** 分页结果（对应后端 TableDataInfo） */
export interface TableDataInfo<T> {
  total: number
  rows: T[]
}

/**
 * API 统一返回结构（对应后端 R<T>）
 * 注意：成功码为 200（Constants.SUCCESS），不是 0
 */
export interface ApiResult<T = unknown> {
  code: number
  msg: string
  data: T
}
