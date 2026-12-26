<template>
    <view class="masonry-root">
        <view class="masonry" :class="{ 'masonry-cate': variant === 'cate' }">
        <view id="left-item" class="masonry-item">
            <template v-for="item in leftList" :key="item.productId || item.id">
                <slot name="left" :item="item">
                    <view class="item-li" @click="toPage(item)">
                        <view class="photo">
                            <image v-if="variant === 'cate'" class="cate-photo" :src="item.picThumb" mode="aspectFill" lazy-load />
                            <text v-if="variant === 'cate' && promoTag(item)" class="photo-tag">{{ $t(promoTag(item)) }}</text>
                            <tig-lazy-image v-else :src="item.picThumb" :mode="imageMode" />
                            <view class="product-status-box">
                                <template v-if="item.isSeckill == 1">
                                    <view v-if="item.seckillStock == 0" class="outsale">{{ $t("已售罄") }}</view>
                                </template>
                                <template v-else>
                                    <view v-if="item.productSku && item.productSku.length === 0 && item.productStock == 0" class="outsale">{{
                                        $t("已售罄")
                                    }}</view>
                                </template>
                            </view>
                        </view>
                        <view class="info">
                            <view class="detail">
                                {{ item.productName }}
                            </view>
                            <template
                                v-if="Object.keys(promotionList).length > 0 && promotionList[item.productId] && promotionList[item.productId].activityInfo"
                            >
                                <view class="flex activity-box">
                                    <activityCard
                                        v-for="subItem in promotionList[item.productId].activityInfo"
                                        :key="subItem.promotionId"
                                        :activity-info="subItem"
                                    />
                                </view>
                            </template>

                            <view class="action">
                                <view class="pricenum">
                                    <template v-if="type === 'exchange'">
                                        <view class="exchange-box">
                                            <format-price
                                                :font-style="{ fontSize: '32rpx' }"
                                                :currency-style="{
                                                    fontSize: '22rpx'
                                                }"
                                                :decimals-style="{
                                                    fontSize: '25rpx'
                                                }"
                                                :price-data="item.discountsPrice"
                                            />
                                            <text class="exchange-icon">+</text>
                                            <image class="exchange-img" :src="staticResource('exchange/exchange.png')" />
                                            <text class="exchange-text">{{ item.exchangeIntegral }}</text>
                                        </view>
                                    </template>
                                    <template v-else>
                                        <view class="price-main">
                                            <format-price
                                                :font-style="{ fontSize: '32rpx' }"
                                                :currency-style="{
                                                    fontSize: '22rpx'
                                                }"
                                                :decimals-style="{
                                                    fontSize: '25rpx'
                                                }"
                                                :price-data="currentPrice(item)"
                                            />
                                        </view>
                                        <view v-if="variant === 'cate' && (strikePrice(item) || extraMarketPrice(item))" class="price-sub">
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
                                    </template>
                                </view>

                                <view class="buy_btn" @click.stop="handleBuy(item)">
                                    <template v-if="item.isCheck">
                                        <up-loading-icon size="22" mode="circle" color="#ffffff" />
                                    </template>
                                    <template v-else>
                                        <template v-if="type === 'exchange'">
                                            <!-- <view class="exchange-btn">兑换</view> -->
                                        </template>
                                        <template v-else>
                                            <text v-if="variant === 'cate'" class="iconfont-h5 icon-gouwuche3 buy_btn_icon" />
                                            <text v-else class="iconfont-h5 icon-gouwuche3 buy_btn_icon" />
                                        </template>
                                    </template>
                                </view>
                            </view>
                        </view>
                    </view>
                </slot>
            </template>
        </view>
        <view id="right-item" class="masonry-item">
            <template v-for="item in rightList" :key="item.productId || item.id">
                <slot name="right" :item="item">
                    <view class="item-li" @click="toPage(item)">
                        <view class="photo">
                            <image v-if="variant === 'cate'" class="cate-photo" :src="item.picThumb" mode="aspectFill" lazy-load />
                            <text v-if="variant === 'cate' && promoTag(item)" class="photo-tag">{{ $t(promoTag(item)) }}</text>
                            <tig-lazy-image v-else :src="item.picThumb" :mode="imageMode" />
                            <view class="product-status-box">
                                <view v-if="item.productSku && item.productSku.length === 0 && item.productStock == 0" class="outsale">{{ $t("已售罄") }}</view>
                            </view>
                        </view>
                        <view class="info">
                            <view class="detail">
                                {{ item.productName }}
                            </view>
                            <view v-if="Object.keys(promotionList).length > 0" class="flex activity-box">
                                <template v-if="promotionList[item.productId] && promotionList[item.productId].activityInfo">
                                    <activityCard
                                        v-for="subItem in promotionList[item.productId].activityInfo"
                                        :key="subItem.promotionId"
                                        :activity-info="subItem"
                                    />
                                </template>
                            </view>

                            <view class="action">
                                <view class="pricenum">
                                    <template v-if="type === 'exchange'">
                                        <view class="exchange-box">
                                            <format-price
                                                :font-style="{ fontSize: '32rpx' }"
                                                :currency-style="{
                                                    fontSize: '22rpx'
                                                }"
                                                :decimals-style="{
                                                    fontSize: '25rpx'
                                                }"
                                                :price-data="item.discountsPrice"
                                            />
                                            <text class="exchange-icon">+</text>
                                            <image class="exchange-img" :src="staticResource('exchange/exchange.png')" />
                                            <text class="exchange-text">{{ item.exchangeIntegral }}</text>
                                        </view>
                                    </template>
                                    <template v-else>
                                        <view class="price-main">
                                            <format-price
                                                :font-style="{ fontSize: '32rpx' }"
                                                :currency-style="{
                                                    fontSize: '22rpx'
                                                }"
                                                :decimals-style="{
                                                    fontSize: '25rpx'
                                                }"
                                                :price-data="currentPrice(item)"
                                            />
                                        </view>
                                        <view v-if="variant === 'cate' && (strikePrice(item) || extraMarketPrice(item))" class="price-sub">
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
                                    </template>
                                </view>

                                <view class="buy_btn" @click.stop="handleBuy(item)">
                                    <template v-if="item.isCheck">
                                        <up-loading-icon size="22" mode="circle" color="#ffffff" />
                                    </template>
                                    <template v-else>
                                        <template v-if="type === 'exchange'">
                                            <!-- <view class="exchange-btn">兑换</view> -->
                                        </template>
                                        <template v-else>
                                            <text v-if="variant === 'cate'" class="iconfont-h5 icon-gouwuche3 buy_btn_icon" />
                                            <text v-else class="iconfont-h5 icon-gouwuche3 buy_btn_icon" />
                                        </template>
                                    </template>
                                </view>
                            </view>
                        </view>
                    </view>
                </slot>
            </template>
        </view>
    </view>
        <specification ref="specificationRef" v-model="productId" :type="type" @add-card-succeed="getCallback" @load-end="loadEnd" @close="handleClose" />
    </view>
</template>

<script lang="ts" setup>
import { ref, type PropType, watch } from "vue";
import specification from "@/components/product/specification.vue";
import activityCard from "./activityCard.vue";
import { staticResource } from "@/utils";

const props = defineProps({
    commodityList: {
        type: Array as PropType<any[]>,
        default: () => []
    },
    promotionList: {
        type: Object as PropType<any>,
        default: () => ({})
    },
    type: {
        type: String,
        default: ""
    },
    imageMode: {
        type: String,
        default: "widthFix"
    },
    // 卡片变体：cate = 分类页圆角卡片样式（写在组件内部，避免小程序跨组件样式隔离失效）
    variant: {
        type: String,
        default: ""
    }
});

const emit = defineEmits(["callback"]);

const getCallback = () => {
    emit("callback");
};

const leftList = ref<any[]>([]);
const rightList = ref<any[]>([]);
const renderedCount = ref(0);

const cloneData = (data: any) => {
    return JSON.parse(JSON.stringify(data));
};

const appendItems = (items: any[]) => {
    const cloned: any[] = cloneData(items);
    cloned.forEach((item) => {
        item.isCheck = false;
        if (leftList.value.length <= rightList.value.length) {
            leftList.value.push(item);
        } else {
            rightList.value.push(item);
        }
    });
};

watch(
    () => props.commodityList,
    (newVal, oldVal) => {
        const list = Array.isArray(newVal) ? newVal : [];
        const oldArr = Array.isArray(oldVal) ? oldVal : [];
        // 调用方分页追加时使用 [...old, ...next]，首元素引用不变；切换分类/刷新时整体替换，需清空两列重建
        const isLoadMore = list.length > oldArr.length && oldArr.length > 0 && list[0] === oldArr[0] && renderedCount.value === oldArr.length;
        if (isLoadMore) {
            appendItems(list.slice(oldArr.length));
        } else {
            leftList.value = [];
            rightList.value = [];
            appendItems(list);
        }
        renderedCount.value = list.length;
    },
    {
        immediate: true
    }
);

const toPage = (item: any) => {
    let promotionItem, skuId, params;
    promotionItem = props.promotionList[item.productId];
    if (promotionItem && promotionItem.activityInfo && promotionItem.activityInfo.length > 0 && promotionItem.activityInfo[0].skuIds) {
        skuId = promotionItem.activityInfo[0].skuIds[0];
    }

    switch (props.type) {
        case "exchange":
            params = `id=${item.id}&type=exchange`;
            break;
        default:
            params = `id=${item.productId}`;
    }

    params = skuId ? `${params}&skuId=${skuId}` : params;

    uni.navigateTo({ url: "/pages/product/index?" + params });
};

const toNumber = (value: any) => {
    const num = Number(value);
    return Number.isFinite(num) ? num : 0;
};

// 展示价：优先接口补全的 price（首个 SKU 实际售价），兜底促销价/商品售价，避免缺字段时显示 0.00
const currentPrice = (item: any) => {
    if (item.price !== undefined && item.price !== null && item.price !== "") return toNumber(item.price);
    const promotePrice = toNumber(item.promotePrice);
    if (promotePrice > 0) return promotePrice;
    return toNumber(item.productPrice);
};

// 划线价：优先取原价/售价 productPrice（存在限时折扣、秒杀时高于当前价），否则取市场价 marketPrice
const strikePrice = (item: any) => {
    const price = currentPrice(item);
    const productPrice = toNumber(item.productPrice);
    const marketPrice = toNumber(item.marketPrice);
    if (productPrice > price) return productPrice;
    if (marketPrice > price) return marketPrice;
    return 0;
};

// 市场价（marketPrice）：已作为划线价展示时不重复展示
const extraMarketPrice = (item: any) => {
    const price = currentPrice(item);
    const marketPrice = toNumber(item.marketPrice);
    if (marketPrice <= price) return 0;
    return marketPrice === strikePrice(item) ? 0 : marketPrice;
};

// 促销标签：秒杀 / 限时折扣（低价来源于促销活动时才展示）
const promoTag = (item: any) => {
    const price = currentPrice(item);
    if (toNumber(item.isSeckill) === 1) return "秒杀";
    if (toNumber(item.isPromote) === 1 && toNumber(item.productPrice) > price) return "限时折扣";
    return "";
};

const productId = ref(0);
const specificationRef = ref();
const currentItem = ref<AnyObject>({});

const handleBuy = (item: any) => {
    if (item.isCheck) return;
    switch (props.type) {
        case "exchange":
            productId.value = item.id;
            break;
        default:
            productId.value = item.productId;
    }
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
</script>
<style lang="scss" scoped>
.masonry {
    width: 100%;
    display: grid;
    grid-template-columns: 1fr 1fr;
    grid-gap: 14rpx;
    .masonry-item {
        width: 100%;
        overflow: hidden;
        display: flex;
        flex-direction: column;
        overflow: hidden;
    }
}

.activity-box {
    height: 55rpx;
}

.item-li {
    width: 100%;
    margin-bottom: 15rpx;
    background: #fff;
    border-radius: 12rpx;
    overflow: hidden;
    padding-bottom: 10rpx;
}
.item-li .photo {
    padding: 20rpx;
    text-align: center;
    position: relative;
}
.item-li .photo image {
    width: 100%;
}
.item-li .info {
    background: #ffffff;
}

.item-li .info .detail {
    margin: 0 16rpx 10rpx;
    display: block;
    line-height: 40rpx;
    height: 80rpx;
    overflow: hidden;
    font-size: 26rpx;
    display: block;
    font-weight: bold;
    color: #2a3145;
    text-overflow: ellipsis;
    display: -webkit-box;
    display: -moz-box;
    -webkit-line-clamp: 2;
    -moz-line-clamp: 2;
    -webkit-box-orient: vertical;
    -moz-box-orient: vertical;
}

.item-li .info .detail .name {
    line-height: 40rpx;
    overflow: hidden;
    font-size: 26rpx;
    display: block;
    font-weight: bold;
    color: #2a3145;
    text-overflow: ellipsis;
    display: -webkit-box;
    display: -moz-box;
    -webkit-line-clamp: 2;
    -moz-line-clamp: 2;
    -webkit-box-orient: vertical;
    -moz-box-orient: vertical;
}
.item-li .info .shop {
    height: 50rpx;
    font-size: 26rpx;
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0 16rpx 10rpx;

    .shop-name {
        width: 55%;
        overflow: hidden;
        white-space: nowrap;
        text-overflow: ellipsis;
    }

    .shop-btn {
        display: flex;
        align-items: center;
        justify-content: center;

        .icon-youjiantou {
            font-size: 32rpx;
        }
    }
}
.item-li .info .action {
    padding: 0 16rpx 10rpx;
    display: flex;
    justify-content: space-between;
    align-items: center;
}

.item-li .info .price {
    font-weight: bold;
    display: inline-block;
    font-size: 30rpx;
}
.item-li .info .price text {
    font-size: 20rpx;
}

.item-li .buy_btn {
    // margin-right: 10rpx;
    // margin-top: 6rpx;
    color: var(--general);
    display: flex;
    align-items: center;
    justify-content: center;
    .buy_btn_icon {
        font-size: 42rpx;
    }

    .exchange-btn {
        font-size: 24rpx;
        background-color: var(--main-bg);
        border-radius: 20rpx;
        padding: 5rpx 10rpx;
        color: var(--main-text);
    }
}
.item-li .buy_btn image {
    width: 100%;
    height: 100%;
}

.list-cart .buy_btn {
    display: none;
}
.list-overseas {
    background: #fff;
    -webkit-box-shadow: 0 5px 15px 0 rgba(0, 0, 0, 0.05);
    box-shadow: 0 5px 15px 0 rgba(0, 0, 0, 0.05);
}

.product-status-box {
    width: 100%;
    height: 100%;
    position: absolute;
    left: 0;
    top: 0;
    z-index: 10;
    display: flex;
    align-items: center;
    justify-content: center;

    .outsale {
        width: 50%;
        height: 50%;
        line-height: 180rpx;
        background: rgba(0, 0, 0, 0.4);
        font-size: 38rpx;
        color: #ffffff;
        letter-spacing: 0;
        border-radius: 100%;
        display: flex;
        align-items: center;
        justify-content: center;
    }
}

.pricenum {
    color: var(--price, var(--general));
    height: inherit;

    .exchange-box {
        display: flex;
        align-items: center;
        .exchange-img {
            width: 30rpx;
            height: 30rpx;
            padding-right: 5rpx;
        }
        .exchange-icon {
            padding: 0 5rpx;
        }
        .exchange-text {
            font-size: 28rpx;
        }
    }
}

// 分类页卡片变体（仅 variant="cate" 时生效，不影响首页/搜索等默认瀑布流）
.masonry.masonry-cate {
    padding: 20rpx 20rpx 24rpx;
    box-sizing: border-box;
    grid-gap: 18rpx;
    align-items: start;

    .masonry-item {
        overflow: visible;
    }

    .item-li {
        margin-bottom: 18rpx;
        border: 1rpx solid #edf0f5;
        border-radius: 18rpx;
        padding-bottom: 20rpx;
        box-shadow: 0 6rpx 20rpx rgba(24, 32, 48, 0.05);
    }

    .item-li .photo {
        padding: 0;
        // 列表卡片宽 (750 - 20*2 - 18) / 2 = 346rpx，按 1:1 展示方形缩略图，避免裁掉图片顶部
        height: 346rpx;
        overflow: hidden;
        background-color: #f2f3f5;

        .cate-photo {
            width: 100%;
            height: 346rpx;
            display: block;
        }
        .photo-tag {
            position: absolute;
            left: 12rpx;
            top: 12rpx;
            z-index: 5;
            height: 34rpx;
            line-height: 34rpx;
            padding: 0 12rpx;
            border-radius: 8rpx;
            font-size: 20rpx;
            font-weight: 600;
            color: var(--main-text, #1f2329);
            background: var(--main-bg, #D7C8AA);
            box-shadow: 0 2rpx 8rpx rgba(24, 32, 48, 0.12);
        }
    }

    .item-li .info .detail {
        margin: 18rpx 18rpx 10rpx;
        font-size: 26rpx;
        font-weight: 500;
        line-height: 36rpx;
        height: 72rpx;
        color: #1f2532;
    }

    .item-li .info .action {
        padding: 6rpx 18rpx 0;
        gap: 8rpx;
    }

    .pricenum {
        min-width: 0;
        overflow: hidden;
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
            gap: 8rpx;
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

    .item-li .buy_btn {
        width: 48rpx;
        height: 48rpx;
        flex-shrink: 0;
        border-radius: 50%;
        background-color: var(--main-bg);

        .buy_btn_icon {
            font-size: 26rpx;
            color: var(--main-text);
        }
    }

    .product-status-box .outsale {
        width: auto;
        height: auto;
        line-height: normal;
        padding: 12rpx 22rpx;
        border-radius: 40rpx;
        font-size: 24rpx;
        background-color: rgba(31, 37, 50, 0.55);
    }

    .activity-box {
        margin: 0 18rpx;
        height: auto;
        min-height: 30rpx;
    }
}
</style>
