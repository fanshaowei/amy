<template>
    <view class="recharge-box">
        <view v-if="filterState.length > 0" class="recharge-wrap">
            <block v-for="(item, index) in filterState" :key="index">
                <view v-if="item.rechargeId != 0" class="recharge-item" :class="{ selected: item.selected }" @click="selectCard(index)">
                    <view class="recharge-amount">
                        <format-price
                            :show-text="false"
                            :price-data="item.money"
                            :decimals-style="{
                                fontSize: '25rpx'
                            }"
                            :currency-style="{
                                fontSize: '23rpx'
                            }"
                        />
                    </view>
                    <view v-if="Number(item.discountMoney) > 0" class="recharge-give">
                        {{ $t("赠送") }}
                        <format-price :show-text="false" :price-data="item.discountMoney" :is-bottom="false" :font-style="{ fontSize: '11px' }" />
                    </view>
                </view>
                <view v-else class="recharge-item" :class="{ selected: item.selected }" @click="selectCard(index)">
                    <view class="recharge-amount">
                        <block v-if="item.selected">
                            <up-input v-model="pay.amount" type="digit" color="var(--fund-ink, #1f2329)" input-align="center" border="none" />
                        </block>
                        <block v-else>
                            <view style="height: 42rpx" />
                        </block>
                    </view>
                    <view class="recharge-give">{{ $t("自定义金额") }}</view>
                </view>
            </block>
        </view>
    </view>
    <tig-fixed-placeholder background-color="#fff">
        <view class="btn-box">
            <tig-button class="btn" plain @click="backDetail"> {{ $t("取消充值") }} </tig-button>
            <tig-button class="btn" @click="onSubmit"> {{ $t("提交申请") }} </tig-button>
        </view>
    </tig-fixed-placeholder>
</template>

<script lang="ts" setup>
import { ref, onBeforeMount } from "vue";
import { getDepositList, updateRechargeOrder } from "@/api/user/account";
import type { DepositFilterState } from "@/types/user/account";
import { useI18n } from "vue-i18n";

const { t } = useI18n();

const filterState = ref<DepositFilterState[]>([]);
const __getDepositList = async () => {
    uni.showLoading({
        title: t("加载中")
    });
    try {
        const result = await getDepositList();
        filterState.value = result;
        //自定义金额
        let temp: any = {
            rechargeId: 0
        };
        filterState.value.push(temp);
        filterState.value.forEach((item: any) => {
            item.selected = false;
        });
    } catch (error: any) {
        uni.showToast({
            title: error?.message || t("充值金额加载失败"),
            icon: "none"
        });
    } finally {
        uni.hideLoading();
    }
};
onBeforeMount(() => {
    __getDepositList();
});

const inputFocus = ref(false);
const submitting = ref(false);
const selectCard = (index: number) => {
    // 自定义金额是列表里 rechargeId 为 0 的那一项，不能按固定下标判断
    inputFocus.value = filterState.value[index]?.rechargeId === 0;
    filterState.value.forEach((item, idx) => {
        item.selected = idx === index;
    });
};

const pay = ref<any>({
    id: 0,
    amount: 0,
    money: "",
    payType: "recharge"
});
const showTip = (title: string) => {
    setTimeout(() => {
        uni.showToast({ title, icon: "none", duration: 2000 });
    }, 120);
};

const onSubmit = () => {
    if (submitting.value) return;
    const selected = filterState.value.find((item) => item.selected);
    if (!selected) {
        return showTip(t("请选择充值金额"));
    }
    pay.value.id = selected.rechargeId || 0;
    if (selected.rechargeId != 0) {
        pay.value.amount = null;
        pay.value.money = selected.money;
    } else {
        pay.value.money = pay.value.amount;
    }
    if (!pay.value.money || Number(pay.value.money) <= 0) {
        return showTip(t("请输入充值金额"));
    }
    submitting.value = true;
    __updateRechargeOrder(pay.value).finally(() => {
        submitting.value = false;
    });
};

const __updateRechargeOrder = async (data: object) => {
    uni.showLoading({ title: t("加载中"), mask: true });
    try {
        const result = await updateRechargeOrder(data);
        uni.hideLoading();
        if (!result?.orderId) {
            showTip(t("充值申请失败"));
            return;
        }
        uni.navigateTo({
            url: `/pages/order/pay?orderId=${result.orderId}&type=recharge`
        });
    } catch (error: any) {
        uni.hideLoading();
        showTip(error?.message || t("充值申请失败"));
    }
};

const emit = defineEmits(["backDetail"]);
const backDetail = () => {
    emit("backDetail");
};
</script>
<style lang="scss" scoped>
.recharge-box {
    margin-top: 24rpx;
    border-radius: 28rpx;
    background: #fff;
    box-shadow: 0 6rpx 24rpx var(--fund-tint, rgba(129, 104, 55, 0.1));
    overflow: hidden;

    .recharge-wrap {
        padding: 20rpx;
        display: flex;
        flex-wrap: wrap;
        align-content: flex-start;

        .recharge-item {
            position: relative;
            width: 31.3%;
            box-sizing: border-box;
            border: 2rpx solid var(--fund-ring, rgba(129, 104, 55, 0.34));
            background: var(--fund-tint, rgba(129, 104, 55, 0.1));
            padding: 30rpx 0;
            text-align: center;
            font-size: 28rpx;
            border-radius: 16rpx;
            color: var(--fund-accent, #816837);
            margin: 1%;
            transition: all 0.2s ease;

            &:last-child {
                background: #fff;
                border-style: dashed;

                .recharge-amount {
                    margin: 0 20rpx 4rpx 20rpx;
                }
            }

            &.selected {
                border-color: transparent;
                background: linear-gradient(135deg, var(--fund-start, #D7C8AA) 0%, var(--fund-end, #ACA088) 100%);
                box-shadow: 0 8rpx 20rpx var(--fund-shadow, rgba(129, 104, 55, 0.3));
                color: var(--fund-ink, #1f2329);

                .recharge-give {
                    color: var(--fund-muted, #665226);
                }
            }

            .recharge-amount {
                font-weight: 600;
                font-size: 32rpx;
            }

            .recharge-give {
                font-size: 22rpx;
                font-weight: 300;
                color: var(--fund-muted, #665226);
            }
        }
    }
}

:deep(.uni-easyinput__content-input) {
    height: 40rpx;
}
:deep(.uniui-clear) {
    display: none;
}
:deep(.is-input-border) {
    color: var(--fund-ink, #1f2329) !important;
}
:deep(.is-input-border.is-focused) {
    border-color: var(--fund-ring, rgba(129, 104, 55, 0.34)) !important;
}

.btn-box {
    padding: 25rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    height: 100%;

    .btn {
        width: 48%;
        font-size: 28rpx;
    }
}
</style>
