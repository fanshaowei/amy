package com.amy.common.mq.service;

import com.alibaba.fastjson.JSONObject;
import com.amy.common.mq.bo.AmyMqProducerBO;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQLocalRequestCallback;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;


@Slf4j
@Component
public class AmyMqProducer<T extends AmyMqProducerBO> {
    private final RocketMQTemplate rocketMQTemplate;

    /**
     * 链路追踪是「有则用、无则跳过」的可选能力：
     * 只依赖了 amy-common-mq 而没引 bridge 的服务里不存在 Tracer / Propagator bean，
     * 用 ObjectProvider 拿，避免构造器注入失败导致起不来。
     */
    private final ObjectProvider<Tracer> tracerProvider;
    private final ObjectProvider<Propagator> propagatorProvider;

    public AmyMqProducer(RocketMQTemplate rocketMQTemplate,
                         ObjectProvider<Tracer> tracerProvider,
                         ObjectProvider<Propagator> propagatorProvider) {
        this.rocketMQTemplate = rocketMQTemplate;
        this.tracerProvider = tracerProvider;
        this.propagatorProvider = propagatorProvider;
    }

    /**
     * 构造消息体，并把当前 trace 上下文写进 Spring Message header（默认 W3C 的 traceparent）。
     *
     * <p>rocketmq-spring 会把非保留的 Spring Message header 原样转成 RocketMQ 的
     * user property，所以消费端从 {@code MessageExt#getUserProperty} 里就能取回，
     * 用 {@link Propagator#extract} 续接同一条 trace —— 不需要把 traceId 塞进业务消息体。</p>
     *
     * <p>当前线程没有 span（定时任务、启动阶段）时什么都不加，消费端会自己新建一条 trace。</p>
     */
    private <P> Message<P> buildTracedMessage(P payload) {
        MessageBuilder<P> builder = MessageBuilder.withPayload(payload);
        Tracer tracer = tracerProvider.getIfAvailable();
        Propagator propagator = propagatorProvider.getIfAvailable();
        Span current = tracer == null ? null : tracer.currentSpan();
        if (current != null && propagator != null) {
            propagator.inject(current.context(), builder, (carrier, key, value) -> carrier.setHeader(key, value));
        }
        return builder.build();
    }

    /**
     * 普通字符串消息，同步
     * @param topic
     * @param messageData
     */
    public void convertAndSend(String topic, T messageData) {
        String messageDataStr = JSONObject.toJSONString(messageData);
        log.info("convertAndSend send Message topic: {}, messageData : {}", topic, messageDataStr);
        rocketMQTemplate.syncSend(topic, buildTracedMessage(messageDataStr));
    }

    /**
     * * @description: 同步消息
     * 这种可靠性同步地发送方式使用的比较广泛，比如：重要的消息通知，短信通知。
     * @param topic
     * @param messageData
     * @return
     */
    public SendResult syncSend(String topic, T messageData) {
        String messageDataStr = JSONObject.toJSONString(messageData);
        log.info("syncSend send Message topic : {}, messageData : {}", topic, messageDataStr);
        Message<?> message = buildTracedMessage(messageData);
        SendResult sendResult = rocketMQTemplate.syncSend(topic, message);
        log.info("syncSend send Message result : {}", JSONObject.toJSONString(sendResult));
        return sendResult;
    }

    /**
     * 同步按顺序发送消息
     * @param topic
     * @param messageData
     * @param hashKey
     * @param delayLevel
     */
    public SendResult syncSendOrderly(String topic, T messageData, String hashKey, int delayLevel){
        String messageDataStr = JSONObject.toJSONString(messageData);
        log.info("syncSendOrderly send message, topic : {}, messageData : {}", topic, messageDataStr);
        Message<?> message = buildTracedMessage(messageData);
        SendResult sendResult = rocketMQTemplate.syncSendOrderly(topic, message, hashKey);
        log.info("syncSendOrderly send message result : {}", JSONObject.toJSONString(sendResult));
        return sendResult;
    }

    /**
     * 同步发送消息并返回
     * @param topic
     * @param messageData
     */
    public <R> R sendAndReceiveSync(String topic, T messageData, Class<R> clazz) {
        String messageDataStr = JSONObject.toJSONString(messageData);
        log.info("sendAndReceiveSync send message, topic : {}, messageData : {}", topic, messageDataStr);
        Message<T> message = buildTracedMessage(messageData);
        R result = rocketMQTemplate.sendAndReceive(topic, message, clazz);
        log.info("sendAndReceiveSync send message result: {}", result);
        return result;
    }

    /**
     * 异步发送消息
     * @param destination formats: `topicName:tags`
     * @param messageData
     */
    public void asyncSend(String destination, T messageData, Consumer<SendResult> consumer) {
        asyncSend(destination, messageData, consumer, null);
    }

    /**
     * 异步发送消息（可拿到发送失败回调）。
     *
     * <p>3 参重载在发送异常时只打一行 info、调用方收不到失败信号，
     * 结果是「消息没发出去，业务表却停在待发送」。需要在发送失败时做补偿
     * （如标记本地消息记录失败、交给补单任务重放）的调用方，用这个重载传 errorConsumer。</p>
     */
    public void asyncSend(String destination, T messageData, Consumer<SendResult> consumer,
                          Consumer<Throwable> errorConsumer) {
        String messageDataStr = JSONObject.toJSONString(messageData);
        log.info("asyncSend send message, topic : {}, messageData : {}", destination, messageDataStr);
        Message<?> message = buildTracedMessage(messageData);
        rocketMQTemplate.asyncSend(destination, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info( "asyncSend onSuccess, sendResult : {}" , JSONObject.toJSONString(sendResult));
                if(null != consumer)
                    consumer.accept(sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("asyncSend onException, topic : {}, messageData : {}", destination, messageDataStr, throwable);
                if(null != errorConsumer)
                    errorConsumer.accept(throwable);
            }
        });
    }

    /**
     * 异步发送消息并接收返回结果
     * @param topic
     * @param messageData
     * @param consumer
     */
    public void sendAndReceiveAsync(String topic, T messageData, Consumer<String> consumer) {
        String messageDataStr = JSONObject.toJSONString(messageData);
        log.info("sendAndReceiveAsync send message, topic : {}, messageData : {}", topic, messageDataStr);
        Message<String> message = buildTracedMessage(messageDataStr);
        rocketMQTemplate.sendAndReceive(topic, message,
                new RocketMQLocalRequestCallback<String>() {
                    @Override public void onSuccess(String message) {
                        log.info("sendAndReceiveAsync on Success , topic : {}, messageData : {}, successMsg : {}", topic, messageData, message);
                        if(null != consumer) {
                            consumer.accept(message);
                        }
                    }

                    @Override public void onException(Throwable e) {
                        log.error("sendAndReceiveAsync on onException , topic : {}, messageData : {}, errorMsg : {}", topic, messageData, e.getMessage());
                    }
                }, 5000);
    }

}
