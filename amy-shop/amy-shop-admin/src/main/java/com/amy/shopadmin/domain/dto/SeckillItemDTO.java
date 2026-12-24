package com.amy.shopadmin.domain.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 秒杀活动商品项（对齐 Tigshop Seckill::requestData 的 seckill_item 元素）。
 * 原版后端只读取 sku_id / seconds_seckill / seckill_price / seckill_stock 四个字段，
 * 表单里其余展示字段（商品名、图片、规格、原价、库存）由详情接口回显。
 */
@Data
public class SeckillItemDTO {
    @JsonAlias("sku_id")
    private Integer skuId;
    @JsonAlias("seconds_seckill")
    private Integer secondsSeckill;
    @JsonAlias("seckill_price")
    private BigDecimal seckillPrice;
    @JsonAlias("seckill_stock")
    private Integer seckillStock;
}
