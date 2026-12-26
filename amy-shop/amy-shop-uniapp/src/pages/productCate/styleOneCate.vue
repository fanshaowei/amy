<template>
    <view>
        <tig-navbar :show-left="false" title="产品分类" />
        <search :need-menu="true" @menu="handleMenu" @search="handleSearch" />

        <view class="sort-body" :style="{ height: bodyHeight }">
            <!-- 左侧一级分类 -->
            <view class="side">
                <scroll-view scroll-y="true" class="side-scroll">
                    <view class="side-list">
                        <view
                            class="side-item"
                            :class="{ active: catId === 0 }"
                            hover-class="side-item-hover"
                            @click="changeCat(0)"
                        >
                            <view class="side-icon-placeholder">荐</view>
                            <text class="side-text">{{ $t("推荐") }}</text>
                        </view>
                        <view
                            v-for="item in cateList"
                            :key="item.categoryId"
                            class="side-item"
                            :class="{ active: catId === item.categoryId }"
                            hover-class="side-item-hover"
                            @click="changeCat(item.categoryId)"
                        >
                            <image
                                v-if="item.categoryPic"
                                class="side-icon"
                                :src="String(item.categoryPic)"
                                mode="aspectFit"
                                lazy-load
                            />
                            <view v-else class="side-icon-placeholder">{{ (item.categoryName || "").slice(0, 1) }}</view>
                            <text class="side-text">{{ item.categoryName }}</text>
                        </view>
                    </view>
                </scroll-view>
            </view>

            <!-- 右侧分类宫格 -->
            <view class="main">
                <view v-if="loading" class="loading-box">
                    <up-loading-icon mode="circle" />
                </view>
                <scroll-view
                    v-else
                    scroll-y="true"
                    class="main-scroll"
                    :scroll-top="mainScrollTop"
                    :scroll-with-animation="true"
                    @scroll="handleScroll"
                >
                    <view class="main-inner">
                        <view class="section-head">
                            <view class="section-title">{{ catId === 0 ? $t("热门推荐") : currentTopCate?.categoryName }}</view>
                            <view class="section-sub">
                                {{ catId === 0 ? $t("为你精选热门分类") : $t("共") + " " + childGroups.length + " " + $t("个分类") }}
                            </view>
                        </view>

                        <!-- 推荐：热门分类 -->
                        <template v-if="catId === 0">
                            <view v-if="hotCat.length" class="cate-card">
                                <view class="card-header">
                                    <view class="card-title">{{ $t("热门分类") }}</view>
                                </view>
                                <view class="cate-grid">
                                    <view
                                        v-for="item in hotCat"
                                        :key="item.categoryId"
                                        class="cate-tile"
                                        hover-class="tile-hover"
                                        @click="goResult(item.categoryId)"
                                    >
                                        <view class="pic-wrap">
                                            <tig-lazy-image v-if="item.categoryPic" :src="String(item.categoryPic)" mode="aspectFill" />
                                            <view v-else class="pic-placeholder">
                                                <text class="placeholder-text line2">{{ item.categoryName }}</text>
                                            </view>
                                        </view>
                                        <view class="tile-name line1">{{ item.categoryName }}</view>
                                    </view>
                                </view>
                            </view>
                            <view v-else class="cta-card">
                                <view class="cta-desc">{{ $t("去看看商城精选好物") }}</view>
                                <view class="cta-btn" @click="goResult(0)">{{ $t("查看全部商品") }}</view>
                            </view>
                        </template>

                        <!-- 分类：二级分组 + 三级宫格 -->
                        <template v-else>
                            <template v-if="childGroups.length">
                                <view v-for="cat in childGroups" :key="cat.categoryId" class="cate-card">
                                    <view class="card-header" @click="goResult(cat.categoryId)">
                                        <view class="card-title">{{ cat.categoryName }}</view>
                                        <view class="card-more">
                                            <text>{{ $t("查看全部") }}</text>
                                            <text class="iconfont-h5 icon-youjiantou more-icon" />
                                        </view>
                                    </view>
                                    <view class="cate-grid">
                                        <view
                                            v-for="child in getGroupItems(cat)"
                                            :key="child.categoryId"
                                            class="cate-tile"
                                            hover-class="tile-hover"
                                            @click="goResult(child.categoryId)"
                                        >
                                            <view class="pic-wrap">
                                                <tig-lazy-image v-if="child.categoryPic" :src="String(child.categoryPic)" mode="aspectFill" />
                                                <view v-else class="pic-placeholder">
                                                    <text class="placeholder-text line2">{{ child.categoryName }}</text>
                                                </view>
                                            </view>
                                            <view class="tile-name line1">{{ child.categoryName }}</view>
                                        </view>
                                    </view>
                                </view>
                            </template>
                            <view v-else class="cta-card">
                                <view class="cta-desc">{{ $t("该分类下暂无子分类，直接查看全部商品吧") }}</view>
                                <view class="cta-btn" @click="goResult(catId)">{{ $t("查看全部商品") }}</view>
                            </view>
                        </template>
                    </view>
                </scroll-view>
            </view>
        </view>
    </view>
</template>

<script lang="ts" setup>
import { computed, nextTick, ref } from "vue";
import search from "./src/search.vue";
import { getCategoryAll, getCategoryHot } from "@/api/productCate/productCate";
import { redirect } from "@/utils";
import type { filterSeleted } from "@/types/productCate/productCate";

const catId = defineModel("catId", {
    type: Number,
    default: 0
});

const props = defineProps({
    height: {
        type: [Number, String],
        default: "0px"
    }
});

const cateList = ref<filterSeleted[]>([]);
const hotCat = ref<filterSeleted[]>([]);
const loading = ref(true);
const mainScrollTop = ref(0);
const lastScrollTop = ref(0);

const bodyHeight = computed(() => `calc(${props.height} - 90rpx)`);

const currentTopCate = computed(() => cateList.value.find((item) => item.categoryId === catId.value));

// 右侧分组直接由 cateList 计算得出，兼容带 categoryId 参数直接进入页面的场景
const childGroups = computed<filterSeleted[]>(() => {
    if (!catId.value) return [];
    return currentTopCate.value?.children || [];
});

const getGroupItems = (cat: filterSeleted) => {
    return cat.children && cat.children.length ? cat.children : [cat];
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

const goResult = (id: number) => {
    uni.navigateTo({
        url: "/pages/search/result?categoryId=" + id
    });
};

const handleScroll = (e: any) => {
    lastScrollTop.value = e.detail.scrollTop || 0;
};

const changeCat = (id: number) => {
    if (id === catId.value) return;
    catId.value = id;
    mainScrollTop.value = lastScrollTop.value;
    nextTick(() => {
        mainScrollTop.value = 0;
    });
};

const fetchCateAll = async () => {
    try {
        const result = await getCategoryAll();
        cateList.value = result || [];
    } catch (err) {
        console.error(err);
    }
};

const fetchHotCat = async () => {
    try {
        const result = await getCategoryHot();
        hotCat.value = result || [];
    } catch (err) {
        console.error(err);
    }
};

const initData = async () => {
    loading.value = true;
    await Promise.all([fetchCateAll(), fetchHotCat()]);
    loading.value = false;
};

initData();
</script>

<style lang="scss" scoped>
.sort-body {
    display: flex;
    width: 100%;
    overflow: hidden;
}

.side {
    width: 160rpx;
    height: 100%;
    flex-shrink: 0;
    background-color: #f6f6f6;

    .side-scroll {
        height: 100%;
        box-sizing: border-box;
    }

    .side-list {
        padding: 12rpx 0 40rpx;
        box-sizing: border-box;
    }

    .side-item {
        position: relative;
        box-sizing: border-box;
        width: 100%;
        min-height: 172rpx;
        margin: 0 0 6rpx;
        padding: 18rpx 6rpx;
        border-radius: 0;
        background-color: transparent;
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        text-align: center;

        .side-icon {
            width: 72rpx;
            height: 72rpx;
            flex-shrink: 0;
            display: block;
            border-radius: 13rpx;
            overflow: hidden;
        }

        .side-icon-placeholder {
            width: 68rpx;
            height: 68rpx;
            border-radius: 16rpx;
            background-color: var(--vice-bg);
            color: var(--general);
            font-size: 26rpx;
            font-weight: 600;
            line-height: 68rpx;
            text-align: center;
        }

        .side-text {
            margin-top: 8rpx;
            font-size: 22rpx;
            line-height: 30rpx;
            color: #333333;
            font-weight: 400;
            width: 100%;
            overflow: hidden;
            display: -webkit-box;
            -webkit-line-clamp: 2;
            -webkit-box-orient: vertical;
            word-break: break-word;
        }

        &.active {
            background-color: #ffffff;
            background-image:
                radial-gradient(circle at 0 0, #f6f6f6 0, #f6f6f6 21.6rpx, #ffffff 22.4rpx),
                radial-gradient(circle at 0 100%, #f6f6f6 0, #f6f6f6 21.6rpx, #ffffff 22.4rpx),
                radial-gradient(circle at 100% 100%, #ffffff 0, #ffffff 21.6rpx, #f6f6f6 22.4rpx),
                radial-gradient(circle at 100% 0, #ffffff 0, #ffffff 21.6rpx, #f6f6f6 22.4rpx),
                linear-gradient(#f6f6f6, #f6f6f6),
                linear-gradient(#f6f6f6, #f6f6f6),
                linear-gradient(#ffffff, #ffffff);
            background-size:
                22rpx 22rpx,
                22rpx 22rpx,
                22rpx 22rpx,
                22rpx 22rpx,
                calc(100% - 22rpx) 22rpx,
                calc(100% - 22rpx) 22rpx,
                100% 100%;
            background-position:
                100% 0,
                100% 100%,
                0 22rpx,
                0 calc(100% - 44rpx),
                0 0,
                0 100%,
                0 0;
            background-repeat: no-repeat;

            .side-text {
                color: var(--general);
                font-weight: 700;
            }
        }
    }

    .side-item-hover {
        opacity: 0.85;
    }
}

.main {
    position: relative;
    flex: 1;
    width: calc(100% - 160rpx);
    height: 100%;
    background-color: #ffffff;

    .main-scroll {
        height: 100%;
        box-sizing: border-box;
    }

    .main-inner {
        padding: 24rpx 20rpx 30rpx;
        box-sizing: border-box;
    }

    .loading-box {
        height: 100%;
        display: flex;
        align-items: center;
        justify-content: center;
    }
}

.section-head {
    display: flex;
    align-items: baseline;
    justify-content: space-between;
    padding: 4rpx 8rpx 20rpx;
    box-sizing: border-box;

    .section-title {
        font-size: 32rpx;
        font-weight: 600;
        color: #1f2532;
        line-height: 44rpx;
    }

    .section-sub {
        font-size: 22rpx;
        color: #9aa1ad;
    }
}

.cate-card {
    background-color: #ffffff;
    border: 1rpx solid #edf0f5;
    border-radius: 20rpx;
    padding: 24rpx 20rpx 28rpx;
    margin-bottom: 20rpx;
    box-shadow: 0 6rpx 20rpx rgba(24, 32, 48, 0.05);

    .card-header {
        display: flex;
        align-items: center;
        justify-content: space-between;
        margin-bottom: 24rpx;

        .card-title {
            position: relative;
            font-size: 28rpx;
            font-weight: 600;
            color: #222833;
            line-height: 40rpx;
            padding-left: 18rpx;

            &::before {
                content: "";
                position: absolute;
                left: 0;
                top: 50%;
                transform: translateY(-50%);
                width: 6rpx;
                height: 26rpx;
                border-radius: 6rpx;
                background-color: var(--general);
            }
        }

        .card-more {
            display: flex;
            align-items: center;
            font-size: 23rpx;
            color: #9aa1ad;

            .more-icon {
                font-size: 22rpx;
                margin-left: 4rpx;
            }
        }
    }
}

.cate-grid {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    grid-row-gap: 26rpx;
    grid-column-gap: 12rpx;
}

.cate-tile {
    display: flex;
    flex-direction: column;
    align-items: center;
    min-width: 0;

    .pic-wrap {
        width: 132rpx;
        height: 132rpx;
        border-radius: 20rpx;
        overflow: hidden;
        background-color: #f4f5f7;
    }

    .pic-placeholder {
        width: 100%;
        height: 100%;
        box-sizing: border-box;
        padding: 12rpx 10rpx;
        display: flex;
        align-items: center;
        justify-content: center;
        background-color: var(--vice-bg);
        color: var(--general);

        .placeholder-text {
            font-size: 23rpx;
            line-height: 31rpx;
            font-weight: 500;
            text-align: center;
        }
    }

    .tile-name {
        margin-top: 14rpx;
        width: 100%;
        font-size: 24rpx;
        line-height: 34rpx;
        color: #333a47;
        text-align: center;
        box-sizing: border-box;
        padding: 0 4rpx;
    }
}

.tile-hover {
    opacity: 0.75;
}

.cta-card {
    background-color: #ffffff;
    border-radius: 20rpx;
    padding: 56rpx 30rpx;
    text-align: center;

    .cta-desc {
        font-size: 25rpx;
        color: #8b92a0;
        margin-bottom: 28rpx;
    }

    .cta-btn {
        display: inline-block;
        padding: 14rpx 44rpx;
        border-radius: 44rpx;
        font-size: 26rpx;
        background-color: var(--main-bg);
        color: var(--main-text);
    }
}
</style>
