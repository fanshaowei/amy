<template>
    <view class="product-title-info">
        <view class="title-info-top">
            <template v-if="isSeckill || isDiscount">
                <view class="title-info-bottom line2">
                    {{ productInfo.productName }}
                </view>
            </template>
            <template v-else>
                <view class="title-top-price">
                    <format-price
                        :font-style="{ fontSize: '36rpx' }"
                        :decimals-style="{
                            fontSize: '25rpx'
                        }"
                        :currency-style="{
                            fontSize: '23rpx'
                        }"
                        :price-data="productPrice"
                    />
                    <template v-if="type === 'exchange'">
                        <view class="exchange-box">
                            <text class="exchange-icon">+</text>
                            <image class="exchange-img" :src="staticResource('exchange/exchange.png')" />
                            <text class="exchange-text">{{ exchangeIntegral }}</text>
                        </view>
                    </template>
                    <template v-if="type !== 'exchange' && configStore.showMarketprice && productInfo.marketPrice && Number(productInfo.marketPrice) > 0">
                        <view class="title-top-market_price">
                            <format-price :is-bottom="false" :price-data="productInfo.marketPrice" />
                        </view>
                    </template>
                </view>
            </template>
            <view class="title-top-panle">
                <view class="title-top-panle-collect" :class="{ 'is-collected': isCollect }" hover-class="tap-hover" @click="addCollect">
                    <view class="icon-wrap">
                        <view class="iconfont-h5" :class="isCollect ? 'icon-yishoucang' : 'icon-shoucang1'">
                            <text />
                        </view>
                    </view>
                    <view class="title-panle-collect-text">{{ isCollect ? $t("已收藏") : $t("收藏") }}</view>
                </view>
                <view class="title-top-panle-collect" hover-class="tap-hover" @click.stop="handleShare">
                    <view class="icon-wrap">
                        <view class="iconfont-h5 icon-fenxiang" />
                    </view>
                    <view class="title-panle-collect-text">{{ $t("分享") }}</view>
                </view>
            </view>
        </view>
        <template v-if="!isSeckill && !isDiscount">
            <view class="title-info-bottom line2">
                {{ productInfo.productName }}
            </view>
        </template>
        <template v-if="productInfo.productBrief">
            <view class="description line2">{{ productInfo.productBrief }}</view>
        </template>
        <template v-if="promotionList.length > 0">
            <view class="activity-box" @click="handleCoupon">
                <view class="flex">
                    <template v-for="item in promotionList.length > 2 ? promotionList.slice(0, 2) : promotionList" :key="item.promotionId">
                        <activityCard :activity-info="item" card-type="detail" />
                    </template>
                </view>
                <view class="activity-btn"> {{ $t("领券") }}<text class="iconfont-h5 icon-youjiantou" /> </view>
            </view>
        </template>

        <productShare v-model="showShare" :product-id="Number(productId)" :product-info="productInfo" :product-price="productPrice" />
    </view>
</template>

<script setup lang="ts">
import type { ProductItem, SkuPromotion } from "@/types/product/product";
import { ref } from "vue";
import type { PropType } from "vue";
import { getCollectProduct, delCollectProduct, updateCollectProduct } from "@/api/product/product";
import productShare from "./productShare.vue";
import activityCard from "@/components/masonry/activityCard.vue";
import { watch } from "vue";
import { useConfigStore } from "@/store/config";
import { staticResource } from "@/utils";
import { useI18n } from "vue-i18n";
import { useUserStore } from "@/store/user";

const configStore = useConfigStore();
const userStore = useUserStore();

const props = defineProps({
    productInfo: {
        type: Object as PropType<ProductItem>,
        default: () => ({})
    },
    productPrice: {
        type: [String, Number],
        default: "0"
    },
    isSeckill: {
        type: Number,
        default: 0
    },
    isDiscount: {
        type: Number,
        default: 0
    },
    promotionList: {
        type: Array as PropType<SkuPromotion[]>,
        default: () => []
    },
    showCoupon: {
        type: Boolean,
        default: false
    },
    type: {
        type: String,
        default: ""
    },
    exchangeIntegral: {
        type: Number,
        default: 0
    }
});

const emit = defineEmits(["update:showCoupon"]);

const { t } = useI18n();

const isCollect = ref(false);

const productId = ref<number>(0);

const handleCoupon = () => {
    emit("update:showCoupon", true);
};
const getCollect = async (id: any) => {
    try {
        const result = await getCollectProduct({ id });
        isCollect.value = result;
    } catch (error: any) {
        if (error.code === 401) return (isCollect.value = false);
        uni.showToast({
            title: error.message,
            icon: "none"
        });
    }
};
const addCollect = async () => {
    try {
        if (isCollect.value) {
            await delCollectProduct({
                id: productId.value
            });
        } else {
            await updateCollectProduct({
                productId: productId.value
            });
        }
        uni.showToast({
            title: isCollect.value ? t("取消收藏成功") : t("收藏成功"),
            icon: "none"
        });
        await getCollect(productId.value);
    } catch (error: any) {
        uni.showToast({
            title: error.message,
            icon: "none"
        });
    }
};

const showShare = ref(false);
const handleShare = () => {
    if (!userStore.token) {
        uni.navigateTo({
            url: "/pages/login/index"
        });
        return;
    }
    showShare.value = true;
};

watch(
    () => props.productInfo,
    (newValue) => {
        if (newValue) {
            productId.value = newValue.productId;
            getCollect(newValue.productId);
        }
    }
);
</script>

<style lang="scss" scoped>
.product-title-info {
    background-color: #fff;
    padding: 24rpx;
    border-radius: 24rpx;
    margin-top: 20rpx;
    box-shadow: 0 6rpx 24rpx var(--pd-tint, rgba(17, 24, 39, 0.05));

    .title-info-top {
        display: flex;
        justify-content: space-between;
        align-items: flex-start;
        // 秒杀/折扣时商品名与收藏分享同排：占据剩余空间，不挤压右侧图标
        .title-info-bottom {
            flex: 1;
            min-width: 0;
            width: auto;
        }
        .title-top-price {
            color: var(--pd-accent, var(--price, var(--general)));
            font-weight: bold;
            font-size: 38rpx;
            display: flex;
            align-items: baseline;
            padding-top: 4rpx;
        }

        .title-top-market_price {
            display: flex;
            align-items: baseline;
            margin-left: 14rpx;
            font-size: 22rpx;
            color: #a3a8b3;
            text-decoration: line-through;
        }
        .title-top-panle {
            display: flex;
            gap: 14rpx;
            flex-shrink: 0;
            margin-left: 20rpx;

            .title-top-panle-collect {
                width: 68rpx;
                color: var(--pd-accent, #6b7280);
                display: flex;
                flex-direction: column;
                align-items: center;

                .icon-wrap {
                    width: 60rpx;
                    height: 60rpx;
                    border-radius: 50%;
                    background-color: var(--pd-tint, #f4f5f7);
                    border: 1rpx solid var(--pd-tint-strong, transparent);
                    display: flex;
                    align-items: center;
                    justify-content: center;
                    box-sizing: border-box;
                }
                // icon-shoucang1（空心星）与 icon-yishoucang（实心星）必须互斥使用：
                // 两者同时在元素上时，iconfont.css 中排后面的 .icon-shoucang1 会覆盖 .icon-yishoucang 的 content，
                // 导致已收藏仍显示空心星，看起来和未收藏完全一样
                .icon-shoucang1,
                .icon-yishoucang,
                .icon-fenxiang {
                    font-size: 32rpx;
                    line-height: 1;
                }
                .icon-shoucang1 {
                    color: var(--pd-accent, #816837);
                }
                .icon-yishoucang {
                    color: var(--pd-ink, #1f2329);
                }

                .title-panle-collect-text {
                    font-size: 20rpx;
                    margin-top: 8rpx;
                    white-space: nowrap;
                    color: #8a8f99;
                }

                // 已收藏：星标换成主题渐变实心圆 + 实心星 + 「已收藏」，与未收藏的浅底空心星明显区分
                &.is-collected {
                    .icon-wrap {
                        background-color: var(--pd-start, #D7C8AA);
                        background-image: linear-gradient(135deg, var(--pd-start, #D7C8AA) 0%, var(--pd-end, #ACA088) 100%);
                        border-color: transparent;
                        box-shadow: 0 6rpx 16rpx var(--pd-shadow, rgba(129, 104, 55, 0.28));
                    }
                    .title-panle-collect-text {
                        color: var(--pd-accent, #816837);
                        font-weight: 600;
                    }
                }
            }
        }
    }

    .title-info-bottom {
        font-size: 32rpx;
        font-weight: 700;
        line-height: 1.5;
        color: #1f2329;
        padding: 0;
        // 商品名独占一行，铺满卡片宽度（原先 calc(100% - 150rpx) 为旧版与价格同排预留，导致右侧留白提前换行）
        width: 100%;
    }

    .description {
        width: 100%;
        font-size: 24rpx;
        line-height: 1.6;
        color: #8a8f99;
        margin-top: 10rpx;
        padding: 0;
    }
}

.tap-hover {
    opacity: 0.7;
}

.exchange-box {
    display: flex;
    align-items: center;
    .exchange-img {
        width: 35rpx;
        height: 35rpx;
        padding-right: 5rpx;
    }
    .exchange-icon {
        padding: 0 5rpx;
    }
    .exchange-text {
        font-size: 34rpx;
        color: var(--pd-accent, inherit);
    }
}

.activity-box {
    width: 100%;
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-top: 16rpx;
    padding: 14rpx 16rpx;
    border-radius: 16rpx;
    background-color: var(--pd-tint, #fafafa);
    border: 1rpx solid var(--pd-tint-strong, transparent);

    .activity-btn {
        font-size: 24rpx;
        color: var(--pd-accent, var(--main-bg));
        display: flex;
        align-items: center;
        flex-shrink: 0;
        font-weight: 700;
        .icon-youjiantou {
            font-size: 36rpx;
            margin-left: -8rpx;
        }
    }
}
</style>
