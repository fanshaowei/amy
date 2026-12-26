<template>
    <tig-popup v-model:show="showCoupon" :z-index="999" :show-close="false" background-color="#fff" :round="20">
        <view class="coupon-content" :style="couponThemeStyle">
            <view class="coupon-title">
                <text>{{ $t("优惠") }}</text>
                <view class="coupon-title-bar" />
            </view>
            <scroll-view scroll-y="true" class="promotion-box">
                <view class="promotion-content">
                    <!-- 限时折扣 -->
                    <template v-if="false">
                        <view class="discount-box">
                            <view class="discount-title">
                                {{ $t("使用以下优惠，预计到手") }}
                                <format-price
                                    :show-text="false"
                                    :font-style="{ fontSize: '23rpx', fontWeight: '400', color: 'var(--general)' }"
                                    price-data="18"
                                />
                                <text @click="handleShowOfferDetail"
                                    >，{{ $t("优惠明细") }} <text class="iconfont-h5 icon-xiajiantou1-copy" :class="{ rotate: showOfferDetail }"
                                /></text>
                            </view>
                            <view v-if="showOfferDetail" class="discount-content">
                                <view class="discount-item">
                                    <view class="discount-item-label">{{ $t("限时活动价格共计：") }}</view>
                                    <view class="discount-item-content"
                                        ><format-price :show-text="false" :font-style="{ fontSize: '23rpx', fontWeight: '400' }" price-data="18"
                                    /></view>
                                </view>
                            </view>
                        </view>
                    </template>
                    <template v-if="activityList.length > 0 || giftList.length > 0">
                        <view class="activity-box">
                            <view class="public-title">
                                <view class="title-bar" />
                                <text>{{ $t("促销") }}</text>
                            </view>
                            <template v-if="activityList.length > 0">
                                <view v-for="item in activityList" :key="item.promotionId" class="activity-item">
                                    <view class="activity-item-label">{{ activitTextMap[item.type] }}</view>
                                    <view class="activity-item-value">
                                        <view class="activity-item-name">{{ item.data.promotionName }}</view>
                                        <view class="activity-item-time">{{ item?.data?.startTime }}~{{ item.data.endTime }}</view>
                                    </view>
                                </view>
                            </template>
                            <template v-for="giftItem in giftList" v-if="giftList.length > 0" :key="giftItem.promotionId">
                                <view v-for="item in giftItem.data.promotionDesc" :key="item.giftId" class="activity-item">
                                    <view class="activity-item-label">{{ $t("满赠") }}</view>
                                    <view class="activity-product">
                                        <view class="activity-name">
                                            {{ item.desc }}
                                        </view>
                                        <scroll-view class="scroll-x" scroll-x="true">
                                            <view class="activity-product-item" @click="handleLink(item.gift.productInfo.productId)">
                                                <tig-image :src="item.gift.productInfo.picThumb" class="gift-img" />
                                                <view class="gift-price">
                                                    <format-price
                                                        :show-text="false"
                                                        :font-style="{ fontSize: '18rpx', fontWeight: 'bold' }"
                                                        :is-bottom="false"
                                                        :price-data="item.gift.productInfo.productPrice"
                                                    />
                                                </view>
                                            </view>
                                        </scroll-view>
                                    </view>
                                </view>
                            </template>
                        </view>
                    </template>
                    <template v-if="couponList.length > 0">
                        <view class="coupon-box">
                            <view class="public-title">
                                <view class="title-bar" />
                                <text>{{ $t("可领优惠券") }}</text>
                            </view>
                            <view v-for="item in couponList" :key="item.couponId" class="coupon-card">
                                <!-- 左侧面额（与优惠券页同款） -->
                                <view class="coupon-value">
                                    <view v-if="item.couponType === 2" class="discount-value">
                                        <text class="discount-num">{{ item.couponDiscount }}</text>
                                        <text class="discount-unit">{{ $t("折") }}</text>
                                    </view>
                                    <view v-else class="money-value">
                                        <text class="currency">¥</text>
                                        <text class="money-num">{{ formatAmount(item.couponMoney) }}</text>
                                    </view>
                                    <view class="threshold">{{ thresholdText(item) }}</view>
                                </view>

                                <!-- 缺口与分隔线 -->
                                <view class="notch notch-top" />
                                <view class="notch notch-bottom" />
                                <view class="divider" />

                                <!-- 右侧详情 -->
                                <view class="coupon-info">
                                    <view class="info-head">
                                        <text class="coupon-name line2">{{ item.couponName }}</text>
                                        <text v-if="badgeText(item)" class="badge">{{ badgeText(item) }}</text>
                                    </view>
                                    <view v-if="item.couponDesc" class="coupon-desc line1">{{ item.couponDesc }}</view>
                                    <view class="validity">{{ validityText(item) }}</view>
                                    <view class="action-row">
                                        <view
                                            v-if="couponStatus(item.isReceive, item.limitNum, item.receiveNum) !== '已领取'"
                                            class="action-btn primary"
                                            @click="getCoupon(item)"
                                        >
                                            {{ couponStatus(item.isReceive, item.limitNum, item.receiveNum) }}
                                        </view>
                                        <view v-else class="action-btn muted">
                                            {{ couponStatus(item.isReceive, item.limitNum, item.receiveNum) }}
                                        </view>
                                    </view>
                                </view>
                            </view>
                        </view>
                    </template>
                    <tig-fixed-placeholder background-color="#fff">
                        <view class="btn-box">
                            <view class="confirm-btn" @click="$emit('update:modelValue', false)"> {{ $t("我知道了") }} </view>
                        </view>
                    </tig-fixed-placeholder>
                </view>
            </scroll-view>
        </view>
    </tig-popup>
</template>

<script setup lang="ts">
import { computed, ref, watch } from "vue";
import type { PropType } from "vue";
import type { SkuPromotion } from "@/types/product/product";
import { addCoupon } from "@/api/coupon/coupon";
import type { ProductCouponItem } from "@/types/product/product";
import { getProductCouponList } from "@/api/product/product";
import { useI18n } from "vue-i18n";
import { useThemeStore } from "@/store/theme";
import { buildThemeSurfaceStyle } from "@/utils/themeColor";

const { t } = useI18n();

const themeStore = useThemeStore();

// 领券弹窗配色取后台主题风格配置：券面额区用主题渐变，状态/按钮用主题强调色（与优惠券页一致）
const couponThemeStyle = computed(() => buildThemeSurfaceStyle(themeStore.themeStyle, "pc"));

const props = defineProps({
    modelValue: {
        type: Boolean,
        default: false
    },
    promotionList: {
        type: Array as PropType<SkuPromotion[]>,
        default: () => []
    },
    productId: {
        type: Number,
        default: 0
    }
});
console.log(props.promotionList);
const emit = defineEmits(["update:modelValue"]);
const showCoupon = computed({
    get() {
        return props.modelValue;
    },
    set(value) {
        emit("update:modelValue", value);
    }
});

interface ActivitTextMap {
    [key: number]: string;
}

const activitTextMap: ActivitTextMap = {
    3: t("满减"),
    4: t("满折"),
    5: t("满赠")
};

const activityList = computed(() => {
    return props.promotionList.filter((item) => item.type === 3 || item.type === 4);
});
const giftList = computed(() => {
    return props.promotionList.filter((item) => item.type === 5);
});

const showOfferDetail = ref(false);
const handleShowOfferDetail = () => {
    showOfferDetail.value = !showOfferDetail.value;
};

const getCoupon = async (value: any) => {
    if (value.isReceive === 1 && value.limitNum > 0 && value.receiveNum >= value.limitNum) return;
    try {
        await addCoupon({ couponId: value.couponId });
        uni.showToast({
            title: t("领取成功"),
            duration: 1000
        });
        setTimeout(() => {
            getCouponList();
        }, 500);
    } catch (error: any) {
        console.log("error", error);
        uni.showToast({
            title: error.message,
            icon: "none"
        });
    }
};
const couponStatus = (isReceive: number, limitNum: number, receiveNum: number) => {
    if (limitNum === 0) {
        if (isReceive === 1) {
            return "已领取";
        } else if (receiveNum > 0) {
            return "再次领取";
        } else {
            return "马上领";
        }
    } else {
        if (isReceive === 0) {
            return "马上领";
        } else if (receiveNum >= limitNum) {
            return "已领取";
        } else {
            return "再次领取";
        }
    }
};

// 券面展示文案与优惠券页（pages/coupon/index.vue）保持一致
const formatAmount = (value: any): string => {
    const num = Number(value);
    if (!Number.isFinite(num)) return value ? String(value) : "0";
    return String(Number(num.toFixed(2)));
};

const formatDate = (value?: string): string => (value ? String(value).slice(0, 10).replace(/-/g, ".") : "");

const thresholdText = (item: ProductCouponItem): string => {
    const min = Number(item.minOrderAmount);
    if (!Number.isFinite(min) || min <= 0) return t("无门槛");
    return `${t("满")}${formatAmount(min)}${t("元可用")}`;
};

const validityText = (item: ProductCouponItem): string => {
    if (Number(item.sendType) === 1) {
        const start = formatDate(item.useStartDate);
        const end = formatDate(item.useEndDate);
        return start || end ? `${t("有效期")}：${start}${start && end ? " - " : ""}${end}` : "";
    }
    const delay = Number(item.delayDay) || 0;
    const useDay = Number(item.useDay) || 0;
    if (delay > 0) return `领券${delay}天后生效，有效期${useDay}天`;
    return `领券当日起${useDay}天内可用`;
};

const badgeText = (item: ProductCouponItem): string => {
    if (Number(item.isNewUser) === 1) return t("新人专享");
    if (Number(item.isNewUser) === 2) return t("会员专享");
    return "";
};
const couponList = ref<ProductCouponItem[]>([]);
const getCouponList = async () => {
    try {
        const result = await getProductCouponList(Number(props.productId));
        couponList.value = result;
    } catch (error: any) {
        console.error(error.message);
    }
};

const handleLink = (id: number) => {
    uni.navigateTo({
        url: `/pages/product/index?id=${id}`
    });
};

watch(
    () => props.productId,
    (newValue) => {
        if (newValue && newValue > 0) {
            getCouponList();
        }
    }
);
</script>

<style lang="scss" scoped>
.coupon-content {
    height: 60vh;
    width: 100%;
    box-sizing: border-box;
    overflow: hidden;
    overflow-y: auto;
    overflow-x: hidden;
    position: relative;
    background: #fff;

    .coupon-title {
        position: relative;
        height: 92rpx;
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        font-size: 30rpx;
        font-weight: 700;
        color: #1f2329;
        letter-spacing: 2rpx;

        .coupon-title-bar {
            margin-top: 8rpx;
            width: 48rpx;
            height: 6rpx;
            border-radius: 6rpx;
            background: linear-gradient(90deg, var(--pc-accent, #816837) 0%, var(--pc-accent-deep, #6a5322) 100%);
        }
    }

    .public-title {
        display: flex;
        align-items: center;
        font-size: 26rpx;
        font-weight: 600;
        color: #1f2329;
        padding-bottom: 18rpx;

        .title-bar {
            width: 8rpx;
            height: 26rpx;
            border-radius: 4rpx;
            background: var(--pc-accent, #816837);
            margin-right: 12rpx;
        }
    }

    .promotion-box {
        height: calc(100% - 92rpx);

        .promotion-content {
            width: 100%;
            box-sizing: border-box;
            padding: 0 28rpx 20rpx;
        }
    }
    .discount-box {
        font-size: 23rpx;
        border-bottom: 1px solid rgba(31, 35, 41, 0.08);
        margin-bottom: 20rpx;
        .discount-title {
            margin-bottom: 20rpx;
            .icon-xiajiantou1-copy {
                display: inline-block;
                transform: translate(-7rpx, 6rpx);
                transition: all 0.3s;

                &.rotate {
                    transform: translate(-7rpx, 6rpx) rotate(180deg);
                }
            }
        }

        .discount-content {
            font-size: 23rpx;
            padding-bottom: 20rpx;

            .discount-item {
                display: flex;
                justify-content: space-between;
                margin-bottom: 12rpx;

                .discount-item-label {
                    color: #969799;
                }
            }
        }
    }

    .activity-box {
        padding-bottom: 12rpx;
        .activity-item {
            min-height: 130rpx;
            background-color: var(--pc-tint, rgba(129, 104, 55, 0.1));
            border: 1rpx solid var(--pc-tint-strong, rgba(129, 104, 55, 0.16));
            width: 100%;
            box-sizing: border-box;
            display: flex;
            align-items: center;
            overflow: hidden;
            border-radius: 20rpx;
            margin-bottom: 20rpx;
            .activity-item-label {
                display: flex;
                align-items: center;
                justify-content: center;
                width: 160rpx;
                flex-shrink: 0;
                color: var(--pc-accent, #816837);
                font-size: 30rpx;
                font-weight: 600;
            }

            .activity-item-value {
                display: flex;
                flex-direction: column;
                justify-content: center;
                align-items: start;
                flex: 1;
                min-width: 0;
                padding-right: 20rpx;

                .activity-item-name {
                    font-size: 24rpx;
                    font-weight: 500;
                    color: #1f2329;
                    margin-bottom: 12rpx;
                }
                .activity-item-time {
                    font-size: 20rpx;
                    color: rgba(31, 35, 41, 0.52);
                }
            }

            .activity-product {
                font-size: 24rpx;
                display: flex;
                flex-direction: column;
                justify-content: center;
                align-items: start;
                width: calc(100% - 160rpx);
                .activity-name {
                    padding: 15rpx 0;
                    color: #1f2329;
                }

                .scroll-x {
                    width: 100%;
                    display: flex;
                    align-items: center;
                    height: 105rpx;
                    padding-bottom: 20rpx;
                    .activity-product-item {
                        max-width: 105rpx;
                        max-height: 105rpx;
                        width: 14.933vw;
                        height: 14.933vw;
                        border-radius: 10rpx;
                        overflow: hidden;
                        position: relative;
                        flex-shrink: 0;
                        .gift-img {
                            height: 100%;
                            width: 100%;
                        }

                        .gift-price {
                            position: absolute;
                            bottom: 0;
                            left: 0;
                            width: 100%;
                            height: 28rpx;
                            background-color: rgba(0, 0, 0, 0.24);
                            color: #fff;
                            display: flex;
                            justify-content: center;
                            align-items: center;
                            font-weight: bold;
                        }
                    }
                }
            }
        }
    }
}

.coupon-box {
    padding-bottom: 8rpx;

    /* 券卡结构与配色对齐优惠券页（pages/coupon/index.vue）：左面额主题渐变大卡 + 右白底信息区 + 缺口虚线 */
    .coupon-card {
        position: relative;
        display: flex;
        align-items: stretch;
        width: 100%;
        min-height: 210rpx;
        background: rgba(255, 255, 255, 0.72);
        -webkit-backdrop-filter: blur(20px);
        backdrop-filter: blur(20px);
        border: 1rpx solid var(--pc-tint-strong, rgba(129, 104, 55, 0.16));
        border-radius: 20rpx;
        margin-bottom: 20rpx;
        overflow: hidden;
        box-shadow: inset 0 1rpx 0 rgba(255, 255, 255, 0.9), 0 12rpx 32rpx var(--pc-tint, rgba(129, 104, 55, 0.12));
        box-sizing: border-box;

        .coupon-value {
            width: 200rpx;
            flex-shrink: 0;
            position: relative;
            display: flex;
            flex-direction: column;
            align-items: center;
            justify-content: center;
            padding: 20rpx 12rpx;
            box-sizing: border-box;
            background: linear-gradient(150deg, var(--pc-start, #d7c8aa) 0%, var(--pc-end, #aca088) 100%);
            color: var(--pc-ink, #1f2329);

            > .discount-value,
            > .money-value,
            > .threshold {
                position: relative;
                z-index: 1;
            }

            .money-value,
            .discount-value {
                display: flex;
                align-items: baseline;
                justify-content: center;
                color: var(--pc-ink, #1f2329);
                font-weight: 700;
                line-height: 1;
            }

            .currency {
                font-size: 24rpx;
                margin-right: 2rpx;
            }

            .money-num {
                font-size: 56rpx;
            }

            .discount-num {
                font-size: 56rpx;
            }

            .discount-unit {
                font-size: 24rpx;
                margin-left: 4rpx;
            }

            .threshold {
                margin-top: 14rpx;
                font-size: 20rpx;
                color: var(--pc-ink-soft, rgba(31, 35, 41, 0.74));
                text-align: center;
            }
        }

        .divider {
            position: absolute;
            left: 200rpx;
            top: 22rpx;
            bottom: 22rpx;
            border-left: 2rpx dashed var(--pc-tint-strong, rgba(31, 35, 41, 0.14));
        }

        .notch {
            position: absolute;
            left: 188rpx;
            width: 24rpx;
            height: 24rpx;
            border-radius: 50%;
            background: #fff;
            z-index: 2;

            &.notch-top {
                top: -12rpx;
            }

            &.notch-bottom {
                bottom: -12rpx;
            }
        }

        .coupon-info {
            flex: 1 1 0;
            width: 0;
            min-width: 0;
            overflow: hidden;
            padding: 22rpx 24rpx;
            display: flex;
            flex-direction: column;
            justify-content: space-between;
            /* 白底信息区文字固定墨色：主题主文字色深色主题下为白色，不能用于白底 */
            --pc-ink: #1f2329;
            --pc-ink-soft: rgba(31, 35, 41, 0.74);
            --pc-ink-faint: rgba(31, 35, 41, 0.56);

            .info-head {
                display: flex;
                align-items: flex-start;

                .coupon-name {
                    flex: 1;
                    min-width: 0;
                    font-size: 28rpx;
                    font-weight: 600;
                    color: var(--pc-ink, #1f2329);
                    line-height: 1.35;
                }

                .badge {
                    flex-shrink: 0;
                    margin-left: 10rpx;
                    padding: 4rpx 10rpx;
                    border-radius: 6rpx;
                    font-size: 19rpx;
                    line-height: 1.2;
                    color: var(--pc-accent, #816837);
                    background: var(--pc-tint-strong, rgba(129, 104, 55, 0.18));
                }
            }

            .coupon-desc {
                margin-top: 8rpx;
                font-size: 22rpx;
                color: var(--pc-ink-soft, rgba(31, 35, 41, 0.74));
                line-height: 1.4;
            }

            .validity {
                margin-top: 10rpx;
                font-size: 21rpx;
                color: var(--pc-ink-faint, rgba(31, 35, 41, 0.56));
            }

            .action-row {
                display: flex;
                align-items: center;
                justify-content: flex-end;
                margin-top: 14rpx;

                .action-btn {
                    min-width: 136rpx;
                    height: 52rpx;
                    padding: 0 20rpx;
                    border-radius: 26rpx;
                    display: flex;
                    align-items: center;
                    justify-content: center;
                    font-size: 23rpx;
                    font-weight: 600;
                    box-sizing: border-box;
                    transition: opacity 0.15s ease;

                    &.primary {
                        background: linear-gradient(135deg, var(--pc-start, #d7c8aa) 0%, var(--pc-end, #aca088) 100%);
                        color: var(--main-text, #1f2329);
                        box-shadow: 0 6rpx 14rpx var(--pc-shadow, rgba(129, 104, 55, 0.28));

                        &:active {
                            opacity: 0.8;
                        }
                    }

                    &.muted {
                        color: #9ca1ab;
                        background: #f2f3f5;
                        font-weight: 400;
                    }
                }
            }
        }
    }
}

.line1 {
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
}

.line2 {
    display: -webkit-box;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
    overflow: hidden;
}

.btn-box {
    padding: 20rpx 28rpx 28rpx;

    .confirm-btn {
        height: 80rpx;
        border-radius: 999rpx;
        display: flex;
        align-items: center;
        justify-content: center;
        font-size: 28rpx;
        font-weight: 600;
        color: var(--pc-ink, #1f2329);
        background: linear-gradient(135deg, var(--pc-start, #d7c8aa) 0%, var(--pc-end, #aca088) 100%);
        box-shadow: 0 10rpx 24rpx var(--pc-shadow, rgba(129, 104, 55, 0.28));
        transition: opacity 0.15s ease;

        &:active {
            opacity: 0.82;
        }
    }
}
</style>
