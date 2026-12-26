<template>
    <tig-layout title="个人资料" :border-bottom="true">
        <view class="profile-page" :style="profileThemeStyle">
            <!-- 顶部资料卡 -->
            <view class="hero">
                <view class="hero-bg" />
                <view class="hero-avatar">
                    <!-- 图片必须是页面自身的节点：放在 virtualHost 组件的 slot 里时，wx:if / scoped 样式 / inherit 尺寸链在小程序端都不可靠 -->
                    <image v-if="avatarUrl" class="avatar-img" :src="avatarUrl" mode="aspectFill" @error="onAvatarError" />
                    <view v-else class="avatar-placeholder">{{ avatarInitial }}</view>
                    <view class="avatar-upload">
                        <tig-upload request-url="user/user/modifyAvatar" @change="refreshProfile" @success="onAvatarSuccess">
                            <view class="avatar-mask">
                                <view class="iconfont icon-bianji" />
                            </view>
                        </tig-upload>
                    </view>
                </view>
                <view class="hero-info">
                    <view class="hero-name">{{ form.nickname || $t("未设置昵称") }}</view>
                    <view class="hero-sub">UID {{ form.dimUsername || "--" }}</view>
                    <view class="hero-tags">
                        <view v-if="form.userRank && form.userRank.rankName" class="hero-tag">
                            <view class="iconfont icon-pingjiaxingxing" />
                            <text>{{ form.userRank.rankName }}</text>
                        </view>
                        <view class="hero-tag">
                            <view class="iconfont icon-yongjin" />
                            <text>{{ $t("积分") }} {{ form.points || 0 }}</text>
                        </view>
                    </view>
                </view>
            </view>

            <!-- 基本资料 -->
            <view class="card">
                <view class="card-title">
                    <view class="card-bar" />
                    <text>{{ $t("基本资料") }}</text>
                </view>

                <uni-forms ref="formRef" :model-value="form">
                    <view class="row">
                        <view class="row-icon">
                            <view class="iconfont icon-contacts" />
                        </view>
                        <view class="row-label">{{ $t("用户ID") }}</view>
                        <view class="row-value row-value--muted">{{ form.dimUsername || "--" }}</view>
                    </view>

                    <uni-forms-item name="nickname">
                        <template #label>
                            <!-- 小程序端插槽会被编译成 <view slot="label"> 包裹层（块级），
                                 这里再包一层 flex 容器，保证图标与文案同行 -->
                            <view class="row-label-group">
                                <view class="row-icon">
                                    <view class="iconfont icon-bianji" />
                                </view>
                                <view class="row-label">{{ $t("昵称") }}</view>
                            </view>
                        </template>
                        <uni-easyinput
                            v-model="form.nickname"
                            :input-border="false"
                            :placeholder="$t('请输入昵称')"
                            :primary-color="accentColor"
                        />
                    </uni-forms-item>

                    <view class="row">
                        <view class="row-icon">
                            <view class="iconfont icon-daojishi" />
                        </view>
                        <view class="row-label">{{ $t("出生日期") }}</view>
                        <view class="row-value row-value--link" @click="handleShowDatetime">
                            <text>{{ birthdayText }}</text>
                            <view class="iconfont icon-xiangyou row-arrow" />
                        </view>
                    </view>
                </uni-forms>
            </view>

            <!-- 账号与安全 -->
            <view class="card">
                <view class="card-title">
                    <view class="card-bar" />
                    <text>{{ $t("账号与安全") }}</text>
                </view>

                <view class="row" hover-class="row-hover" @tap="goPages('/pages/user/security/password' + '?mobile=' + form.mobile, 'password')">
                    <view class="row-icon">
                        <view class="iconfont icon-model" />
                    </view>
                    <view class="row-label">{{ $t("登录密码") }}</view>
                    <view class="row-value row-value--link">
                        <text>{{ $t("修改") }}</text>
                        <view class="iconfont icon-xiangyou row-arrow" />
                    </view>
                </view>

                <view class="row" hover-class="row-hover" @tap="goPages('/pages/user/security/phone' + '?mobile=' + form.mobile)">
                    <view class="row-icon">
                        <view class="iconfont icon-dianhua" />
                    </view>
                    <view class="row-label">{{ $t("手机号码") }}</view>
                    <view class="row-value row-value--link">
                        <text>{{ form.showMobile || $t("去绑定") }}</text>
                        <view class="iconfont icon-xiangyou row-arrow" />
                    </view>
                </view>

                <view v-if="configStore.openEmailRegister === 1" class="row" hover-class="row-hover" @tap="goPages('/pages/user/security/email' + '?email=' + (form.email || ''))">
                    <view class="row-icon">
                        <view class="iconfont icon-xiaoxi-" />
                    </view>
                    <view class="row-label">{{ $t("邮箱") }}</view>
                    <view class="row-value row-value--link">
                        <text>{{ form.email ? form.email : $t("去绑定") }}</text>
                        <view class="iconfont icon-xiangyou row-arrow" />
                    </view>
                </view>

                <!-- #ifdef H5 -->
                <view v-if="configStore.XClientType == 'wechat'" class="row" hover-class="row-hover" @tap="handleWechatBind">
                    <view class="row-icon">
                        <view class="iconfont icon-weixin" />
                    </view>
                    <view class="row-label">{{ $t("公众号绑定") }}</view>
                    <view class="row-value row-value--link">
                        <text>{{ form.isBindWechat ? $t("解绑") : $t("绑定") }}</text>
                        <view class="iconfont icon-xiangyou row-arrow" />
                    </view>
                </view>
                <!-- #endif -->
            </view>

            <!-- #ifdef APP-PLUS -->
            <view class="card card--danger" hover-class="row-hover" @tap="handleWriteOff">
                <view class="row row--danger">
                    <view class="row-icon row-icon--danger">
                        <view class="iconfont icon-lajitong" />
                    </view>
                    <view class="row-label row-label--danger">{{ $t("注销账号") }}</view>
                    <view class="row-value row-value--link">
                        <text class="danger-text">{{ $t("注销后账号无法恢复，请谨慎操作") }}</text>
                        <view class="iconfont icon-xiangyou row-arrow" />
                    </view>
                </view>
            </view>
            <!-- #endif -->

            <tig-copyright />
        </view>

        <tig-fixed-placeholder background-color="#fff">
            <view class="btn-box" :style="profileThemeStyle">
                <view class="btn btn--ghost" @click="onLogout">{{ $t("退出登录") }}</view>
                <view class="btn btn--primary" :class="{ 'btn--disabled': submitting }" @click="onSubmit">
                    {{ submitting ? $t("保存中...") : $t("保存修改") }}
                </view>
            </view>
        </tig-fixed-placeholder>

        <up-datetime-picker
            ref="datetimePickerRef"
            :cancel-text="$t('取消')"
            :confirm-text="$t('确定')"
            :show="showDatetime"
            :model-value="birthdayValue"
            mode="date"
            :formatter="formatter"
            format="YYYY-MM-DD"
            :confirm-color="accentColor"
            :min-date="1"
            :max-date="nowStamp"
            @cancel="showDatetime = false"
            @confirm="getBirthday"
        />
    </tig-layout>
</template>

<script lang="ts" setup>
import { computed, nextTick, reactive, ref } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import { getProfile, updateProfile } from "@/api/user/profile";
import { useUserStore } from "@/store/user";
import { getOauthUrl, bindWechat, unbindWechat } from "@/api/login/login";
import { userClose } from "@/api/user/user";
import { useConfigStore } from "@/store/config";
import { useI18n } from "vue-i18n";
import { redirect } from "@/utils";
import { imageFormat } from "@/utils/format";
import { useThemeStore } from "@/store/theme";
import { buildThemeSurfaceStyle } from "@/utils/themeColor";

const { t } = useI18n();

const userStore = useUserStore();

const configStore = useConfigStore();

const themeStore = useThemeStore();

// 个人资料页配色直接取后台主题风格配置：主背景渐变 + 主文字 + 价格/辅助强调色
const profileThemeStyle = computed(() => buildThemeSurfaceStyle(themeStore.themeStyle, "pf"));

const accentColor = computed(() => {
    const theme = (themeStore.themeStyle || {}) as Record<string, string>;
    return theme["--price"] || theme["--icon"] || theme["--vice-text"] || "#816837";
});

const form = reactive<any>({
    nickname: "",
    birthday: "",
    mobile: ""
});

/** 上传成功后的本地临时图，优先于网络图显示：真机加载超大 http 图片容易解码失败/超时 */
const localAvatar = ref("");
/** 网络图加载失败时回退到首字母占位，避免空白圆 */
const avatarFailed = ref(false);

/** 后端 avatar 可能是相对 key，也可能是完整 URL，统一走 imageFormat */
const avatarUrl = computed(() => {
    if (avatarFailed.value) return "";
    if (localAvatar.value) return localAvatar.value;
    return imageFormat(form.avatar || "");
});
const avatarInitial = computed(() => (form.nickname || "?").slice(0, 1).toUpperCase());

/** 头像上传成功：立即用本地图预览，并同步会员中心缓存 */
const onAvatarSuccess = (payload: any) => {
    avatarFailed.value = false;
    localAvatar.value = (payload && payload.localPaths && payload.localPaths[0]) || "";
    userStore.getUserInfo();
};

const onAvatarError = () => {
    avatarFailed.value = true;
};

const goPages = (url: string, type?: string) => {
    if (type == "password" && form.mobile == "") {
        uni.showToast({
            title: t("未绑定手机号，请先绑定手机号再修改密码"),
            icon: "none"
        });
        return;
    }
    uni.navigateTo({
        url
    });
};

const handleUerClose = async () => {
    try {
        await userClose();
        uni.showToast({
            title: t("账号已注销"),
            icon: "none",
            duration: 1000
        });
        setTimeout(() => {
            userStore.logout();
        }, 500);
    } catch (error) {
        console.error(error);
    }
};

const handleWriteOff = () => {
    uni.showModal({
        title: t("温馨提示"),
        content: t("注销账号后会删除相关账号数据，您是否要确认注销?"),
        success: (res) => {
            if (res.confirm) {
                handleUerClose();
            }
        }
    });
};

const rules = {
    nickname: {
        rules: [{ required: true, errorMessage: t("请您填写用户昵称") }]
    }
};

const formRef = ref();

const submitting = ref(false);

const onSubmit = () => {
    if (submitting.value) return;
    formRef.value
        .validate()
        .then(() => {
            edit();
        })
        .catch((err: any) => {
            console.log("表单错误信息：", err);
        });
};

const onLogout = () => {
    userStore.logout();
};

const edit = async () => {
    submitting.value = true;
    try {
        // 只提交后端 updateInformation 实际消费的字段，避免把只读字段（头像/积分/等级等）一起写回
        await updateProfile({
            nickname: form.nickname,
            email: form.email,
            mobile: form.mobile,
            birthday: form.birthday
        });

        uni.showToast({
            title: t("修改成功"),
            icon: "none",
            duration: 1000
        });

        setTimeout(() => {
            uni.navigateBack({
                success: function () {
                    uni.$emit("refreshData");
                }
            });
        }, 1000);
    } catch (error: any) {
        console.error(error);
        uni.showToast({
            title: error.message,
            icon: "none",
            duration: 1000
        });
    } finally {
        submitting.value = false;
    }
};

onShow(() => {
    nextTick(() => {
        formRef.value.setRules(rules);
        // 微信小程序需要用此写法
        datetimePickerRef.value.setFormatter(formatter);
    });
    if (configStore.XClientType === "wechat" && uni.getStorageSync("token") && typeof location !== "undefined") {
        const params = getUlParams(location.href);
        if (params.code && params.code.length > 12) {
            //授权
            bindWechatAct(params.code);
        }
    }
});

//绑定微信
const bindWechatAct = async (code: string) => {
    uni.showLoading({
        title: t("授权中") + "..."
    });
    try {
        await bindWechat({ code: code });
        uni.showToast({
            title: t("授权成功"),
            icon: "none",
            duration: 1000
        });

        let url = "/pages/user/profile/index";

        if (flowType.value) {
            url = `/pages/order/check?flowType=${flowType.value}`;
        }

        setTimeout(() => {
            redirect({
                url,
                mode: "redirectTo",
                success: () => {
                    if (flowType.value) {
                        uni.removeStorageSync("bindWechatFlowType");
                    }
                }
            });
        }, 1000);
    } catch (error: any) {
        console.error(error);
        uni.showToast({
            title: error.message,
            icon: "none",
            duration: 1000
        });
    } finally {
        uni.hideLoading();
    }
};
//解绑
const unbindWechatAct = async () => {
    uni.showModal({
        title: t("提示"),
        content: t("确定取消绑定吗？"),
        success: async (res) => {
            if (res.confirm) {
                uni.showLoading({
                    title: t("正在解绑...")
                });
                try {
                    await unbindWechat();
                    uni.hideLoading();
                    uni.showToast({
                        title: t("解绑成功"),
                        icon: "none",
                        duration: 1000
                    });
                    setTimeout(() => {
                        refreshProfile();
                    }, 500);
                } catch (error: any) {
                    console.error(error);
                    uni.showToast({
                        title: error.message,
                        icon: "none",
                        duration: 1000
                    });
                } finally {
                    uni.hideLoading();
                }
            }
        }
    });
};

const getUlParams = (url: string) => {
    const params: Record<string, string> = {};
    const urlParams = url.split("?")[1];
    if (urlParams) {
        urlParams.split("&").forEach((item: string) => {
            const [key, value] = item.split("=");
            params[key] = value;
        });
    }
    return params;
};

const flowType = ref(uni.getStorageSync("bindWechatFlowType") || null);

onLoad(async (options) => {
    if (options && options.bindWechat) {
        await wechatLogin();
    }
    refreshProfile();
});

/** 重新拉取会员资料（头像上传 / 微信解绑后刷新） */
const refreshProfile = async () => {
    try {
        const result: any = await getProfile();
        const mobile = result.mobile || "";
        result.showMobile = mobile ? mobile.replace(/(\d{2})\d*(\d{4})$/, "$1*****$2") : "";
        // 后端可能返回 null，统一转成空串，避免 easyinput / 链接参数出现 "null"
        // email 保留 null（后端按非空才更新，留空即不改动原值）
        result.nickname = result.nickname || "";
        result.mobile = mobile;
        result.birthday = result.birthday || "";
        Object.assign(form, result);
    } catch (error) {
        console.error(error);
        uni.showToast({
            title: t("资料刷新失败"),
            icon: "none",
            duration: 2000
        });
    }
};

const formatter = (type: string, value: string) => {
    if (type === "year") {
        return `${value}${t("年")}`;
    }
    if (type === "month") {
        return `${value}${t("月")}`;
    }
    if (type === "day") {
        return `${value}${t("日")}`;
    }
    return value;
};

const datetimePickerRef = ref();
const showDatetime = ref(false);
const nowStamp = Date.now();
const handleShowDatetime = () => {
    showDatetime.value = true;
};

/** 出生日期展示：无值或非法值统一提示选择 */
const birthdayText = computed(() => {
    const value = form.birthday;
    if (!value || value === "0000-00-00") return t("请选择出生日期");
    return value;
});

/** 选择器回显值：优先已保存的出生日期，没有则用今天 */
const birthdayValue = computed(() => {
    const value = form.birthday;
    if (!value || value === "0000-00-00") return nowStamp;
    const time = new Date(value.replace(/-/g, "/")).getTime();
    return Number.isNaN(time) ? nowStamp : time;
});

const getBirthday = (val?: any) => {
    if (val && val.value) {
        form.birthday = uni.$u.timeFormat(val.value, "yyyy-mm-dd");
    }
    showDatetime.value = false;
};

//微信授权登录
const wechatLogin = async () => {
    const result = await getOauthUrl({ url: location.origin + location.pathname });
    window.location.href = result.url;
};

/** 公众号绑定 / 解绑入口（H5 微信端） */
const handleWechatBind = () => {
    if (form.isBindWechat) {
        unbindWechatAct();
    } else {
        wechatLogin();
    }
};
</script>

<style lang="scss" scoped>
.profile-page {
    padding: 0 24rpx 40rpx;
}

/* 顶部资料卡 */
.hero {
    position: relative;
    display: flex;
    align-items: center;
    margin-top: 24rpx;
    padding: 32rpx 28rpx;
    border-radius: 28rpx;
    overflow: hidden;
    background: linear-gradient(140deg, var(--pf-start, #D7C8AA) 0%, var(--pf-end, #ACA088) 100%);
    box-shadow: 0 14rpx 32rpx var(--pf-shadow, rgba(129, 104, 55, 0.28));

    .hero-bg {
        position: absolute;
        right: -80rpx;
        top: -120rpx;
        width: 320rpx;
        height: 320rpx;
        border-radius: 50%;
        background: rgba(255, 255, 255, 0.16);
    }

    .hero-avatar {
        position: relative;
        width: 128rpx;
        height: 128rpx;
        flex-shrink: 0;
        margin-right: 26rpx;
        border-radius: 50%;
        overflow: hidden;
        background-color: rgba(255, 255, 255, 0.34);
        /* 用 box-shadow 画描边，避免 border 挤压内部图片尺寸 */
        box-shadow: 0 0 0 4rpx rgba(255, 255, 255, 0.56);

        .avatar-img {
            width: 100%;
            height: 100%;
            display: block;
            border-radius: 50%;
            overflow: hidden;
        }

        .avatar-placeholder {
            width: 100%;
            height: 100%;
            display: flex;
            align-items: center;
            justify-content: center;
            border-radius: 50%;
            background-color: rgba(255, 255, 255, 0.42);
            color: var(--pf-ink, #1f2329);
            font-size: 52rpx;
            font-weight: 600;
        }

        /* 上传点击层：只覆盖、不参与图片布局，避免 virtualHost 的 inherit 尺寸链影响头像 */
        .avatar-upload {
            position: absolute;
            left: 0;
            top: 0;
            width: 100%;
            height: 100%;
            z-index: 2;
        }

        .avatar-mask {
            position: absolute;
            left: 0;
            bottom: 0;
            width: 100%;
            height: 44rpx;
            display: flex;
            align-items: center;
            justify-content: center;
            background-color: rgba(0, 0, 0, 0.42);
            color: #fff;
            font-size: 22rpx;
        }
    }

    .hero-info {
        position: relative;
        flex: 1;
        min-width: 0;
        color: var(--pf-ink, #1f2329);

        .hero-name {
            font-size: 34rpx;
            line-height: 46rpx;
            font-weight: 700;
            overflow: hidden;
            text-overflow: ellipsis;
            white-space: nowrap;
            color: var(--pf-ink, #1f2329);
        }

        .hero-sub {
            margin-top: 6rpx;
            font-size: 24rpx;
            color: var(--pf-ink-soft, rgba(31, 35, 41, 0.74));
        }

        .hero-tags {
            margin-top: 14rpx;
            display: flex;
            flex-wrap: wrap;

            .hero-tag {
                display: flex;
                align-items: center;
                margin-right: 14rpx;
                padding: 4rpx 16rpx;
                border-radius: 999rpx;
                font-size: 22rpx;
                color: var(--pf-ink, #1f2329);
                background-color: rgba(255, 255, 255, 0.4);

                .iconfont {
                    font-size: 22rpx;
                    margin-right: 6rpx;
                }
            }
        }
    }
}

/* 卡片 */
.card {
    margin-top: 24rpx;
    padding: 8rpx 24rpx 8rpx;
    border-radius: 28rpx;
    background-color: #fff;
    box-shadow: 0 6rpx 24rpx rgba(17, 24, 39, 0.05);

    .card-title {
        display: flex;
        align-items: center;
        padding: 24rpx 4rpx 12rpx;
        font-size: 28rpx;
        font-weight: 700;
        color: #1f2329;

        .card-bar {
            width: 8rpx;
            height: 30rpx;
            border-radius: 4rpx;
            background-color: var(--pf-accent, #816837);
            margin-right: 14rpx;
        }
    }
}

/* 表单行 */
.row,
:deep(.uni-forms-item) {
    display: flex;
    align-items: center;
    min-height: 100rpx;
    padding: 16rpx 4rpx;
    border-bottom: 1rpx solid #f2f3f5;
    box-sizing: border-box;
}

:deep(.uni-forms-item:last-child),
.row:last-child {
    border-bottom: none;
}

:deep(.uni-forms-item) {
    margin-bottom: 0;
}

/* #label 插槽内容会整体替换 uni-forms-item__label，这里按行内元素排布 */
:deep(.uni-forms-item__content) {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    align-items: flex-end;
}

:deep(.uni-forms-item__error) {
    position: static;
    transform: none;
    opacity: 0;
    padding-top: 4rpx;
    font-size: 22rpx;
    text-align: right;
    width: 100%;

    &.msg--active {
        opacity: 1;
    }
}

:deep(.uni-easyinput) {
    width: 100%;
    text-align: right;
}

:deep(.uni-easyinput__content-input) {
    text-align: right;
    font-size: 28rpx;
    color: #1f2329;
}

:deep(.uni-easyinput__placeholder-class) {
    font-size: 28rpx;
    text-align: right;
}

:deep(.is-disabled) {
    background-color: transparent !important;
}

/* 小程序端 #label 插槽会被编译成 <view slot="label"> 块级包裹层，
   图标与文案必须再包一层 flex 容器才会同行 */
.row-label-group {
    display: flex;
    align-items: center;
    flex-shrink: 0;
}

.row-icon {
    width: 56rpx;
    height: 56rpx;
    flex-shrink: 0;
    margin-right: 18rpx;
    border-radius: 18rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    background-color: var(--pf-tint, rgba(129, 104, 55, 0.1));
    color: var(--pf-accent, #816837);

    .iconfont {
        font-size: 28rpx;
        line-height: 1;
    }
}

.row-label {
    flex-shrink: 0;
    font-size: 28rpx;
    color: #1f2329;
}

.row-value {
    flex: 1;
    min-width: 0;
    display: flex;
    align-items: center;
    justify-content: flex-end;
    font-size: 28rpx;
    color: #1f2329;
    text-align: right;

    &--muted {
        color: #8a8f99;
    }

    &--link {
        color: var(--pf-accent, #816837);
    }
}

.row-arrow {
    font-size: 24rpx;
    margin-left: 10rpx;
    color: #c3c7ce;
    flex-shrink: 0;
}

.row-hover {
    background-color: #f7f8fa;
}

/* 注销账号 */
.card--danger {
    .row--danger {
        border-bottom: none;
    }

    .row-label--danger {
        color: #f04438;
    }

    .row-icon--danger {
        background-color: #fef0ee;
        color: #f04438;
    }

    .danger-text {
        font-size: 22rpx;
        color: #b3b7bf;
    }
}

/* 底部操作栏 */
.btn-box {
    display: flex;
    align-items: center;
    height: 100%;
    padding: 16rpx 24rpx;
    box-sizing: border-box;

    .btn {
        flex: 1;
        height: 88rpx;
        border-radius: 999rpx;
        display: flex;
        align-items: center;
        justify-content: center;
        font-size: 30rpx;
        font-weight: 600;

        & + & {
            margin-left: 24rpx;
        }

        &--ghost {
            color: var(--pf-accent, #816837);
            background-color: #fff;
            border: 2rpx solid var(--pf-accent, #816837);
        }

        &--primary {
            color: var(--pf-ink, #1f2329);
            background: linear-gradient(135deg, var(--pf-start, #D7C8AA) 0%, var(--pf-end, #ACA088) 100%);
            box-shadow: 0 8rpx 20rpx var(--pf-shadow, rgba(129, 104, 55, 0.28));
        }

        &--disabled {
            opacity: 0.6;
        }
    }
}
</style>

<style lang="scss">
/* 资料页整体底色：浅灰衬托白色卡片 */
page {
    background-color: #f4f5f7;
}
</style>
