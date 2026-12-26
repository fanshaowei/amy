<template>
    <tig-layout ref="layoutRef">
        <template v-if="detailData">
            <!-- #ifdef MP-WEIXIN -->
            <tig-navbar title="优惠券" />
            <!-- #endif -->
            <view class="coupon-detail" :style="couponThemeStyle">
            <view class="coupon-hero">
                <view class="hero-card" :class="{ inactive: couponStatus === '已领取' }">
                    <view class="hero-left">
                        <view v-if="detailData.couponType === 2" class="hero-discount">
                            <text class="hero-discount-num">{{ detailData.couponDiscount }}</text>
                            <text class="hero-discount-unit">{{ $t("折") }}</text>
                        </view>
                        <format-price
                            v-else
                            class="hero-amount"
                            :show-text="false"
                            :font-style="{ fontSize: '56rpx', fontWeight: '700', lineHeight: 1 }"
                            :currency-style="{ fontSize: '24rpx', fontWeight: '600' }"
                            :decimals-style="{ fontSize: '30rpx', fontWeight: '700' }"
                            :price-data="detailData.couponMoney"
                        />
                        <view class="hero-threshold">{{ thresholdText }}</view>
                    </view>
                    <view class="hero-notch hero-notch-top" />
                    <view class="hero-notch hero-notch-bottom" />
                    <view class="hero-divider" />
                    <view class="hero-right">
                        <view class="hero-name line2">{{ detailData.couponName }}</view>
                        <view v-if="detailData.couponDesc" class="hero-desc line1">{{ detailData.couponDesc }}</view>
                        <view class="hero-validity">{{ validityText }}</view>
                        <view class="hero-btn" :class="{ disabled: couponStatus === '已领取' }" @click="handleSubmit">
                            {{ $t(couponStatus) }}
                        </view>
                    </view>
                </view>
            </view>
            <view class="sticky">
                <view class="coupon-menu">
                    <view class="coupon-search" @click="handleToSearch">
                        <view class="coupon-search-box">
                            <template v-if="!filterParams.keyword">
                                <view class="search-text"> <text class="iconfont-h5 icon-sousuo sousuo-icon" />{{ $t("搜索") }} </view>
                            </template>
                            <template v-else>
                                <view class="search-text is-value"> <text class="iconfont-h5 icon-sousuo sousuo-icon" />{{ filterParams.keyword }} </view>
                            </template>
                        </view>
                    </view>
                    <view class="coupon-content">
                        <view
                            v-for="(item, index) in tabList"
                            :key="index"
                            class="coupon-item"
                            :class="{ active: tabIndex === item.value }"
                            @click="onChangeTab(item)"
                        >
                            <text>{{ $t(item.label) }}</text>
                            <view v-show="item.value === 'price'" class="price-ico-box flex flex-column">
                                <text class="iconfont-h5 icon-shangjiantou price-icon" :class="{ order: tabIndex === 'price' && item.order === 'asc' }" />
                                <text class="iconfont-h5 icon-xiajiantou price-icon" :class="{ order: tabIndex === 'price' && item.order === 'desc' }" />
                            </view>
                        </view>
                    </view>
                </view>
            </view>
            <template v-if="productList.length > 0">
                <view class="product-list">
                    <view v-for="item in productList" :key="item.productId" class="product-item">
                        <view class="item-left" @click="handleToDetail(item.productId!)">
                            <tig-image :src="item.picThumb" />
                            <view class="product-status-box">
                                <view v-if="item.productStock == 0 || item.productStatus == 0" class="outsale">{{
                                    item.productStock == 0 ? $t("已售罄") : $t("已下架")
                                }}</view>
                            </view>
                        </view>
                        <view class="item-right">
                            <view class="item-right-title line2" @click="handleToDetail(item.productId!)">
                                {{ item.productName }}
                            </view>
                            <view class="item-right-price">
                                <format-price
                                    :decimals-style="{
                                        fontSize: '24rpx',
                                        fontWeight: 'bold'
                                    }"
                                    :currency-style="{
                                        fontSize: '23rpx',
                                        fontWeight: 'bold'
                                    }"
                                    :font-style="{ fontSize: '32rpx' }"
                                    :price-data="item.price"
                                />
                            </view>
                            <view class="buy_icon">
                                <view class="buy_btn" @click="handleBuy(item)">
                                    <template v-if="item.isCheck">
                                        <up-loading-icon mode="circle" />
                                    </template>
                                    <template v-else>
                                        <text class="iconfont-h5 icon-gouwuche3 buy_btn_icon" />
                                    </template>
                                </view>
                            </view>
                        </view>
                    </view>
                </view>
            </template>
            <template v-if="!loading && total === 0">
                <empty-box text="好狠的筛选条件啊，把相关的商品都埋没了！" />
            </template>
            <tig-fixed-placeholder background-color="#fff">
                <view class="btn-box">
                    <view class="btn-box-left">
                        <view class="left-text"> {{ $t("合计") }}： </view>
                        <view class="total-money">
                            <format-price
                                :decimals-style="{
                                    fontSize: '26rpx'
                                }"
                                :currency-style="{
                                    fontSize: '23rpx'
                                }"
                                :font-style="{ fontSize: '36rpx' }"
                                :price-data="discountAmount.productPrice.toString()"
                            />
                        </view>
                    </view>
                    <view class="btn-box-right" @click="handleToCart">{{ $t("去购物车") }}</view>
                    <view class="tip line2">{{ tipText }}</view>
                </view>
            </tig-fixed-placeholder>
            </view>
            <specification ref="specificationRef" v-model="productId" @add-card-succeed="getAddCardSucceed" @load-end="loadEnd" @close="handleClose" />
            <tig-back-top :scroll-top="scrollTop" :bottom="90" />
        </template>
    </tig-layout>
</template>

<script setup lang="ts">
import { onLoad, onReachBottom, onShow, onUnload } from "@dcloudio/uni-app";
import { ref, reactive, computed } from "vue";
import { getMyCouponInfo, addCoupon, getCouponDiscount } from "@/api/coupon/coupon";
import type { CouponDetailItem, DiscountAmountData } from "@/types/coupon/coupon";
import { getCategoryProduct } from "@/api/search/search";
import type { ProductList } from "@/types/search/search";
import { redirect } from "@/utils";
import specification from "@/components/product/specification.vue";
import { useScrollTop } from "@/hooks/index";
import { useI18n } from "vue-i18n";
import { useThemeStore } from "@/store/theme";
import { buildThemeSurfaceStyle } from "@/utils/themeColor";

const { t } = useI18n();
const { scrollTop } = useScrollTop();
const themeStore = useThemeStore();
// 券面配色取后台主题风格配置：面额区用主背景色→深一级主题色渐变，文字/按钮用主题主文字与强调色
const couponThemeStyle = computed(() => buildThemeSurfaceStyle(themeStore.themeStyle, "cp"));

const detailData = ref<CouponDetailItem>({} as CouponDetailItem);

const id = ref<number>();

const layoutRef = ref();

const getDetail = async () => {
    uni.showLoading({
        title: t("加载中")
    });
    try {
        if (id.value) {
            const result = await getMyCouponInfo({ id: id.value });
            detailData.value = result;
        }
    } catch (error) {
        console.error(error);
    } finally {
        uni.hideLoading();
    }
};

const couponStatus = computed(() => {
    const limitNum = Number(detailData.value.limitNum) || 0;
    const receiveNum = Number(detailData.value.receiveNum) || 0;
    const isReceive = Number(detailData.value.isReceive) || 0;
    if (limitNum === 0) {
        return receiveNum > 0 ? "再次领取" : "马上领";
    }
    if (isReceive === 0 || receiveNum >= limitNum) {
        return "已领取";
    }
    return receiveNum > 0 ? "再次领取" : "马上领";
});

const formatAmount = (value: any): string => {
    const num = Number(value);
    if (!Number.isFinite(num)) return value ? String(value) : "0";
    return String(Number(num.toFixed(2)));
};

const thresholdText = computed(() => {
    const min = Number(detailData.value.minOrderAmount);
    if (!Number.isFinite(min) || min <= 0) return t("无门槛");
    const amount = formatAmount(min);
    return Number(detailData.value.couponUnit) === 2 ? `${t("满")}${amount}${t("件可用")}` : `${t("满")}${amount}${t("元可用")}`;
});

const validityText = computed(() => {
    const data = detailData.value;
    if (Number(data.sendType) === 1) {
        const start = data.useStartDate ? String(data.useStartDate).slice(0, 10).replace(/-/g, ".") : "";
        const end = data.useEndDate ? String(data.useEndDate).slice(0, 10).replace(/-/g, ".") : "";
        return start || end ? `${t("有效期")}：${start}${start && end ? " - " : ""}${end}` : "";
    }
    const delay = Number(data.delayDay) || 0;
    const useDay = Number(data.useDay) || 0;
    return delay > 0 ? `领券${delay}天后生效，有效期${useDay}天` : `领券当日起${useDay}天内可用`;
});

onLoad((options) => {
    uni.$on("coupon-search-return", (val: any) => {
        filterParams.keyword = val;
        resetList();
        __getCategoryProduct();
    });
    if (options) {
        if (options.id) {
            id.value = Number(options.id);
            filterParams.couponId = id.value;
        }

        __getCategoryProduct();
    }
});

onUnload(() => {
    uni.$off("coupon-search-return");
});

onShow(() => {
    if (id.value) {
        getDetail();
        __getCouponDiscount();
    }
});

const handleSubmit = async () => {
    if (couponStatus.value === "已领取") {
        return uni.showToast({
            title: t("已领取"),
            icon: "none",
            duration: 1500
        });
    }

    try {
        if (id.value) {
            await addCoupon({ couponId: id.value });
            getDetail();
            uni.showToast({
                title: t("领取成功"),
                duration: 1500
            });
        }
    } catch (error: any) {
        uni.showToast({
            title: error.message,
            icon: "none",
            duration: 1500
        });
        console.error(error);
    }
};

interface FilterParams {
    page: number;
    size: number;
    sort: string;
    order: string;
    keyword: string;
    couponId: number;
}
const filterParams = reactive<FilterParams>({
    //初始化用于查询的参数
    page: 1,
    size: 20,
    sort: "",
    order: "asc",
    keyword: "",
    couponId: 0
});
const tabIndex = ref("default");
const tabList = ref([
    {
        label: "默认",
        value: "default"
    },
    {
        label: "销量",
        value: "sale"
    },
    {
        label: "价格",
        value: "price",
        order: "desc"
    }
]);
const resetList = () => {
    productList.value = [];
    filterParams.page = 1;
};
const onChangeTab = (item: any) => {
    if (item.value == "price") {
        item.order = item.order === "desc" ? "asc" : "desc";
    } else {
        item.order = "";
    }
    tabIndex.value = item.value;
    filterParams.sort = item.value;
    filterParams.order = item.order;
    resetList();
    __getCategoryProduct();
};

const total = ref(0);
const loading = ref(true);
const productList = ref<ProductList[]>([]);

const __getCategoryProduct = async () => {
    try {
        const productInfo = await getCategoryProduct({ ...filterParams });
        total.value = productInfo.total;
        productInfo.records.forEach((item) => (item.isCheck = false));
        productList.value = [...productList.value, ...productInfo.records];
    } catch (error: any) {
        uni.showToast({
            title: error.message,
            icon: "none"
        });
    } finally {
        loading.value = false;
    }
};

const handleToSearch = () => {
    uni.navigateTo({
        url: "/pages/coupon/search"
    });
};

const handleSearch = () => {
    resetList();
    __getCategoryProduct();
};

const discountAmount = ref<DiscountAmountData>({
    minOrderAmount: "0",
    couponMoney: "0",
    productPrice: "0",
    discountMoney: "0",
    couponUnit: 0,
    quantityCount: 0
});

const tipText = computed(() => {
    let text = "";
    if (Number(discountAmount.value.productPrice) == 0) {
        text = t(`快去选购商品参与优惠活动`);
    } else if (discountAmount.value.couponUnit === 1) {
        if (Number(discountAmount.value.productPrice) > Number(discountAmount.value.minOrderAmount)) {
            text = `已满足优惠条件，用券下单立减${discountAmount.value.discountMoney}元`;
        } else {
            text = `还需${Number(discountAmount.value.minOrderAmount) - Number(discountAmount.value.productPrice)}元，即可用券下单立减${
                discountAmount.value.discountMoney
            }元，快去选购商品参与优惠活动`;
        }
    } else {
        if (Number(discountAmount.value.quantityCount) >= Number(discountAmount.value.minOrderAmount)) {
            text = `已满足优惠条件，用券下单立减${discountAmount.value.discountMoney}元`;
        } else {
            text = `还差${Number(discountAmount.value.minOrderAmount) - Number(discountAmount.value.quantityCount)}件，即可用券下单立减${
                discountAmount.value.discountMoney
            }元，快去选购商品参与优惠活动`;
        }
    }

    return text;
});
const __getCouponDiscount = async () => {
    try {
        const result = await getCouponDiscount(id.value!);
        discountAmount.value = result;
    } catch (error: any) {
        uni.showToast({
            title: error.message,
            icon: "none"
        });
        console.error(error);
    }
};

const handleToCart = () => {
    redirect({ url: "/pages/cart/index" });
};

const handleToDetail = (id: number) => {
    uni.navigateTo({
        url: `/pages/product/index?id=${id}`
    });
};

onReachBottom(() => {
    if (filterParams.page < Math.ceil(total.value / filterParams.size)) {
        filterParams.page++;
        __getCategoryProduct();
    }
});

const productId = ref(0);
const specificationRef = ref();
const currentItem = ref<AnyObject>({});

const handleBuy = (item: any) => {
    if (item.isCheck) return;
    productId.value = item.productId;
    item.isCheck = true;
    currentItem.value = item;
};
const loadEnd = () => {
    specificationRef.value.handleShowPopup();
    currentItem.value.isCheck = false;
};
const handleClose = () => {
    productId.value = 0;
};

const getAddCardSucceed = () => {
    __getCouponDiscount();
};
</script>

<style>
page {
    background-color: #f6f7f9;
}
</style>

<style lang="scss" scoped>
page {
    background-color: #f6f7f9;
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

.coupon-hero {
    position: relative;
    padding: 36rpx 24rpx 40rpx;
    background: linear-gradient(180deg, var(--cp-tint-strong, rgba(129, 104, 55, 0.18)) 0%, #f6f7f9 100%);
    overflow: hidden;

    &::before {
        content: "";
        position: absolute;
        top: -140rpx;
        right: -100rpx;
        width: 420rpx;
        height: 420rpx;
        border-radius: 50%;
        background: var(--cp-start, #D7C8AA);
        opacity: 0.45;
        filter: blur(50rpx);
    }

    &::after {
        content: "";
        position: absolute;
        bottom: -160rpx;
        left: -120rpx;
        width: 380rpx;
        height: 380rpx;
        border-radius: 50%;
        background: var(--cp-end, #ACA088);
        opacity: 0.34;
        filter: blur(50rpx);
    }

    .hero-card {
        position: relative;
        z-index: 1;
        display: flex;
        align-items: stretch;
        min-height: 216rpx;
        border-radius: 24rpx;
        background: rgba(255, 255, 255, 0.72);
        -webkit-backdrop-filter: blur(20px);
        backdrop-filter: blur(20px);
        border: 1rpx solid rgba(255, 255, 255, 0.88);
        box-shadow: inset 0 1rpx 0 rgba(255, 255, 255, 0.9), 0 12rpx 36rpx var(--cp-tint, rgba(129, 104, 55, 0.12));
        overflow: hidden;

        .hero-left {
            width: 216rpx;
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

            > .hero-discount,
            > .hero-amount,
            > .hero-threshold {
                position: relative;
                z-index: 1;
            }

            .hero-discount {
                display: flex;
                align-items: baseline;
                color: var(--cp-ink, #1f2329);
                font-weight: 700;
                line-height: 1;

                .hero-discount-num {
                    font-size: 56rpx;
                }

                .hero-discount-unit {
                    font-size: 24rpx;
                    margin-left: 4rpx;
                }
            }

            .hero-threshold {
                margin-top: 14rpx;
                font-size: 20rpx;
                color: var(--cp-ink-soft, rgba(31, 35, 41, 0.74));
                text-align: center;
            }
        }

        .hero-divider {
            position: absolute;
            left: 216rpx;
            top: 24rpx;
            bottom: 24rpx;
            border-left: 2rpx dashed var(--cp-tint-strong, rgba(31, 35, 41, 0.14));
        }

        .hero-notch {
            position: absolute;
            left: 204rpx;
            width: 24rpx;
            height: 24rpx;
            border-radius: 50%;
            background: var(--vice-bg, #f6f4f1);
            z-index: 2;

            &.hero-notch-top {
                top: -12rpx;
            }

            &.hero-notch-bottom {
                bottom: -12rpx;
            }
        }

        .hero-right {
            flex: 1;
            min-width: 0;
            padding: 22rpx 24rpx;
            display: flex;
            flex-direction: column;
            justify-content: space-between;
            /* 白底区域固定墨色文字，避免深色主题（--main-text 为白色）下白字白底 */
            --cp-ink: #1f2329;
            --cp-ink-soft: rgba(31, 35, 41, 0.74);
            --cp-ink-faint: rgba(31, 35, 41, 0.56);

            .hero-name {
                font-size: 30rpx;
                font-weight: 700;
                color: var(--cp-ink, #1f2329);
                line-height: 1.35;
            }

            .hero-desc {
                margin-top: 6rpx;
                font-size: 21rpx;
                color: var(--cp-ink-soft, rgba(31, 35, 41, 0.74));
            }

            .hero-validity {
                margin-top: 8rpx;
                font-size: 20rpx;
                color: var(--cp-ink-faint, rgba(31, 35, 41, 0.56));
            }

            .hero-btn {
                align-self: flex-end;
                margin-top: 12rpx;
                min-width: 132rpx;
                height: 52rpx;
                padding: 0 20rpx;
                border-radius: 26rpx;
                display: flex;
                align-items: center;
                justify-content: center;
                font-size: 23rpx;
                font-weight: 600;
                color: var(--main-text, #1f2329);
                background: linear-gradient(135deg, var(--cp-start, #D7C8AA) 0%, var(--cp-end, #ACA088) 100%);
                box-shadow: 0 6rpx 16rpx var(--cp-shadow, rgba(129, 104, 55, 0.28));

                &.disabled {
                    background: rgba(160, 165, 176, 0.35);
                    color: #9ca1ab;
                    box-shadow: none;
                }
            }
        }

        &.inactive {
            .hero-left {
                background: linear-gradient(150deg, #c9ccd3 0%, #a9adb5 100%);

                .hero-discount,
                .hero-threshold {
                    color: #fff;
                }

                .hero-threshold {
                    color: rgba(255, 255, 255, 0.82);
                }
            }

            .hero-name {
                color: var(--cp-ink-faint, rgba(31, 35, 41, 0.56));
            }
        }
    }
}

.sticky {
    position: sticky;
    top: 0;
    z-index: 10;
    // #ifdef MP-WEIXIN
    top: var(--nav-height);
    // #endif
}

.coupon-menu {
    position: relative;
    z-index: 88;
    margin: 0 20rpx;
    padding: 20rpx 16rpx 8rpx;
    border-radius: 20rpx;
    background: rgba(255, 255, 255, 0.78);
    -webkit-backdrop-filter: blur(18px);
    backdrop-filter: blur(18px);
    border: 1rpx solid var(--cp-tint-strong, rgba(129, 104, 55, 0.18));
    /* 白底区域固定墨色文字 */
    --cp-ink: #1f2329;
    --cp-ink-soft: rgba(31, 35, 41, 0.74);
    --cp-ink-faint: rgba(31, 35, 41, 0.56);
    box-shadow: 0 8rpx 24rpx var(--cp-tint, rgba(129, 104, 55, 0.1));

    .coupon-search-box {
        height: 68rpx;
        display: flex;
        align-items: center;
        width: 100%;
        box-sizing: border-box;

        .search-text {
            width: 100%;
            display: flex;
            align-items: center;
            height: 100%;
            border-radius: 34rpx;
            background-color: var(--cp-tint, rgba(129, 104, 55, 0.1));
            font-size: 25rpx;
            color: var(--cp-ink-faint, rgba(31, 35, 41, 0.56));
            padding: 0 24rpx;

            .sousuo-icon {
                padding-right: 8rpx;
            }
        }

        .is-value {
            color: var(--cp-ink, #1f2329);

            .sousuo-icon {
                color: var(--cp-ink-faint, rgba(31, 35, 41, 0.56));
            }
        }
    }

    .coupon-content {
        padding: 12rpx 0 4rpx;
        display: flex;

        .coupon-item {
            flex: 1;
            display: flex;
            align-items: center;
            justify-content: center;
            padding: 14rpx 0;
            font-size: 25rpx;
            color: var(--cp-ink-faint, rgba(31, 35, 41, 0.56));

            &.active {
                color: var(--cp-accent, #816837);
                font-weight: 600;
            }

            .price-icon {
                font-size: 10rpx;
                color: var(--cp-ink-faint, rgba(31, 35, 41, 0.56));
                padding-left: 6rpx;

                &.order {
                    color: var(--cp-accent, #816837);
                }

                &:first-child {
                    padding-bottom: 4rpx;
                }
            }
        }
    }
}

.product-list {
    padding: 20rpx;
    margin-bottom: 140rpx;
    display: flex;
    flex-direction: column;
    /* 白底区域固定墨色文字 */
    --cp-ink: #1f2329;
    --cp-ink-soft: rgba(31, 35, 41, 0.74);
    --cp-ink-faint: rgba(31, 35, 41, 0.56);

    .product-item {
        display: flex;
        align-items: center;
        background: rgba(255, 255, 255, 0.78);
        -webkit-backdrop-filter: blur(14px);
        backdrop-filter: blur(14px);
        border: 1rpx solid rgba(255, 255, 255, 0.85);
        border-radius: 18rpx;
        padding: 20rpx;
        margin-bottom: 16rpx;
        box-shadow: 0 8rpx 24rpx var(--cp-tint, rgba(129, 104, 55, 0.1));

        .item-left {
            width: 160rpx;
            height: 160rpx;
            border-radius: 12rpx;
            overflow: hidden;
            position: relative;
            flex-shrink: 0;
        }

        .item-right {
            flex: 1;
            min-width: 0;
            padding-left: 20rpx;
            display: flex;
            flex-direction: column;
            justify-content: space-between;
            position: relative;

            .item-right-title {
                font-size: 25rpx;
                font-weight: 500;
                color: var(--cp-ink, #1f2329);
                line-height: 1.4;
            }

            .item-right-price {
                color: var(--cp-accent, #816837);
                font-weight: 700;
                margin-top: 10rpx;
            }

            .buy_icon {
                position: absolute;
                right: 0;
                bottom: 0;
                color: var(--cp-accent, #816837);

                .buy_btn_icon {
                    font-size: 40rpx;
                }
            }
        }
    }
}

.btn-box {
    width: 100%;
    height: 100%;
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 24rpx 25rpx;
    box-sizing: border-box;
    position: relative;
    background: rgba(255, 255, 255, 0.82);
    -webkit-backdrop-filter: blur(18px);
    backdrop-filter: blur(18px);
    border-top: 1rpx solid rgba(255, 255, 255, 0.85);
    /* 白底区域固定墨色文字 */
    --cp-ink: #1f2329;
    --cp-ink-soft: rgba(31, 35, 41, 0.74);
    --cp-ink-faint: rgba(31, 35, 41, 0.56);

    .btn-box-left {
        display: flex;
        align-items: center;

        .left-text {
            font-size: 24rpx;
            color: var(--cp-ink-soft, rgba(31, 35, 41, 0.74));
        }

        .total-money {
            color: var(--cp-accent, #816837);
        }
    }

    .btn-box-right {
        min-width: 180rpx;
        padding: 0 20rpx;
        height: 70rpx;
        font-size: 26rpx;
        font-weight: 600;
        border-radius: 36rpx !important;
        background: linear-gradient(135deg, var(--cp-start, #D7C8AA) 0%, var(--cp-end, #ACA088) 100%);
        box-shadow: 0 8rpx 20rpx var(--cp-shadow, rgba(129, 104, 55, 0.28));
        color: var(--main-text, #1f2329);
        display: flex;
        align-items: center;
        justify-content: center;
    }

    .tip {
        padding: 10rpx 20rpx;
        position: absolute;
        max-height: 110rpx;
        line-height: 45rpx;
        background-color: rgba(255, 251, 232, 0.94);
        color: #ed6a0c;
        top: 0;
        left: 0;
        width: 100%;
        box-sizing: border-box;
        font-size: 22rpx;
        transform: translateY(-100%);
        text-align: center;
    }
}

.product-status-box {
    width: 100%;
    height: 100%;
    position: absolute;
    left: 0;
    top: 0;
    display: flex;
    align-items: center;
    justify-content: center;

    .outsale {
        width: 56%;
        height: 56%;
        line-height: 180rpx;
        background: rgba(0, 0, 0, 0.4);
        font-size: 22rpx;
        color: #fff;
        border-radius: 100%;
        display: flex;
        align-items: center;
        justify-content: center;
    }
}
</style>
