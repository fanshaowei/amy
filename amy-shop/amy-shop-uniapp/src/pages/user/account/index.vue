<template>
    <tig-layout title="资金管理">
        <view class="account-page" :style="fundThemeStyle">
            <view class="balance-card">
                <view class="card-deco deco-1" />
                <view class="card-deco deco-2" />
                <view class="card-deco deco-3" />

                <view class="card-head">
                    <view class="card-label">
                        <view class="label-icon">¥</view>
                        <text class="label-text">{{ $t("可用余额") }}</text>
                    </view>
                </view>

                <view class="amount-row">
                    <format-price
                        :show-text="false"
                        :price-data="formState.balance"
                        :decimals-style="{
                            fontSize: '40rpx',
                            fontWeight: '600'
                        }"
                        :currency-style="{
                            fontSize: '42rpx',
                            fontWeight: '600'
                        }"
                    />
                </view>

                <view class="asset-panel">
                    <view class="asset-item">
                        <view class="asset-label">{{ $t("冻结金额") }}</view>
                        <view class="asset-value">¥{{ formatMoney(formState.frozenBalance) }}</view>
                    </view>
                    <view class="asset-divider" />
                    <view class="asset-item">
                        <view class="asset-label">{{ $t("账户总额") }}</view>
                        <view class="asset-value">¥{{ formatMoney(formState.totalBalance) }}</view>
                    </view>
                </view>

                <view class="button-row">
                    <view
                        class="fund-btn fund-btn-primary"
                        :class="{ active: activeTab === 'deposit' }"
                        hover-class="fund-btn-hover"
                        @click="actionClick('deposit')"
                    >
                        {{ $t("充值") }}
                    </view>
                    <view
                        class="fund-btn fund-btn-ghost"
                        :class="{ active: activeTab === 'raplytocard' }"
                        hover-class="fund-btn-hover"
                        @click="actionClick('raplytocard')"
                    >
                        {{ $t("提现") }}
                    </view>
                </view>
            </view>

            <view class="custom-tabs">
                <view v-for="(tab, index) in tabs" :key="index" :class="{ 'active-tab': activeTab === tab.action }" class="tab" @click="actionClick(tab.action)">
                    <text>{{ $t(tab.title) }}</text>
                </view>
            </view>

            <view v-show="activeTab === 'detail'">
                <detail v-model:active-tab="activeTab" />
            </view>

            <view v-show="activeTab === 'log'">
                <log v-model:active-tab="activeTab" />
            </view>

            <block v-if="activeTab === 'deposit'">
                <deposit @back-detail="backDetail" />
            </block>

            <block v-if="activeTab === 'raplytocard'">
                <raplyToCard :balance="formState.balance" @back-detail="backDetail" />
            </block>
        </view>
    </tig-layout>
</template>

<script lang="ts" setup>
import { computed, ref } from "vue";
import detail from "@/pages/user/account/src/detail.vue";
import log from "@/pages/user/account/src/log.vue";
import deposit from "@/pages/user/account/src/deposit.vue";
import raplyToCard from "@/pages/user/account/src/raplyToCard.vue";
import { onShow } from "@dcloudio/uni-app";
import { getUser } from "@/api/user/user";
import type { UserItem } from "@/types/user/user";
import { useThemeStore } from "@/store/theme";

const themeStore = useThemeStore();
const formState = ref<UserItem>({} as UserItem);

const __getUser = async () => {
    try {
        const result = await getUser();
        Object.assign(formState.value, result);
    } catch (error: any) {
        uni.showToast({
            title: error?.message || "余额加载失败",
            icon: "none"
        });
    }
};

const formatMoney = (value: unknown) => {
    const num = Number(value);
    return Number.isFinite(num) ? num.toFixed(2) : "0.00";
};

const clampChannel = (num: number) => Math.max(0, Math.min(255, num));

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
        const h = (((parseFloat(parts[0]) % 360) + 360) % 360) / 360;
        const s = Math.max(0, Math.min(1, parseFloat(parts[1]) / 100));
        const l = Math.max(0, Math.min(1, parseFloat(parts[2]) / 100));
        if ([h, s, l].some((item) => isNaN(item))) return null;
        return hslToRgb(h, s, l);
    }
    return null;
};

const hslToRgb = (hue: number, sat: number, lig: number): [number, number, number] => {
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

const rgbToHsl = (r: number, g: number, b: number): [number, number, number] => {
    const rn = r / 255;
    const gn = g / 255;
    const bn = b / 255;
    const max = Math.max(rn, gn, bn);
    const min = Math.min(rn, gn, bn);
    const l = (max + min) / 2;
    if (max === min) return [0, 0, l];
    const d = max - min;
    const s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    let h = 0;
    if (max === rn) h = (gn - bn) / d + (gn < bn ? 6 : 0);
    else if (max === gn) h = (bn - rn) / d + 2;
    else h = (rn - gn) / d + 4;
    return [h * 60, s, l];
};

const channelToHex = (value: number) => Math.round(clampChannel(value)).toString(16).padStart(2, "0");

const hslToHex = (h: number, s: number, l: number) => {
    const [r, g, b] = hslToRgb((((h % 360) + 360) % 360) / 360, Math.max(0, Math.min(1, s)), Math.max(0, Math.min(1, l)));
    return `#${channelToHex(r)}${channelToHex(g)}${channelToHex(b)}`;
};

// 资金卡配色直接取后台主题风格配置：主背景色 → 深一级主题色渐变，文字/强调色用主题主文字与辅助色
const fundThemeStyle = computed(() => {
    const theme = (themeStore.themeStyle || {}) as Record<string, string>;
    const startColor = theme["--main-bg"] || theme["--general"] || "#D7C8AA";
    const rgb = parseColorToRgb(startColor);
    if (!rgb) return "";
    const [h, rawS, rawL] = rgbToHsl(rgb[0], rgb[1], rgb[2]);
    const s = Math.max(0.18, Math.min(0.68, rawS));
    const endColor = theme["--primary-dark-2"] || hslToHex(h, s, Math.max(0.46, rawL - 0.15));
    const accentColor = theme["--vice-text"] || theme["--icon"] || theme["--price"] || hslToHex(h, Math.max(0.3, Math.min(0.6, s + 0.15)), 0.34);
    const inkColor = theme["--main-text"] || "#1f2329";
    const accentRgb = parseColorToRgb(accentColor);
    if (!accentRgb) return "";
    const [ah, as, al] = rgbToHsl(accentRgb[0], accentRgb[1], accentRgb[2]);
    const accent2 = hslToHex(ah, as, Math.max(0.18, al - 0.08));
    const muted = hslToHex(ah, Math.min(as, 0.5), Math.max(0.28, al - 0.08));
    const tint = `${accentRgb[0]}, ${accentRgb[1]}, ${accentRgb[2]}`;
    return (
        `--fund-start:${startColor};` +
        `--fund-end:${endColor};` +
        `--fund-ink:${inkColor};` +
        `--fund-muted:${muted};` +
        `--fund-accent:${accentColor};` +
        `--fund-accent-2:${accent2};` +
        `--fund-shadow:rgba(${tint}, 0.3);` +
        `--fund-tint:rgba(${tint}, 0.1);` +
        `--fund-ring:rgba(${tint}, 0.34);`
    );
});

const tabs = [
    { title: "账户明细", action: "detail" },
    { title: "申请记录", action: "log" }
];

const activeTab = ref("detail");

const actionClick = (value: string) => {
    if (value === activeTab.value) return;
    activeTab.value = value;
};

const backDetail = () => {
    activeTab.value = "detail";
};

// 从支付页/账号管理页返回时刷新余额
onShow(() => {
    __getUser();
});
</script>
<style lang="scss" scoped>
.account-page {
    min-height: 100vh;
    box-sizing: border-box;
    padding: 24rpx 24rpx 40rpx;
    background: var(--vice-bg, #f6f4f1);
}

.balance-card {
    position: relative;
    overflow: hidden;
    box-sizing: border-box;
    padding: 32rpx 30rpx 30rpx;
    border-radius: 32rpx;
    color: var(--fund-ink, #1f2329);
    background: linear-gradient(140deg, var(--fund-start, #D7C8AA) 0%, var(--fund-end, #ACA088) 100%);
    box-shadow: 0 16rpx 36rpx var(--fund-shadow, rgba(129, 104, 55, 0.3));
}

.card-deco {
    position: absolute;
    border-radius: 50%;
    pointer-events: none;
}
.deco-1 {
    width: 360rpx;
    height: 360rpx;
    right: -110rpx;
    top: -160rpx;
    background: rgba(255, 255, 255, 0.16);
}
.deco-2 {
    width: 200rpx;
    height: 200rpx;
    right: 30rpx;
    top: -40rpx;
    background: rgba(255, 255, 255, 0.12);
}
.deco-3 {
    width: 300rpx;
    height: 300rpx;
    left: -150rpx;
    bottom: -190rpx;
    border: 2rpx solid rgba(255, 255, 255, 0.26);
}

.card-head {
    position: relative;
    z-index: 1;
    display: flex;
    align-items: center;
    justify-content: space-between;
}
.card-label {
    display: flex;
    align-items: center;
}
.label-icon {
    width: 48rpx;
    height: 48rpx;
    margin-right: 16rpx;
    border-radius: 16rpx;
    background: linear-gradient(135deg, var(--fund-accent, #816837) 0%, var(--fund-accent-2, #6a5322) 100%);
    color: #fff;
    font-size: 26rpx;
    font-weight: 700;
    line-height: 48rpx;
    text-align: center;
    box-shadow: 0 6rpx 14rpx var(--fund-shadow, rgba(129, 104, 55, 0.3));
}
.label-text {
    font-size: 28rpx;
    font-weight: 600;
    letter-spacing: 1rpx;
    color: var(--fund-ink, #1f2329);
}

.amount-row {
    position: relative;
    z-index: 1;
    display: flex;
    align-items: baseline;
    margin-top: 22rpx;
    font-size: 72rpx;
    font-weight: 700;
    line-height: 1.12;
    color: var(--fund-ink, #1f2329);
}

.asset-panel {
    position: relative;
    z-index: 1;
    display: flex;
    align-items: center;
    margin-top: 30rpx;
    padding: 20rpx 8rpx;
    border-radius: 22rpx;
    background: rgba(255, 255, 255, 0.36);
    border: 1rpx solid rgba(255, 255, 255, 0.42);
}
.asset-item {
    flex: 1;
    text-align: center;
}
.asset-label {
    font-size: 22rpx;
    line-height: 1.4;
    color: var(--fund-muted, #665226);
}
.asset-value {
    margin-top: 8rpx;
    font-size: 28rpx;
    font-weight: 600;
    line-height: 1.3;
    color: var(--fund-ink, #1f2329);
}
.asset-divider {
    width: 1rpx;
    height: 48rpx;
    background: rgba(255, 255, 255, 0.55);
}

.button-row {
    position: relative;
    z-index: 1;
    display: flex;
    gap: 20rpx;
    margin-top: 28rpx;
}
.fund-btn {
    flex: 1;
    height: 84rpx;
    box-sizing: border-box;
    border-radius: 42rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 30rpx;
    font-weight: 600;
    line-height: 1;
    color: var(--fund-ink, #1f2329);
    background: rgba(255, 255, 255, 0.3);
    border: 1rpx solid rgba(255, 255, 255, 0.55);
    transition: all 0.15s ease;
}
.fund-btn-primary.active,
.fund-btn-ghost.active {
    color: var(--fund-ink, #1f2329);
    background: linear-gradient(135deg, var(--fund-start, #D7C8AA) 0%, var(--fund-end, #ACA088) 100%);
    border-color: rgba(255, 255, 255, 0.95);
    box-shadow: 0 0 0 4rpx var(--fund-ring, rgba(129, 104, 55, 0.34)), 0 10rpx 22rpx var(--fund-shadow, rgba(129, 104, 55, 0.3));
}
.fund-btn-hover {
    opacity: 0.86;
    transform: scale(0.985);
}

.custom-tabs {
    display: flex;
    margin: 24rpx 0 20rpx;
    padding: 8rpx;
    border-radius: 24rpx;
    background: #fff;
    border: 1rpx solid rgba(31, 35, 41, 0.04);
    box-shadow: 0 8rpx 24rpx rgba(31, 35, 41, 0.05);
}
.tab {
    flex: 1;
    height: 72rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    border-radius: 18rpx;
    font-size: 28rpx;
    font-weight: 500;
    color: #6b7280;
    transition: all 0.18s ease;
}
.tab.active-tab {
    color: var(--fund-ink, #1f2329);
    font-weight: 600;
    background: linear-gradient(135deg, var(--fund-start, #D7C8AA) 0%, var(--fund-end, #ACA088) 100%);
    box-shadow: 0 6rpx 16rpx var(--fund-shadow, rgba(129, 104, 55, 0.24));
}
</style>
