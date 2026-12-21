package com.amy.sunpalaceartspace.domain.resp;

import java.util.List;

import com.amy.sunpalaceartspace.domain.vo.DashboardTrendItemVO;
import lombok.Data;

/**
 * 控制台统计响应对象
 *
 * @author fantasyfan
 * @date 2026-09-13
 */
@Data
public class DashboardStatisticsResp {

    /** 今日预订订单量（按预约日期统计，不含预约中/预约失败） */
    private Long todayReservationCount;

    /** 今日预约人数（含随行，按 guests_num 求和；不含预约中/预约失败） */
    private Long todayReservationUserCount;

    /** 今日核销订单量 */
    private Long todayVerifyCount;

    /** 今日取消订单量（按预约日期 reservation_time 统计：今日预约且状态为已取消） */
    private Long todayCancelCount;

    /** 今日过期订单量（按预约日期 reservation_time 统计：今日预约且状态为已过期） */
    private Long todayExpireCount;

    /** 明日预约人数（含随行，按 guests_num 求和） */
    private Long tomorrowReservationUserCount;

    /** 历史预约总人数（含随行，按 guests_num 求和） */
    private Long totalReservationUserCount;

    /** 今日新增会员 */
    private Long todayNewUserCount;

    /** 会员总数 */
    private Long totalUserCount;

    /** 近30天预约趋势（按日期顺序） */
    private List<DashboardTrendItemVO> last30DaysReservationTrend;

    /** 近30天用户增长趋势（按日期顺序） */
    private List<DashboardTrendItemVO> last30DaysUserTrend;
}
