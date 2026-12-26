<template>
    <view class="cate-box" :class="{ main: type === 'main' }">
        <scroll-view :scroll-x="true" class="cate-scroll" :scroll-with-animation="true" :scroll-left="scrollLeft" @scroll="handleScroll">
            <template v-for="item in menuList" :key="item.categoryId">
                <view v-if="item.categoryName" class="cate-item" @click="handleClick(item.categoryId)">
                    <view class="item-text" :class="{ active: item.categoryId === subCurrentCateId, main: type === 'main' }">
                        {{ item.categoryName }}
                    </view>
                </view>
            </template>
        </scroll-view>
        <view class="cate-btn" @click="handleShowPopup">
            <text class="iconfont-h5 icon-xiajiantou" :class="{ 'icon-xiajiantou1-copy': type === 'main' }" />
        </view>
        <tig-popup v-model:show="show" position="top" :z-index="999" :show-close="false" background-color="#fff" :custom-style="popupStyle">
            <view class="cate-popup">
                <view class="cate-popup-title">{{ catePopupTitle }}</view>
                <view class="cate-popup-list-box">
                    <view class="cate-popup-list">
                        <template v-for="item in menuList" :key="item.categoryId">
                            <view class="list-item popup-item" @click="handleClick(item.categoryId)">
                                <view class="item-text popup-text line1" :class="{ active: item.categoryId === subCurrentCateId, main: type === 'main' }">
                                    {{ item.categoryName }}
                                </view>
                            </view>
                        </template>
                    </view>
                </view>
                <view class="cate-popup-close" @click="show = false">{{ $t("点击收起") }}<text class="iconfont-h5 icon-xiajiantou1-copy" /></view>
            </view>
        </tig-popup>
    </view>
</template>

<script setup lang="ts">
import { computed, getCurrentInstance, ref, watch } from "vue";
import { getCategoryList } from "@/api/productCate/productCate";
import type { filterSeleted } from "@/types/productCate/productCate";
import { useI18n } from "vue-i18n";
const { t } = useI18n();

const props = defineProps({
    currentCateId: {
        type: Number
    },
    type: {
        type: String,
        default: ""
    }
});
const emit = defineEmits(["change"]);
const subCurrentCateId = defineModel("subCurrentCateId", {
    default: 0
});
const scrollLeft = ref(0);
const menuList = defineModel<filterSeleted[]>("menuList", {
    default: []
});
const getMenuList = async (id: number) => {
    try {
        const result = await getCategoryList(id);
        menuList.value = [{ categoryId: 0, categoryName: t("全部商品") }, ...result];
        emit("change");
        scrollLeft.value = 0;
    } catch (error) {
        console.error(error);
    }
};

const handleClick = (id: number) => {
    show.value = false;
    if (id === subCurrentCateId.value) return;
    subCurrentCateId.value = id;
    emit("change");
};

const handleScroll = (e: any) => {
    scrollLeft.value = e.detail.scrollLeft;
};

const instance = getCurrentInstance();
// 弹层顶部对齐二级分类栏上边缘（即搜索栏下方），避免原版从 top:0 弹出遮挡状态栏与导航标题
const popupTop = ref(0);
const popupStyle = computed(() => (popupTop.value > 0 ? { top: `${popupTop.value}px` } : {}));

const handleShowPopup = () => {
    if (!menuList.value.length) return;
    uni.createSelectorQuery()
        .in(instance?.proxy)
        .select(".cate-box")
        .boundingClientRect((rect: any) => {
            if (rect && typeof rect.top === "number" && rect.top > 0) {
                popupTop.value = rect.top;
            }
            show.value = true;
        })
        .exec();
};

const catePopupTitle = computed(() => {
    return menuList.value.find((item) => item.categoryId === subCurrentCateId.value)?.categoryName;
});

watch(
    () => props.currentCateId,
    async (newVal) => {
        if (newVal && newVal > 0) {
            await getMenuList(newVal);
        }
    }
);

const show = ref(false);
</script>

<style lang="scss" scoped>
.cate-box {
    width: 100%;
    height: 100rpx;
    position: relative;
    background-color: #fff;
    .cate-btn {
        position: absolute;
        right: 0;
        top: 0;
        width: 80rpx;
        height: 100%;
        background: linear-gradient(to right, rgba(255, 255, 255, 0), #ffffff 42%);
        display: flex;
        align-items: center;
        justify-content: flex-end;
        padding-right: 20rpx;
        box-sizing: border-box;
        z-index: 2;

        .icon-xiajiantou {
            font-size: 20rpx;
            color: #999999;
        }

        .icon-xiajiantou1-copy {
            font-size: 34rpx;
            color: #666666;
        }
    }

    .cate-scroll {
        width: 100%;
        white-space: nowrap;
        padding: 18rpx 0 14rpx;
        box-sizing: border-box;
    }

    .cate-item {
        display: inline-block;
        padding: 0;
        margin-right: 20rpx;
        vertical-align: top;

        &:first-child {
            margin-left: 24rpx;
        }

        &:last-child {
            margin-right: 100rpx;
        }
    }
    .popup-item {
        max-width: none;
    }
}

.item-text {
    box-sizing: border-box;
    height: 60rpx;
    line-height: 58rpx;
    padding: 0 28rpx;
    background-color: #f4f5f7;
    border: 1px solid transparent;
    border-radius: 60rpx;
    font-size: 25rpx;
    color: #606776;
    text-align: center;
    transition: background-color 0.2s ease, color 0.2s ease;

    &.popup-text {
        margin-right: 0;
        width: 100%;
        padding: 0 8rpx;
        font-size: 24rpx;
    }

    &.active {
        background-color: var(--tag-bg);
        color: var(--tag-text);
        border-color: var(--tag-text);
        font-weight: 500;
    }

    &.active.main {
        color: var(--main-text);
        background-color: var(--main-bg);
        border-color: var(--main-bg);
    }
}
.cate-popup {
    max-height: 56vh;
    padding: 0 28rpx;
    box-sizing: border-box;
    display: flex;
    flex-direction: column;

    .cate-popup-title {
        flex-shrink: 0;
        font-size: 30rpx;
        font-weight: 600;
        color: #222833;
        height: 96rpx;
        display: flex;
        align-items: center;
    }

    .cate-popup-list-box {
        flex: 1;
        min-height: 0;
        max-height: calc(56vh - 184rpx);
        padding-bottom: 20rpx;
        box-sizing: border-box;
        overflow: hidden;
        overflow-y: auto;
        .cate-popup-list {
            display: grid;
            grid-template-columns: repeat(4, 1fr);
            grid-gap: 20rpx 16rpx;
            .list-item {
                height: 60rpx;
            }
        }
    }

    .cate-popup-close {
        flex-shrink: 0;
        font-size: 24rpx;
        color: #999999;
        display: flex;
        align-items: center;
        justify-content: center;
        padding: 20rpx 0 28rpx;
        white-space: nowrap;

        .icon-xiajiantou1-copy {
            font-size: 26rpx;
            transform: rotate(180deg);
            margin-left: 4rpx;
        }
    }
}
</style>
