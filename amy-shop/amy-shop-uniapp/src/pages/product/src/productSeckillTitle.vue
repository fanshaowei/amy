<template>
    <view class="product-seckill-title flex justify-between align-center" :style="promoStyle">
        <view class="seckill-price-box">
            <view class="title-top-price">
                <view class="price-box">
                    <view class="price">
                        <format-price
                            :font-style="{ fontWeight: 'bold' }"
                            :decimals-style="{
                                fontSize: '24rpx',
                                fontWeight: 'bold'
                            }"
                            :currency-style="{
                                fontSize: '23rpx',
                                fontWeight: 'bold'
                            }"
                            :price-data="productPrice"
                        />
                    </view>
                    <view class="tag-text-box">
                        <view class="tag-text"> {{ $t("秒杀价") }} </view>
                    </view>
                </view>

                <view class="title-top-market_price flex align-center">
                    <view v-if="productOriginPrice && Number(productOriginPrice) > Number(productPrice)" class="originalprice-box">
                        {{ $t("价格") }}
                        <view>
                            <format-price :is-bottom="false" :price-data="productOriginPrice" :font-style="{ 'text-decoration': 'line-through' }" />
                        </view>
                    </view>
                </view>
            </view>
        </view>
        <view class="seckill-time-box">
            <view class="countdown-box flex align-center">
                <view class="title-top-time">{{ $t("距结束还剩") }}</view>
                <tig-countdown :background-color="promo.countdownBg" :end-time="seckillValue.seckillEndTime" :font-size="11" color="#fff" />
            </view>
            <view class="stock-progress">
                <view class="progress-line-box">
                    <view class="progress-line" :style="{ width: `${progressTextValue}` }" />
                </view>
                <view class="progress-text">{{ $t("仅剩") }} {{ residueNum }} {{ $t("件") }}</view>
            </view>
        </view>
    </view>
</template>

<script setup lang="ts">
import type { ProductItem } from "@/types/product/product";
import { computed } from "vue";
import { useThemeStore } from "@/store/theme";
import { buildPromoBarTheme } from "@/utils/themeColor";
interface Props {
    productInfo: ProductItem;
    productPrice: string | number;
    productOriginPrice: string;
    seckillValue: AnyObject;
}
const props = defineProps<Props>();

const themeStore = useThemeStore();
const promo = computed(() => buildPromoBarTheme(themeStore.themeStyle));
const promoStyle = computed(() => promo.value.style);

const residueNum = computed(() => {
    return props.seckillValue.seckillStock;
});
const seckillPercentage = (sales: number, stock: number) => {
    return Math.round((sales / (stock + sales)) * 100) + "%";
};
const progressTextValue = computed(() => {
    return seckillPercentage(props.seckillValue.seckillSales, props.seckillValue.seckillStock);
});
</script>

<style lang="scss" scoped>
.product-seckill-title {
    margin-bottom: 20rpx;
    background: linear-gradient(135deg, var(--ump-grad-start, #f86f30), var(--ump-grad-end, #e91717));
    padding: 22rpx 24rpx 20rpx;
    .title-top-price {
        .price-box {
            display: flex;
            align-items: baseline;

            .tag-text-box {
                display: inline-flex;
                align-items: center;
                padding-left: 14rpx;

                .tag-text {
                    background-color: #fff;
                    font-size: 20rpx;
                    color: var(--price, var(--main-bg));
                    font-weight: 600;
                    padding: 3rpx 12rpx;
                    border-radius: 999rpx;
                    line-height: 1.4;
                    box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.08);
                }
            }
        }

        .price {
            color: var(--ump-fg, #fff);
            font-size: 44rpx;
            display: flex;
            align-items: baseline;
            text-shadow: none;
        }
        .title-top-market_price {
            .label {
                font-size: 20rpx;
                margin-right: 10rpx;
                .icon {
                    background-color: var(--ump-fg, #fff);
                    border-bottom: 1rpx solid var(--ump-fg, #fff);
                    border-radius: 5rpx 0 0 5rpx;
                }
                .txt {
                    border: 1rpx solid var(--ump-fg, #fff);
                    padding-left: 5rpx;
                    padding-right: 5rpx;
                    color: var(--ump-fg, #fff);
                    border-radius: 0 5rpx 5rpx 0;
                }
            }
            .originalprice-box {
                display: flex;
                font-size: 21rpx;
                color: var(--ump-fg-soft, #fff);
                opacity: 1;
            }
        }
    }
    .seckill-time-box {
        .title-top-time {
            font-size: 21rpx;
            color: var(--ump-fg-soft, #fff);
            opacity: 1;
            padding-right: 10rpx;
        }

        .stock-progress {
            font-size: 21rpx;
            color: var(--ump-fg-soft, #fff);
            display: flex;
            align-items: center;
            justify-content: end;
            padding-top: 8rpx;

            .progress-line-box {
                width: 120rpx;
                height: 8rpx;
                margin-right: 12rpx;
                border-radius: 999rpx;
                background: var(--ump-track, rgba(0, 0, 0, 0.18));
                overflow: hidden;
                .progress-line {
                    background: var(--ump-fg, #fff);
                    height: 100%;
                    width: 0;
                    border-radius: 999rpx;
                }
            }
        }
    }
}
</style>
