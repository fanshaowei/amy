package com.amy.sunpalaceartspace.service;

import java.util.Date;
import java.util.List;

import com.amy.sunpalaceartspace.domain.entity.ReservationStock;
import com.amy.sunpalaceartspace.enums.ReservationStockStatus;
import com.baomidou.mybatisplus.spring.service.IService;

/**
 * 预约库存 服务层
 *
 * @author fantasyfan
 * @date 2026-09-28
 */
public interface IReservationStockService extends IService<ReservationStock> {

    /**
     * 新增预约库存（默认状态=正常可预约 1）
     *
     * @param stock 预约库存
     * @return 是否成功
     */
    boolean saveReservationStock(ReservationStock stock);

    /**
     * 查询指定项目、指定时段的库存（一个项目+时段唯一对应一条库存记录；返回 null 表示不存在）
     *
     * @param projectId       项目ID
     * @param reservationTime 预约时段（Date，列存 DATETIME）
     * @return 库存记录
     */
    ReservationStock selectByProjectAndTime(Long projectId, Date reservationTime);

    /**
     * 查询指定项目「某一天及以后」的全部时段库存，按预约时段升序。
     *
     * <p>reservationTime DATETIME，传一个 Date 下界（含）即可筛出该时刻及之后的所有库存。</p>
     *
     * @param projectId 项目ID
     * @param minDate   时间下界（含）
     * @return 库存列表
     */
    List<ReservationStock> selectStockByIdAndTimeGe(Long projectId, Date minDate);

    /**
     * 查询「某时刻及以后」<b>最晚的一条</b>时段库存，<b>不区分状态</b>。
     *
     * <p>用于小程序「预约动态」：只要某天的库存行存在，就说明这天的号已经放出来了，
     * 即便该天的时段已经全部过期（status=0/2）也要能查到，避免 11:30~12:00 这段
     * 「今天已关、明天未放」的空窗期什么都展示不出来。</p>
     *
     * <p>按 {@code reservation_time} 倒序取第一条：12:00 之前是最晚的那一行（今天最后一段），
     * 12:00 释放明天名额后自然切到明天的最后一段。</p>
     *
     * @param projectId 项目ID；传 null 表示不限项目
     * @param minDate   时间下界（含）
     * @return 最新的一条库存行；没有则返回 null
     */
    ReservationStock selectLatestStock(Long projectId, Date minDate);

    /**
     * 预约成功后累加已预约数（用于库存统计：可用 = 已放号 - 已预约）
     *
     * @param projectId       项目ID
     * @param reservationTime 预约时段（Date，列存 DATETIME）
     * @param reservationUserCount 预约用户数（预约人+随行人数）扣库存
     * @return 是否成功
     */
    boolean incrementReservedCount(Long projectId, Date reservationTime, int reservationUserCount);

    /**
     * 查询指定状态的全部库存：既用于把「正常可预约」的时段重建到 Redis 缓存，
     * 也用于小程序预约动态看板判断「当前哪些项目/日期有生效放号库存」。
     *
     * <p>继承 {@code BaseEntity} 的 @TableLogic 会自动过滤软删行。</p>
     *
     * @param status 状态枚举（非空）
     * @return 库存列表
     */
    List<ReservationStock> selectAllByStatus(ReservationStockStatus status);

    /**
     * 查询「除指定状态以外」的全部库存（用于清除过期/手动关闭时段可能残留的 Redis 缓存 key）
     *
     * @param excludeStatus 需要排除的状态枚举（非空）
     * @return 库存列表
     */
    List<ReservationStock> selectAllExcludeStatus(ReservationStockStatus excludeStatus);

    /**
     * 将「已经开始」的库存时段置为过期不可预约，并清掉对应的 Redis 库存 key。
     *
     * <p>判定基准是当前时刻（截断到分钟），即 {@code reservation_time < 当前分钟整点} 视为已开始；
     * 若项目配置了当天截止时间且当前已过截止点，则连截止那一段一起关闭（如 11:30 之后
     * 连 11:30-12:00 这段也不再开放）。每 30 分钟执行一次即可做到「过了 10 点就约不到 9-10 点」。</p>
     *
     * @return 本次置为过期的库存行数
     */
    int expirePassedStock();
}
