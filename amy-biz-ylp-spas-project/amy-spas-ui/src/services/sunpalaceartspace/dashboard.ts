import {request} from '@umijs/max';
import type {RuoYiResponse} from '@/types/api';

/** 控制台趋势项（按日期聚合的统计） */
export interface DashboardTrendItem {
    /** 日期（yyyy-MM-dd） */
    date: string;
    /** 用户增长趋势的当日新增会员数 */
    count?: number;
    /** 当日预订订单总量（不含预约中/预约失败） */
    reserveTotalCnt?: number;
    /** 当日预订总人数（含随行，用于环比） */
    reserveTotalUserCnt?: number;
    /** 当日核销量（按预约日期统计的最终状态） */
    reserveVerifyCnt?: number;
    /** 当日过期量（按预约日期统计的最终状态） */
    reserveExpireCnt?: number;
    /** 当日取消量（按预约日期统计的最终状态） */
    reserveCancelCnt?: number;
}

/** 预约时段满员率趋势项（横轴为 reservation_time） */
export interface DashboardStockRateItem {
    /** 预约时段（yyyy-MM-dd HH:mm） */
    time: string;
    /** 满员率（0~100，已预约数 / 已放号数）；手动关闭时段为 null */
    rate?: number | null;
    /** 库存状态：0=已过可预约时间，1=正常可预约，2=手动设置不可预约 */
    status?: number;
    /** 售罄时间（yyyy-MM-dd HH:mm:ss），未售罄为空 */
    soldOutTime?: string | null;
    /** 可预约数 reservation_count */
    reservationCount?: number;
    /** 已预约数 reserved_count */
    reservedCount?: number;
}

/** 控制台统计信息（对应后端 DashboardStatisticsResp） */
export interface DashboardStatistics {
    /** 今日预订订单量（不含预约中/预约失败） */
    todayReservationCount?: number;
    /** 今日预约人数（含随行，不含预约中/预约失败） */
    todayReservationUserCount?: number;
    /** 今日核销人数 */
    todayVerifyCount?: number;
    /** 今日取消量（按预约日期 reservation_time 统计：今日预约且已取消） */
    todayCancelCount?: number;
    /** 今日过期量（按预约日期 reservation_time 统计：今日预约且已过期） */
    todayExpireCount?: number;
    /** 明日预约人数（含随行） */
    tomorrowReservationUserCount?: number;
    /** 历史预约总人数（含随行） */
    totalReservationUserCount?: number;
    /** 今日新增会员 */
    todayNewUserCount?: number;
    /** 会员总数 */
    totalUserCount?: number;
    /** 近30天预约趋势（按日期顺序） */
    last30DaysReservationTrend?: DashboardTrendItem[];
    /** 近30天用户增长趋势（按日期顺序） */
    last30DaysUserTrend?: DashboardTrendItem[];
}

/** 获取控制台统计信息 */
export const getDashboardStatistics = () =>
    request<RuoYiResponse<DashboardStatistics>>('/spas/dashboard/statistics');

/** 按日期区间查询订单趋势（最大 1 个月） */
export const getReservationTrend = (start: string, end: string) =>
    request<RuoYiResponse<DashboardTrendItem[]>>('/spas/dashboard/reservation-trend', {params: {start, end}});

/** 按日期区间查询用户增长趋势（最大 1 个月） */
export const getUserTrend = (start: string, end: string) =>
    request<RuoYiResponse<DashboardTrendItem[]>>('/spas/dashboard/user-trend', {params: {start, end}});

/** 按单个日期查询当天各预约时段满员率 */
export const getStockRate = (date: string) =>
    request<RuoYiResponse<DashboardStockRateItem[]>>('/spas/dashboard/stock-rate', {params: {date}});
