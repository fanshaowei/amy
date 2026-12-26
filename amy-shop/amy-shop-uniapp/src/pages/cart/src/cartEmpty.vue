<template>
    <view class="noCart">
        <view class="pictrue"><image lazy-load :src="staticResource('cart_empty.png')" /></view>
        <view class="noCart_text">{{ $t("购物车内还没商品哦，去逛逛吧") }}~</view>
    </view>
</template>

<script setup lang="ts">
import { staticResource } from "@/utils";
</script>

<style lang="scss" scoped>
.noCart {
    padding: 80rpx 24rpx 90rpx;
    margin: 24rpx;
    background-color: #fff;
    border-radius: 28rpx;
    box-shadow: 0 8rpx 24rpx rgba(17, 24, 39, 0.05);
}
.noCart .pictrue {
    width: 260rpx;
    height: 260rpx;
    margin: 0 auto;
    padding: 36rpx;
    box-sizing: border-box;
    border-radius: 50%;
    background: var(--ct-tint, rgba(129, 104, 55, 0.1));
    display: flex;
    align-items: center;
    justify-content: center;
}
.noCart .pictrue image {
    width: 100%;
    height: 100%;
}
.noCart .noCart_text {
    text-align: center;
    padding-top: 30rpx;
    font-size: 26rpx;
    color: var(--ct-ink-faint, #8a8f99);
}
</style>
