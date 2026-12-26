<template>
    <view class="tabbar-box">
        <view class="tabbar-container">
            <view class="tabbar">
                <template v-for="(item, index) in displayList" :key="index">
                    <view class="tabbar-item" @click="handleTabbar(item, index)">
                        <view class="tabbar-icon">
                            <image v-show="tabbarStore.currentActiveValue === index" class="tabbar-icon-img" :src="iconSrc(item, index, true)" @error="onIconError(index, true)" />
                            <image v-show="tabbarStore.currentActiveValue !== index" class="tabbar-icon-img" :src="iconSrc(item, index, false)" @error="onIconError(index, false)" />
                        </view>
                        <view class="tabbar-text" :class="{ active: tabbarStore.currentActiveValue === index }">{{ $t(item.text) }}</view>
                    </view>
                </template>
            </view>
        </view>
        <view class="placeholder" />
    </view>
</template>

<script setup lang="ts">
import { useTabbarStore } from "@/store/tabbar";
import { useThemeStore } from "@/store/theme";
import { redirect } from "@/utils";
import { urlFormat } from "@/utils/format";
import { imageFormat } from "@/utils/format";
import { computed, ref } from "vue";
import ico1 from "@/static/images/common/ico_1.png";
import ico2 from "@/static/images/common/ico_2.png";
import ico3 from "@/static/images/common/ico_3.png";
import ico4 from "@/static/images/common/ico_4.png";
import ico1h from "@/static/images/common/ico_1h.png";
import ico2h from "@/static/images/common/ico_2h.png";
import ico3h from "@/static/images/common/ico_3h.png";
import ico4h from "@/static/images/common/ico_4h.png";

const tabbarStore = useTabbarStore();
const themeStore = useThemeStore();

const props = defineProps({
    backgroundColor: {
        type: String,
        default: "#fff"
    },
    color: {
        type: String,
        default: "#000"
    },
    activeColor: {
        type: String,
        default: ""
    }
});

// 选中文字色默认跟随主题风格 --general；显式传入 activeColor 时优先使用传入值
const resolvedActiveColor = computed(() => props.activeColor || themeStore.themeStyle["--general"] || "#ea3c2d");

// 后台「主题风格」13 套成套配色（对齐 amy-spas-ui 小程序样式预设）的主色，
// 外加 c3a769 兼容当前线上金色主题；每个目录只放 4 张按主题着色的选中态图标，
// 常态图标全主题共用根目录的灰色一份，不重复打包。
const THEME_ICON_COLORS = new Set([
    "5b9bd5", "4fa8a8", "5fb89a", "74b372", "6e8eb7", "868ea0", "d7c8aa",
    "cac2b8", "d66a4f", "d9b871", "c09365", "9a82d4", "9072b3", "c3a769"
]);
const TABBAR_KEYS = ["home", "cate", "cart", "user"];

/** 系统默认导航图标的本地路径：常态共用灰色图，选中态按主题色取对应配色图 */
const themeIconPath = (general: string, key: string, active: boolean) =>
    active ? `/static/mini/tabbar/c-${general}/${key}_active.png` : `/static/mini/tabbar/${key}.png`;

// 系统默认导航图标跟随主题色切换配色版本，并直接使用随包内置的本地路径：
// 真机上 http 局域网图片会被域名/明文限制拦截，走远端只会显示红色默认兜底图标，
// 与开发者工具里的主题配色不一致。自定义上传的图标保持原样。
const displayList = computed(() =>
    tabbarStore.tabbarList.map((item: any) => {
        const general = String(themeStore.themeStyle["--general"] || "").toLowerCase().replace("#", "");
        if (!THEME_ICON_COLORS.has(general)) return item;
        const m = String(item.image || "").match(/\/static\/mini\/tabbar\/(?:c-[0-9a-f]{6}\/)?(home|cate|cart|user)(?:_active)?\.png/i);
        if (!m) return item;
        const key = m[1].toLowerCase();
        return {
            ...item,
            image: themeIconPath(general, key, false),
            activeImage: themeIconPath(general, key, true)
        };
    })
);

// 最后一层兜底：优先用同主题色的内置图标，其次才是包内通用图标
const LOCAL_ICONS = [ico1, ico2, ico3, ico4];
const LOCAL_ACTIVE_ICONS = [ico1h, ico2h, ico3h, ico4h];
const failedIcons = ref<Record<string, boolean>>({});

const localThemeIcon = (item: any, index: number, active: boolean) => {
    const general = String(themeStore.themeStyle["--general"] || "").toLowerCase().replace("#", "");
    if (!THEME_ICON_COLORS.has(general)) return "";
    const m = String(item.image || item.activeImage || "").match(/\/static\/mini\/tabbar\/(?:c-[0-9a-f]{6}\/)?(home|cate|cart|user)(?:_active)?\.png/i);
    const key = m ? m[1].toLowerCase() : TABBAR_KEYS[index] || "";
    if (!key) return "";
    return themeIconPath(general, key, active);
};

const iconSrc = (item: any, index: number, active: boolean) => {
    const key = `${index}-${active ? "active" : "normal"}`;
    if (failedIcons.value[key]) {
        return localThemeIcon(item, index, active) || (active ? LOCAL_ACTIVE_ICONS : LOCAL_ICONS)[index] || "";
    }
    const raw = active ? item.activeImage || item.image : item.image;
    // 内置图标直接用本地路径，不能经过 imageFormat（否则会被拼成远端 storageUrl）
    return typeof raw === "string" && raw.startsWith("/static/") ? raw : imageFormat(raw);
};

const onIconError = (index: number, active: boolean) => {
    failedIcons.value = { ...failedIcons.value, [`${index}-${active ? "active" : "normal"}`]: true };
};

const handleTabbar = (item: any, index: number) => {
    if (tabbarStore.currentActiveValue === index) return;

    item.link && redirect({ url: urlFormat(item.link) });
};
</script>

<style lang="scss" scoped>
.placeholder {
    width: 100%;
    height: 0;
    padding-bottom: var(--tabbar-height);
}
.tabbar-container {
    background-color: v-bind("props.backgroundColor");
    z-index: 98;
    position: fixed;
    bottom: 0;
    left: 0;
    right: 0;
    box-sizing: border-box;
    height: var(--tabbar-height);
    padding-bottom: var(--safe-bottom);
    .tabbar {
        display: flex;
        align-items: center;
        box-sizing: border-box;
        height: 100%;
        .tabbar-item {
            color: v-bind("props.color");
            flex: 1;
            display: flex;
            flex-direction: column;
            justify-content: center;
            height: inherit;
            padding: 20rpx 0;
            .tabbar-icon {
                display: flex;
                align-items: center;
                justify-content: center;
                .tabbar-icon-img {
                    height: 42rpx;
                    width: 42rpx;
                }
            }
            .tabbar-text {
                padding-top: 5rpx;
                font-size: 24rpx;
                display: flex;
                align-items: center;
                justify-content: center;
                &.active {
                    color: v-bind("resolvedActiveColor");
                }
            }
        }
    }
}
</style>
