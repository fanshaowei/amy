package com.amy.sunpalaceartspace.service.impl;

import java.util.Arrays;
import java.util.Date;
import java.util.List;

import com.amy.common.core.utils.DateUtils;
import com.amy.sunpalaceartspace.domain.entity.ReservationMessage;
import com.amy.sunpalaceartspace.enums.ReservationMessageStatus;
import com.amy.sunpalaceartspace.mapper.ReservationMessageMapper;
import com.amy.sunpalaceartspace.service.IReservationMessageService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 预约消息 服务层实现（MyBatis-Plus 模式，单表 CRUD）
 *
 * @author fantasyfan
 * @date 2026-09-28
 */
@Service
public class ReservationMessageServiceImpl extends ServiceImpl<ReservationMessageMapper, ReservationMessage>
        implements IReservationMessageService {

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveReservationMessage(ReservationMessage message) {
        if (message.getStatus() == null) {
            message.setStatus(ReservationMessageStatus.WAITING.getCode());
        }
        if (message.getRetryCount() == null) {
            message.setRetryCount(0);
        }
        message.setCreateTime(DateUtils.getNowDate());
        return save(message);
    }

    @Override
    public IPage<ReservationMessage> selectReservationMessagePage(Page<ReservationMessage> page,
            Long userId, Long projectId, String reservationId, Integer status) {
        LambdaQueryWrapper<ReservationMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(status != null, ReservationMessage::getStatus, status)
                .orderByDesc(ReservationMessage::getCreateTime);
        return page(page, wrapper);
    }

    @Override
    public List<ReservationMessage> selectRetryableFail(Date dateStart, Date dateEnd, int maxRetryCount) {
        LambdaQueryWrapper<ReservationMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ReservationMessage::getStatus, ReservationMessageStatus.FAIL.getCode())
                .ge(ReservationMessage::getCreateTime, dateStart)
                .le(ReservationMessage::getCreateTime, dateEnd)
                // retry_count 可能是历史数据里的 NULL，按 0 次处理；已达上限的不再捞出来空转
                .and(w -> w.isNull(ReservationMessage::getRetryCount)
                        .or().lt(ReservationMessage::getRetryCount, maxRetryCount))
                .orderByAsc(ReservationMessage::getCreateTime);
        return list(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(Long reservationMessageId, ReservationMessageStatus status) {
        ReservationMessage update = new ReservationMessage();
        update.setStatus(status.getCode());
        update.setUpdateTime(DateUtils.getNowDate());
        LambdaUpdateWrapper<ReservationMessage> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(ReservationMessage::getReservationMessageId, reservationMessageId);
        return update(update, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markSent(Long reservationMessageId) {
        return updateStatus(reservationMessageId, ReservationMessageStatus.SENT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markSuccess(Long reservationMessageId) {
        return updateStatus(reservationMessageId, ReservationMessageStatus.SUCCESS);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markFail(Long reservationMessageId) {
        return updateStatus(reservationMessageId, ReservationMessageStatus.FAIL);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean tryAcquireRetry(Long reservationMessageId, int maxRetryCount) {
        // 单条 UPDATE 完成「判上限 + 自增」：IFNULL 兼容历史 NULL，条件里带 < 上限，
        // 并发时数据库行锁保证只有一个执行者能拿到这一张「重试券」
        LambdaUpdateWrapper<ReservationMessage> wrapper = new LambdaUpdateWrapper<>();
        wrapper.setSql("retry_count = IFNULL(retry_count, 0) + 1")
                .set(ReservationMessage::getUpdateTime, DateUtils.getNowDate())
                .eq(ReservationMessage::getReservationMessageId, reservationMessageId)
                .and(w -> w.isNull(ReservationMessage::getRetryCount)
                        .or().lt(ReservationMessage::getRetryCount, maxRetryCount));
        return update(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeReservationMessageByIds(Long[] reservationMessageIds) {
        return removeByIds(Arrays.asList(reservationMessageIds));
    }
}
