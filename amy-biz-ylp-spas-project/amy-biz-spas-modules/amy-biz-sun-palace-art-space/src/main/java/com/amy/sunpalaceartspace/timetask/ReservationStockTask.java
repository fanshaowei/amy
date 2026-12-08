package com.amy.sunpalaceartspace.timetask;

import com.amy.sunpalaceartspace.common.SpasLock;
import com.amy.sunpalaceartspace.service.IReservationStockService;
import com.amy.sunpalaceartspace.service.ReservationRulesService;
import com.amy.sunpalaceartspace.service.SubmitReservationOrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Date;

import static com.amy.sunpalaceartspace.constant.SpasConstant.SAPS_RELEASE_LOCK;

/**
 * 预约库存放号逻辑（拆为两个批次）。
 *
 * <p>调度入口已迁移到 amy-job（通过 Feign 内部接口 {@code ReservationStockInnerController} 触发），
 * 本类不再自带 {@code @Scheduled}，避免与 job 重复放号导致库存超发。</p>
 *
 * @ClassName ReservationStockTask
 * @Description 12:00 释放第二天第一批（每时段 +10，共 60）；00:00 释放当天剩余名额（补足至满，共 60）
 * @Author fantasyfan
 * @Date 2026-09-27 16:17
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class ReservationStockTask {
    private final ReservationRulesService reservationRulesService;
    private final SpasLock spasLock;
    private final IReservationStockService reservationStockService;
    private final SubmitReservationOrderService submitReservationOrderService;

    /**
     * 每天 12:00 释放“第二天”第一批名额（每时段 +10，共 60）。
     */
    public void releaseBatch1() {
        spasLock.run(() -> reservationRulesService.releaseStock(new Date(), 1),
                SAPS_RELEASE_LOCK, "releaseBatch1");
    }

    /**
     * 每天 00:00 释放“当天”剩余名额（每时段补足至满，共 60）。
     */
    public void releaseBatch2() {
        spasLock.run(() -> reservationRulesService.releaseStock(new Date(), 2),
                SAPS_RELEASE_LOCK, "releaseBatch2");
    }

    /**
     * 关闭「已经开始」的库存时段（每 30 分钟触发一次）。
     *
     * <p>历史实现是每天 11:30 一次性把当天所有时段（按项目 cut_off_time）关掉，
     * 结果 10 点之后仍能约到 9:00-10:00 的号。现在按当前时刻逐段关闭：过了 10 点，
     * 9:00 与 9:30 两段不可预约，10:00 及之后的时段保留。</p>
     */
    public void updateExpireStock() {
        log.info("Start to updateExpireStock");
        spasLock.run(reservationStockService::expirePassedStock,
                "updateExpireStock", "updateExpireStock");
        log.info("Finish updating expire stock");
    }

    /**
     * 从mq弥补失败订单，如果库存不足，更新预订失败
     */
    public void makeUpUserOrderFromMqRecord() {
        log.info("Start to makeUpUserOrderFromMq");
        submitReservationOrderService.makeUpUserOrderFromMqRecord();
        log.info("Finish making up user orders from MQ");
    }
}
