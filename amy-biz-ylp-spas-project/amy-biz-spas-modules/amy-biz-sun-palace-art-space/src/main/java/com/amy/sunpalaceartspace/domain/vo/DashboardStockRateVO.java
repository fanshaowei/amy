package com.amy.sunpalaceartspace.domain.vo;

import lombok.Data;

/**
 * 预约时段满员率趋势项（按 reservation_time 聚合，附带库存状态）
 *
 * @author fantasyfan
 * @date 2026-11-30
 */
@Data
public class DashboardStockRateVO {

    /** 预约时段（yyyy-MM-dd HH:mm） */
    private String time;

    /** 库存状态：0=已过可预约时间，1=正常可预约，2=手动设置不可预约 */
    private Integer status;

    /** 满员率（0~100，已预约数 reserved_count / 已放号数 release_count）；手动关闭时段为 null */
    private Double rate;

    /** 可预约数 reservation_count（同一时段多项目取合计） */
    private Integer reservationCount;

    /** 已预约数 reserved_count（同一时段多项目取合计） */
    private Integer reservedCount;

    /** 售罄时间（yyyy-MM-dd HH:mm:ss）；同一时段多项目取最早售罄时间，未售罄为 null */
    private String soldOutTime;
}
