package com.amy.sunpalaceartspace.constant;

/**
 * @ClassName WechatRedisContant
 * @Description TODO
 * @Author fantasyfan
 * @Date 2026-09-18 23:29
 */
public class SpasConstant {
    /********** 预约订单相关 ***********/
    // 生成预约订单时，控制订单号唯一的序列
    public static final String RESERVATION_ORDER_NUM_SEQ = "reservation:order:seq:%s";

    // 每天的预约库存 eg: reservation:project:1:stock:202609270930
    public static final String RESERVATION_STOCK_KEY_PREFIX = "reservation:project:%s:stock:%s";

    // 每个用户每天的预约记录 eg:reservation:project:1:user:202609270930:001
    public static final String RESERVATION_USER_KEY_PREFIX = "reservation:project:%s:user:%s:%s";

    // 订单核销码
    public static final String RESERVATION_ORDER_VERIFY_CODE = "reservation:order:verify:%s";

    /********** 微信相关 ***********/
    // redis cash, spasToken : openId
    public static final String CASH_WX_API_TOKEN_OPEN_ID = "wx:api:token:%s";
    // redis cash,  openId : sessionKey
    public static final String CASH_WX_OPEN_ID_SESSION_KEY = "wx:sessionKey:%s";

    /**
     * spasToken 的【绝对上限】，单位：秒。JWT 的 exp 固定为此值（7 天），仅作安全兜底（防 token 永不过期）。
     * 真正的会话有效期由 Redis 滑动 TTL（存 openId，每次请求续 2h）决定：访问越活跃越不过期，闲置超 2h 即失效。
     */
    public static final long API_TOKEN_ABSOLUTE_TTL_SECONDS = 7L * 24 * 3600;
    public static final String ISSUER = "SPAS";
    public static final String AUDIENCE = "MINA_APP";

    /********** 预约库存放号相关 ***********/
    // 每批次每时段放号数：批次1(12:00) 与 批次2(00:00) 各放 10，合计 20
    public static final int RESERVATION_RELEASE_BATCH_STEP = 10;

    // 放号分布式锁（与 SAPS_LOCK 区分，避免与其它任务相互阻塞）
    public static final String SAPS_RELEASE_LOCK = "spas:lock:release:stock";

    // 用户预约防并发重复标记 key（value=预约单号）；仅作 Lua 内的短期防并发重复（EX 600s 后自动失效），
    // 不再表示"一人一次"永久标记（预约频次改为按 DB 订单统计：1月最多2次、3天内不可重复）。
    public static final String RESERVATION_USER_DONE_KEY = "reservation:user:done:%s";

    // 单笔订单处理锁（value=reservationOrderId）：MQ 重投与定时补单可能同时命中同一单，
    // 用锁串行化，保证同一时刻只有一个执行者去扣库存/落单
    public static final String RESERVATION_ORDER_LOCK_PREFIX = "reservation:order:lock:%s";

    // 失败消息的最大补单次数：MQ 重投用完转 FAIL 后由定时任务补单，每条最多重放 1 次。
    // 用满仍失败则不再自动重放（retry_count 达到上限即为终态），且当次失败就把订单收敛为
    // 「预约失败」，让用户尽快看到结果。
    public static final int RESERVATION_MESSAGE_MAX_RETRY = 1;

    // 「预约中」订单的兜底收敛阈值（分钟）：正常下单 1 秒内就能落单。
    // 现在重试通道是「MQ 重投 1 次（约 10 秒）+ 补单 1 次（每 3 分钟一轮）」，全程不超过 5 分钟；
    // 超过该阈值仍停在「预约中」只可能是通道整体失效（实例宕机未消费、消息丢失等），
    // 由定时任务收敛为「预约失败」，避免订单永久卡在预约中、用户端一直显示处理中。
    public static final int RESERVATION_ORDER_STALE_MINUTES = 30;

    /**
     * 时段时长兜底值（秒）：项目未配置 reservation_interval_second 时按 30 分钟计。
     * 用于「时段是否已结束」的判定（订单过期、库存过期），与放号生成时段的口径保持一致。
     */
    public static final int RESERVATION_DEFAULT_INTERVAL_SECOND = 1800;

    /********** mq相关 ***********/
    public static final String MQ_TOPIC = "amy_message_spas_mq_topic";
    public static final String MQ_TAG = "amy_message_spas_mq_tag";
    public static final String MQ_CONSUMER_GROUP = "amy_message_spas_mq_consumer_group";
    public static final String MQ_DESTINATE = MQ_TOPIC + ":" + MQ_TAG;

    public static final String SAPS_LOCK = "reservation-stock-lock";
}
