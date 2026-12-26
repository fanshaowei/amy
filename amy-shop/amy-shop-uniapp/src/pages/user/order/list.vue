<template>
    <tig-layout title="我的订单">
        <view class="order" :style="orderThemeStyle">
            <view class="order-menu">
                <up-tabs
                    v-model:current="currentIndex"
                    line-color="transparent"
                    :list="menuTypeList"
                    :active-style="activeTabStyle"
                    :inactive-style="inactiveTabStyle"
                    :scrollable="true"
                    key-name="value"
                    @change="changeMenu"
                />
            </view>
            <view class="placeholder" />
            <view class="order-list">
                <template v-for="item in orderList" :key="item.orderId">
                    <view class="order-list-item">
                        <view class="order-list-item-header">
                            <text v-if="item.shop" class="special-text">
                                <text class="iconfont icon-dianpu" />
                                {{ item.shop?.shopTitle }}
                                <text class="iconfont icon-xiangyou" />
                            </text>
                            <text v-else class="order-special-text"
                                >{{ $t("订单编号") }}：<text class="special-color">{{ item.orderSn }}</text>
                            </text>
                            <text class="order-status-tag">{{ item.orderStatusName }}</text>
                        </view>
                        <view class="order-list-item-content">
                            <view class="item-content-text">
                                <view> {{ $t("收件人") }}：{{ item.consignee }} </view>
                                <view class="special-color">{{ item.addTime }}</view>
                            </view>
                            <view class="item-content-product">
                                <template v-for="subItem in item.items" :key="subItem.itemId">
                                    <navigator :url="'/pages/user/order/info?id=' + subItem.orderId" hover-class="navigator-hover">
                                        <view class="item-content-product-item">
                                            <view class="item-content-product-img">
                                                <tig-image :src="subItem.picThumb" />
                                                <template v-if="subItem.isGift === 1">
                                                    <view class="gift-text">{{ $t("赠品") }}</view>
                                                </template>
                                            </view>
                                            <view class="item-content-product-info">
                                                <view class="product-item-title">
                                                    {{ subItem.productName }}
                                                </view>

                                                <view class="sku-card" :class="{ nodata: !subItem.skuData || subItem.skuData.length === 0 }">
                                                    <template v-if="subItem.skuData && subItem.skuData.length > 0">
                                                        <view v-for="(skuItem, skuIndex) in subItem.skuData" :key="skuIndex" class="sku-item line1">{{
                                                            skuItem.value
                                                        }}</view>
                                                    </template>
                                                </view>
                                                <template v-if="subItem.extraSkuData && subItem.extraSkuData.length">
                                                    <view class="extraskudata-box">
                                                        <view class="extraskudata">
                                                            <template v-for="attr in subItem.extraSkuData" :key="attr">
                                                                <view class="extraskudata-item">
                                                                    <view class="title">{{ attr.attrName }}</view>
                                                                    <view class="line-box">
                                                                        <view class="line" />
                                                                    </view>
                                                                    <view class="content">
                                                                        <text class="line1 content-text">{{ attr.attrValue }}</text>
                                                                        <format-price :show-text="false" class="price" :price-data="attr.attrPrice" />
                                                                        <view class="num">x{{ subItem.quantity }}</view>
                                                                    </view>
                                                                </view>
                                                            </template>
                                                        </view>
                                                    </view>
                                                </template>
                                                <view class="product-item-price">
                                                    <format-price
                                                        :show-text="false"
                                                        class="product-item-pricenum"
                                                        :decimals-style="{
                                                            fontSize: '25rpx'
                                                        }"
                                                        :currency-style="{
                                                            fontSize: '23rpx'
                                                        }"
                                                        :price-data="subItem.price"
                                                    />
                                                    <view class="product-item-quantity">x {{ subItem.quantity }}</view>
                                                </view>
                                            </view>
                                        </view>
                                        <!-- <template v-if="subItem.extraSkuData && subItem.extraSkuData.length">
                                            <view class="attr-list">
                                                <template v-for="attr in subItem.extraSkuData" :key="attr">
                                                    <view class="attr-item">
                                                        <view class="sub-title">{{ attr.attrName }}</view>
                                                        <view class="item-content">
                                                            <text class="line1 content-text">{{ attr.attrValue }}</text>
                                                            <view class="right">
                                                                <format-price class="price" :priceData="attr.attrPrice"></format-price>
                                                                <view class="num">x{{ subItem.quantity }}</view>
                                                            </view>
                                                        </view>
                                                    </view>
                                                </template>
                                            </view>
                                        </template> -->
                                    </navigator>
                                </template>
                            </view>

                            <view class="item-content-pay">
                                <view class="item-content-pay-box">
                                    <view class="pay-item pay-type">
                                        {{ item.payTypeId === 1 ? $t("在线支付") : item.payTypeId === 2 ? $t("货到付款") : t("线下支付") }}</view
                                    >
                                    <view class="pay-item total-money"
                                        >{{ $t("总额") }}：<format-price :show-text="false" :is-bottom="false" :price-data="item.totalAmount"
                                    /></view>
                                    <view v-if="item.orderStatus === 0 && Number(item.unpaidAmount) > 0" class="pay-item">
                                        {{ $t("应付") }}：<format-price :show-text="false" :is-bottom="false" :price-data="item.unpaidAmount" />
                                    </view>
                                </view>
                            </view>
                        </view>
                        <view class="order-list-item-btn">
                            <view class="autodeliverydays">
                                <template v-if="item.autoDeliveryDays">
                                    <view class="autodeliverydays-text line1">订单将在{{ item.autoDeliveryDays }}天后自动收货</view>
                                </template>
                            </view>
                            <view class="item-btn-box">
                                <view class="ol-btn ol-btn-ghost btn-margin" @click="handleOrederDetail(item.orderId)">{{ $t("订单详情") }}</view>
                                <view
                                    v-if="item.availableActions.toPay"
                                    class="ol-btn ol-btn-primary btn-margin"
                                    @click="handlePay(item.orderId)"
                                >
                                    {{ $t("去付款") }}
                                </view>
                                <view
                                    v-if="item.availableActions.cancelOrder"
                                    class="ol-btn ol-btn-ghost btn-margin"
                                    @click="handleCancelOrder(item.orderId)"
                                >
                                    {{ $t("取消订单") }}
                                </view>
                                <view
                                    v-if="item.availableActions.delOrder"
                                    class="ol-btn ol-btn-ghost btn-margin"
                                    @click="handleDelOrder(item.orderId)"
                                >
                                    {{ $t("删除订单") }}
                                </view>
                                <view
                                    v-if="item.availableActions.rebuy"
                                    class="ol-btn ol-btn-primary btn-margin"
                                    @click="handleBuyAgain(item.orderId)"
                                >
                                    {{ $t("再次购买") }}
                                </view>
                                <view
                                    v-if="item.availableActions.toComment"
                                    class="ol-btn ol-btn-primary btn-margin"
                                    @click="handleEvaluate(item.orderId)"
                                >
                                    {{ $t("去评价") }}
                                </view>
                                <view
                                    v-if="item.availableActions.confirmReceipt"
                                    class="ol-btn ol-btn-primary btn-margin"
                                    @click="handleConfirmReceipt(item.orderId)"
                                >
                                    {{ $t("确认收货") }}
                                </view>
                            </view>
                        </view>
                    </view>
                </template>
            </view>
            <loading-box v-model="isLoadMore" :page="filterParams.page" :length="orderList.length" />
            <emptyBox v-if="!isLoading && total === 0" mode="list" background="transparent" :text="$t('暂无订单')" />
        </view>
        <tig-loadingpage v-model="isLoading" />
    </tig-layout>
</template>

<script setup lang="ts">
import emptyBox from "@/components/empty-box/empty-box.vue";
import { reactive, ref, computed } from "vue";
import { getOrderList, cancelOrder, delOrder, orderBuyAgain, confirmReceipt } from "@/api/user/order";
import type { OrderListFilterParams, OrderListFilterResult } from "@/types/user/order";
import { onLoad } from "@dcloudio/uni-app";
import { redirect } from "@/utils";
import { useList } from "@/hooks";
import { useI18n } from "vue-i18n";
import { useThemeStore } from "@/store/theme";
import { buildThemeSurfaceStyle, colorToRgba } from "@/utils/themeColor";

const { t } = useI18n();

const themeStore = useThemeStore();

// 我的订单配色取后台主题风格配置：顶部标签栏用主题渐变，白卡内状态/价格/按钮用主题强调色
const orderThemeStyle = computed(() => buildThemeSurfaceStyle(themeStore.themeStyle, "ol"));

// 标签栏在主题色块上，文字用主文字前景色（--main-text，暖金主题为深墨、深色主题为白）
const tabInkColor = computed(() => {
    const theme = (themeStore.themeStyle || {}) as Record<string, string>;
    return theme["--main-text"] || "#1f2329";
});

// 标签栏在主题渐变上：选中项做成白色半透明胶囊（浅底固定墨字，深色主题下同样清晰），未选中用主文字前景色半透明
const activeTabStyle = computed(() => ({
    padding: "10rpx 14rpx",
    color: "#1f2329",
    fontSize: "26rpx",
    fontWeight: "600",
    backgroundColor: "rgba(255, 255, 255, 0.86)",
    borderRadius: "999rpx"
}));

const inactiveTabStyle = computed(() => ({
    padding: "10rpx 14rpx",
    color: colorToRgba(tabInkColor.value, 0.78) || tabInkColor.value,
    fontSize: "26rpx",
    fontWeight: "400"
}));

interface MenuType {
    type: string;
    value: string;
    badge: AnyObject;
}
const menuTypeList = reactive<MenuType[]>([
    { type: "all", value: t("全部订单"), badge: { value: 0 } },
    { type: "awaitPay", value: t("待支付"), badge: { value: 0 } },
    { type: "awaitShipping", value: t("待发货"), badge: { value: 0 } },
    { type: "awaitReceived", value: t("待收货"), badge: { value: 0 } },
    { type: "awaitComment", value: t("待评价"), badge: { value: 0 } }
]);
const currentType = ref<string>("all");
const filterParams = reactive<OrderListFilterParams>({
    page: 1,
    size: 10,
    orderStatus: -1,
    commentStatus: -1
});

const currentIndex = ref(0);
const changeMenu = (data: any) => {
    if (currentType.value === data.type) return;
    currentType.value = data.type;
    filterParams.page = 1;
    orderList.value = [];
    if (data.type === "awaitComment") {
        filterParams.commentStatus = 0;
        filterParams.orderStatus = -1;
    } else {
        filterParams.orderStatus = formatOrderStatus(data.type);
        filterParams.commentStatus = -1;
    }
    getList();
};

const {
    getList,
    data: orderList,
    isLoadMore,
    isLoading,
    total
} = useList<OrderListFilterResult>(getOrderList, {
    params: filterParams,
    path: {
        dataKey: "records"
    }
});

const handleCancelOrder = async (id: number) => {
    uni.showModal({
        title: t("提示"),
        content: t("确认要取消该订单吗？"),
        success: async (res) => {
            if (res.confirm) {
                try {
                    await cancelOrder({ id });
                    filterParams.page = 1;
                    orderList.value = [];
                    getList();
                } catch (error: any) {
                    uni.showToast({
                        title: error.message,
                        icon: "none"
                    });
                }
            }
        }
    });
};

const handleDelOrder = async (id: number) => {
    uni.showModal({
        title: t("提示"),
        content: t("确认要删除该订单吗？"),
        success: async (res) => {
            if (res.confirm) {
                try {
                    await delOrder({ id });
                    filterParams.page = 1;
                    orderList.value = [];
                    getList();
                } catch (error: any) {
                    uni.showToast({
                        title: error.message,
                        icon: "none"
                    });
                }
            }
        }
    });
};

const handleBuyAgain = async (id: number) => {
    try {
        const result: any = await orderBuyAgain({ id });
        const warnings = Array.isArray(result?.warnings) ? result.warnings : [];
        redirect({ url: "/pages/cart/index" });
        // 部分商品已下架/库存不足时仍加入其余商品，跳到购物车后提示失败项
        if (warnings.length) {
            setTimeout(() => {
                uni.showToast({
                    title: warnings[0],
                    icon: "none",
                    duration: 2600
                });
            }, 300);
        }
    } catch (error: any) {
        uni.showToast({
            title: error.message || "再次购买失败",
            icon: "none"
        });
    }
};

const handlePay = (id: number) => {
    uni.navigateTo({
        url: `/pages/order/pay?orderId=${id}`
    });
};

const handleOrederDetail = (id: number) => {
    uni.navigateTo({
        url: `/pages/user/order/info?id=${id}`
    });
};
const handleEvaluate = (id: number) => {
    uni.navigateTo({
        url: `/pages/user/comment/info?id=${id}`
    });
};
const handleConfirmReceipt = (id: number) => {
    uni.showModal({
        title: t("提示"),
        content: t("确认收货吗？"),
        success: async (res) => {
            if (res.confirm) {
                try {
                    await confirmReceipt({ id });
                    uni.redirectTo({
                        url: "/pages/user/order/list?type=awaitComment"
                    });
                } catch (error: any) {
                    uni.showToast({
                        title: error.message,
                        icon: "none"
                    });
                }
            }
        }
    });
};

const formatOrderStatus = (status: string) => {
    switch (status) {
        case "all":
            return -1;
        case "awaitPay":
            return 0;
        case "awaitShipping":
            return 1;
        case "awaitReceived":
            return 2;
        default:
            return -1;
    }
};

onLoad((options) => {
    if (options && options.type) {
        currentIndex.value = menuTypeList.findIndex((item) => item.type === options.type);

        if (options.type === "awaitComment") {
            filterParams.commentStatus = 0;
        } else {
            filterParams.orderStatus = formatOrderStatus(options.type);
        }
        currentType.value = options.type;
    }
    getList();
});
</script>

<style lang="scss" scoped>
.extraskudata-box {
    display: flex;
    .extraskudata {
        background-color: var(--ol-tint, rgba(129, 104, 55, 0.1));
        padding: 10rpx 15rpx;
        border-radius: 10rpx;
        margin-top: 5rpx;
        color: rgba(31, 35, 41, 0.56);
        display: flex;
        flex-direction: column;
        .extraskudata-item {
            overflow: hidden;
            font-size: 22rpx;
            display: flex;
            line-height: 40rpx;
            .content {
                flex: 1;
                display: flex;
                align-items: center;
                overflow: hidden;
                .price {
                    color: #1f2329;
                    padding-left: 10rpx;
                }
                .content-text {
                    flex: 1;
                }
                .num {
                    padding-left: 10rpx;
                }
            }

            .line-box {
                width: 25rpx;
                position: relative;
                .line {
                    width: 1rpx;
                    height: 15rpx;
                    background-color: var(--ol-tint-strong, rgba(129, 104, 55, 0.22));
                    position: absolute;
                    top: 50%;
                    left: 50%;
                    transform: translate(-50%, -50%);
                }
            }
        }
    }
}

.attr-list {
    padding-bottom: 10rpx;
    .attr-item {
        display: flex;
        justify-content: space-between;
        align-items: center;
        height: 45rpx;
        line-height: 45rpx;
        .sub-title {
            padding-right: 30rpx;
        }
        .item-content {
            flex: 1;
            display: flex;
            align-items: center;
            justify-content: flex-end;
            overflow: hidden;

            .content-text {
                flex: 1;
                text-align: end;
            }
            .right {
                display: flex;
                padding-left: 10rpx;
                color: #242424;
                .num {
                    padding-left: 10rpx;
                }
            }
        }
    }
}

.placeholder {
    height: 88rpx;
}

.badgecolor {
    :deep(.u-badge--error) {
        background-color: var(--general);
    }
}

.order-menu {
    margin-bottom: 30rpx;
    position: fixed;
    width: 100%;
    z-index: 88;

    .order-menu-item {
        flex: 1;
        display: flex;
        align-items: center;
        justify-content: center;
        height: 88rpx;
        position: relative;

        .order-menu-item-text {
            padding: 0 10rpx 0 0;
        }
        &.active {
            color: #333;
            font-weight: bold;

            &:after {
                content: "";
                position: absolute;
                bottom: 0;
                height: 5rpx;
                width: 60rpx;
                background-color: var(--general);
                border-radius: 10rpx;
            }
        }
    }
}

.order-list {
    padding: 10rpx 20rpx;

    .order-list-item {
        background-color: #fff;
        border-radius: 10rpx;
        margin-bottom: 20rpx;
        padding: 20rpx;
        font-size: 24rpx;

        &:last-child {
            margin-bottom: 0;
        }

        .order-list-item-header {
            display: flex;
            justify-content: space-between;
            align-items: center;
            padding-bottom: 20rpx;
            .special-text {
                font-size: 26rpx;
                font-weight: bold;
            }
            .order-special-text {
                font-size: 26rpx;
            }
            .special-color {
                color: #999;
                font-weight: normal;
            }
        }

        .order-list-item-content {
            .item-content-text {
                display: flex;
                justify-content: space-between;
                align-items: center;
                padding-bottom: 10rpx;

                .special-color {
                    color: #999;
                }
            }

            .item-content-product-item {
                padding-bottom: 15rpx;
                display: flex;
                &:first-child {
                    padding-top: 15rpx;
                }

                .item-content-product-img {
                    width: 140rpx;
                    height: 140rpx;
                    // border-radius: 10rpx;
                    overflow: hidden;
                    position: relative;

                    .gift-text {
                        position: absolute;
                        top: 0;
                        left: 0;
                        font-size: 23rpx;
                        padding: 3rpx 8rpx;
                        background-color: var(--main-bg);
                        color: var(--main-text);
                        border-radius: 0 var(--tag-round-border-radius, 999px) var(--tag-round-border-radius, 999px) 0;
                    }
                }
                .item-content-product-info {
                    flex: 1;
                    padding-left: 25rpx;
                    overflow: hidden;

                    .product-item-title {
                        font-weight: bold;
                        overflow: hidden;
                        white-space: nowrap;
                        text-overflow: ellipsis;
                        padding-bottom: 10rpx;
                    }

                    .product-item-price {
                        display: flex;
                        padding-top: 5rpx;
                        .product-item-pricenum {
                            font-size: 30rpx;
                        }

                        .product-item-quantity {
                            font-size: 28rpx;
                            color: #999;
                            padding-left: 15rpx;
                        }
                    }
                }
            }

            .item-content-pay {
                display: flex;
                justify-content: flex-end;

                .item-content-pay-box {
                    display: flex;
                    .pay-item {
                        padding: 0 10rpx;

                        &.pay-type {
                            color: #999;
                        }

                        &.total-money {
                            .price-content {
                                color: var(--general);
                            }
                        }
                    }
                }
            }
        }

        .order-list-item-btn {
            display: flex;
            justify-content: flex-end;
            padding-top: 25rpx;

            .autodeliverydays {
                flex: 1;
                display: flex;
                align-items: center;
                overflow: hidden;

                .autodeliverydays-text {
                    width: 100%;
                    color: var(--main-bg);
                }
            }

            .item-btn-box {
                display: flex;

                .btn-margin {
                    margin-right: 10rpx;

                    &:last-child {
                        margin-right: 0;
                    }
                }
            }
        }
    }
}

/* ===== 视觉统一：主题底色 + 主题渐变标签栏 + 白色圆角卡 + 主题强调（与购物车/订单详情页一致） ===== */
.order {
    min-height: 100vh;
    background: var(--vice-bg, #f6f4f1);
}

.order-menu {
    margin-bottom: 0;
    padding: 12rpx 10rpx;
    background: linear-gradient(135deg, var(--ol-start, #d7c8aa) 0%, var(--ol-end, #aca088) 100%);
    box-shadow: 0 8rpx 24rpx var(--ol-shadow, rgba(129, 104, 55, 0.24));
    overflow: hidden;
    position: relative;

    &::after {
        content: "";
        position: absolute;
        right: -70rpx;
        top: -100rpx;
        width: 220rpx;
        height: 220rpx;
        border-radius: 50%;
        background: rgba(255, 255, 255, 0.16);
        pointer-events: none;
        z-index: 0;
    }

    :deep(.u-tabs) {
        position: relative;
        z-index: 1;
        background: transparent;
    }

    :deep(.u-tabs__wrapper__nav__item) {
        padding: 0 4rpx;
    }
}

.placeholder {
    height: 0;
}

.order-list {
    padding: 24rpx 24rpx 8rpx;

    .order-list-item {
        background-color: #fff;
        border-radius: 28rpx;
        margin-bottom: 24rpx;
        padding: 24rpx;
        box-shadow: 0 8rpx 24rpx var(--ol-tint, rgba(129, 104, 55, 0.1));
        font-size: 26rpx;
        color: #5a6069;

        &:last-child {
            margin-bottom: 8rpx;
        }

        .order-list-item-header {
            padding-bottom: 20rpx;
            border-bottom: 1rpx solid var(--ol-tint, rgba(129, 104, 55, 0.1));

            .special-text {
                font-size: 27rpx;
                font-weight: 600;
                color: #1f2329;

                .iconfont {
                    color: var(--ol-accent, #816837);
                    font-size: 24rpx;
                }

                .icon-xiangyou {
                    margin-left: 6rpx;
                    color: #a0a4ac;
                    font-size: 20rpx;
                }
            }

            .special-color {
                color: #5a6069;
                font-weight: 500;
            }

            .order-status-tag {
                flex-shrink: 0;
                margin-left: 16rpx;
                padding: 6rpx 20rpx;
                border-radius: 999rpx;
                background: var(--ol-tint, rgba(129, 104, 55, 0.1));
                border: 1rpx solid var(--ol-tint-strong, rgba(129, 104, 55, 0.18));
                color: var(--ol-accent, #816837);
                font-size: 23rpx;
                font-weight: 600;
                line-height: 1.4;
            }
        }

        .order-list-item-content {
            padding-top: 16rpx;

            .item-content-text {
                padding-bottom: 8rpx;
                font-size: 24rpx;
                color: #8a8f99;

                & > view:first-child {
                    color: #5a6069;
                    overflow: hidden;
                    white-space: nowrap;
                    text-overflow: ellipsis;
                    margin-right: 16rpx;
                }

                .special-color {
                    flex-shrink: 0;
                    color: #a0a4ac;
                }
            }

            .item-content-product-item {
                padding-bottom: 20rpx;
                align-items: flex-start;

                &:first-child {
                    padding-top: 10rpx;
                }

                .item-content-product-img {
                    width: 150rpx;
                    height: 150rpx;
                    border-radius: 20rpx;
                    background: var(--ol-tint, #f4f5f7);

                    .gift-text {
                        font-size: 20rpx;
                        padding: 4rpx 12rpx;
                    }
                }

                .item-content-product-info {
                    padding-left: 22rpx;
                    flex: 1;
                    min-width: 0;
                    display: flex;
                    flex-direction: column;
                    min-height: 150rpx;
                    box-sizing: border-box;

                    .product-item-title {
                        font-size: 28rpx;
                        font-weight: 600;
                        color: #1f2329;
                        padding-bottom: 8rpx;
                    }

                    .sku-card {
                        align-self: flex-start;
                        max-width: 100%;
                        background-color: var(--ol-tint, rgba(129, 104, 55, 0.1));
                        color: var(--ol-accent, #816837);
                        border-radius: 8rpx;
                        font-size: 22rpx;
                        padding: 6rpx 14rpx;

                        &.nodata {
                            display: none;
                        }
                    }

                    .extraskudata {
                        background-color: var(--ol-tint, rgba(129, 104, 55, 0.1));
                        border-radius: 10rpx;
                        font-size: 22rpx;
                    }

                    .product-item-price {
                        margin-top: auto;
                        padding-top: 10rpx;
                        align-items: baseline;

                        .product-item-pricenum {
                            font-size: 30rpx;
                            font-weight: 700;
                            color: var(--ol-accent, #816837);
                        }

                        .product-item-quantity {
                            font-size: 24rpx;
                            color: #a0a4ac;
                        }
                    }
                }
            }

            .item-content-pay {
                padding-top: 14rpx;
                border-top: 1rpx solid var(--ol-tint, rgba(129, 104, 55, 0.1));

                .item-content-pay-box {
                    align-items: center;

                    .pay-item {
                        padding: 0 8rpx;
                        font-size: 24rpx;

                        &.pay-type {
                            margin-right: 6rpx;
                            padding: 2rpx 14rpx;
                            border-radius: 999rpx;
                            background: var(--ol-tint, rgba(129, 104, 55, 0.1));
                            color: var(--ol-accent, #816837);
                            font-size: 22rpx;
                            line-height: 1.6;
                        }

                        &.total-money {
                            color: #5a6069;
                            font-weight: 500;

                            :deep(.price-content) {
                                color: var(--ol-accent, #816837);
                                font-size: 28rpx;
                                font-weight: 700;
                            }
                        }

                        &:last-child {
                            padding-right: 0;
                        }
                    }
                }
            }
        }

        .order-list-item-btn {
            padding-top: 20rpx;
            margin-top: 4rpx;
            border-top: 1rpx solid var(--ol-tint, rgba(129, 104, 55, 0.1));
            align-items: center;

            .autodeliverydays .autodeliverydays-text {
                display: inline-block;
                width: auto;
                max-width: 100%;
                padding: 4rpx 16rpx;
                border-radius: 999rpx;
                background: var(--ol-tint, rgba(129, 104, 55, 0.1));
                color: var(--ol-accent, #816837);
                font-size: 22rpx;
                box-sizing: border-box;
            }

            .item-btn-box {
                flex-wrap: wrap;
                justify-content: flex-end;
            }
        }
    }
}

/* 订单操作按钮：主操作浅主体渐变 + 前景字，次操作白底主题描边（与订单详情页一致） */
.ol-btn {
    height: 64rpx;
    padding: 0 26rpx;
    border-radius: 999rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 25rpx;
    font-weight: 500;
    box-sizing: border-box;
    transition: opacity 0.15s ease;

    &:active {
        opacity: 0.78;
    }

    &-primary {
        color: var(--ol-ink, #1f2329);
        background: linear-gradient(135deg, var(--ol-start, #d7c8aa) 0%, var(--ol-end, #aca088) 100%);
        box-shadow: 0 8rpx 18rpx var(--ol-shadow, rgba(129, 104, 55, 0.24));
    }

    &-ghost {
        color: var(--ol-accent, #816837);
        background: #fff;
        border: 2rpx solid var(--ol-tint-strong, rgba(129, 104, 55, 0.24));
    }
}

.btn-margin {
    margin: 0 0 8rpx 12rpx;
    border-radius: 999rpx;

    &:last-child {
        margin-right: 0;
    }
}
</style>
