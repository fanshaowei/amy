package com.amy.sunpalaceartspace.domain.vo;

import lombok.Data;

/**
 * 控制台趋势项（按日期聚合的统计）
 *
 * @author fantasyfan
 * @date 2026-09-13
 */
@Data
public class DashboardTrendItemVO {

    /** 日期（yyyy-MM-dd） */
    private String date;

    /** 通用当日数量（用户增长趋势使用；预约趋势请用下面四个字段） */
    private Long count;

    /** 当日预订订单总量（不含预约中/预约失败） */
    private Long reserveTotalCnt;

    /** 当日预订总人数（含随行；仅用于「今日预约人数」环比，不展示在趋势图） */
    private Long reserveTotalUserCnt;

    /** 当日核销量 */
    private Long reserveVerifyCnt;

    /** 当日过期爽约量 */
    private Long reserveExpireCnt;

    /** 当日取消量 */
    private Long reserveCancelCnt;
}
