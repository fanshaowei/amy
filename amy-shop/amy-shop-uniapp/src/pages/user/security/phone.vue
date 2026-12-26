<template>
    <tig-layout title="账户安全">
        <view class="profile-edit-main">
            <view class="profile-edit-content">
                <view v-if="hasMobile" class="item">
                    <view class="title">
                        <view>{{ $t("请输入") }}</view>
                        <view class="info">{{ mobile.replace(/(\d{2})\d*(\d{4})$/, "$1*****$2") }}</view>
                        <view>{{ $t("收到的短信验证码") }}</view>
                    </view>
                </view>
                <template v-else>
                    <view class="item">
                        <view class="title">
                            <view>{{ $t("您还未绑定手机号，请输入手机号绑定") }}</view>
                        </view>
                    </view>
                    <view class="item special-item line">
                        <uni-easyinput
                            :input-border="false"
                            :value="mobile"
                            :focus="!hasMobile"
                            class="uni-input item-input"
                            :placeholder="$t('请输入手机号')"
                            primary-color="rgb(192, 196, 204)"
                            @input="inputMobile"
                        />
                    </view>
                </template>

                <view class="flex align-center">
                    <view class="item line">
                        <uni-easyinput
                            :input-border="false"
                            :value="mobileCode"
                            :focus="hasMobile"
                            class=""
                            :placeholder="$t('手机短信验证码')"
                            primary-color="rgb(192, 196, 204)"
                            @input="inputMobileCode"
                        />
                    </view>
                    <VerificationCode
                        v-if="hasMobile"
                        v-model:is-checked="isChecked"
                        v-model:mobile="mobile"
                        v-model:verify-token-data="verifyToken"
                        style="height: 65rpx"
                        :request-api="sendMobileCodeByMobileValidate"
                        @mobile-error-callback="mobileErrorCallback"
                    />

                    <VerificationCode
                        v-else
                        v-model:is-checked="isChecked"
                        v-model:mobile="mobile"
                        v-model:verify-token-data="verifyToken"
                        style="height: 65rpx"
                        :request-api="sendMobileCodeByMobileMobile"
                        @mobile-error-callback="mobileErrorCallback"
                    />
                </view>

                <view class="item" style="height: 60rpx">
                    <tig-button :disabled="isRegisterDisabled" class="next" @click="onNext">{{ $t("下一步") }}</tig-button>
                </view>
            </view>

            <view class="profile-edit-content">
                <view class="btn-item">
                    <view class="title">
                        <view class="big-title">{{ $t("为什么要进行身份验证") }}？</view>
                    </view>
                    <view class="info">1. {{ $t("为保障您的账户信息安全，在变更账户中的重要信息时需要进行身份验证，感谢您的理解和支持") }}。</view>
                    <view class="info">2. {{ $t("验证身份遇到问题？您可以通知我们的客服，我们将尽快联系您") }}。</view>
                </view>
            </view>
        </view>
    </tig-layout>
</template>
<script lang="ts" setup>
import { computed, ref } from "vue";
import VerificationCode from "@/components/verificationCode/index.vue";
import { mobileMobile, mobileValidate, sendMobileCodeByMobileMobile, sendMobileCodeByMobileValidate } from "@/api/user/security";
import { onLoad } from "@dcloudio/uni-app";
import { redirect } from "@/utils";

const inputMobileCode = (e: any) => {
    mobileCode.value = e;
};

const inputMobile = (e: any) => {
    mobile.value = e;
};

const mobileCode = ref("");
const mobile = ref("");
const verifyToken = ref("");
const isChecked = ref(true);
const hasMobile = ref(false);
onLoad((options: any) => {
    if (options.mobile) {
        hasMobile.value = true;
        mobile.value = options.mobile;
    } else {
        hasMobile.value = false;
    }
});
const submitting = ref(false);

// 只在提交中禁用；其余情况交给 onNext 给出可见提示，避免按钮点了没反应
const isRegisterDisabled = computed(() => submitting.value);

const mobileErrorCallback = (msg: string) => {
    uni.showToast({
        title: msg,
        duration: 1500,
        icon: "none"
    });
};

const showTip = (title: string) => {
    uni.showToast({
        title,
        icon: "none",
        duration: 2000
    });
};

const onNext = async () => {
    if (submitting.value) return;
    if (!verifyToken.value) return showTip("请先获取短信验证码");
    if (!mobileCode.value) return showTip("请输入验证码");
    if (!hasMobile.value && !mobile.value) return showTip("请输入手机号");

    submitting.value = true;
    uni.showLoading({ title: "提交中", mask: true });
    try {
        let temp = {
            mobile: mobile.value,
            code: mobileCode.value
        };
        if (hasMobile.value) {
            await mobileValidate({ ...temp });
            uni.hideLoading();
            redirect({
                url: "/pages/user/security/newPhone"
            });
        } else {
            await mobileMobile({ ...temp });
            uni.hideLoading();
            // hideLoading 会吞掉紧接着的 toast，延时再提示
            setTimeout(() => showTip("绑定成功"), 100);
            setTimeout(() => {
                redirect({
                    url: "/pages/user/index"
                });
            }, 1200);
        }
    } catch (error: any) {
        uni.hideLoading();
        mobileCode.value = "";
        verifyToken.value = "";
        const msg = (error && (error.message || error.errMsg)) || "操作失败，请稍后重试";
        setTimeout(() => showTip(msg), 100);
        submitting.value = false;
    }
};
</script>
<style lang="scss" scoped>
.profile-edit-main {
    padding: 30rpx;

    .profile-edit-content {
        background-color: #fff;
        border-radius: 15rpx;
        padding: 20rpx;
        margin-bottom: 30rpx;
        display: flex;
        flex-direction: column;
        gap: 16rpx;

        .item {
            display: flex;
            justify-content: space-between;
            flex-direction: row;
            margin: 20rpx;

            &.special-item {
                width: 600rpx;
            }

            .next {
                width: 100%;
                height: 100%;
            }

            .title {
                font-size: 24rpx;
                display: flex;
                gap: 16rpx;

                .info {
                    color: #999999;
                }
            }
        }

        .btn-item {
            display: flex;
            flex-direction: column;
            margin: 20rpx;
            font-size: 24rpx;
            gap: 16rpx;

            .big-title {
                font-size: 28rpx;
            }

            .info {
                color: #999999;
            }
        }

        .line {
            padding-bottom: 10rpx;
            border-bottom: 1px solid #dfdfdf;
            width: 390rpx;
        }
    }
}
</style>
