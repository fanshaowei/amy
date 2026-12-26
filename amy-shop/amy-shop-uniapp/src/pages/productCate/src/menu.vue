<template>
    <view class="menu-content">
        <scroll-view scroll-y="true" class="menu-scroll">
            <view class="menu-list">
                <template v-for="(item, index) in menuList" :key="item.categoryId">
                    <view
                        class="menu-item"
                        :class="{ active: currentCateId === item.categoryId }"
                        hover-class="menu-item-hover"
                        @click="handleClick(item.categoryId)"
                    >
                        <image v-if="item.categoryPic" class="menu-icon" :src="String(item.categoryPic)" mode="aspectFit" lazy-load />
                        <view v-else class="menu-icon-placeholder">{{ (item.categoryName || "").slice(0, 1) }}</view>
                        <text class="menu-text">{{ item.categoryName }}</text>
                    </view>
                </template>
            </view>
        </scroll-view>
    </view>
</template>

<script setup lang="ts">
import { getCategoryList } from "@/api/productCate/productCate";
import type { filterSeleted } from "@/types/productCate/productCate";
import { shallowRef } from "vue";

const currentCateId = defineModel<number>("currentCateId");

const emit = defineEmits(["change"]);

const menuList = shallowRef<filterSeleted[]>([]);

const getMenuList = async () => {
    try {
        const result = await getCategoryList(0);
        menuList.value = result;
        currentCateId.value = result[0].categoryId;
    } catch (error) {
        console.error(error);
    }
};

getMenuList();

const handleClick = (id: number) => {
    if (id === currentCateId.value) return;
    currentCateId.value = id;
    emit("change", id);
};
</script>

<style lang="scss" scoped>
.menu-content {
    height: 100%;
    width: 100%;
    background-color: #f6f6f6;

    .menu-scroll {
        height: 100%;
        box-sizing: border-box;
    }

    .menu-list {
        padding: 12rpx 0 40rpx;
        box-sizing: border-box;
    }

    .menu-item {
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

        .menu-icon {
            width: 72rpx;
            height: 72rpx;
            flex-shrink: 0;
            display: block;
            border-radius: 13rpx;
            overflow: hidden;
        }

        .menu-icon-placeholder {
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

        .menu-text {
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

        /* 左外凸圆角(22rpx) + 右内凹弧(22rpx)，右侧整条白边融入内容区 */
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

            .menu-text {
                color: var(--general);
                font-weight: 700;
            }
        }
    }

    .menu-item-hover {
        opacity: 0.85;
    }
}
</style>
