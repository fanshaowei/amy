<template>
    <view class="search-box">
        <view v-if="needMenu" class="btn-box" @click="$emit('menu')">
            <text class="iconfont-h5 icon-shouye" />
        </view>
        <view class="search-content" @click="$emit('search')">
            <text class="iconfont-h5 icon-sousuo1" />
            <text class="placeholder-text">{{ $t(placeholder) }}</text>
        </view>
    </view>
</template>

<script setup lang="ts">
const props = defineProps({
    placeholder: {
        type: String,
        default: "搜索商品"
    },
    needMenu: {
        type: Boolean,
        default: false
    }
});
const emit = defineEmits(["menu", "search"]);
</script>

<style lang="scss" scoped>
.search-box {
    width: 100%;
    height: 90rpx;
    box-sizing: border-box;
    padding: 8rpx 24rpx 18rpx;
    display: flex;
    align-items: center;
    background-color: #fff;

    .btn-box {
        width: 60rpx;
        height: 60rpx;
        flex-shrink: 0;
        border-radius: 50%;
        display: flex;
        align-items: center;
        justify-content: center;
        margin-right: 18rpx;
        margin-left: -8rpx;
        transition: background-color 0.2s;

        &:active {
            background-color: #f3f4f6;
        }

        .icon-shouye {
            font-size: 40rpx;
            color: #2f3642;
        }
    }

    .search-content {
        flex: 1;
        height: 62rpx;
        background-color: #f5f6f8;
        border-radius: 62rpx;
        display: flex;
        align-items: center;
        padding: 0 26rpx;
        box-sizing: border-box;

        .placeholder-text {
            font-size: 25rpx;
            color: #9aa1ad;
            margin-left: 12rpx;
        }

        .icon-sousuo1 {
            font-size: 28rpx;
            color: #8b92a0;
        }
    }
}
</style>
