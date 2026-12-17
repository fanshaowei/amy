package com.amy.sunpalaceartspace.exception;

/**
 * 可重投的预约失败。
 *
 * <p>只在「Redis 库存已回滚、订单可以整单重做」的阶段抛出，例如落单（把订单从
 * 预约中改为待核销）时数据库抛异常或影响行数为 0。消费端收到本异常会重新抛给
 * RocketMQ 重投，下一轮重新抢库存 + 重新落单即可。</p>
 *
 * <p><b>不要</b>用它包装落单之后的步骤（累加统计、标记消息成功）：
 * 那时 userKey 还在有效期内，重投会被 Lua 判定为「重复预约」，
 * 反而把一条已经成功的订单改成预约失败。</p>
 *
 * @author fantasyfan
 */
public class RetryableReservationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public RetryableReservationException(String message) {
        super(message);
    }

    public RetryableReservationException(String message, Throwable cause) {
        super(message, cause);
    }
}
