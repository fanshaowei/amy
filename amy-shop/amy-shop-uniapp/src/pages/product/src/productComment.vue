<template>
    <view class="product-comment-card">
        <view class="comment-title flex justify-between align-center">
            <view class="txt">
                {{ $t("评价") }}<text>({{ comment.total ?? 0 }})</text>
            </view>
            <view class="more" @click="toPage(`/pages/product/comment?id=${productId}`)">
                <view class="rate-box">
                    <view class="rate-text">
                        <text class="rate-label">{{ $t("好评") }}</text>
                        <text class="rate-num">{{ comment.goodPercent ?? 0 }}%</text>
                    </view>
                    <view class="rate-bar">
                        <view class="rate-bar-inner" :style="{ width: `${Math.min(Number(comment.goodPercent ?? 0), 100)}%` }" />
                    </view>
                </view>
                <uni-icons type="right" size="16" color="#bfbfbf" />
            </view>
        </view>
        <block v-if="commentList.length > 0">
            <view v-for="(item, index) in commentList.slice(0, 2)" :key="index" class="comment-item">
                <view class="user-info flex justify-between align-center">
                    <view class="user-name flex align-center">
                        <view class="head_logo">
                            <image :src="imageFormat(item?.avatar || '')" />
                        </view>
                        <view>
                            <text>{{ item.username }}</text>
                            <uni-rate :readonly="true" :value="item.commentRank" size="14" color="#bfbfbf" active-color="#ffa800" />
                        </view>
                    </view>
                    <view class="time">{{ item.addTime }}</view>
                </view>
                <view class="user-content">
                    {{ item.content }}
                </view>
                <view class="user-imgs flex-wrap align-center">
                    <image
                        v-for="(pic, index) in item.showPics"
                        :key="index"
                        :src="imageFormat(pic.picThumb)"
                        @click="imagePreview(imageFormat(pic?.picUrl || ''))"
                    />
                </view>
            </view>
        </block>
        <block v-else>
            <view class="no-data"> {{ $t("暂无评价") }}~ </view>
        </block>

        <view class="comment-btn-box flex align-center justify-around">
            <view class="btn flex align-center" @click="toPage(`/pages/product/comment?id=${productId}`)">
                <uni-icons type="chat" size="20" color="#333" />
                <text>{{ $t("全部评价") }}({{ comment.total ?? 0 }})</text>
            </view>
            <view class="btn flex align-center" @click="toPage(`/pages/product/consult?id=${productId}`)">
                <uni-icons type="chatboxes" size="20" color="#333" />
                <text>{{ $t("购买咨询") }}({{ consultationTotal ?? 0 }})</text>
            </view>
        </view>
    </view>
</template>

<script setup lang="ts">
import { reactive, ref } from "vue";
import { imageFormat } from "@/utils/format";
import { onLoad, onReachBottom } from "@dcloudio/uni-app";
import { getComment, getCommentList, getProductConsultationList } from "@/api/product/product";
import type { CommentDetail, CommentItem, ProductConsultationItem } from "@/types/product/product";
const emit = defineEmits(["change"]);
interface Props {
    productId: number;
}
const props = defineProps<Props>();
const loading = ref(false);
const comment = ref<CommentDetail>({});
const commentList = ref<CommentItem[]>([]);
const page = ref<number>(1);
const size = ref(10);
const toPage = (url: string) => {
    uni.navigateTo({
        url: url
    });
};
const imagePreview = (url: string) => {
    uni.previewImage({
        urls: [url]
    });
};
const _getComment = async (id: any) => {
    loading.value = true;
    try {
        const result = await getComment(id);
        comment.value = result;
    } catch (error) {
    } finally {
        loading.value = false;
    }
};
const _getCommentList = async (id: any) => {
    loading.value = true;
    try {
        const result = await getCommentList(id, {
            type: 1,
            page: page.value
        });
        commentList.value = result.records;
    } catch (error: any) {
        uni.showToast({
            title: error.message,
            icon: "none"
        });
    } finally {
        loading.value = false;
    }
};
const consultationList = ref<ProductConsultationItem[]>([]);
const consultationTotal = ref(0);
const fetchConsultation = async (id: any) => {
    try {
        const result = await getProductConsultationList({ productId: id, page: page.value, size: size.value });
        consultationList.value = result.records;
        consultationTotal.value = result.total;
    } catch (error: any) {
    } finally {
        loading.value = false;
    }
};
onLoad((option) => {
    if (option) {
        const { id } = option;
        if (id) {
            _getComment(id);
            _getCommentList(id);
            fetchConsultation(id);
        }
    }
});
</script>

<style lang="scss" scoped>
.product-comment-card {
    background-color: #fff;
    padding: 24rpx;
    border-radius: 24rpx;
    margin: 20rpx 0;
    box-shadow: 0 6rpx 24rpx var(--pd-tint, rgba(17, 24, 39, 0.05));
    .comment-title {
        padding-bottom: 20rpx;
        border-bottom: 1rpx solid #f2f3f5;
        .txt {
            font-size: 30rpx;
            font-weight: 700;
            color: #1f2329;
            text {
                margin-left: 6rpx;
                font-size: 24rpx;
                color: #a3a8b3;
                font-weight: 400;
            }
        }
        .more {
            display: flex;
            align-items: center;
            font-size: 26rpx;

            .rate-box {
                display: flex;
                align-items: center;
            }
            .rate-text {
                display: flex;
                align-items: baseline;
                .rate-label {
                    font-size: 22rpx;
                    color: #8a8f99;
                }
                .rate-num {
                    font-size: 26rpx;
                    font-weight: 700;
                    color: var(--pd-accent, var(--general));
                    margin-left: 6rpx;
                }
            }
            .rate-bar {
                width: 110rpx;
                height: 8rpx;
                border-radius: 999rpx;
                background-color: #f0f1f3;
                margin-left: 14rpx;
                overflow: hidden;

                .rate-bar-inner {
                    height: 100%;
                    border-radius: 999rpx;
                    background: linear-gradient(90deg, var(--pd-accent, var(--general)), var(--pd-start, var(--vice-bg)));
                }
            }
        }
    }
    .comment-item {
        margin: 24rpx 0;
        border-bottom: 1rpx solid #f2f3f5;
        padding-bottom: 24rpx;
        .user-info {
            .user-name {
                font-size: 25rpx;
                color: #1f2329;
                font-weight: 600;
                .head_logo {
                    margin-right: 18rpx;
                    image {
                        width: 60rpx;
                        height: 60rpx;
                        border-radius: 100rpx;
                        background-color: #f4f5f7;
                    }
                }
            }
            .time {
                font-size: 22rpx;
                color: #a3a8b3;
            }
        }
        .user-content {
            margin: 16rpx 0;
            font-size: 26rpx;
            line-height: 1.65;
            color: #4b5563;
        }
        .user-imgs {
            image {
                width: 96rpx;
                height: 96rpx;
                margin-right: 12rpx;
                margin-bottom: 12rpx;
                border-radius: 10rpx;
                background-color: #f4f5f7;
            }
        }
    }
    .comment-btn-box {
        padding: 4rpx 0;
        .btn {
            color: var(--pd-accent, #4b5563);
            font-size: 24rpx;
            font-weight: 500;
            padding: 10rpx 32rpx;
            border: 1rpx solid var(--pd-tint-strong, #e5e7eb);
            border-radius: 999rpx;
            background-color: var(--pd-tint, #fafafa);
        }
    }
    .no-data {
        font-size: 26rpx;
        color: #a3a8b3;
        display: flex;
        align-items: center;
        justify-content: center;
        padding: 48rpx 0;
    }
}
</style>
