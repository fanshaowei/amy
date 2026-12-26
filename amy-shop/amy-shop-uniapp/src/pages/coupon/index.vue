<template>
    <tig-layout title="优惠券">
        <view class="coupon-page" :style="couponThemeStyle">
            <!-- 顶部切换 -->
            <view class="tab-bar">
                <view class="tab-item" :class="{ active: pageType === 1 }" @click="switchType(1)">
                    <text>{{ $t("领券中心") }}</text>
                    <text v-if="pageType === 1 && total > 0" class="tab-count">{{ total }}</text>
                    <view class="tab-line" />
                </view>
                <view class="tab-item" :class="{ active: pageType === 2 }" @click="switchType(2)">
                    <text>{{ $t("我的优惠券") }}</text>
                    <text v-if="pageType === 2 && total > 0" class="tab-count">{{ total }}</text>
                    <view class="tab-line" />
                </view>
            </view>

            <!-- 首屏骨架 -->
            <view v-if="firstLoading" class="skeleton-list">
                <view v-for="n in 3" :key="n" class="skeleton-card">
                    <view class="skeleton-left skeleton-block" />
                    <view class="skeleton-right">
                        <view class="skeleton-line title skeleton-block" />
                        <view class="skeleton-line short skeleton-block" />
                        <view class="skeleton-line tiny skeleton-block" />
                    </view>
                </view>
            </view>

            <!-- 券列表 -->
            <view v-else-if="couponList.length > 0" class="coupon-list">
                <view
                    v-for="item in couponList"
                    :key="pageType === 2 ? item.id || item.couponId : item.couponId || item.id"
                    class="coupon-card"
                    :class="{ inactive: isInactive(item) }"
                >
                    <!-- 左侧面额 -->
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
                            <text v-if="badgeText(item)" class="badge" :class="badgeClass(item)">{{ badgeText(item) }}</text>
                        </view>
                        <view v-if="item.couponDesc" class="coupon-desc line1">{{ item.couponDesc }}</view>
                        <view class="validity">{{ validityText(item) }}</view>
                        <view class="action-row">
                            <view
                                class="action-btn"
                                :class="{
                                    primary: canClaim(item),
                                    usable: canUse(item),
                                    muted: isInactive(item)
                                }"
                                @click="onAction(item)"
                            >
                                {{ actionText(item) }}
                            </view>
                            <view v-if="pageType === 2 && isInactive(item)" class="delete-btn" @click="onDelete(item)">
                                {{ $t("删除") }}
                            </view>
                        </view>
                    </view>
                </view>

                <view class="list-footer">
                    <view v-if="loadingMore" class="footer-loading">
                        <image class="loading-icon" lazy-load :src="staticResource('common/loading.gif')" />
                        <text>{{ $t("加载中") }}...</text>
                    </view>
                    <text v-else-if="hasMore">{{ $t("上拉加载更多") }}</text>
                    <text v-else>{{ $t("没有更多优惠券了") }}</text>
                </view>
            </view>

            <!-- 空状态 -->
            <empty-box
                v-else
                mode="coupon"
                :text="pageType === 1 ? $t('暂无可领取优惠券') : $t('暂无优惠券')"
                height="500rpx"
                background="transparent"
            />
        </view>
    </tig-layout>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { addCoupon, delCoupon, getCouponList, getMyCouponList } from "@/api/coupon/coupon";
import type { CouponFilterParams, CouponFilterResult } from "@/types/coupon/coupon";
import { onLoad, onReachBottom, onShow } from "@dcloudio/uni-app";
import { staticResource } from "@/utils";
import { useI18n } from "vue-i18n";
import { useThemeStore } from "@/store/theme";
import { buildThemeSurfaceStyle } from "@/utils/themeColor";

const { t } = useI18n();
const themeStore = useThemeStore();
// 券面配色取后台主题风格配置：面额区用主背景色→深一级主题色渐变，文字/按钮用主题主文字与强调色
const couponThemeStyle = computed(() => buildThemeSurfaceStyle(themeStore.themeStyle, "cp"));

const pageType = ref<number>(1);
const filterParams = ref<CouponFilterParams>({ page: 1, size: 10 });
const total = ref(0);
const couponList = ref<CouponFilterResult[]>([]);
const firstLoading = ref(true);
const loadingMore = ref(false);
const claiming = ref(false);

const hasMore = computed(() => couponList.value.length < total.value);

const fetchList = async (reset = false) => {
    if (loadingMore.value && !reset) return;
    if (reset) {
        filterParams.value.page = 1;
        couponList.value = [];
        total.value = 0;
        firstLoading.value = true;
    } else {
        loadingMore.value = true;
    }
    try {
        const result =
            pageType.value === 1
                ? await getCouponList({ ...filterParams.value })
                : await getMyCouponList({ ...filterParams.value });
        const records = Array.isArray(result?.records) ? result.records : [];
        couponList.value = [...couponList.value, ...records];
        total.value = Number(result?.total || 0);
    } catch (error: any) {
        uni.showToast({
            title: error?.message || t("加载失败"),
            icon: "none"
        });
    } finally {
        firstLoading.value = false;
        loadingMore.value = false;
    }
};

const switchType = (type: number) => {
    if (pageType.value === type && !firstLoading.value) return;
    pageType.value = type;
    fetchList(true);
};

/** 状态：1 即将过期、2 正常、3 未开始、4 已使用、5 已过期 */
const isInactive = (item: CouponFilterResult) => {
    if (pageType.value === 1) {
        // 后端 isReceive: limitNum > 0 且未达上限时为 1
        return Number(item.limitNum) > 0 && Number(item.isReceive) === 0;
    }
    const status = Number(item.status);
    return status !== 1 && status !== 2;
};

const canClaim = (item: CouponFilterResult) => pageType.value === 1 && !isInactive(item);
const canUse = (item: CouponFilterResult) =>
    pageType.value === 2 && (Number(item.status) === 1 || Number(item.status) === 2);

const actionText = (item: CouponFilterResult) => {
    if (pageType.value === 1) {
        if (isInactive(item)) return t("已领完");
        return Number(item.receiveNum) > 0 ? t("再次领取") : t("马上领");
    }
    switch (Number(item.status)) {
        case 1:
        case 2:
            return t("立即使用");
        case 3:
            return t("即将生效");
        case 4:
            return t("已使用");
        default:
            return t("已过期");
    }
};

const badgeText = (item: CouponFilterResult) => {
    if (pageType.value === 1) {
        if (Number(item.isNewUser) === 1) return t("新人专享");
        if (Number(item.isNewUser) === 2) return t("会员专享");
        return "";
    }
    switch (Number(item.status)) {
        case 1:
            return t("即将过期");
        case 3:
            return t("即将生效");
        case 4:
            return t("已使用");
        case 5:
            return t("已过期");
        default:
            return "";
    }
};

const badgeClass = (item: CouponFilterResult) => {
    if (pageType.value === 1) return "badge-primary";
    const status = Number(item.status);
    if (status === 1) return "badge-warning";
    if (status === 2) return "badge-primary";
    return "badge-muted";
};

const formatAmount = (value: any): string => {
    const num = Number(value);
    if (!Number.isFinite(num)) return value ? String(value) : "0";
    return String(Number(num.toFixed(2)));
};

const formatDate = (value?: string): string => (value ? String(value).slice(0, 10).replace(/-/g, ".") : "");

const thresholdText = (item: CouponFilterResult): string => {
    const min = Number(item.minOrderAmount);
    if (!Number.isFinite(min) || min <= 0) return t("无门槛");
    const amount = formatAmount(min);
    return Number(item.couponUnit) === 2 ? `${t("满")}${amount}${t("件可用")}` : `${t("满")}${amount}${t("元可用")}`;
};

const validityText = (item: CouponFilterResult): string => {
    if (pageType.value === 2) {
        const start = formatDate(item.startDate);
        const end = formatDate(item.endDate);
        return start || end ? `${t("有效期")}：${start}${start && end ? " - " : ""}${end}` : "";
    }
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

const onAction = async (item: CouponFilterResult) => {
    if (pageType.value === 1) {
        if (!canClaim(item) || claiming.value) return;
        claiming.value = true;
        uni.showLoading({ title: t("加载中") });
        try {
            await addCoupon({ couponId: item.couponId });
            uni.showToast({ title: t("领取成功"), duration: 1500 });
            filterParams.value.page = 1;
            couponList.value = [];
            await fetchList(true);
        } catch (error: any) {
            uni.showToast({ title: error?.message || t("领取失败"), icon: "none", duration: 1500 });
        } finally {
            claiming.value = false;
            uni.hideLoading();
        }
        return;
    }
    if (!canUse(item)) return;
    uni.navigateTo({
        url: "/pages/search/result?couponInfo=" + encodeURIComponent(JSON.stringify({ couponId: item.couponId, couponName: item.couponName }))
    });
};

const onDelete = (item: CouponFilterResult) => {
    if (pageType.value !== 2 || !isInactive(item)) return;
    uni.showModal({
        title: t("提示"),
        content: t("确定删除这张优惠券吗？"),
        success: async (res) => {
            if (!res.confirm) return;
            try {
                await delCoupon({ id: item.id });
                couponList.value = couponList.value.filter((row) => row.id !== item.id);
                total.value = Math.max(0, total.value - 1);
                uni.showToast({ title: t("删除成功"), icon: "none" });
            } catch (error: any) {
                uni.showToast({ title: error?.message || t("删除失败"), icon: "none" });
            }
        }
    });
};

onLoad((options) => {
    if (options?.type && String(options.type) === "2") {
        pageType.value = 2;
    }
});

onShow(() => {
    fetchList(true);
});

onReachBottom(() => {
    if (firstLoading.value || loadingMore.value || !hasMore.value) return;
    filterParams.value.page++;
    fetchList();
});
</script>

<style lang="scss" scoped>
.coupon-page {
    position: relative;
    min-height: 100vh;
    background: var(--vice-bg, #f6f4f1);
    padding: 20rpx;
    box-sizing: border-box;
    overflow: hidden;

    &::before,
    &::after {
        content: "";
        position: absolute;
        border-radius: 50%;
        filter: blur(50rpx);
        pointer-events: none;
    }

    &::before {
        top: -100rpx;
        right: -120rpx;
        width: 420rpx;
        height: 420rpx;
        background: var(--cp-start, #D7C8AA);
        opacity: 0.42;
    }

    &::after {
        top: 280rpx;
        left: -140rpx;
        width: 360rpx;
        height: 360rpx;
        background: var(--cp-end, #ACA088);
        opacity: 0.32;
    }
}

.tab-bar {
    position: relative;
    z-index: 1;
    display: flex;
    align-items: center;
    background: rgba(255, 255, 255, 0.78);
    -webkit-backdrop-filter: blur(20px);
    backdrop-filter: blur(20px);
    border: 1rpx solid var(--cp-tint-strong, rgba(129, 104, 55, 0.18));
    border-radius: 16rpx;
    padding: 8rpx 6rpx;
    margin-bottom: 20rpx;
    box-shadow: 0 6rpx 22rpx var(--cp-tint, rgba(129, 104, 55, 0.1));

    .tab-item {
        flex: 1;
        position: relative;
        display: flex;
        align-items: center;
        justify-content: center;
        padding: 18rpx 0;
        font-size: 27rpx;
        color: rgba(31, 35, 41, 0.58);

        .tab-count {
            font-size: 20rpx;
            color: rgba(31, 35, 41, 0.45);
            margin-left: 6rpx;
        }

        .tab-line {
            position: absolute;
            bottom: 0;
            left: 50%;
            transform: translateX(-50%);
            width: 0;
            height: 4rpx;
            border-radius: 4rpx;
            background: linear-gradient(90deg, var(--cp-accent, #816837) 0%, var(--cp-accent-deep, #6a5322) 100%);
            transition: width 0.2s;
        }

        &.active {
            color: var(--cp-accent, #816837);
            font-weight: 600;

            .tab-count {
                color: var(--cp-accent, #816837);
            }

            .tab-line {
                width: 48rpx;
            }
        }
    }
}

.skeleton-list {
    position: relative;
    z-index: 1;

    .skeleton-card {
        display: flex;
        height: 210rpx;
        background: rgba(255, 255, 255, 0.72);
        border-radius: 20rpx;
        margin-bottom: 20rpx;
        overflow: hidden;

        .skeleton-left {
            width: 200rpx;
            flex-shrink: 0;
            background: #f2f3f6;
        }

        .skeleton-right {
            flex: 1;
            padding: 30rpx 24rpx;
            display: flex;
            flex-direction: column;
            justify-content: space-between;
        }
    }

    .skeleton-block {
        background: linear-gradient(90deg, #f2f3f6 25%, #e9ebef 50%, #f2f3f6 75%);
        background-size: 200% 100%;
        animation: shimmer 1.2s infinite linear;
        border-radius: 8rpx;
    }

    .skeleton-line {
        height: 24rpx;
        width: 100%;

        &.title {
            height: 30rpx;
            width: 80%;
        }

        &.short {
            width: 60%;
        }

        &.tiny {
            width: 40%;
        }
    }
}

@keyframes shimmer {
    0% {
        background-position: 200% 0;
    }
    100% {
        background-position: -200% 0;
    }
}

.coupon-list {
    position: relative;
    z-index: 1;
    display: flex;
    flex-direction: column;
}

.coupon-card {
    position: relative;
    display: flex;
    align-items: stretch;
    min-height: 210rpx;
    background: rgba(255, 255, 255, 0.72);
    -webkit-backdrop-filter: blur(20px);
    backdrop-filter: blur(20px);
    border: 1rpx solid rgba(255, 255, 255, 0.9);
    border-radius: 20rpx;
    margin-bottom: 20rpx;
    overflow: hidden;
    box-shadow: inset 0 1rpx 0 rgba(255, 255, 255, 0.9), 0 12rpx 32rpx var(--cp-tint, rgba(129, 104, 55, 0.12));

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
        background: linear-gradient(150deg, var(--cp-start, #D7C8AA) 0%, var(--cp-end, #ACA088) 100%);
        color: var(--cp-ink, #1f2329);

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
            color: var(--cp-ink, #1f2329);
            font-weight: 700;
            line-height: 1;
        }

        .currency {
            font-size: 24rpx;
            margin-right: 2rpx;
        }

        .money-num {
            font-size: 60rpx;
        }

        .discount-num {
            font-size: 60rpx;
        }

        .discount-unit {
            font-size: 24rpx;
            margin-left: 4rpx;
        }

        .threshold {
            margin-top: 14rpx;
            font-size: 20rpx;
            color: var(--cp-ink-soft, rgba(31, 35, 41, 0.74));
            text-align: center;
        }
    }

    .divider {
        position: absolute;
        left: 200rpx;
        top: 22rpx;
        bottom: 22rpx;
        border-left: 2rpx dashed var(--cp-tint-strong, rgba(31, 35, 41, 0.14));
    }

    .notch {
        position: absolute;
        left: 188rpx;
        width: 24rpx;
        height: 24rpx;
        border-radius: 50%;
        background: var(--vice-bg, #f6f4f1);

        &.notch-top {
            top: -12rpx;
        }

        &.notch-bottom {
            bottom: -12rpx;
        }
    }

    .coupon-info {
        flex: 1;
        min-width: 0;
        padding: 22rpx 24rpx;
        display: flex;
        flex-direction: column;
        justify-content: space-between;
        /* 白底信息区文字固定墨色：主题主文字色（--main-text）是主题色块上的前景色，深色主题下为白色，不能用于白底 */
        --cp-ink: #1f2329;
        --cp-ink-soft: rgba(31, 35, 41, 0.74);
        --cp-ink-faint: rgba(31, 35, 41, 0.56);

        .info-head {
            display: flex;
            align-items: flex-start;

            .coupon-name {
                flex: 1;
                min-width: 0;
                font-size: 28rpx;
                font-weight: 600;
                color: var(--cp-ink, #1f2329);
                line-height: 1.35;
            }

            .badge {
                flex-shrink: 0;
                margin-left: 10rpx;
                padding: 4rpx 10rpx;
                border-radius: 6rpx;
                font-size: 19rpx;
                line-height: 1.2;

                &.badge-primary {
                    color: var(--cp-accent, #816837);
                    background: var(--cp-tint-strong, rgba(129, 104, 55, 0.18));
                }

                &.badge-warning {
                    color: #ed6a0c;
                    background: #fff5e6;
                }

                &.badge-muted {
                    color: #9ca1ab;
                    background: #f2f3f5;
                }
            }
        }

        .coupon-desc {
            margin-top: 8rpx;
            font-size: 22rpx;
            color: var(--cp-ink-soft, rgba(31, 35, 41, 0.74));
            line-height: 1.4;
        }

        .validity {
            margin-top: 10rpx;
            font-size: 21rpx;
            color: var(--cp-ink-faint, rgba(31, 35, 41, 0.56));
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

                &.primary,
                &.usable {
                    color: var(--main-text, #1f2329);
                    background: linear-gradient(135deg, var(--cp-start, #D7C8AA) 0%, var(--cp-end, #ACA088) 100%);
                    box-shadow: 0 6rpx 14rpx var(--cp-shadow, rgba(129, 104, 55, 0.28));
                }

                &.muted {
                    color: #9ca1ab;
                    background: #f2f3f5;
                    font-weight: 400;
                }
            }

            .delete-btn {
                margin-left: 20rpx;
                font-size: 22rpx;
                color: var(--cp-ink-faint, rgba(31, 35, 41, 0.56));
            }
        }
    }

    &.inactive {
        .coupon-value {
            background: linear-gradient(150deg, #c9ccd3 0%, #a9adb5 100%);

            .money-value,
            .discount-value {
                color: #fff;
            }

            .threshold {
                color: rgba(255, 255, 255, 0.82);
            }
        }

        .coupon-name {
            color: var(--cp-ink-faint, rgba(31, 35, 41, 0.56));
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

.list-footer {
    display: flex;
    align-items: center;
    justify-content: center;
    padding: 24rpx 0 40rpx;
    font-size: 22rpx;
    color: rgba(31, 35, 41, 0.56);

    .footer-loading {
        display: flex;
        align-items: center;

        .loading-icon {
            width: 28rpx;
            height: 28rpx;
            margin-right: 10rpx;
        }
    }
}
</style>
