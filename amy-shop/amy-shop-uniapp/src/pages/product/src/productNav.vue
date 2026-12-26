<template>
    <view class="product-nav">
        <view class="product-nav-container">
            <view
                class="product-nav-left product-nav-icon"
                :class="{ 'nav-icon-light': modelValue > contentThresholdValue }"
                hover-class="nav-icon-hover"
                @click="handleBack"
            >
                <text class="iconfont icon-houtui" :class="{ change: modelValue > contentThresholdValue }" />
            </view>

            <view class="product-nav-middle" :style="{ opacity: contentOpacity }">
                <view
                    v-for="item in moduleList"
                    :key="item.label"
                    class="middle-text"
                    :class="{ active: item.value === activeModule }"
                    @click="handleClick(item.value)"
                    >{{ $t(item.label) }}</view
                >
            </view>
            <view
                class="product-nav-right product-nav-icon"
                :class="{ 'nav-icon-light': modelValue > contentThresholdValue }"
                hover-class="nav-icon-hover"
                @click="handelShowMenu"
            >
                <text class="iconfont-h5 icon-gengduo" :class="{ change: modelValue > contentThresholdValue }" />
            </view>
        </view>
    </view>
    <tig-menu v-model="showMenu" />
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { useConfigStore } from "@/store/config";
const configStore = useConfigStore();

const props = defineProps({
    modelValue: {
        type: Number,
        default: 0
    },
    activeModule: {
        type: String,
        default: ""
    },
    event: {
        type: Function,
        default: () => {}
    }
});
const emit = defineEmits(["update:modelValue", "update:activeModule"]);
const moduleList = ref([
    {
        label: "商品",
        value: ".product-area"
    },
    {
        label: "评价",
        value: ".evaluate-area"
    },
    {
        label: "详情",
        value: ".product-detail-area"
    }
]);
const contentThresholdValue = ref(250);
const contentOpacity = computed(() => {
    let opacity = 0;
    if (props.modelValue > contentThresholdValue.value) {
        opacity = 1;
    } else if (props.modelValue < contentThresholdValue.value && props.modelValue > 0) {
        opacity = props.modelValue / contentThresholdValue.value;
    }
    return opacity;
});

const handleClick = (val: string) => {
    emit("update:activeModule", val);
    props.event(val);
};
const showMenu = ref(false);
const handelShowMenu = () => {
    showMenu.value = true;
};
const handleBack = () => {
    // #ifdef H5
    history.back();
    // #endif

    // #ifndef H5
    uni.navigateBack();
    // #endif
};

const paddingTop = computed(() => {
    let num = configStore.saveTop + 10;
    // #ifdef MP-WEIXIN
    num = configStore.menuButtonInfo.top;
    // #endif
    return num + "px";
});

const iconInfo = computed(() => {
    return configStore.menuButtonInfo;
});
</script>

<style lang="scss" scoped>
.product-nav {
    position: fixed;
    left: 0;
    // top: v-bind(topNum);
    top: 0;
    z-index: 10;
    width: 100%;

    .product-nav-container {
        display: flex;
        position: relative;
        justify-content: center;
        width: 100%;

        .product-nav-icon {
            color: #fff;
            position: absolute;
            z-index: 20;
            width: 64rpx;
            height: 64rpx;
            border-radius: 50%;
            background-color: rgba(0, 0, 0, 0.22);
            display: flex;
            align-items: center;
            justify-content: center;
            padding-top: v-bind(paddingTop);
            transition: background-color 0.25s ease;
            // #ifdef MP-WEIXIN
            top: v-bind("iconInfo.top + 'px'");
            height: v-bind("iconInfo.height + 'px'");
            padding-top: 0;
            // #endif

            &.nav-icon-light {
                background-color: rgba(255, 255, 255, 0.92);
            }
        }

        .nav-icon-hover {
            opacity: 0.7 !important;
        }

        .product-nav-left {
            left: 20rpx;
            .icon-houtui {
                font-weight: bold;
                font-size: 36rpx;

                &.change {
                    color: #333;
                }
            }
        }

        .product-nav-right {
            right: 20rpx;
            // #ifdef MP-WEIXIN
            right: v-bind("iconInfo.width + 20 + 'px'");
            // #endif
            .icon-gengduo {
                font-size: 40rpx;
                &.change {
                    color: #333;
                }
            }
        }

        .product-nav-middle {
            box-sizing: content-box;
            padding: 10px 60rpx;
            display: flex;
            align-items: center;
            width: 100%;
            justify-content: space-around;
            font-size: 30rpx;
            background-color: #fff;
            box-shadow: 0 4rpx 16rpx rgba(17, 24, 39, 0.06);
            // #ifdef MP-WEIXIN
            height: v-bind("iconInfo.height + 'px'");
            padding-bottom: 0;
            padding-right: v-bind("iconInfo.width + 40 + 'px'");
            // #endif
            padding-top: v-bind(paddingTop);
            .middle-text {
                position: relative;
                color: #4b5563;

                &.active {
                    color: var(--pd-accent, var(--price, var(--general)));
                    font-weight: 700;
                }
            }
        }
    }
}
</style>
