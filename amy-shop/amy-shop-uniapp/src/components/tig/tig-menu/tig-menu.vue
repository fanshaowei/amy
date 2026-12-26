<template>
    <tig-popup v-model:show="show" position="top" background-color="transparent" :show-close="false">
        <view class="menu-box">
            <view class="menu-safe-top" />

            <view class="menu-head">
                <view class="menu-head-left">
                    <view class="menu-title-bar" />
                    <view class="menu-title">{{ $t("快捷入口") }}</view>
                </view>
                <view class="menu-desc">{{ $t("一键前往常用页面") }}</view>
            </view>

            <view class="menu-divider" />

            <view class="menu-list">
                <view
                    v-for="(item, index) in menuList"
                    :key="index"
                    class="menu-item"
                    hover-class="menu-item-hover"
                    hover-stay-time="80"
                    @click="handelLink(item)"
                >
                    <view class="menu-item-icon">
                        <view :class="item.icon" />
                    </view>
                    <view class="menu-item-text">{{ $t(item.text) }}</view>
                </view>
            </view>
        </view>
    </tig-popup>
</template>

<script setup lang="ts">
import { computed } from "vue";
import { redirect } from "@/utils";
const props = defineProps({
    modelValue: {
        type: Boolean,
        default: false
    }
});
const emit = defineEmits(["update:modelValue"]);
const show = computed({
    get() {
        return props.modelValue;
    },
    set(val) {
        emit("update:modelValue", val);
    }
});

const menuList = [
    {
        icon: "iconfont-h5 icon-shouye",
        text: "首页",
        link: "/pages/index/index"
    },
    {
        icon: "iconfont-h5 icon-sousuo1",
        text: "搜索",
        link: "/pages/search/index"
    },
    {
        icon: "iconfont-h5 icon-wode",
        text: "个人中心",
        link: "/pages/user/index"
    },
    {
        icon: "iconfont-h5 icon-shoucang",
        text: "商品收藏",
        link: "/pages/user/collectProduct/index"
    },
    {
        // 倒计时图标属于 iconfont 族（不是 iconfont-h5），混用时务必带上对应基础类
        icon: "iconfont icon-daojishi",
        text: "查看足迹",
        link: "/pages/user/historyProduct/index"
    },
    {
        icon: "iconfont-h5 icon-tongzhi",
        text: "消息中心",
        link: "/pages/user/messageLog/index"
    }
];

const handelLink = (item: any) => {
    emit("update:modelValue", false);
    redirect({ url: item.link });
};
</script>

<style lang="scss" scoped>
.menu-box {
    padding: 0 32rpx 44rpx;
    border-radius: 0 0 28px 28px;
    box-shadow: 0 12px 40px rgba(17, 24, 39, 0.16);
    /* 顶部用主题浅色晕染，向下淡出到纯白，让抽屉更有品牌感 */
    background: linear-gradient(180deg, var(--primary-light-9, #f7f8fa) 0, #ffffff 280rpx);

    .menu-safe-top {
        height: var(--safe-top);
    }

    .menu-head {
        display: flex;
        align-items: center;
        justify-content: space-between;
        padding-top: 24rpx;

        .menu-head-left {
            display: flex;
            align-items: center;
        }

        /* 主题色竖条，作为标题的视觉锚点 */
        .menu-title-bar {
            width: 8rpx;
            height: 32rpx;
            border-radius: 4rpx;
            background-color: var(--general);
            margin-right: 14rpx;
        }

        .menu-title {
            font-size: 34rpx;
            line-height: 44rpx;
            font-weight: 700;
            color: #1f2329;
            letter-spacing: 1rpx;
        }

        .menu-desc {
            font-size: 22rpx;
            line-height: 30rpx;
            color: #a3a8b3;
        }
    }

    /* 渐隐分割线，比实线更轻 */
    .menu-divider {
        height: 1rpx;
        margin: 24rpx 0 32rpx;
        background: linear-gradient(90deg, rgba(17, 24, 39, 0) 0%, rgba(17, 24, 39, 0.08) 22%, rgba(17, 24, 39, 0.08) 78%, rgba(17, 24, 39, 0) 100%);
    }

    .menu-list {
        display: grid;
        /* 3 列 × 2 行，6 个入口正好排满，不留半行空档 */
        grid-template-columns: repeat(3, 1fr);
        column-gap: 24rpx;
        row-gap: 30rpx;

        .menu-item {
            display: flex;
            flex-direction: column;
            align-items: center;
            transition: transform 0.15s ease, opacity 0.15s ease;

            .menu-item-icon {
                width: 104rpx;
                height: 104rpx;
                border-radius: 28rpx;
                background-color: var(--primary-light-8, #f2f3f5);
                border: 1rpx solid var(--primary-light-7, #e9eaee);
                display: flex;
                align-items: center;
                justify-content: center;

                .iconfont,
                .iconfont-h5 {
                    font-size: 48rpx;
                    line-height: 1;
                    color: var(--general);
                }
            }

            .menu-item-text {
                margin-top: 16rpx;
                font-size: 26rpx;
                line-height: 36rpx;
                color: #4b5563;
                font-weight: 500;
            }
        }

        .menu-item-hover {
            transform: scale(0.94);
            opacity: 0.82;
        }
    }
}
</style>
