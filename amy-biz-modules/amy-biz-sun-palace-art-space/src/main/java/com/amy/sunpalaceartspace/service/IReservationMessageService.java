package com.amy.sunpalaceartspace.service;

import java.util.Date;
import java.util.List;

import com.amy.sunpalaceartspace.domain.entity.ReservationMessage;
import com.amy.sunpalaceartspace.enums.ReservationMessageStatus;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.IService;

/**
 * 预约消息 服务层
 *
 * @author fantasyfan
 * @date 2026-09-28
 */
public interface IReservationMessageService extends IService<ReservationMessage> {

    /**
     * 新增预约消息（默认状态 WAITING 待发送，重试次数 0）
     *
     * @param message 预约消息
     * @return 是否成功
     */
    boolean saveReservationMessage(ReservationMessage message);

    /**
     * 分页查询预约消息（可按会员、项目、预约ID、状态过滤；入参为空表示不限制）
     *
     * @param page          分页参数
     * @param userId        会员ID（可空）
     * @param projectId     项目ID（可空）
     * @param reservationId 预约ID（可空）
     * @param status        状态 code（可空）
     * @return 分页结果
     */
    IPage<ReservationMessage> selectReservationMessagePage(Page<ReservationMessage> page,
            Long userId, Long projectId, String reservationId, Integer status);

    /**
     * 查询可补单的失败消息（FAIL 且重试次数未达上限）
     *
     * @param dateStart     开始时间
     * @param dateEnd       结束时间
     * @param maxRetryCount 最大补单次数
     * @return 消息列表（按创建时间升序，只含还有重试机会的；retry_count 已达上限的消息不再返回）
     */
    List<ReservationMessage> selectRetryableFail(Date dateStart, Date dateEnd, int maxRetryCount);

    /**
     * 更新预约消息状态
     *
     * @param reservationMessageId 消息ID
     * @param status               目标状态
     * @return 是否成功
     */
    boolean updateStatus(Long reservationMessageId, ReservationMessageStatus status);

    /**
     * 标记消息为已发送 SENT（已投递到 MQ）
     *
     * @param reservationMessageId 消息ID
     * @return 是否成功
     */
    boolean markSent(Long reservationMessageId);

    /**
     * 标记消息为发送成功 SUCCESS
     *
     * @param reservationMessageId 消息ID
     * @return 是否成功
     */
    boolean markSuccess(Long reservationMessageId);

    /**
     * 标记消息为发送失败 FAIL
     *
     * @param reservationMessageId 消息ID
     * @return 是否成功
     */
    boolean markFail(Long reservationMessageId);

    /**
     * 原子占用一次重试机会（retry_count + 1，仅当当前次数小于上限时才更新）。
     *
     * <p>既是并发闸门也是次数闸门：MQ 重投与定时补单、或多实例同时补单时，
     * 只有拿到这次机会的执行者才会真正重放，且总次数不会超过 {@code maxRetryCount}。</p>
     *
     * @param reservationMessageId 消息ID
     * @param maxRetryCount        最大补单次数
     * @return true=占用成功（可以重放）；false=已达上限或消息不存在
     */
    boolean tryAcquireRetry(Long reservationMessageId, int maxRetryCount);

    /**
     * 批量删除预约消息（软删除）
     *
     * @param reservationMessageIds 消息ID集合
     * @return 是否成功
     */
    boolean removeReservationMessageByIds(Long[] reservationMessageIds);
}
