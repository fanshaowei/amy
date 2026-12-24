package com.amy.shopadmin.domain.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

import java.util.List;

/**
 * 秒杀活动新增/编辑请求（对齐 Tigshop Seckill::requestData + SeckillFormState）。
 * 时间用 yyyy-MM-dd HH:mm:ss 字符串，由后端 Time::toTime 等价逻辑转成 Unix 秒。
 */
@Data
public class SeckillFormDTO {
    private Integer seckillId;
    private Integer id;
    @JsonAlias("seckill_name")
    private String seckillName;
    @JsonAlias("seckill_start_time")
    private String seckillStartTime;
    @JsonAlias("seckill_end_time")
    private String seckillEndTime;
    @JsonAlias("seckill_limit_num")
    private Integer seckillLimitNum;
    @JsonAlias("product_id")
    private Integer productId;
    @JsonAlias("seckill_item")
    private List<SeckillItemDTO> seckillItem;
    @JsonAlias("shop_id")
    private Integer shopId;

    /** 原版 create/update 由 URL 参数 id 指定；兼容前端同时把 id 放进 body 的写法 */
    public Integer resolveId() {
        return seckillId != null ? seckillId : id;
    }
}
