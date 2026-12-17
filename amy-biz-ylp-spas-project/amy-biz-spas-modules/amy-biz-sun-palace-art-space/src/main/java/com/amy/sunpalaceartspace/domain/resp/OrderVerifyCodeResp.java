package com.amy.sunpalaceartspace.domain.resp;

import lombok.Builder;
import lombok.Data;

/**
 * 管理后台「获取核销码」结果（ReservationOrderController#getOrderVerifyCode）。
 *
 * <p>核销码与其有效时长必须同一次下发：每次调用都会换发一枚新码并重置 Redis 有效期，
 * 前端只有拿到「本次这枚码」的时长才能把倒计时和后端 TTL 对齐，归零时再次调用同一接口。
 * 因此时长跟着码走，列表接口不需要、也不再返回任何核销码相关字段。</p>
 *
 * <p>小程序预约订单与后台手动添加订单走同一套逻辑：打开二维码入口就换发一次性码、都参与倒计时。
 * 手动订单的核销端不校验 Redis 码（见 MinaAppService#verifyReservationOrder），
 * 写缓存只影响后台展示与倒计时，不改变核销行为。</p>
 *
 * @author amy
 */
@Builder
@Data
public class OrderVerifyCodeResp {
    /** 本次换发的核销码（Redis 中的一次性 UUID） */
    private String verifyCode;

    /** 核销码有效持续时长，单位分钟（与写入 Redis 的 TTL 同源） */
    private Long verifyCodeEffectiveDuration;
}
