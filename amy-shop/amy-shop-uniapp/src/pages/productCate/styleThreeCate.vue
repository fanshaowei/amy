<template>
    <view>
        <tig-navbar title="产品分类" :show-left="false" />
        <search :needMenu="true" @menu="handleMenu" @search="handleSearch" />
        <view class="scroll-box">
            <view class="content-box">
                <view class="side">
                    <menuBox v-model:current-cate-id="currentCateId" @change="reset" />
                </view>
                <view class="list-box">
                    <selectCate
                        v-model:menu-list="menuList"
                        v-model:sub-current-cate-id="subCurrentCateId"
                        type="main"
                        :current-cate-id="currentCateId"
                        @change="handleChange"
                    />
                    <view class="list-content">
                        <template v-if="!isLoading && total > 0">
                            <scroll-view :scroll-y="true" class="list-scroll" @scrolltolower="reachBottom">
                                <view class="product-list">
                                    <view v-for="item in list" :key="item.productId" class="product-item">
                                        <view class="item-left" @click="handleToDetail(item.productId!)">
                                            <tig-lazy-image :src="item.picThumb" mode="aspectFill" />
                                            <text v-if="promoTag(item)" class="photo-tag">{{ $t(promoTag(item)) }}</text>
                                            <template v-if="item.productStock == 0 || item.productStatus == 0">
                                                <view class="product-status-box">
                                                    <view class="outsale">{{ $t(item.productStock == 0 ? "已售罄" : "已下架") }}</view>
                                                </view>
                                            </template>
                                        </view>
                                        <view class="item-right">
                                            <view class="item-right-title line2" @click="handleToDetail(item.productId!)">
                                                {{ item.productName }}
                                            </view>
                                            <view class="item-bottom">
                                                <view class="item-right-price">
                                                    <view class="price-main">
                                                        <format-price
                                                            :decimals-style="{
                                                                fontSize: '22rpx',
                                                                fontWeight: '700'
                                                            }"
                                                            :currency-style="{
                                                                fontSize: '22rpx',
                                                                fontWeight: '700'
                                                            }"
                                                            :font-style="{ fontSize: '34rpx', fontWeight: '700' }"
                                                            :price-data="item.price ?? item.productPrice"
                                                        />
                                                    </view>
                                                    <view v-if="strikePrice(item) || extraMarketPrice(item)" class="price-sub">
                                                        <view v-if="strikePrice(item)" class="price-strike">
                                                            <format-price
                                                                :show-text="false"
                                                                :is-bottom="false"
                                                                :font-style="{
                                                                    fontSize: '20rpx',
                                                                    fontWeight: '400',
                                                                    color: '#9aa0ab',
                                                                    textDecoration: 'line-through'
                                                                }"
                                                                :currency-style="{
                                                                    fontSize: '18rpx',
                                                                    fontWeight: '400',
                                                                    color: '#9aa0ab',
                                                                    textDecoration: 'line-through'
                                                                }"
                                                                :decimals-style="{
                                                                    fontSize: '18rpx',
                                                                    fontWeight: '400',
                                                                    color: '#9aa0ab',
                                                                    textDecoration: 'line-through'
                                                                }"
                                                                :price-data="strikePrice(item)"
                                                            />
                                                        </view>
                                                        <text v-if="extraMarketPrice(item)" class="price-market">
                                                            {{ $t("市场价") }} ¥{{ extraMarketPrice(item).toFixed(2) }}
                                                        </text>
                                                    </view>
                                                </view>
                                                <view class="buy_btn" @click="handleBuy(item)">
                                                    <template v-if="item.isCheck">
                                                        <up-loading-icon mode="circle" color="#ffffff" />
                                                    </template>
                                                    <template v-else>
                                                        <text class="iconfont-h5 icon-gouwuche3 buy_btn_icon" />
                                                    </template>
                                                </view>
                                            </view>
                                        </view>
                                    </view>
                                </view>
                            </scroll-view>
                        </template>
                        <template v-if="!isLoading && total === 0">
                            <view class="empty-box">
                                <up-empty :icon="staticResource('salesman/no_order.png')" :text="$t('暂无数据')" />
                            </view>
                        </template>
                    </view>
                </view>
            </view>
        </view>
        <specification ref="specificationRef" v-model="productId" @add-card-succeed="" @load-end="loadEnd" @close="handleClose" />
    </view>
</template>

<script lang="ts" setup>
import { computed, reactive, ref } from "vue";
import search from "./src/search.vue";
import menuBox from "./src/menu.vue";
import selectCate from "./src/selectCate.vue";
import specification from "@/components/product/specification.vue";
import { getCateProduct } from "@/api/home/home";
import type { GetProductFilterResult } from "@/types/home/home";
import { useList } from "@/hooks";
import { staticResource, redirect } from "@/utils";
import type { filterSeleted } from "@/types/productCate/productCate";

const currentCateId = ref(0);

const subCurrentCateId = ref(0);

const menuList = ref<filterSeleted[]>([]);

const props = defineProps({
    height: {
        type: [Number, String],
        default: 0
    }
});

const params = reactive({
    categoryId: 0,
    page: 1,
    size: 10
});
const {
    data: list,
    getList,
    reachBottom,
    isLoading,
    total
} = useList<GetProductFilterResult>(getCateProduct, {
    params,
    path: {
        dataKey: "records"
    },
    needReachBottom: false
});

const handleChange = () => {
    list.value = [];
    params.page = 1;
    if (subCurrentCateId.value === 0) {
        params.categoryId = currentCateId.value;
    } else {
        params.categoryId = subCurrentCateId.value;
    }
    getList();
};

const reset = () => {
    subCurrentCateId.value = 0;
    list.value = [];
    menuList.value = [];
    params.page = 1;
};

const handleMenu = () => {
    redirect({
        url: "/pages/index/index"
    });
};
const handleSearch = () => {
    redirect({
        url: "/pages/search/index"
    });
};

const handleToDetail = (id: number) => {
    redirect({
        url: `/pages/product/index?id=${id}`
    });
};

const productId = ref(0);
const specificationRef = ref();
const currentItem = ref<AnyObject>({});

const toNumber = (value: any) => {
    const num = Number(value);
    return Number.isFinite(num) ? num : 0;
};

// 划线价：优先取原价/售价 productPrice（存在限时折扣、秒杀时高于当前价），否则取市场价 marketPrice
const strikePrice = (item: any) => {
    const price = toNumber(item.price ?? item.productPrice);
    const productPrice = toNumber(item.productPrice);
    const marketPrice = toNumber(item.marketPrice);
    if (productPrice > price) return productPrice;
    if (marketPrice > price) return marketPrice;
    return 0;
};

// 市场价（marketPrice）：已作为划线价展示时不重复展示
const extraMarketPrice = (item: any) => {
    const price = toNumber(item.price ?? item.productPrice);
    const marketPrice = toNumber(item.marketPrice);
    if (marketPrice <= price) return 0;
    return marketPrice === strikePrice(item) ? 0 : marketPrice;
};

// 促销标签：秒杀 / 限时折扣（价格低于日常售价时才展示）
const promoTag = (item: any) => {
    const price = toNumber(item.price ?? item.productPrice);
    if (toNumber(item.isSeckill) === 1) return "秒杀";
    if (toNumber(item.isPromote) === 1 && toNumber(item.productPrice) > price) return "限时折扣";
    return "";
};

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

const height = computed(() => {
    return `calc(${props.height} - 90rpx)`;
});
</script>
<style>
/* 兼容小程序 */
page {
    background-color: #fff !important;
}
</style>
<style lang="scss" scoped>
.scroll-box {
    height: v-bind("height");
    overflow: hidden;
}
.content-box {
    height: 100%;
    width: 100%;
    display: flex;

    .side {
        width: 160rpx;
        flex-shrink: 0;
        height: 100%;
        background-color: #f6f6f6;
    }

    .list-box {
        width: calc(100% - 160rpx);
        height: 100%;
        background-color: #ffffff;

        .list-content {
            height: calc(100% - 100rpx);
            background-color: #ffffff;

            .list-scroll {
                height: 100%;
            }

            .empty-box {
                display: flex;
                align-items: center;
                justify-content: center;
                height: 100%;
                width: 100%;
            }
        }
    }
}

.product-list {
    padding: 20rpx 20rpx 30rpx;

    .product-item {
        display: flex;
        background-color: #ffffff;
        border: 1rpx solid #edf0f5;
        border-radius: 18rpx;
        padding: 20rpx;
        margin-bottom: 20rpx;
        box-shadow: 0 6rpx 20rpx rgba(24, 32, 48, 0.05);

        &:last-child {
            margin-bottom: 0;
        }

        .item-left {
            width: 200rpx;
            height: 200rpx;
            flex-shrink: 0;
            border-radius: 14rpx;
            overflow: hidden;
            position: relative;
            background-color: #f0f1f4;

            .photo-tag {
                position: absolute;
                left: 8rpx;
                top: 8rpx;
                z-index: 5;
                height: 30rpx;
                line-height: 30rpx;
                padding: 0 10rpx;
                border-radius: 8rpx;
                font-size: 18rpx;
                font-weight: 600;
                color: var(--main-text, #1f2329);
                background: var(--main-bg, #D7C8AA);
                box-shadow: 0 2rpx 8rpx rgba(24, 32, 48, 0.12);
            }

            .product-status-box {
                position: absolute;
                left: 0;
                right: 0;
                top: 0;
                bottom: 0;
                display: flex;
                align-items: center;
                justify-content: center;
                background-color: rgba(255, 255, 255, 0.45);
            }

            .outsale {
                padding: 6rpx 18rpx;
                border-radius: 30rpx;
                background-color: rgba(31, 36, 45, 0.75);
                color: #ffffff;
                font-size: 22rpx;
            }
        }

        .item-right {
            flex: 1;
            width: calc(100% - 200rpx);
            padding-left: 22rpx;
            min-height: 200rpx;
            box-sizing: border-box;
            display: flex;
            flex-direction: column;
            position: relative;

            .item-right-title {
                font-size: 27rpx;
                line-height: 38rpx;
                font-weight: 500;
                color: #1f2532;

                &.line2 {
                    display: -webkit-box;
                    -webkit-line-clamp: 2;
                    -webkit-box-orient: vertical;
                    overflow: hidden;
                }
            }

            .item-bottom {
                margin-top: auto;
                padding-top: 12rpx;
                display: flex;
                align-items: center;
                justify-content: space-between;

                .item-right-price {
                    flex: 1;
                    min-width: 0;
                    overflow: hidden;
                    color: var(--price, var(--general));
                    display: flex;
                    flex-direction: column;
                    gap: 2rpx;

                    .price-main {
                        display: flex;
                        align-items: baseline;
                        min-width: 0;
                        white-space: nowrap;
                    }

                    .price-sub {
                        display: flex;
                        align-items: baseline;
                        gap: 10rpx;
                        min-width: 0;
                        white-space: nowrap;
                    }

                    .price-strike {
                        flex-shrink: 0;
                    }

                    .price-market {
                        font-size: 20rpx;
                        line-height: 26rpx;
                        color: #9aa0ab;
                    }
                }

                .buy_btn {
                    width: 56rpx;
                    height: 56rpx;
                    border-radius: 50%;
                    background-color: var(--main-bg);
                    display: flex;
                    align-items: center;
                    justify-content: center;
                    flex-shrink: 0;
                    transition: opacity 0.2s;

                    &:active {
                        opacity: 0.82;
                    }

                    .buy_btn_icon {
                        font-size: 30rpx;
                        color: var(--main-text, #ffffff);
                    }
                }
            }
        }
    }
}
</style>
