<template>
    <view>
        <template v-if="pageModles && pageModles.title">
            <navBar :module="pageModles" />
        </template>

        <template v-for="(module, index) in modules" :key="module.moduleIndex">
            <template v-if="module.type == 'searchBar'">
                <searchBar :module="module.module" />
            </template>
            <template v-else-if="module.type == 'catNav'">
                <catNav :module="module.module" :scroll-top="scrollTop" @change-cat-nav="onChangeCatNav" @is-cut="getShow" />
                <sticky :module="module.module" :scroll-top="scrollTop" @change-cat-nav="onChangeCatNav" @is-cut="getShow" />
            </template>
            <view :class="{ show }">
                <template v-if="showCatNav == 0">
                    <template v-if="module.type == 'notice'">
                        <notice :module="module.module" />
                    </template>

                    <template v-else-if="module.type == 'titleAd'">
                        <titleAd :module="module.module" />
                    </template>

                    <template v-else-if="module.type == 'imageAd'">
                        <imageAd :module="module.module" />
                    </template>

                    <template v-else-if="module.type == 'imageNav'">
                        <imageNav :module="module.module" />
                    </template>

                    <template v-else-if="module.type == 'coupon'">
                        <coupon :module="module.module" />
                    </template>

                    <template v-else-if="module.type == 'seckill'">
                        <seckill :module="module.module" />
                    </template>
                    <template v-else-if="module.type == 'whiteBlank'">
                        <whiteBlank :module="module.module" />
                    </template>

                    <template v-else-if="module.type == 'whiteLine'">
                        <whiteLine :module="module.module" />
                    </template>

                    <template v-else-if="module.type == 'imageSquareAd'">
                        <imageSquareAd :module="module.module" />
                    </template>

                    <template v-else-if="module.type == 'imageHotarea'">
                        <imageHotarea :module="module.module" />
                    </template>

                    <template v-else-if="module.type == 'product'">
                        <product :module="module.module" :module-index="module.moduleIndex" />
                    </template>
                </template>
            </view>
        </template>
        <template v-if="showCatNav == 1">
            <view>
                <template v-if="imgUrlData.length > 0">
                    <view class="bannerBox" :style="sectionColor ? 'background: ' + sectionColor + ';' : ''">
                        <view :class="{ show }" class="bannerWrap">
                            <swiper
                                :current="current"
                                :indicator-dots="false"
                                :autoplay="true"
                                :circular="true"
                                interval="3000"
                                duration="500"
                                indicator-color="rgba(255,255,255,0.6)"
                                indicator-active-color="#fff"
                                :style="{ height: swiperHeight + 'px' }"
                            >
                                <template v-for="(item, index) in imgUrlData" :key="index">
                                    <swiper-item>
                                        <view class="swiper-slide">
                                            <image class="swiper-image" mode="widthFix" :src="imageFormat(item.picUrl)" @load="computeImgHeight" />
                                        </view>
                                    </swiper-item>
                                </template>
                            </swiper>
                        </view>
                    </view>
                </template>

                <template v-if="childCatInfoData.length > 0">
                    <view class="categoryBox" :style="categoryBoxStyle">
                        <view :class="{ show }" class="categoryWrap">
                            <view class="category-accent" />
                            <template v-for="(item, index) in childCatInfoData" :key="index">
                                <template v-if="index < 10">
                                    <view
                                        class="item"
                                        hover-class="cate-item-hover"
                                        @click="redirect({ url: '/pages/search/result', param: { categoryId: item.categoryId } })"
                                    >
                                        <view class="item-img">
                                            <tig-image :src="item.categoryPic" mode="aspectFit" />
                                        </view>
                                        <view class="txt">{{ item.categoryName }}</view>
                                    </view>
                                </template>
                            </template>
                        </view>
                    </view>
                </template>

                <template v-if="brandInfoData.length > 0">
                    <view class="brandBox">
                        <view :class="[brandWrapClass, { show }]" class="brandWrap">
                            <template v-for="(brand, index) in brandInfoData" :key="index">
                                <view v-if="index < 8" class="item">
                                    <view class="itemWrap" hover-class="brand-item-hover" @click="redirect({ url: '/pages/search/result', param: { brandId: brand.brandId } })">
                                        <view class="brand-logo">
                                            <tig-image :src="brand.brandLogo" mode="aspectFit" />
                                        </view>
                                        <view class="txt">{{ brand.brandName }}</view>
                                    </view>
                                </view>
                            </template>
                        </view>
                    </view>
                </template>
            </view>
        </template>
    </view>
</template>

<script lang="ts" setup>
import navBar from "@/components/modules/navbar/index.vue";
import searchBar from "@/components/modules/searchBar/index.vue";
import catNav from "@/components/modules/catNav/index.vue";
import sticky from "@/components/modules/catNav/sticky.vue";
import notice from "@/components/modules/notice/index.vue";
import titleAd from "@/components/modules/titleAd/index.vue";
import imageAd from "@/components/modules/imageAd/index.vue";
import whiteBlank from "@/components/modules/whiteBlank/index.vue";
import whiteLine from "@/components/modules/whiteLine/index.vue";
import imageSquareAd from "@/components/modules/imageSquareAd/index.vue";
import imageNav from "@/components/modules/imageNav/index.vue";
import coupon from "@/components/modules/coupon/index.vue";
import seckill from "@/components/modules/seckill/index.vue";
import imageHotarea from "@/components/modules/imageHotarea/index.vue";
import product from "@/components/modules/product/index.vue";
import { ref, computed, getCurrentInstance, nextTick } from "vue";
import { redirect, getElementRect } from "@/utils/index";
import { imageFormat } from "@/utils/format";

interface Props {
    modules: any[];
    pageModles: {};
    scrollTop: number;
}
defineProps<Props>();
const emit = defineEmits(["load-goods-list"]);
const showCatNav = ref(0);
const catId = ref(0);
const current = "";

const childCatInfoData = ref<any[]>([]);
const brandInfoData = ref<any[]>([]);
const brandWrapClass = computed(() => {
    const count = brandInfoData.value.length;
    if (count === 2) return "brand-wrap-double";
    if (count === 3) return "brand-wrap-triple";
    return "";
});
const imgUrlData = ref<any[]>([]);
const currentColor = ref("");
const navBackgroundColor = ref("");
const show = ref(false);
const getShow = (val: boolean) => {
    show.value = val;
};

const sectionColor = computed(() => currentColor.value || navBackgroundColor.value);

const clampChannel = (num: number) => Math.max(0, Math.min(255, num));

const hslToRgb = (h: number, s: number, l: number): [number, number, number] => {
    const hue = (((h % 360) + 360) % 360) / 360;
    const sat = Math.max(0, Math.min(1, s));
    const lig = Math.max(0, Math.min(1, l));
    if (sat === 0) {
        const v = Math.round(lig * 255);
        return [v, v, v];
    }
    const q = lig < 0.5 ? lig * (1 + sat) : lig + sat - lig * sat;
    const p = 2 * lig - q;
    const channel = (t: number) => {
        let tt = t;
        if (tt < 0) tt += 1;
        if (tt > 1) tt -= 1;
        if (tt < 1 / 6) return p + (q - p) * 6 * tt;
        if (tt < 1 / 2) return q;
        if (tt < 2 / 3) return p + (q - p) * (2 / 3 - tt) * 6;
        return p;
    };
    return [Math.round(channel(hue + 1 / 3) * 255), Math.round(channel(hue) * 255), Math.round(channel(hue - 1 / 3) * 255)];
};

const parseColorToRgb = (input: string): [number, number, number] | null => {
    const value = (input || "").trim();
    if (!value) return null;
    const hex = value.replace(/^#/, "");
    if (/^([0-9a-fA-F]{3}|[0-9a-fA-F]{4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$/.test(hex)) {
        const normalized = hex.length <= 4 ? hex.split("").map((c) => c + c).join("") : hex;
        return [parseInt(normalized.slice(0, 2), 16), parseInt(normalized.slice(2, 4), 16), parseInt(normalized.slice(4, 6), 16)];
    }
    const rgbMatch = value.match(/^rgba?\(\s*([^)]+)\)$/i);
    if (rgbMatch) {
        const parts = rgbMatch[1].replace(/\//g, " ").replace(/,/g, " ").trim().split(/\s+/);
        if (parts.length < 3) return null;
        const toChannel = (part: string) => clampChannel(part.endsWith("%") ? (parseFloat(part) / 100) * 255 : parseFloat(part));
        const channels = [toChannel(parts[0]), toChannel(parts[1]), toChannel(parts[2])];
        if (channels.some((item) => isNaN(item))) return null;
        return [Math.round(channels[0]), Math.round(channels[1]), Math.round(channels[2])];
    }
    const hslMatch = value.match(/^hsla?\(\s*([^)]+)\)$/i);
    if (hslMatch) {
        const parts = hslMatch[1].replace(/\//g, " ").replace(/,/g, " ").trim().split(/\s+/);
        if (parts.length < 3) return null;
        const h = parseFloat(parts[0]);
        const s = parseFloat(parts[1]) / 100;
        const l = parseFloat(parts[2]) / 100;
        if ([h, s, l].some((item) => isNaN(item))) return null;
        return hslToRgb(h, s, l);
    }
    return null;
};

// 子分类区域配色跟随后台「分类导航」配置的分类背景色，派生同色系浅色用于底托/描边/高亮
const categoryBoxStyle = computed(() => {
    const color = sectionColor.value;
    if (!color) return "";
    const rgb = parseColorToRgb(color);
    if (!rgb) return `background:${color};`;
    const [r, g, b] = rgb;
    return (
        `background:${color};` +
        `--cate-color:rgb(${r}, ${g}, ${b});` +
        `--cate-soft:rgba(${r}, ${g}, ${b}, 0.08);` +
        `--cate-soft-strong:rgba(${r}, ${g}, ${b}, 0.16);` +
        `--cate-border:rgba(${r}, ${g}, ${b}, 0.2);` +
        `--cate-shadow:rgba(${r}, ${g}, ${b}, 0.16);`
    );
});

interface CatNav {
    id: number;
    categoryId: number;
    showCatNav: number;
    catColor: string;
    navBackgroundColor?: string;
    childCatInfo: any[];
    brandInfo: any[];
    imgUrl: any[];
}

const onChangeCatNav = async (data: CatNav) => {
    const { categoryId, catColor, navBackgroundColor: navBg, imgUrl, childCatInfo, brandInfo } = data;
    childCatInfoData.value = childCatInfo;
    brandInfoData.value = brandInfo;
    imgUrlData.value = imgUrl;
    currentColor.value = catColor;
    navBackgroundColor.value = navBg || "";
    if (categoryId === catId.value) return;
    catId.value = categoryId; //  记录当前分类id
    nextTick(() => {
        if (catId.value > 0) {
            showCatNav.value = 1;
        } else {
            showCatNav.value = 0;
        }
        show.value = true;
        emit("load-goods-list", categoryId);
    });
};

const instance = getCurrentInstance();
const swiperHeight = ref(0);
const computeImgHeight = (e: any) => {
    nextTick(async () => {
        const res = await getElementRect(".swiper-image", instance);
        swiperHeight.value = res?.height ?? 0;
    });
};
</script>
<style scoped>
@import url("../../static/css/modules.css");
</style>
