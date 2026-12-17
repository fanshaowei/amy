package com.amy.sunpalaceartspace.controller;

import java.util.List;

import com.amy.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.amy.common.core.web.controller.BaseController;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.sunpalaceartspace.domain.resp.DashboardStatisticsResp;
import com.amy.sunpalaceartspace.domain.vo.DashboardStockRateVO;
import com.amy.sunpalaceartspace.domain.vo.DashboardTrendItemVO;
import com.amy.sunpalaceartspace.service.IStatisticService;
import lombok.RequiredArgsConstructor;

/**
 * 控制台统计 信息操作处理
 *
 * @author fantasyfan
 * @date 2026-09-13
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/dashboard")
public class DashboardController extends BaseController {

    private final IStatisticService statisticService;

    /**
     * 获取控制台统计信息（卡片指标）
     */
    @RequiresPermissions("sunpalaceartspace:dashboard:query")
    @GetMapping("/statistics")
    public R<DashboardStatisticsResp> getStatistics()
    {
        return R.ok(statisticService.getDashboardStatistics());
    }

    /**
     * 按日期区间查询订单趋势（最大 1 个月）
     */
    @RequiresPermissions("sunpalaceartspace:dashboard:query")
    @GetMapping("/reservation-trend")
    public R<List<DashboardTrendItemVO>> getReservationTrend(@RequestParam String start, @RequestParam String end)
    {
        try
        {
            return R.ok(statisticService.getReservationTrend(start, end));
        }
        catch (IllegalArgumentException e)
        {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 按日期区间查询用户增长趋势（最大 1 个月）
     */
    @RequiresPermissions("sunpalaceartspace:dashboard:query")
    @GetMapping("/user-trend")
    public R<List<DashboardTrendItemVO>> getUserTrend(@RequestParam String start, @RequestParam String end)
    {
        try
        {
            return R.ok(statisticService.getUserTrend(start, end));
        }
        catch (IllegalArgumentException e)
        {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 按单个日期查询当天各预约时段的满员率
     */
    @RequiresPermissions("sunpalaceartspace:dashboard:query")
    @GetMapping("/stock-rate")
    public R<List<DashboardStockRateVO>> getStockRate(@RequestParam String date)
    {
        try
        {
            return R.ok(statisticService.getStockRate(date));
        }
        catch (IllegalArgumentException e)
        {
            return R.fail(e.getMessage());
        }
    }
}
