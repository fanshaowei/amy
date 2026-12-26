<template>
    <view v-if="filterState.length > 0" class="record-list">
        <block v-for="(item, index) in filterState" :key="index">
            <view class="record-card" :class="isIncrease(item) ? 'is-income' : 'is-expense'">
                <view class="record-icon">
                    <text class="record-arrow">{{ isIncrease(item) ? "↑" : "↓" }}</text>
                </view>
                <view class="record-body">
                    <view class="record-title">{{ item.changeTypeName }}</view>
                    <view class="record-time">{{ item.changeTime }}</view>
                    <view v-if="item.changeDesc" class="record-desc">{{ item.changeDesc }}</view>
                </view>
                <view class="record-amount">
                    <text v-if="hasAmount(item)" class="amount-sign">{{ isIncrease(item) ? "+" : "-" }}</text>
                    <text class="amount-unit">¥</text>
                    <text class="amount-num">{{ formatMoney(item.balance) }}</text>
                </view>
            </view>
        </block>
    </view>
    <view v-if="filterState.length === 0 && loadend === true" class="empty-box">
        <view class="pictrue"><image :src="staticResource('common/data_empty.png')" /></view>
        <view class="txt">{{ $t("暂无数据") }}</view>
    </view>
    <loading-box v-model="loaded" :page="filterParams.page" :length="filterState.length" />
</template>

<script lang="ts" setup>
import { ref, reactive, watch } from "vue";
import { onReachBottom } from "@dcloudio/uni-app";
import { getAccountList } from "@/api/user/account";
import type { AccountFilterParams, AccountDetailFilterState } from "@/types/user/account";
import { staticResource } from "@/utils";
import { useI18n } from "vue-i18n";

const { t } = useI18n();

const activeTab = defineModel("activeTab");

const total = ref(0);
const loaded = ref(false);
const loadend = ref(false);
const filterParams = reactive<AccountFilterParams>({
    //初使化用于查询的参数
    page: 1,
    size: 10,
    status: 1
});
const filterState = ref<AccountDetailFilterState[]>([]);

const isIncrease = (item: AccountDetailFilterState) => item.changeTypeName === "增加";

const hasAmount = (item: AccountDetailFilterState) => Number(item.balance) > 0;

const formatMoney = (value: unknown) => {
    const num = Number(value);
    return Number.isFinite(num) ? num.toFixed(2) : "0.00";
};

const __detail = async () => {
    if (filterParams.page > 1) {
        loaded.value = true;
    } else {
        uni.showLoading({
            title: t("加载中")
        });
    }
    try {
        const result = await getAccountList({ ...filterParams });
        total.value = result.total;
        filterState.value = [...filterState.value, ...result.records];
    } catch (error: any) {
        setTimeout(() => {
            uni.showToast({ title: error?.message || "账户明细加载失败", icon: "none" });
        }, 120);
    } finally {
        uni.hideLoading();
        loaded.value = false;
        loadend.value = true;
    }
};

__detail();

// 从充值/提现/其他 tab 切回账户明细时重新拉取最新数据
watch(activeTab, (value) => {
    if (value !== "detail") return;
    filterParams.page = 1;
    filterState.value = [];
    total.value = 0;
    loadend.value = false;
    __detail();
});

onReachBottom(() => {
    if (activeTab.value && activeTab.value === "detail" && filterParams.page < Math.ceil(total.value / filterParams.size)) {
        filterParams.page++;
        __detail();
    }
});
</script>
<style lang="scss" scoped>
.record-list {
    padding-bottom: 12rpx;
}
.record-card {
    display: flex;
    align-items: flex-start;
    padding: 28rpx 26rpx;
    margin-bottom: 20rpx;
    background: #fff;
    border-radius: 24rpx;
    border: 1rpx solid rgba(31, 35, 41, 0.04);
    box-shadow: 0 8rpx 24rpx rgba(31, 35, 41, 0.05);
}
.record-icon {
    flex-shrink: 0;
    width: 72rpx;
    height: 72rpx;
    margin-right: 20rpx;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
}
.record-arrow {
    font-size: 34rpx;
    font-weight: 700;
    line-height: 1;
}
.record-card.is-income .record-icon {
    background: var(--fund-tint, rgba(129, 104, 55, 0.1));
    color: var(--fund-accent, #816837);
}
.record-card.is-expense .record-icon {
    background: #f2f4f7;
    color: #596171;
}
.record-body {
    flex: 1;
    min-width: 0;
    padding-right: 16rpx;
}
.record-title {
    font-size: 30rpx;
    font-weight: 600;
    line-height: 1.35;
    color: #1f2329;
}
.record-time {
    margin-top: 8rpx;
    font-size: 23rpx;
    line-height: 1.4;
    color: #8a919e;
}
.record-desc {
    margin-top: 10rpx;
    font-size: 24rpx;
    line-height: 1.5;
    color: #5c6370;
}
.record-amount {
    flex-shrink: 0;
    padding-top: 2rpx;
    font-size: 34rpx;
    font-weight: 700;
    line-height: 1.35;
    white-space: nowrap;
}
.record-card.is-income .record-amount {
    color: var(--fund-accent, #816837);
}
.record-card.is-expense .record-amount {
    color: #2b3140;
}
.amount-sign,
.amount-unit {
    font-size: 26rpx;
    font-weight: 600;
}
.amount-num {
    font-size: 34rpx;
    font-weight: 700;
}
.empty-box {
    padding: 120rpx 0 80rpx;
    display: flex;
    flex-direction: column;
    align-items: center;
    .pictrue {
        width: 260rpx;
        height: 260rpx;
    }
    .txt {
        margin-top: 20rpx;
        font-size: 26rpx;
        color: #8a919e;
    }
}
</style>
