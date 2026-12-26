<template>
    <tig-layout title="账户安全">
        <view class="profile-edit-main">
            <view class="profile-edit-content">
                <view class="item input">
                    <uni-easyinput
                        :input-border="false"
                        :value="mobile"
                        class="uni-input item-input"
                        :placeholder="$t('请输入新手机号')"
                        primary-color="rgb(192, 196, 204)"
                        @input="inputMobile"
                    />
                </view>
                <view class="flex align-center">
                    <view class="item line">
                        <uni-easyinput
                            :input-border="false"
                            :value="mobileCode"
                            class="uni-input item-input"
                            focus
                            :placeholder="$t('新手机短信验证码')"
                            primary-color="rgb(192, 196, 204)"
                            @input="inputMobileCode"
                        />
                    </view>
                    <VerificationCode
                        v-model:is-checked="isChecked"
                        v-model:mobile="mobile"
                        v-model:verify-token-data="verifyToken"
                        style="height: 65rpx"
                        :request-api="sendMobileCodeByMobileMobile"
                        @mobile-error-callback="mobileErrorCallback"
                    />
                </view>
                <view class="item" style="height: 60rpx">
                    <tig-button :disabled="isRegisterDisabled" class="next" @click="onsubmit">{{ $t("提交") }}</tig-button>
                </view>
            </view>
        </view>
    </tig-layout>
</template>
<script lang="ts" setup>
import { computed, ref } from "vue";
import VerificationCode from "@/components/verificationCode/index.vue";
import { mobileMobile, sendMobileCodeByMobileMobile } from "@/api/user/security";
import { useI18n } from "vue-i18n";

const { t } = useI18n();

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

const submitting = ref(false);

// 只在提交中禁用；其余情况交给 onsubmit 给出可见提示，避免按钮点了没反应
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

const onsubmit = async () => {
    if (submitting.value) return;
    if (!verifyToken.value) return showTip("请先获取短信验证码");
    if (!mobile.value) return showTip("请输入新手机号");
    if (!mobileCode.value) return showTip("请输入验证码");

    submitting.value = true;
    uni.showLoading({ title: "提交中", mask: true });
    try {
        let temp = {
            mobile: mobile.value,
            code: mobileCode.value
        };
        await mobileMobile({ ...temp });
        uni.hideLoading();
        // hideLoading 会吞掉紧接着的 toast，延时再提示
        setTimeout(() => showTip(t("修改成功")), 100);
        setTimeout(() => {
            uni.redirectTo({
                url: "/pages/user/profile/index"
            });
        }, 1200);
    } catch (error: any) {
        uni.hideLoading();
        mobileCode.value = "";
        verifyToken.value = "";
        const msg = (error && (error.message || error.errMsg)) || "修改失败，请稍后重试";
        setTimeout(() => showTip(msg), 100);
        submitting.value = false;
    }
};
</script>
<style lang="scss" scoped>
.line {
    padding-bottom: 10rpx;
    border-bottom: 1px solid #dfdfdf;
    width: 390rpx;
}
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

            .next {
                width: 100%;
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
            gap: 8rpx;

            .big-title {
                font-size: 28rpx;
            }

            .info {
                color: #999999;
            }
        }

        .input {
            padding-bottom: 10rpx;
            border-bottom: 1px solid #dfdfdf;
        }
    }
}
</style>
