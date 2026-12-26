<template>
    <tig-layout :title="`${configStore.integralName}明细`">
        <view class="point-page" :style="pointThemeStyle">
            <view class="point-card">
                <view class="card-deco deco-1" />
                <view class="card-deco deco-2" />
                <view class="card-deco deco-3" />

                <view class="card-head">
                    <view class="card-label">
                        <view class="label-badge">✦</view>
                        <text class="label-text">{{ $t(`我的${configStore.integralName}`) }}</text>
                    </view>
                    <view class="card-tag">{{ $t("当前可用") }}</view>
                </view>

                <view class="amount-row">
                    <text class="amount-num">{{ pointBalance }}</text>
                    <text class="amount-unit">{{ configStore.integralName }}</text>
                </view>
            </view>

            <view v-if="filterState.length > 0" class="log-section">
                <view class="section-head">
                    <view class="section-bar" />
                    <text class="section-title">{{ $t("收支明细") }}</text>
                    <text class="section-total">共 {{ total }} 条记录</text>
                </view>

                <view class="log-list">
                    <view
                        v-for="(item, index) in filterState"
                        :key="item.logId ?? index"
                        class="log-item"
                        :class="isIncrease(item) ? 'is-add' : 'is-sub'"
                    >
                        <view class="log-icon">{{ isIncrease(item) ? "+" : "−" }}</view>
                        <view class="log-body">
                            <view class="log-title">{{ item.changeDesc }}</view>
                            <view class="log-time">{{ formatTime(item.changeTime) }}</view>
                        </view>
                        <view class="log-amount">
                            <text class="log-sign">{{ isIncrease(item) ? "+" : "-" }}</text>
                            <text class="log-num">{{ formatPoints(item.points) }}</text>
                        </view>
                    </view>
                </view>

                <view v-if="isLoadMore" class="log-more">{{ $t("加载中") }}...</view>
            </view>

            <view v-if="!isLoading && filterState.length === 0" class="empty-box">
                <view class="pictrue"><image class="empty-img" :src="staticResource('common/data_empty.png')" /></view>
                <view class="txt">{{ $t("暂无数据") }}</view>
            </view>
        </view>
    </tig-layout>
</template>

<script lang="ts" setup>
import { reactive, computed } from "vue";
import { onLoad } from "@dcloudio/uni-app";
import type { AccountFilterParams } from "@/types/user/account";
import { getPointList } from "@/api/user/point";
import type { PointFilterState } from "@/types/user/point";
import { staticResource } from "@/utils";
import { buildThemeSurfaceStyle } from "@/utils/themeColor";
import { useUserStore } from "@/store/user";
import { useConfigStore } from "@/store/config";
import { useThemeStore } from "@/store/theme";
import { useList } from "@/hooks";

const configStore = useConfigStore();

const userStore = useUserStore();

const themeStore = useThemeStore();

const filterParams = reactive<AccountFilterParams>({
    page: 1,
    size: 10,
    status: 1
});

const {
    getList,
    data: filterState,
    total,
    isLoading,
    isLoadMore
} = useList<PointFilterState>(getPointList, {
    params: filterParams,
    path: {
        dataKey: "records"
    }
});

onLoad(async () => {
    await userStore.getUserInfo();
    await getList();
});

// 积分卡配色直接取后台主题风格配置：主题主背景渐变 + 自适应前景色，白卡内文字固定墨色
const pointThemeStyle = computed(() => buildThemeSurfaceStyle(themeStore.themeStyle, "pt"));

const pointBalance = computed(() => {
    const value = userStore.userInfo?.points;
    return value === undefined || value === null || value === "" ? 0 : value;
});

// 接口实际返回 changeType（1 增加 / 2 减少）与秒级时间戳，兼容已格式化字段
const isIncrease = (item: PointFilterState) => {
    if (item.changeTypeName) return item.changeTypeName === "增加";
    return item.changeType === 1;
};

const padZero = (num: number) => String(num).padStart(2, "0");

const formatTime = (value: unknown) => {
    if (value === undefined || value === null || value === "") return "";
    if (typeof value === "string" && !/^\d+$/.test(value)) return value;
    const num = Number(value);
    if (!Number.isFinite(num) || num <= 0) return "";
    const date = new Date(num < 1e12 ? num * 1000 : num);
    return `${date.getFullYear()}-${padZero(date.getMonth() + 1)}-${padZero(date.getDate())} ${padZero(date.getHours())}:${padZero(date.getMinutes())}`;
};

const formatPoints = (value: unknown) => {
    const num = Number(value);
    if (!Number.isFinite(num)) return value ?? "";
    return Math.abs(num);
};
</script>
<style lang="scss" scoped>
.point-page {
    min-height: 100vh;
    box-sizing: border-box;
    padding: 24rpx 24rpx 40rpx;
    background: var(--vice-bg, #f6f4f1);
}

.point-card {
    position: relative;
    overflow: hidden;
    box-sizing: border-box;
    padding: 36rpx 32rpx 42rpx;
    border-radius: 32rpx;
    color: var(--pt-ink, #1f2329);
    background: linear-gradient(140deg, var(--pt-start, #D7C8AA) 0%, var(--pt-end, #ACA088) 100%);
    box-shadow: 0 16rpx 36rpx var(--pt-shadow, rgba(129, 104, 55, 0.3));
}

.card-deco {
    position: absolute;
    border-radius: 50%;
    pointer-events: none;
}

.deco-1 {
    top: -80rpx;
    right: -60rpx;
    width: 260rpx;
    height: 260rpx;
    background: rgba(255, 255, 255, 0.18);
}

.deco-2 {
    bottom: -110rpx;
    right: 110rpx;
    width: 210rpx;
    height: 210rpx;
    background: rgba(255, 255, 255, 0.12);
}

.deco-3 {
    top: 56rpx;
    right: 170rpx;
    width: 96rpx;
    height: 96rpx;
    background: rgba(255, 255, 255, 0.1);
}

.card-head {
    position: relative;
    z-index: 1;
    display: flex;
    align-items: center;
    justify-content: space-between;
}

.card-label {
    display: flex;
    align-items: center;
}

.label-badge {
    width: 44rpx;
    height: 44rpx;
    margin-right: 12rpx;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 24rpx;
    line-height: 1;
    background: rgba(255, 255, 255, 0.32);
    color: var(--pt-ink, #1f2329);
}

.label-text {
    font-size: 28rpx;
    font-weight: 500;
    opacity: 0.86;
}

.card-tag {
    padding: 6rpx 18rpx;
    border-radius: 999rpx;
    font-size: 20rpx;
    line-height: 1.4;
    background: rgba(255, 255, 255, 0.28);
    color: var(--pt-ink, #1f2329);
    opacity: 0.88;
}

.amount-row {
    position: relative;
    z-index: 1;
    display: flex;
    align-items: baseline;
    margin-top: 28rpx;
}

.amount-num {
    font-size: 80rpx;
    font-weight: 700;
    line-height: 1.05;
    letter-spacing: 2rpx;
}

.amount-unit {
    margin-left: 12rpx;
    font-size: 26rpx;
    opacity: 0.72;
}

.log-section {
    margin-top: 32rpx;
}

.section-head {
    display: flex;
    align-items: center;
    padding: 0 6rpx 20rpx;
}

.section-bar {
    width: 8rpx;
    height: 28rpx;
    margin-right: 12rpx;
    border-radius: 4rpx;
    background: var(--pt-accent, #816837);
}

.section-title {
    font-size: 28rpx;
    font-weight: 600;
    color: #1f2329;
}

.section-total {
    margin-left: auto;
    font-size: 22rpx;
    color: #9aa0ab;
}

.log-item {
    display: flex;
    align-items: center;
    padding: 28rpx 26rpx;
    margin-bottom: 18rpx;
    background: #fff;
    border-radius: 24rpx;
    border: 1rpx solid rgba(31, 35, 41, 0.04);
    box-shadow: 0 8rpx 24rpx rgba(31, 35, 41, 0.05);
}

.log-icon {
    flex-shrink: 0;
    width: 72rpx;
    height: 72rpx;
    margin-right: 20rpx;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 34rpx;
    font-weight: 700;
    line-height: 1;
}

.log-item.is-add .log-icon {
    background: var(--pt-tint, rgba(129, 104, 55, 0.1));
    color: var(--pt-accent, #816837);
}

.log-item.is-sub .log-icon {
    background: #f2f4f7;
    color: #596171;
}

.log-body {
    flex: 1;
    min-width: 0;
    padding-right: 24rpx;
}

.log-title {
    display: -webkit-box;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
    overflow: hidden;
    word-break: break-all;
    font-size: 29rpx;
    font-weight: 600;
    line-height: 1.4;
    color: #1f2329;
}

.log-time {
    margin-top: 8rpx;
    font-size: 23rpx;
    line-height: 1.4;
    color: #8a919e;
}

.log-amount {
    flex-shrink: 0;
    display: flex;
    align-items: baseline;
    white-space: nowrap;
}

.log-sign {
    margin-right: 2rpx;
    font-size: 26rpx;
    font-weight: 600;
}

.log-num {
    font-size: 36rpx;
    font-weight: 700;
    line-height: 1.2;
}

.log-item.is-add .log-amount {
    color: var(--pt-accent, #816837);
}

.log-item.is-sub .log-amount {
    color: #2b3140;
}

.log-more {
    padding: 10rpx 0 24rpx;
    text-align: center;
    font-size: 22rpx;
    color: #9aa0ab;
}

.empty-box {
    padding: 120rpx 0 80rpx;
    display: flex;
    flex-direction: column;
    align-items: center;
}

.empty-box .pictrue {
    width: 260rpx;
    height: 260rpx;
}

.empty-box .empty-img {
    width: 100%;
    height: 100%;
}

.empty-box .txt {
    margin-top: 20rpx;
    font-size: 26rpx;
    color: #8a919e;
}
</style>
