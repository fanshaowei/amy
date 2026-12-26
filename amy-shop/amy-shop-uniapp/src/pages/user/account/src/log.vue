<template>
    <view v-if="filterStateLog.length > 0" class="record-list">
        <block v-for="(item, index) in filterStateLog" :key="index">
            <view class="record-card" :class="isRecharge(item) ? 'is-income' : 'is-expense'">
                <view class="record-icon">
                    <text class="record-arrow">{{ isRecharge(item) ? "↓" : "↑" }}</text>
                </view>
                <view class="record-body">
                    <view class="record-title">{{ item.type }}</view>
                    <view class="record-time">{{ item.addTime }}</view>
                    <view class="record-desc">{{ $t("管理员备注") }}：{{ item.postscript || $t("无") }}</view>
                </view>
                <view class="record-side">
                    <view class="record-amount">
                        <format-price
                            :show-text="false"
                            :decimals-style="{
                                fontSize: '28rpx',
                                fontWeight: '700'
                            }"
                            :currency-style="{
                                fontSize: '24rpx',
                                fontWeight: '600'
                            }"
                            :price-data="item.amount"
                        />
                    </view>
                    <view class="status-pill" :class="statusTone(item.statusType)">{{ item.statusType }}</view>
                </view>
            </view>
        </block>
    </view>
    <view v-if="filterStateLog.length === 0 && loadend === true" class="empty-box">
        <view class="pictrue"><image :src="staticResource('common/data_empty.png')" /></view>
        <view class="txt">{{ $t("暂无数据") }}！</view>
    </view>
    <loading-box v-model="loaded" :page="filterParams.page" :length="filterStateLog.length" />
</template>

<script lang="ts" setup>
import { ref, reactive, watch } from "vue";
import { onReachBottom } from "@dcloudio/uni-app";
import { getRechargeOrderList } from "@/api/user/account";
import type { AccountFilterParams, AccountFilterState } from "@/types/user/account";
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
    size: 10
});
const filterStateLog = ref<AccountFilterState[]>([]);

const isRecharge = (item: AccountFilterState) => /充值|增加|recharge/i.test(item.type || "");

const statusTone = (status?: string) => {
    const text = status || "";
    if (/拒绝|驳回|失败|取消/.test(text)) return "is-danger";
    if (/通过|成功|完成|已支付|已付款|已到账/.test(text)) return "is-success";
    return "is-pending";
};

const __log = async () => {
    if (filterParams.page > 1) {
        loaded.value = true;
    } else {
        uni.showLoading({
            title: t("加载中")
        });
    }
    try {
        const result = await getRechargeOrderList({ ...filterParams });
        total.value = result.total;
        filterStateLog.value = [...filterStateLog.value, ...result.records];
    } catch (error: any) {
        setTimeout(() => {
            uni.showToast({ title: error?.message || "申请记录加载失败", icon: "none" });
        }, 120);
    } finally {
        uni.hideLoading();
        loaded.value = false;
        loadend.value = true;
    }
};

__log();

// 从充值/提现/其他 tab 切回申请记录时重新拉取最新数据
watch(activeTab, (value) => {
    if (value !== "log") return;
    filterParams.page = 1;
    filterStateLog.value = [];
    total.value = 0;
    loadend.value = false;
    __log();
});

onReachBottom(() => {
    if (activeTab.value && activeTab.value === "log" && filterParams.page < Math.ceil(total.value / filterParams.size)) {
        filterParams.page++;
        __log();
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
    padding-right: 12rpx;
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
    word-break: break-all;
}
.record-side {
    flex-shrink: 0;
    display: flex;
    flex-direction: column;
    align-items: flex-end;
}
.record-amount {
    font-size: 32rpx;
    font-weight: 700;
    line-height: 1.35;
    padding-top: 2rpx;
    color: var(--fund-accent, #816837);
}
.record-card.is-expense .record-amount {
    color: #2b3140;
}
.status-pill {
    margin-top: 14rpx;
    padding: 4rpx 16rpx;
    border-radius: 20rpx;
    font-size: 22rpx;
    font-weight: 500;
    line-height: 1.6;
    white-space: nowrap;
}
.status-pill.is-pending {
    color: #9a6516;
    background: #fdf3e2;
}
.status-pill.is-success {
    color: #1a7f4b;
    background: #e9f7ef;
}
.status-pill.is-danger {
    color: #b42318;
    background: #fdecea;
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
