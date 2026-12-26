<template>
    <view @click="handleClick">
        <slot />
    </view>
</template>

<script setup lang="ts">
// #ifdef MP-WEIXIN
defineOptions({
    options: { virtualHost: true }
});
// #endif
import { useUserStore } from "@/store/user";
import { useI18n } from "vue-i18n";
import { handleLogin } from "@/utils/request";

const userStore = useUserStore();
const { t } = useI18n();
defineProps({
    productId: {
        type: Number,
        default: 0
    },
    orderId: {
        type: Number,
        default: 0
    },
    phone: {
        type: String,
        default: ""
    }
});

const handleClick = () => {
    const token = uni.getStorageSync("token");
    if (!token) return handleLogin();
    const config = userStore.serviceConfig;
    const type = Number(config?.serviceType || 0);
    const customUrl = String(config?.url || "").trim();
    const corpId = String(config?.corpId || "").trim();
    const isHttpUrl = /^https?:\/\/\S+$/i.test(customUrl);
    const showToast = (title: string) => uni.showToast({ title, duration: 1500, icon: "none" });

    // 0=无客服；其余类型若没有有效链接同样视为未配置（如默认占位 javascript:;）
    if (type === 0 || !isHttpUrl) {
        showToast(t("暂无客服"));
        return;
    }

    // #ifdef H5
    window.open(customUrl, "_blank");
    // #endif

    // #ifdef MP-WEIXIN
    // 仅 2=企业微信客服 可调用 wx.openCustomerServiceChat；
    // 1=腾讯云网页客服 / 3=自定义客服 均为普通网页链接，需走 web-view
    if (type === 2) {
        if (!corpId || !/^https:\/\/work\.weixin\.qq\.com\/kfid\//i.test(customUrl)) {
            showToast(t("客服配置不完整"));
            return;
        }
        wx.openCustomerServiceChat({
            extInfo: { url: customUrl },
            corpId,
            success() {},
            fail(res: any) {
                const errMsg = String(res?.errMsg || "");
                if (errMsg.includes("开发者工具暂时不支持")) {
                    showToast(t("请使用真机打开微信客服"));
                } else {
                    showToast(errMsg.replace(/^openCustomerServiceChat:fail\s*/, "") || t("客服打开失败"));
                }
            }
        });
        return;
    }
    // #endif

    // #ifdef MP-WEIXIN || APP-PLUS || MP-ALIPAY
    uni.navigateTo({
        url: `/pages/webviewPage/index?url=${encodeURIComponent(customUrl)}`
    });
    // #endif
};

defineExpose({
    handleClick
});
</script>

<style lang="scss" scoped></style>
