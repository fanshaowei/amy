package com.amy.sunpalaceartspace.service;

import java.util.List;

import com.amy.sunpalaceartspace.domain.resp.DashboardStatisticsResp;
import com.amy.sunpalaceartspace.domain.vo.DashboardStockRateVO;
import com.amy.sunpalaceartspace.domain.vo.DashboardTrendItemVO;

/**
 * 控制台统计 Service
 *
 * @author fantasyfan
 * @date 2026-09-13
 */
public interface IStatisticService {

    /**
     * 获取控制台统计信息（卡片指标 + 默认趋势）
     *
     * @return 统计响应对象
     */
    DashboardStatisticsResp getDashboardStatistics();

    /**
     * 按日期区间查询订单趋势（区间最大 1 个月）
     *
     * @param start 开始日期 yyyy-MM-dd（含）
     * @param end   结束日期 yyyy-MM-dd（含）
     * @return 按日期补零后的趋势数据
     */
    List<DashboardTrendItemVO> getReservationTrend(String start, String end);

    /**
     * 按日期区间查询用户增长趋势（区间最大 1 个月）
     *
     * @param start 开始日期 yyyy-MM-dd（含）
     * @param end   结束日期 yyyy-MM-dd（含）
     * @return 按日期补零后的趋势数据
     */
    List<DashboardTrendItemVO> getUserTrend(String start, String end);

    /**
     * 按单个日期查询当天各预约时段的满员率
     *
     * @param date 查询日期 yyyy-MM-dd
     * @return 按预约时段升序的满员率（0~100）
     */
    List<DashboardStockRateVO> getStockRate(String date);
}
