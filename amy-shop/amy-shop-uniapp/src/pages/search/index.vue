<template>
    <tig-layout :title="navbarTitle" :custom-back="true" @back="handleBack">
        <view class="search-page" :style="searchThemeStyle">
            <view class="search-warp">
                <view class="search-input">
                    <text class="iconfont icon-neirongsousuo" />
                    <input
                        v-model="keyWords"
                        :focus="true"
                        type="text"
                        :placeholder="$t('点击搜索商品')"
                        placeholder-class="placeholder"
                        confirm-type="search"
                        @confirm="searchSubmit"
                    />
                </view>
                <view class="search-btn" @click="searchSubmit">{{ $t("搜索") }}</view>
            </view>

            <view class="history-card">
                <view class="history-head">
                    <view class="head-left">
                        <view class="head-bar" />
                        <text class="head-title">{{ $t("搜索历史") }}</text>
                    </view>
                    <view v-if="searchHistory.length" class="clear-btn" @click.stop="clearHistory">
                        <text class="iconfont-h5 icon-shanchu" />
                        <text class="clear-text">{{ $t("清空") }}</text>
                    </view>
                </view>
                <view v-if="searchHistory.length" class="history-list">
                    <view v-for="(item, index) in searchHistory" :key="index" class="history-tag line1" @click="handleSearch(item)">{{ item }}</view>
                </view>
                <view v-else class="history-empty">{{ $t("暂无搜索历史，快去搜索心仪的商品吧") }}</view>
            </view>
        </view>
    </tig-layout>
</template>

<script lang="ts" setup>
import { ref, computed } from "vue";
import { onLoad } from "@dcloudio/uni-app";
import { useI18n } from "vue-i18n";
import { redirect } from "@/utils";
import { buildThemeSurfaceStyle } from "@/utils/themeColor";
import { useThemeStore } from "@/store/theme";

const { t } = useI18n();

const themeStore = useThemeStore();

const searchThemeStyle = computed(() => buildThemeSurfaceStyle(themeStore.themeStyle, "sx"));

const navbarTitle = ref("搜索商品");

const keyWords = ref("");

const searchHistory = ref<any[]>([]);

const shopId = ref("");

onLoad(() => {
    if (uni.getStorageSync("searchHistory")) {
        searchHistory.value = uni.getStorageSync("searchHistory");
    }
});
const searchSubmit = () => {
    if (keyWords.value) {
        searchHistory.value.unshift(keyWords.value);
        searchHistory.value = [...new Set(searchHistory.value)];
        if (searchHistory.value.length > 10) {
            searchHistory.value.splice(10, searchHistory.value.length - 10);
        }
        uni.setStorageSync("searchHistory", searchHistory.value);
        handleSearch(keyWords.value);
    } else {
        uni.showToast({
            title: t("请输入搜索内容"),
            icon: "none"
        });
    }
};
const clearHistory = () => {
    searchHistory.value = [];
    uni.removeStorageSync("searchHistory");
};

const handleSearch = (item: any) => {
    let url = `/pages/search/result?keyWords=${item}`;
    redirect({
        url
    });
};

const handleBack = () => {
    uni.switchTab({
        url: "/pages/index/index"
    });
};
</script>
<style lang="scss" scoped>
.search-page {
    min-height: 100vh;
    box-sizing: border-box;
    padding: 24rpx 24rpx 40rpx;
    background: var(--vice-bg, #f6f4f1);
}

.search-warp {
    display: flex;
    align-items: center;
}

.search-input {
    flex: 1;
    min-width: 0;
    height: 76rpx;
    padding: 0 26rpx;
    box-sizing: border-box;
    display: flex;
    align-items: center;
    background: #fff;
    border: 1rpx solid var(--sx-tint-strong, rgba(129, 104, 55, 0.18));
    border-radius: 999rpx;
    box-shadow: 0 8rpx 22rpx rgba(31, 35, 41, 0.05);

    .iconfont {
        flex-shrink: 0;
        margin-right: 12rpx;
        font-size: 32rpx;
        color: var(--sx-accent, #816837);
    }

    input {
        flex: 1;
        min-width: 0;
        height: 100%;
        font-size: 27rpx;
        color: #1f2329;
    }

    .placeholder {
        color: #a3a9b3;
    }
}

.search-btn {
    flex-shrink: 0;
    width: 132rpx;
    height: 76rpx;
    margin-left: 16rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 28rpx;
    font-weight: 600;
    color: var(--sx-ink, #1f2329);
    background: linear-gradient(135deg, var(--sx-start, #D7C8AA) 0%, var(--sx-end, #ACA088) 100%);
    border-radius: 999rpx;
    box-shadow: 0 8rpx 18rpx var(--sx-shadow, rgba(129, 104, 55, 0.28));
}

.history-card {
    margin-top: 24rpx;
    padding: 28rpx 26rpx 20rpx;
    background: #fff;
    border-radius: 28rpx;
    border: 1rpx solid rgba(31, 35, 41, 0.04);
    box-shadow: 0 8rpx 24rpx rgba(31, 35, 41, 0.05);
}

.history-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
}

.head-left {
    display: flex;
    align-items: center;
}

.head-bar {
    width: 8rpx;
    height: 28rpx;
    margin-right: 12rpx;
    border-radius: 4rpx;
    background: var(--sx-accent, #816837);
}

.head-title {
    font-size: 28rpx;
    font-weight: 600;
    color: #1f2329;
}

.clear-btn {
    display: flex;
    align-items: center;
    height: 48rpx;
    padding: 0 18rpx;
    border-radius: 999rpx;
    background: var(--sx-tint, rgba(129, 104, 55, 0.1));
    color: var(--sx-accent, #816837);

    .iconfont-h5 {
        font-size: 22rpx;
        margin-right: 6rpx;
    }

    .clear-text {
        font-size: 22rpx;
        line-height: 1;
    }
}

.history-list {
    display: flex;
    flex-wrap: wrap;
    padding-top: 4rpx;
}

.history-tag {
    max-width: 100%;
    box-sizing: border-box;
    height: 62rpx;
    line-height: 60rpx;
    margin: 16rpx 16rpx 0 0;
    padding: 0 26rpx;
    font-size: 25rpx;
    color: #4a5160;
    background: var(--sx-tint, rgba(129, 104, 55, 0.1));
    border: 1rpx solid var(--sx-tint-strong, rgba(129, 104, 55, 0.18));
    border-radius: 999rpx;
}

.history-empty {
    padding: 36rpx 0 22rpx;
    text-align: center;
    font-size: 24rpx;
    color: #9aa0ab;
}
</style>
