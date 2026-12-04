package com.amy.sunpalaceartspace.rocketmq;

import com.amy.sunpalaceartspace.domain.bo.ReservationOrderMqSendBO;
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
        consumeMode = ConsumeMode.CONCURRENTLY, messageModel = MessageModel.CLUSTERING
)
public class ReservationOrderMqConsumer implements RocketMQListener<MessageExt> {
    private final SubmitReservationOrderService submitReservationOrderService;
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
        // 进入 scope 后 Brave 的 MDCScopeDecorator 才会把 traceId 写进 MDC；
        // 不包这一层，日志里的 [%X{traceId:-}] 仍然是空的
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            log.info("消费者接收消息: => {}", body);
            ReservationOrderMqSendBO messageMqConsumerBO = objectMapper.readValue(body, ReservationOrderMqSendBO.class);
            submitReservationOrderService.reservateOrder(messageMqConsumerBO);
        } catch (JsonProcessingException e) {
            span.error(e);
            throw new RuntimeException(e);
        } catch (Exception e) {
            span.error(e);
            log.error("处理消息失败: => {}", body, e);
        } finally {
            span.end();
        }
    }

}
