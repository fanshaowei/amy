package com.amy.sunpalaceartspace.service.impl;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.amy.sunpalaceartspace.domain.resp.DashboardStatisticsResp;
import com.amy.sunpalaceartspace.domain.vo.DashboardStockRateVO;
import com.amy.sunpalaceartspace.domain.vo.DashboardTrendItemVO;
import com.amy.sunpalaceartspace.mapper.StatisticMapper;
import com.amy.sunpalaceartspace.service.IStatisticService;
import lombok.RequiredArgsConstructor;

/**
 * 控制台统计 Service 实现
 *
 * @author fantasyfan
 * @date 2026-09-13
 */
@Service
@RequiredArgsConstructor
public class StatisticServiceImpl implements IStatisticService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    /** 趋势查询允许的最大跨度（开始日与结束日的天数差） */
    private static final long MAX_TREND_DAYS = 31;

    private final StatisticMapper statisticMapper;

    @Override
    public DashboardStatisticsResp getDashboardStatistics()
    {
        // 时间边界统一在应用层按「自然日」切成左闭右开区间 [start, end)，
        // SQL 里只做裸列比较，保证 reservation_time / verify_time / create_time 上的索引可用
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);
        LocalDate dayAfterTomorrow = tomorrow.plusDays(1);
        // 卡片附带的默认趋势 = [today-29, today]
        LocalDate trendStart = today.minusDays(29);

        Date yesterdayStart = startOfDay(today.minusDays(1));
        Date todayStart = startOfDay(today);
        Date tomorrowStart = startOfDay(tomorrow);
        Date dayAfterTomorrowStart = startOfDay(dayAfterTomorrow);
        Date trendStartDay = startOfDay(trendStart);

        DashboardStatisticsResp resp = new DashboardStatisticsResp();
        resp.setTodayReservationCount(statisticMapper.selectTodayReservationCount(todayStart, tomorrowStart));
        resp.setTodayReservationUserCount(statisticMapper.selectTodayReservationUserCount(todayStart, tomorrowStart));
        resp.setTodayVerifyCount(statisticMapper.selectTodayVerifyCount(todayStart, tomorrowStart));
        resp.setTodayCancelCount(statisticMapper.selectTodayCancelCount(todayStart, tomorrowStart));
        resp.setYesterdayExpireCount(statisticMapper.selectYesterdayExpireCount(yesterdayStart, todayStart));
        resp.setTomorrowReservationUserCount(statisticMapper.selectTomorrowReservationUserCount(tomorrowStart, dayAfterTomorrowStart));
        resp.setTotalReservationUserCount(statisticMapper.selectTotalReservationUserCount());
        resp.setLast30DaysReservationTrend(fillReservationTrend(
                statisticMapper.selectLast30DaysReservationTrend(trendStartDay, tomorrowStart), trendStart, today));
        resp.setTodayNewUserCount(statisticMapper.selectTodayNewUserCount(todayStart, tomorrowStart));
        resp.setTotalUserCount(statisticMapper.selectTotalUserCount());
        resp.setLast30DaysUserTrend(fillUserTrend(
                statisticMapper.selectLast30DaysUserTrend(trendStartDay, tomorrowStart), trendStart, today));

        return resp;
    }

    @Override
    public List<DashboardTrendItemVO> getReservationTrend(String start, String end)
    {
        LocalDate[] range = parseRange(start, end);
        // SQL 用左闭右开，前端传的 end 是包含的日期，这里顺延一天
        return fillReservationTrend(
                statisticMapper.selectLast30DaysReservationTrend(startOfDay(range[0]), startOfDay(range[1].plusDays(1))),
                range[0], range[1]);
    }

    @Override
    public List<DashboardTrendItemVO> getUserTrend(String start, String end)
    {
        LocalDate[] range = parseRange(start, end);
        return fillUserTrend(
                statisticMapper.selectLast30DaysUserTrend(startOfDay(range[0]), startOfDay(range[1].plusDays(1))),
                range[0], range[1]);
    }

    @Override
    public List<DashboardStockRateVO> getStockRate(String date)
    {
        LocalDate day;
        try
        {
            day = LocalDate.parse(date, DATE_FORMATTER);
        }
        catch (Exception e)
        {
            throw new IllegalArgumentException("日期格式应为 yyyy-MM-dd");
        }
        // 单日查询：左闭右开 [当天 00:00, 次日 00:00)，SQL 仍是裸列范围比较，走索引
        return statisticMapper.selectLast30DaysStockRate(startOfDay(day), startOfDay(day.plusDays(1)));
    }

    /**
     * 解析并校验趋势查询的日期区间（前后端都要限制最大 1 个月）
     *
     * @return [开始日, 结束日]，两端都包含
     */
    private LocalDate[] parseRange(String start, String end)
    {
        LocalDate startDate;
        LocalDate endDate;
        try
        {
            startDate = LocalDate.parse(start, DATE_FORMATTER);
            endDate = LocalDate.parse(end, DATE_FORMATTER);
        }
        catch (Exception e)
        {
            throw new IllegalArgumentException("日期格式应为 yyyy-MM-dd");
        }
        if (endDate.isBefore(startDate))
        {
            throw new IllegalArgumentException("结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) > MAX_TREND_DAYS)
        {
            throw new IllegalArgumentException("查询区间不能超过一个月");
        }
        return new LocalDate[]{startDate, endDate};
    }

    /**
     * 取某个自然日的零点时刻（左闭右开区间的边界）
     *
     * @param date 自然日
     * @return 该日 00:00:00 对应的 {@link Date}
     */
    private Date startOfDay(LocalDate date)
    {
        return Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    /** 生成 [start, end] 闭区间的连续日期序列，格式 yyyy-MM-dd */
    private List<String> datesBetween(LocalDate start, LocalDate end)
    {
        List<String> dates = new ArrayList<>();
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1))
        {
            dates.add(date.format(DATE_FORMATTER));
        }
        return dates;
    }

    /**
     * 预约趋势补零：数据库只返回有数据的日期，这里补齐为所选区间的连续日期，
     * 且五个指标（订单总量/总人数/核销/过期/取消）都要补，否则折线会断线。
     */
    private List<DashboardTrendItemVO> fillReservationTrend(List<DashboardTrendItemVO> dbList,
            LocalDate start, LocalDate end)
    {
        Map<String, DashboardTrendItemVO> byDate = dbList.stream()
                .collect(Collectors.toMap(DashboardTrendItemVO::getDate, item -> item, (a, b) -> a));

        List<DashboardTrendItemVO> result = new ArrayList<>();
        for (String dateStr : datesBetween(start, end))
        {
            DashboardTrendItemVO dbItem = byDate.get(dateStr);
            DashboardTrendItemVO item = new DashboardTrendItemVO();
            item.setDate(dateStr);
            item.setReserveTotalCnt(dbItem != null && dbItem.getReserveTotalCnt() != null
                    ? dbItem.getReserveTotalCnt() : 0L);
            item.setReserveTotalUserCnt(dbItem != null && dbItem.getReserveTotalUserCnt() != null
                    ? dbItem.getReserveTotalUserCnt() : 0L);
            item.setReserveVerifyCnt(dbItem != null && dbItem.getReserveVerifyCnt() != null
                    ? dbItem.getReserveVerifyCnt() : 0L);
            item.setReserveExpireCnt(dbItem != null && dbItem.getReserveExpireCnt() != null
                    ? dbItem.getReserveExpireCnt() : 0L);
            item.setReserveCancelCnt(dbItem != null && dbItem.getReserveCancelCnt() != null
                    ? dbItem.getReserveCancelCnt() : 0L);
            result.add(item);
        }
        return result;
    }

    /**
     * 用户增长趋势补零：用户趋势只有单一 count，沿用通用字段，避免和预约五指标混淆。
     */
    private List<DashboardTrendItemVO> fillUserTrend(List<DashboardTrendItemVO> dbList,
            LocalDate start, LocalDate end)
    {
        Map<String, Long> byDate = dbList.stream()
                .collect(Collectors.toMap(DashboardTrendItemVO::getDate,
                        item -> item.getCount() != null ? item.getCount() : 0L,
                        (a, b) -> a));

        List<DashboardTrendItemVO> result = new ArrayList<>();
        for (String dateStr : datesBetween(start, end))
        {
            DashboardTrendItemVO item = new DashboardTrendItemVO();
            item.setDate(dateStr);
            item.setCount(byDate.getOrDefault(dateStr, 0L));
            result.add(item);
        }
        return result;
    }
}
