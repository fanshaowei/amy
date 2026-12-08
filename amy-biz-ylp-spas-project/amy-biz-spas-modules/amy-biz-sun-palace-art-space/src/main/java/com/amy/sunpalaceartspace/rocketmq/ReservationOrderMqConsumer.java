package com.amy.sunpalaceartspace.rocketmq;

import com.amy.sunpalaceartspace.domain.bo.ReservationOrderMqSendBO;
import com.amy.sunpalaceartspace.exception.RetryableReservationException;
import com.amy.sunpalaceartspace.service.IReservationMessageService;
import com.amy.sunpalaceartspace.service.SubmitReservationOrderService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.ConsumeMode;
import org.apache.rocketmq.spring.annotation.MessageModel;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.annotation.SelectorType;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

import static com.amy.sunpalaceartspace.constant.SpasConstant.*;

/**
 * @ClassName RocketmqConsumer
 * @Description TODO
 * @Author fantasyfan
 * @Date 2023/4/18 19:40
 */
@RequiredArgsConstructor
@Slf4j
@Component
@RocketMQMessageListener(consumerGroup = MQ_CONSUMER_GROUP, topic = MQ_TOPIC,
        selectorType = SelectorType.TAG, selectorExpression = MQ_TAG,
        consumeMode = ConsumeMode.CONCURRENTLY, messageModel = MessageModel.CLUSTERING,
        maxReconsumeTimes = ReservationOrderMqConsumer.MAX_RECONSUME_TIMES
)
public class ReservationOrderMqConsumer implements RocketMQListener<MessageExt> {

    /**
     * 落单失败的最大重投次数（reconsumeTimes 的上限）。
     *
     * <p>取 1 = 只重投一次（失败后约 10 秒再投一次，总共消费 2 次），之后立刻把消息置 FAIL
     * 交给定时补单，让订单尽快落到终态。瞬时故障（数据库抖动）这一次重投足够应付；
     * 「消费者读不到订单」那种结构性竞态已经由 afterCommit 发送根治，不需要靠多次重投兜。</p>
     */
    static final int MAX_RECONSUME_TIMES = 1;

    private final SubmitReservationOrderService submitReservationOrderService;
    private final IReservationMessageService reservationMessageService;
    private final ObjectMapper objectMapper;
    private final Tracer tracer;
    private final Propagator propagator;

    /**
     * 消费入口。
     *
     * <p>泛型用 {@link MessageExt} 而不是 String：rocketmq-spring 只在泛型是 MessageExt / Message 时
     * 把原始消息原样交出来，否则会先反序列化成业务对象 —— 而 traceparent 在 user property 里，
     * 只有拿到原始消息才取得到。</p>
     *
     * <p>{@code extract} 会把生产者的 traceparent 解析成 parent，消费端成为它的子 span；
     * 同一个 traceId 也会写进 MDC，下方 service 里打的日志就都带上了。</p>
     *
     * <p>异常策略（避免同一条消息被两个通道同时重试）：</p>
     * <ul>
     *   <li>落单阶段的可重试失败 → 上抛让 MQ 重投（这段时间消息状态是 SENT，定时补单只扫 FAIL，不会插手）；</li>
     *   <li>重投次数用完 → 先把消息置 FAIL 再上抛，此后由定时补单独占重放；</li>
     *   <li>业务拒绝 / 落单之后的异常 → 只记日志不再上抛：重投会被 Lua 判成「重复预约」，
     *       反而把一条已成功的订单改成预约失败。</li>
     * </ul>
     */
    @Override
    public void onMessage(MessageExt raw) {
        String body = new String(raw.getBody(), StandardCharsets.UTF_8);
        // 老消息（或未注入 traceparent 的生产者）没有该属性，extract 得到空上下文，
        // start() 时自然新建一条 trace，不会抛异常
        Span span = propagator.extract(raw, (message, key) -> message.getUserProperty(key))
                .name("reservation-order-consume")
                .kind(Span.Kind.CONSUMER)
                .tag("messaging.system", "rocketmq")
                .tag("messaging.destination", MQ_TOPIC)
                .tag("messaging.rocketmq.message_id", raw.getMsgId())
                .start();
        ReservationOrderMqSendBO bo = null;
        // 进入 scope 后 Brave 的 MDCScopeDecorator 才会把 traceId 写进 MDC；
        // 不包这一层，日志里的 [%X{traceId:-}] 仍然是空的
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            log.info("消费者接收消息: => {}", body);
            bo = objectMapper.readValue(body, ReservationOrderMqSendBO.class);
            submitReservationOrderService.reservateOrder(bo);
        } catch (JsonProcessingException e) {
            span.error(e);
            log.error("消息体反序列化失败，重投也不会成功，将由 MQ 重投至死信, msgId:{}, reconsumeTimes:{}, body:{}",
                    raw.getMsgId(), raw.getReconsumeTimes(), body, e);
            throw new RuntimeException(e);
        } catch (RetryableReservationException e) {
            span.error(e);
            // 已经是最后一次投递（reconsumeTimes 从 0 开始，等于上限时 MQ 不会再投）：
            // 置 FAIL 交给定时补单，此后 MQ 与补单不会同时重试。
            //
            // 注意不能写成 >= MAX_RECONSUME_TIMES - 1：那样会在「倒数第二次」就置 FAIL，
            // 而 MQ 还会再投一次，补单扫描（只扫 FAIL）就会与这次重投撞上。
            // MAX=1 时尤其致命 —— 第一次失败就置 FAIL，10 秒后的重投与补单会并行。
            boolean lastChance = raw.getReconsumeTimes() >= MAX_RECONSUME_TIMES;
            log.error("落单失败（订单可整单重做），{}, msgId:{}, reconsumeTimes:{}, reservationOrderId:{}, "
                            + "reservationNum:{}, body:{}",
                    lastChance ? "重投次数已用完，已置消息为失败并转定时补单" : "交由 MQ 重投",
                    raw.getMsgId(), raw.getReconsumeTimes(),
                    bo == null ? null : bo.getReservationOrderId(),
                    bo == null ? null : bo.getReservationNum(), body, e);
            if (lastChance && bo != null) {
                reservationMessageService.markFail(bo.getReservationMessageId());
            }
            throw e;
        } catch (Exception e) {
            span.error(e);
            log.error("处理消息失败，不重投（业务拒绝或落单之后的异常，重投会二次扣减库存或把成功订单改成失败）, "
                            + "msgId:{}, reconsumeTimes:{}, body:{}",
                    raw.getMsgId(), raw.getReconsumeTimes(), body, e);
        } finally {
            span.end();
        }
    }

}
