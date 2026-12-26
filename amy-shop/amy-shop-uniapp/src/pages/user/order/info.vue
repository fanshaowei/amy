<template>
    <tig-layout title="我的订单">
        <view class="order-info" :style="orderThemeStyle">
            <template v-if="Object.keys(orderInfo).length">
                <view class="order-info-steps">
                    <uni-steps :active-color="accentColor" :options="stepStatus.options" :active="stepStatus.active" />
                </view>

                <view class="order-info-content">
                    <view class="order-card card-space">
                        <view class="order-card-head">
                            <view class="order-sn-box">
                                <text class="order-sn-label">{{ $t("订单编号") }}</text>
                                <text class="order-sn">{{ orderInfo.orderSn }}</text>
                            </view>
                            <view class="order-status-tag">{{ orderInfo.orderStatusName }}</view>
                        </view>
                        <view class="order-card-meta">
                            <view class="order-meta-row">
                                <text class="order-meta-label">{{ $t("下单时间") }}</text>
                                <text class="order-meta-value">{{ orderInfo.addTime }}</text>
                            </view>
                        </view>
                        <view v-if="orderInfo.autoDeliveryDays" class="order-tip">订单将在{{ orderInfo.autoDeliveryDays }}天后自动收货</view>
                        <view v-else class="order-tip">{{ oStatusInfo[orderInfo.orderStatus] || "" }}</view>
                    </view>
                    <template v-if="orderInfo.orderId && (orderInfo.orderStatus === 2 || orderInfo.orderStatus === 5)">
                        <view class="expressage-card card-space">
                            <view class="card-title">
                                <view class="card-bar" />
                                <text>{{ $t("物流信息") }}</text>
                            </view>

                            <view class="expressage-box">
                                <view class="expressage-info">
                                    <view class="expressage-name">{{ orderInfo.logisticsName }}</view>
                                    <view class="expressage-no">{{ orderInfo.trackingNo }}</view>
                                </view>
                                <view class="copy-btn" @click="handleCopy(orderInfo.trackingNo)">{{ $t("复制") }}</view>
                            </view>
                            <template v-if="shippingInfo.length > 0">
                                <view class="shippingInfo-box">
                                    <view class="shippingInfo-box-content" :class="{ dim: !showMore, 'more-height': showMore }">
                                        <up-steps :current="0" dot :active-color="accentColor" direction="column">
                                            <up-steps-item
                                                v-for="(item, index) in shippingInfo"
                                                :key="index"
                                                :title="item.acceptStation"
                                                :desc="item.acceptTime"
                                            />
                                        </up-steps>
                                    </view>
                                    <view class="shippingInfo-btn" @click="showMore = !showMore"
                                        >{{ showMore ? $t("收起") : $t("展开")
                                        }}<uni-icons class="btn-icon" :class="{ rotate: showMore }" type="down" size="18" color="#999"
                                    /></view>
                                </view>
                            </template>
                            <template v-else>
                                <view class="emptyText">
                                    {{ emptyText }}
                                </view>
                            </template>
                        </view>
                    </template>

                    <view class="pay-card card-space">
                        <view class="card-title">
                            <view class="card-bar" />
                            <text>{{ $t("收货信息") }}</text>
                        </view>
                        <view class="pay-card-item address-item">
                            <text class="pay-value address-text">{{ orderInfo.userAddress + " " + orderInfo.consignee + " " + orderInfo.mobile }}</text>
                        </view>
                        <template v-if="orderInfo.shippingTypeName">
                            <view class="pay-card-item">
                                <text class="order-item-label">{{ $t("配送方式") }}</text>
                                <text class="pay-value">{{ orderInfo.shippingTypeName }}</text>
                            </view>
                        </template>
                        <view class="pay-card-item">
                            <text class="order-item-label">{{ $t("支付方式") }}</text>
                            <text class="pay-value">{{ orderInfo.payTypeId === 1 ? $t("在线支付") : orderInfo.payTypeId === 2 ? $t("货到付款") : $t("线下支付") }}</text>
                        </view>
                        <template v-if="showService">
                            <view class="pay-card-item im-btn">
                                <service
                                    :phone="orderInfo.shop && orderInfo.shop.kefuPhone ? orderInfo.shop.kefuPhone : ''"
                                    :order-id="orderInfo.orderId"
                                    :shop-id="orderInfo.shopId"
                                >
                                    <view class="mini-btn">{{ $t("联系客服") }}</view>
                                </service>
                            </view>
                        </template>
                    </view>

                    <view class="product-card card-space">
                        <view class="card-title">
                            <view class="card-bar" />
                            <text>{{ $t("商品信息") }}</text>
                        </view>
                        <template v-for="item in orderInfo.items" :key="item.productId">
                            <view class="item-box">
                                <view v-if="orderInfo.shop" class="shop-info">
                                    <text class="text">
                                        {{ orderInfo.shop?.shopTitle }}
                                    </text>
                                    <text class="iconfont icon-xiangyou" />
                                </view>
                                <view class="product-card-item">
                                    <view class="product-card-item-left" @click="handleLink(item.productId)">
                                        <view class="left-img">
                                            <tig-image :src="item.picThumb" />
                                            <template v-if="item.isGift === 1">
                                                <view class="gift-text">{{ $t("赠品") }}</view>
                                            </template>
                                        </view>
                                    </view>
                                    <view class="product-card-item-right" @click="handleLink(item.productId)">
                                        <view class="right-title line2">
                                            <text>{{ item.productName }}</text>
                                        </view>
                                        <view class="sku-card" :class="{ nodata: !item.skuData || item.skuData.length === 0 }">
                                            <template v-if="item.skuData && item.skuData.length > 0">
                                                <template v-for="(skuItem, skuIndex) in item.skuData" :key="skuIndex">
                                                    <view class="sku-item line1">{{ skuItem.value }}</view>
                                                </template>
                                            </template>
                                        </view>
                                        <template v-if="item.extraSkuData && item.extraSkuData.length">
                                            <view class="extraskudata-box">
                                                <view class="extraskudata">
                                                    <template v-for="attr in item.extraSkuData" :key="attr">
                                                        <view class="extraskudata-item">
                                                            <view class="title">{{ attr.attrName }}</view>
                                                            <view class="line-box">
                                                                <view class="line" />
                                                            </view>
                                                            <view class="content">
                                                                <text class="line1 content-text">{{ attr.attrValue }}</text>
                                                                <format-price :show-text="false" class="price" :price-data="attr.attrPrice" />
                                                                <view class="num">x{{ item.quantity }}</view>
                                                            </view>
                                                        </view>
                                                    </template>
                                                </view>
                                            </view>
                                        </template>
                                        <view class="right-price">
                                            <format-price
                                                :show-text="false"
                                                class="right-price-pricenum"
                                                :decimals-style="{
                                                    fontSize: '23rpx',
                                                    fontWeight: 'bold'
                                                }"
                                                :currency-style="{
                                                    fontSize: '21rpx',
                                                    fontWeight: 'bold'
                                                }"
                                                :price-data="item.price"
                                            />
                                            <view class="right-price-quantity">x {{ item.quantity }}</view>
                                        </view>
                                    </view>
                                    <template v-if="orderInfo.payStatus === 2 && item.isGift === 0">
                                        <view class="item-btn">
                                            <template v-if="item.aftersalesItem">
                                                <view class="mini-btn" @click="handleAfterSaleDetail(item.aftersalesItem.aftersaleId)">
                                                    {{ $t("售后详情") }}
                                                </view>
                                            </template>
                                            <template v-else-if="actions.toAftersales">
                                                <view class="mini-btn" @click="handleAfterSale(item.itemId)">
                                                    {{ $t("申请售后") }}
                                                </view>
                                            </template>
                                        </view>
                                    </template>
                                </view>
                                <template v-if="orderInfo.orderType === 8 && item.eCard && item.eCard.length > 0">
                                    <view class="virtualsample-box">
                                        <template v-for="subItem in item.eCard" :key="subItem">
                                            <view>
                                                <view class="virtualsample-item">
                                                    <view class="virtualsample-item-con">
                                                        <view class="label">{{ $t("卡号") }}：</view>
                                                        <view class="value"> {{ subItem.cardNumber }}</view>
                                                    </view>
                                                    <view class="virtualsample-item-con">
                                                        <view class="label">{{ $t("卡密") }}：</view>
                                                        <view class="value"> {{ subItem.cardPwd }}</view>
                                                    </view>
                                                </view>
                                                <view class="virtualsample-btn">
                                                    <view
                                                        class="mini-btn"
                                                        @click="handleCopy(`卡号：${subItem.cardNumber}  卡密：${subItem.cardPwd}`)"
                                                    >
                                                        {{ $t("复制") }}
                                                    </view>
                                                </view>
                                            </view>
                                        </template>
                                    </view>
                                </template>
                            </view>
                        </template>
                    </view>

                    <template v-if="orderInfo.orderType === 6 && safeItems[0] && safeItems[0].virtualSample">
                        <view class="virtualsample card-space">
                            <view class="virtualsample-label">{{ $t("虚拟内容") }}：</view>
                            <view class="virtualsample-value">
                                <rich-text class="desc-text-item" :nodes="safeItems[0].virtualSample" />
                            </view>
                        </view>
                    </template>

                    <view class="money-card card-space">
                        <view class="money-card-item">
                            <text class="order-item-label">{{ $t("商品总价") }}：</text>
                            <format-price :show-text="false" :is-bottom="false" :price-data="orderInfo.productAmount" />
                        </view>
                        <view v-if="orderInfo.serviceFee && orderInfo.serviceFee > 0" class="money-card-item">
                            <text class="order-item-label">{{ $t("附加费用") }}：</text>
                            <format-price :show-text="false" :is-bottom="false" :price-data="orderInfo.serviceFee" />
                        </view>
                        <view v-if="orderInfo.shippingFee && orderInfo.shippingFee > 0" class="money-card-item">
                            <text class="order-item-label">{{ $t("运费") }}：</text>
                            <format-price :show-text="false" :is-bottom="false" :price-data="orderInfo.shippingFee" />
                        </view>
                        <view v-if="orderInfo.balance && orderInfo.balance > 0" class="money-card-item">
                            <text class="order-item-label">{{ $t("使用余额") }}：</text>
                            <format-price :show-text="false" :is-bottom="false" :price-data="orderInfo.balance" />
                        </view>
                        <view v-if="orderInfo.pointsAmount && orderInfo.pointsAmount > 0" class="money-card-item">
                            <text class="order-item-label">{{ $t(`使用${configStore.integralName}`) }}：</text>
                            <format-price :show-text="false" :is-bottom="false" :price-data="orderInfo.pointsAmount" />
                        </view>
                        <view v-if="orderInfo.couponAmount && orderInfo.couponAmount > 0" class="money-card-item">
                            <text class="order-item-label">{{ $t("优惠券") }}：</text>
                            <format-price :show-text="false" :is-bottom="false" :price-data="orderInfo.couponAmount" />
                        </view>
                        <view v-if="orderInfo.discountAmount && orderInfo.discountAmount > 0" class="money-card-item">
                            <text class="order-item-label">{{ $t("其他优惠") }}：</text>
                            <format-price :show-text="false" :is-bottom="false" :price-data="orderInfo.discountAmount" />
                        </view>
                        <view v-if="orderInfo.unpaidAmount && orderInfo.unpaidAmount > 0" class="money-card-item">
                            <text class="order-item-label">{{ $t("待支付金额") }}：</text>
                            <format-price :show-text="false" :is-bottom="false" :price-data="orderInfo.unpaidAmount" />
                        </view>
                        <view v-if="orderInfo.payStatus == 2" class="money-card-item">
                            <text class="order-item-label">{{ $t("实付款") }}：</text>
                            <view class="order-item-price">
                                <format-price :show-text="false" :is-bottom="false" :price-data="orderInfo.totalAmount" />
                            </view>
                        </view>
                    </view>
                </view>

                <template
                    v-if="
                        actions.cancelOrder ||
                        actions.toPay ||
                        actions.confirmReceipt ||
                        actions.toAftersales
                    "
                >
                    <tig-fixed-placeholder height="100rpx" background-color="#fff">
                        <view class="order-info-btn">
                            <view class="order-info-btn-box">
                                <view
                                    v-if="actions.cancelOrder"
                                    class="od-btn od-btn-ghost"
                                    @click="handleCancelOrder(orderInfo.orderId)"
                                >
                                    {{ $t("取消订单") }}
                                </view>
                                <view v-if="actions.toPay" class="od-btn od-btn-primary" @click="handlePay(orderInfo.orderId)">
                                    {{ $t("去付款") }}
                                </view>
                                <view
                                    v-if="actions.confirmReceipt"
                                    class="od-btn od-btn-primary"
                                    @click="handleConfirmReceipt(orderInfo.orderId)"
                                >
                                    {{ $t("确认已收货") }}
                                </view>
                                <view v-if="actions.toAftersales" class="od-btn od-btn-ghost" @click="handleAfterSale(null)">
                                    {{ $t("整单售后") }}
                                </view>
                            </view>
                        </view>
                    </tig-fixed-placeholder>
                </template>
            </template>
            <view v-else-if="loadFailed" class="order-info-empty">
                <text class="empty-text">{{ loadFailedMsg }}</text>
                <view class="empty-btn" @click="reloadOrder">{{ $t("重新加载") }}</view>
            </view>
        </view>
    </tig-layout>
</template>

<script setup lang="ts">
import service from "@/components/service/index.vue";
import { onLoad } from "@dcloudio/uni-app";
import { getOrder, cancelOrder, confirmReceipt, getShippingInfo } from "@/api/user/order";
import type { OrderInfoResponseItem, ShippingInfoTrace } from "@/types/user/order";
import { ref, computed } from "vue";
import { useI18n } from "vue-i18n";
import { useUserStore } from "@/store/user";
import { useConfigStore } from "@/store/config";
import { useThemeStore } from "@/store/theme";
import { copy } from "@/utils";
import { buildThemeSurfaceStyle } from "@/utils/themeColor";

const configStore = useConfigStore();

const userStore = useUserStore();

const themeStore = useThemeStore();

// 订单详情配色取后台主题风格配置：概览卡用主题渐变，强调色用于步骤条/金额/选中态
const orderThemeStyle = computed(() => buildThemeSurfaceStyle(themeStore.themeStyle, "od"));

const accentColor = computed(() => {
    const theme = (themeStore.themeStyle || {}) as Record<string, string>;
    return theme["--price"] || theme["--icon"] || theme["--vice-text"] || "#816837";
});

const { t } = useI18n();

interface IoStatusInfo {
    [key: number]: string;
}

const oStatusInfo = ref<IoStatusInfo>({
    0: t("您的订单已提交成功，请尽快完成付款哦！"),
    1: t("感谢您在本店的购物，您的订单已提交成功，我们会尽快为您发货！"),
    2: t("您的订单已经发货，请注意查收，祝您购物愉快！"),
    3: t('您的订单已被取消，您可以通过"再次购买"，重新购买订单中的商品。'),
    4: t('您的订单被认定为无效订单，订单已被关闭。您可以通过"再次购买"，重新购买订单中的商品。给您造成的不便请多多谅解！'),
    5: t("您的订单已经确认收货，感谢您在本店购物，祝您生活愉快！")
});

const orderInfo = ref<OrderInfoResponseItem>({} as OrderInfoResponseItem);
const showMore = ref(false);
const loadFailed = ref(false);
const loadFailedMsg = ref("");

/**
 * 后端详情视图契约兜底：保证 stepStatus / items / availableActions 一定是合法结构。
 * 任一项缺失都会导致模板读取 undefined.xxx 抛错，整页渲染中断成空白页。
 */
const normalizeOrderInfo = (raw: any): OrderInfoResponseItem => {
    const data = raw && typeof raw === "object" ? raw : {};
    const steps = data.stepStatus && Array.isArray(data.stepStatus.steps) ? data.stepStatus.steps : [];
    const actions = data.availableActions && typeof data.availableActions === "object" ? data.availableActions : {};
    const items = Array.isArray(data.items) ? data.items : [];
    return {
        ...data,
        stepStatus: {
            current: typeof data.stepStatus?.current === "number" ? data.stepStatus.current : 0,
            status: data.stepStatus?.status || "process",
            steps
        },
        availableActions: {
            cancelOrder: !!actions.cancelOrder,
            toPay: !!actions.toPay,
            confirmReceipt: !!actions.confirmReceipt,
            toAftersales: !!actions.toAftersales
        },
        items: items.map((item: any) => ({
            ...item,
            skuData: Array.isArray(item?.skuData) ? item.skuData : [],
            extraSkuData: Array.isArray(item?.extraSkuData) ? item.extraSkuData : [],
            eCard: Array.isArray(item?.eCard) ? item.eCard : []
        }))
    } as OrderInfoResponseItem;
};

const stepStatus = computed(() => ({
    options: orderInfo.value?.stepStatus?.steps || [],
    active: orderInfo.value?.stepStatus?.current || 0
}));
const actions = computed(() => orderInfo.value?.availableActions || {});
const safeItems = computed(() => orderInfo.value?.items || []);

const id = ref<null | number>();
onLoad((option: any) => {
    if (option && option.id) {
        id.value = option.id;
        try {
            uni.showLoading({
                title: t("加载中")
            });
            Promise.all([__getOrder(), __getShippingInfo()]);
        } catch (error) {
            console.error(error);
        } finally {
            // uni.hideLoading();
        }
    }
});

const __getOrder = async () => {
    try {
        const result = await getOrder({ id: id.value });
        if (!result || typeof result !== "object" || !Object.keys(result).length) {
            throw new Error(t("订单信息加载失败"));
        }
        orderInfo.value = normalizeOrderInfo(result);
        loadFailed.value = false;
    } catch (error: any) {
        console.error(error);
        loadFailed.value = true;
        loadFailedMsg.value = error?.message || t("订单信息加载失败");
        uni.showToast({ title: loadFailedMsg.value, icon: "none" });
    }
};

const reloadOrder = () => {
    if (!id.value) return;
    uni.showLoading({ title: t("加载中") });
    Promise.all([__getOrder(), __getShippingInfo()]);
};

const shippingInfo = ref<ShippingInfoTrace[]>([]);
const emptyText = ref<string>("");
const __getShippingInfo = async () => {
    try {
        const result = await getShippingInfo({ id: id.value });
        if (result) {
            if (Array.isArray(result)) {
                shippingInfo.value = result;
            } else {
                shippingInfo.value = result.traces ?? ([] as ShippingInfoTrace[]);
            }
        }
    } catch (error) {
        console.error(error);
    } finally {
        uni.hideLoading();
    }
};

const handleCancelOrder = (id: number) => {
    uni.showModal({
        title: t("提示"),
        content: t("确认要取消该订单吗？"),
        success: async (res) => {
            if (res.confirm) {
                try {
                    await cancelOrder({ id });
                    __getOrder();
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

const handlePay = (id: number) => {
    uni.navigateTo({
        url: `/pages/order/pay?orderId=${id}`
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
                    __getOrder();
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

const handleAfterSale = (itemId: null | number) => {
    if (itemId) {
        uni.navigateTo({
            url: `/pages/user/afterSale/edit?itemId=${itemId}&orderId=${orderInfo.value.orderId}`
        });
    } else {
        uni.navigateTo({
            url: `/pages/user/afterSale/edit?orderId=${orderInfo.value.orderId}`
        });
    }
};

const handleAfterSaleDetail = (id: number) => {
    uni.navigateTo({
        url: `/pages/user/afterSale/info?id=${id}`
    });
};

const handleLink = (id: number) => {
    uni.navigateTo({
        url: `/pages/product/index?id=${id}`
    });
};

const handleCopy = (data: any) => {
    copy(data, () => {
        uni.showToast({
            title: t("复制成功"),
            icon: "none"
        });
    });
};

const showService = computed(() => {
    if (orderInfo.value.shop && Object.keys(orderInfo.value.shop).length > 0) {
        const inlets = orderInfo.value.shop.kefuInlet;
        return Array.isArray(inlets) && inlets.includes(2);
    }
    return !!userStore.serviceConfig?.show;
});
</script>

<style lang="scss" scoped>
.extraskudata-box {
    display: flex;
    .extraskudata {
        background-color: var(--od-tint, rgba(129, 104, 55, 0.1));
        padding: 10rpx 15rpx;
        border-radius: 10rpx;
        margin-top: 5rpx;
        color: var(--od-ink-soft, rgba(31, 35, 41, 0.74));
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
                    color: var(--od-ink, #1f2329);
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
                    background-color: var(--od-tint-strong, rgba(129, 104, 55, 0.22));
                    position: absolute;
                    top: 50%;
                    left: 50%;
                    transform: translate(-50%, -50%);
                }
            }
        }
    }
}

.item-box {
    padding-bottom: 24rpx;

    &:last-child {
        padding-bottom: 0;
    }
    .shop-info {
        display: flex;
        align-items: center;
        font-size: 26rpx;
        font-weight: 600;
        color: var(--od-ink, #1f2329);
        margin-bottom: 20rpx;

        .iconfont {
            font-size: 22rpx;
            margin-left: 6rpx;
            color: var(--od-ink-faint, rgba(31, 35, 41, 0.56));
        }
    }
}
.virtualsample-box {
    border-top: 1rpx solid var(--od-tint-strong, rgba(129, 104, 55, 0.16));
    margin-top: 20rpx;
    padding-top: 20rpx;

    .virtualsample-item {
        .virtualsample-item-con {
            display: flex;
            font-size: 26rpx;
            line-height: 40rpx;
            .label {
                color: var(--od-ink-faint, rgba(31, 35, 41, 0.56));
            }
            .value {
                color: var(--od-ink, #1f2329);
            }
        }
    }
    .virtualsample-btn {
        display: flex;
        justify-content: flex-end;
        margin-top: 20rpx;
    }
}

.card-space {
    padding: 28rpx;
    border-radius: 28rpx;
    background-color: #fff;
    margin-top: 20rpx;
    box-shadow: 0 6rpx 24rpx rgba(31, 35, 41, 0.04);
}

/* 白底卡片上的文字固定用墨色：主题主文字色（--main-text）是主色块上的前景色，
   遇到深色主题（如青绿主题为白色文字）时不能用于白卡，否则会白字白底 */
.pay-card,
.product-card,
.money-card,
.expressage-card,
.virtualsample {
    --od-ink: #1f2329;
    --od-ink-soft: rgba(31, 35, 41, 0.74);
    --od-ink-faint: rgba(31, 35, 41, 0.56);
}

.card-title {
    display: flex;
    align-items: center;
    padding: 2rpx 0 20rpx;
    font-size: 28rpx;
    font-weight: 700;
    color: var(--od-ink, #1f2329);

    .card-bar {
        width: 8rpx;
        height: 28rpx;
        border-radius: 4rpx;
        background: var(--od-accent, #816837);
        margin-right: 14rpx;
    }
}

.mini-btn {
    height: 56rpx;
    padding: 0 26rpx;
    border-radius: 999rpx;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    font-size: 23rpx;
    font-weight: 500;
    color: var(--od-accent, #816837);
    background: var(--od-tint, rgba(129, 104, 55, 0.1));
    border: 1rpx solid var(--od-tint-strong, rgba(129, 104, 55, 0.22));
    box-sizing: border-box;
}

.address-text {
    width: 100%;
    text-align: left;
}
.order-item-label {
    color: var(--od-ink-faint, rgba(31, 35, 41, 0.56));
    // max-width: 160rpx;
}

.order-info {
    min-height: 100vh;
    box-sizing: border-box;
    padding-bottom: 24rpx;
    background: var(--vice-bg, #f6f4f1);
}

.order-info-steps {
    margin: 20rpx 20rpx 0;
    padding: 26rpx 22rpx 28rpx;
    background-color: #fff;
    border-radius: 24rpx;
    box-shadow: 0 6rpx 24rpx rgba(31, 35, 41, 0.04);
    overflow: hidden;
}

.order-info-content {
    padding: 0 20rpx 20rpx;
    .order-card {
        position: relative;
        overflow: hidden;
        background: linear-gradient(140deg, var(--od-start, #D7C8AA) 0%, var(--od-end, #ACA088) 100%);
        color: var(--od-ink, #1f2329);
        box-shadow: 0 12rpx 30rpx var(--od-shadow, rgba(129, 104, 55, 0.26));

        &::after {
            content: "";
            position: absolute;
            right: -80rpx;
            top: -110rpx;
            width: 280rpx;
            height: 280rpx;
            border-radius: 50%;
            background: rgba(255, 255, 255, 0.18);
        }

        .order-card-head {
            position: relative;
            z-index: 1;
            display: flex;
            align-items: flex-start;
            justify-content: space-between;
        }

        .order-sn-box {
            flex: 1;
            min-width: 0;
            display: flex;
            flex-direction: column;
        }

        .order-sn-label {
            font-size: 22rpx;
            color: var(--od-ink-soft, rgba(31, 35, 41, 0.72));
        }

        .order-sn {
            margin-top: 6rpx;
            font-size: 28rpx;
            font-weight: 700;
            letter-spacing: 1rpx;
            color: var(--od-ink, #1f2329);
            word-break: break-all;
        }

        .order-status-tag {
            flex-shrink: 0;
            margin-left: 16rpx;
            padding: 8rpx 22rpx;
            border-radius: 999rpx;
            background: rgba(255, 255, 255, 0.62);
            border: 1rpx solid rgba(255, 255, 255, 0.8);
            font-size: 24rpx;
            font-weight: 600;
            color: var(--od-ink, #1f2329);
        }

        .order-card-meta {
            position: relative;
            z-index: 1;
            margin-top: 20rpx;
            padding-top: 18rpx;
            border-top: 1rpx dashed rgba(31, 35, 41, 0.18);
            font-size: 24rpx;
        }

        .order-meta-row {
            display: flex;
            align-items: center;
            justify-content: space-between;
        }

        .order-meta-label {
            color: var(--od-ink-soft, rgba(31, 35, 41, 0.72));
        }

        .order-meta-value {
            color: var(--od-ink, #1f2329);
            font-weight: 500;
        }

        .order-tip {
            position: relative;
            z-index: 1;
            margin-top: 14rpx;
            font-size: 24rpx;
            line-height: 1.6;
            color: var(--od-ink-soft, rgba(31, 35, 41, 0.74));
        }
    }

    .pay-card {
        font-size: 24rpx;
        .pay-card-item {
            padding: 22rpx 0;
            display: flex;
            justify-content: space-between;
            align-items: flex-start;
            border-bottom: 1rpx solid var(--od-tint, rgba(129, 104, 55, 0.1));

            &.address-item {
                padding-top: 0;
            }

            &.im-btn {
                justify-content: flex-end;
                border-bottom: none;
                padding-bottom: 0;
            }

            &:last-child {
                border-bottom: none;
                padding-bottom: 0;
            }

            .order-item-label {
                flex-shrink: 0;
                width: 140rpx;
            }

            .pay-value {
                flex: 1;
                text-align: right;
                font-size: 25rpx;
                line-height: 1.5;
                color: var(--od-ink, #1f2329);
            }

            .address-text {
                flex: 1;
                width: 100%;
                text-align: left;
            }
        }
    }

    .product-card {
        .product-card-item {
            display: flex;
            position: relative;
            margin-bottom: 24rpx;
            &:last-child {
                margin-bottom: 0;
            }

            .product-card-item-left {
                .left-img {
                    width: 168rpx;
                    height: 168rpx;
                    border-radius: 16rpx;
                    overflow: hidden;
                    margin-right: 20rpx;
                    box-shadow: 0 4rpx 14rpx rgba(31, 35, 41, 0.08);
                    position: relative;
                }
            }

            .product-card-item-right {
                font-size: 24rpx;
                flex: 1;
                min-width: 0;

                .right-title {
                    font-weight: 600;
                    font-size: 26rpx;
                    line-height: 1.4;
                    color: var(--od-ink, #1f2329);
                    margin-bottom: 10rpx;
                }

                .sku-card {
                    .sku-item {
                        display: inline-block;
                        padding: 4rpx 14rpx;
                        margin: 0 10rpx 8rpx 0;
                        border-radius: 8rpx;
                        font-size: 22rpx;
                        color: var(--od-ink-soft, rgba(31, 35, 41, 0.74));
                        background: var(--od-tint, rgba(129, 104, 55, 0.1));
                    }
                }

                .right-price {
                    display: flex;
                    align-items: baseline;
                    font-size: 28rpx;
                    padding-top: 12rpx;
                    .right-price-pricenum {
                        font-weight: 700;
                        color: var(--od-accent, #816837);
                        padding-right: 10rpx;
                    }

                    .right-price-quantity {
                        color: var(--od-ink-faint, rgba(31, 35, 41, 0.56));
                        font-size: 22rpx;
                    }
                }
            }
            .item-btn {
                position: absolute;
                right: 0;
                bottom: 0;
                display: flex;
                justify-content: center;
                align-items: center;
                column-gap: 10rpx;
            }
        }
    }

    .virtualsample {
        display: flex;
        width: 100%;
        column-gap: 20rpx;
        font-size: 24rpx;
        .virtualsample-label {
            color: var(--od-ink-faint, rgba(31, 35, 41, 0.56));
        }
        .virtualsample-value {
            flex: 1;
            overflow: hidden;
            color: var(--od-ink, #1f2329);

            img {
                width: 100%;
                height: auto;
            }
        }
    }

    .money-card {
        font-size: 24rpx;
        color: var(--od-ink, #1f2329);
        .money-card-item {
            display: flex;
            align-items: center;
            justify-content: space-between;
            padding: 18rpx 0;
            &:last-child {
                margin-top: 8rpx;
                padding-top: 22rpx;
                padding-bottom: 0;
                border-top: 1rpx dashed var(--od-tint-strong, rgba(129, 104, 55, 0.18));
                border-bottom: none;
            }

            .order-item-price {
                font-weight: 700;
                color: var(--od-accent, #816837);
                // padding-right: 10rpx;
                font-size: 34rpx;
                :deep(.util) {
                    font-size: 24rpx;
                    font-weight: 600;
                }
            }
        }
    }
}

.order-info-btn {
    height: 100%;
    width: 100%;
    display: flex;
    align-items: center;
    justify-content: flex-end;
    box-sizing: border-box;
    padding: 16rpx 24rpx;
    background: #fff;
    border-top: 1rpx solid var(--od-tint, rgba(129, 104, 55, 0.1));

    .order-info-btn-box {
        display: flex;
        align-items: center;
    }
}

.od-btn {
    min-width: 176rpx;
    height: 72rpx;
    padding: 0 34rpx;
    border-radius: 999rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 26rpx;
    font-weight: 600;
    box-sizing: border-box;
    transition: opacity 0.15s ease;

    & + & {
        margin-left: 16rpx;
    }

    &-primary {
        color: var(--od-ink, #1f2329);
        background: linear-gradient(135deg, var(--od-start, #D7C8AA) 0%, var(--od-end, #ACA088) 100%);
        box-shadow: 0 8rpx 20rpx var(--od-shadow, rgba(129, 104, 55, 0.26));
    }

    &-ghost {
        color: var(--od-accent, #816837);
        background: #fff;
        border: 2rpx solid var(--od-tint-strong, rgba(129, 104, 55, 0.24));
    }
}

.expressage-box {
    display: flex;
    align-items: center;
    font-size: 26rpx;
    justify-content: space-between;
    padding-bottom: 20rpx;

    .expressage-info {
        flex: 1;
        min-width: 0;
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        column-gap: 15rpx;
        row-gap: 6rpx;
        color: var(--od-ink, #1f2329);
    }

    .expressage-name {
        font-weight: 600;
    }

    .expressage-no {
        color: var(--od-ink-soft, rgba(31, 35, 41, 0.74));
        letter-spacing: 1rpx;
    }

    .copy-btn {
        flex-shrink: 0;
        margin-left: 16rpx;
        padding: 6rpx 22rpx;
        border-radius: 999rpx;
        font-size: 23rpx;
        color: var(--od-accent, #816837);
        background: var(--od-tint, rgba(129, 104, 55, 0.1));
        border: 1rpx solid var(--od-tint-strong, rgba(129, 104, 55, 0.22));
        transition: opacity 0.2s;

        &:active {
            opacity: 0.7;
        }
    }
}

.shippingInfo-box {
    padding: 0;
    .shippingInfo-box-content {
        height: 400rpx;
        overflow: hidden;
        position: relative;

        &.dim::after {
            width: 100%;
            height: 200rpx;
            content: "";
            position: absolute;
            left: 0;
            bottom: 0rpx;
            background-image: linear-gradient(-180deg, rgba(255, 255, 255, 0) 0%, rgb(255, 255, 255) 80%);
        }

        &.more-height {
            height: auto;
        }
    }

    .shippingInfo-btn {
        display: flex;
        flex-direction: row;
        justify-content: center;

        .btn-icon {
            &.rotate {
                transition: all 0.3s;
                transform: rotate(180deg);
            }
        }
    }
}

.emptyText {
    padding-top: 6rpx;
    font-size: 24rpx;
    color: var(--od-ink-faint, rgba(31, 35, 41, 0.56));
}

.order-info-empty {
    padding: 120rpx 40rpx;
    display: flex;
    flex-direction: column;
    align-items: center;

    .empty-text {
        font-size: 28rpx;
        color: rgba(31, 35, 41, 0.74);
    }

    .empty-btn {
        margin-top: 32rpx;
        padding: 18rpx 52rpx;
        border-radius: 999rpx;
        font-size: 26rpx;
        font-weight: 600;
        color: var(--od-ink, #1f2329);
        background: linear-gradient(135deg, var(--od-start, #D7C8AA) 0%, var(--od-end, #ACA088) 100%);
        box-shadow: 0 8rpx 20rpx var(--od-shadow, rgba(129, 104, 55, 0.26));
    }
}
</style>
