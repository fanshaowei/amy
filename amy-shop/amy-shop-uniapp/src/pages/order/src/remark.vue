<template>
    <view class="remark">
        <view class="remark-title">{{ $t("备注") }}</view>
        <view class="remark-content">
            <up-input v-model="remark" :placeholder="$t('备注建议提前协商（250字以内）')" border="none" input-align="right" maxlength="250" :clearable="true" />
        </view>
    </view>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";

const props = defineProps({
    modelValue: {
        type: String,
        default: ""
    }
});
const emit = defineEmits(["update:modelValue"]);
const remark = computed({
    get() {
        return props.modelValue;
    },
    set(val) {
        emit("update:modelValue", val);
    }
});
</script>

<style lang="scss" scoped>
.remark {
    border-radius: 18rpx;
    background: #fff;
    padding: 30rpx 32rpx;
    margin-top: 20rpx;
    display: flex;
    justify-content: space-between;
    align-items: center;
    height: 100%;

    .remark-content {
        width: 550rpx;
    }
}

/* ===== 提交订单视觉统一 ===== */
.remark {
    margin: 24rpx 24rpx 0;
    border-radius: 28rpx;
    box-shadow: 0 8rpx 24rpx rgba(17, 24, 39, 0.05);
    padding: 28rpx 32rpx;
}
.remark-title {
    display: flex;
    align-items: center;
    color: #1f2329;
    font-weight: 600;

    &::before {
        content: "";
        display: inline-block;
        width: 6rpx;
        height: 26rpx;
        margin-right: 12rpx;
        border-radius: 6rpx;
        background: var(--general);
        flex-shrink: 0;
    }
}
</style>
