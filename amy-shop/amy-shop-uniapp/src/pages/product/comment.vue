<template>
    <tig-layout title="商品评价">
        <view class="comment-page" :style="cmStyle">
            <!-- 评价概览 -->
            <view v-if="summary.total || summary.goodPercent" class="summary-card">
                <view class="summary-score">
                    <view class="score-value">
                        <text class="score-num">{{ summary.goodPercent ?? 0 }}</text>
                        <text class="score-unit">%</text>
                    </view>
                    <text class="score-label">{{ $t("好评率") }}</text>
                    <uni-rate :value="5" :readonly="true" size="14" :color="themeColors.inkFaint" :active-color="themeColors.ink" />
                </view>
                <view class="summary-split" />
                <view class="summary-stats">
                    <view class="stat-row" @click="switchTab(1)">
                        <text class="stat-label">{{ $t("全部评价") }}</text>
                        <text class="stat-num">{{ summary.total ?? 0 }}</text>
                    </view>
                    <view class="stat-row" @click="switchTab(2)">
                        <text class="stat-label">{{ $t("好评") }}</text>
                        <text class="stat-num">{{ summary.goodCount ?? 0 }}</text>
                    </view>
                    <view class="stat-row" @click="switchTab(3)">
                        <text class="stat-label">{{ $t("中评") }}</text>
                        <text class="stat-num">{{ summary.moderateCount ?? 0 }}</text>
                    </view>
                    <view class="stat-row" @click="switchTab(4)">
                        <text class="stat-label">{{ $t("差评") }}</text>
                        <text class="stat-num">{{ summary.badCount ?? 0 }}</text>
                    </view>
                </view>
            </view>

            <!-- 筛选栏 -->
            <view class="filter-bar">
                <view
                    v-for="tab in tabs"
                    :key="tab.type"
                    class="filter-item"
                    :class="{ active: activeType === tab.type }"
                    @click="switchTab(tab.type)"
                >
                    <text class="filter-label">{{ $t(tab.label) }}</text>
                    <text v-if="tab.count >= 0" class="filter-count">{{ tab.count }}</text>
                </view>
            </view>

            <!-- 首屏骨架 -->
            <view v-if="firstLoading" class="skeleton-list">
                <view v-for="n in 2" :key="n" class="skeleton-card">
                    <view class="skeleton-head">
                        <view class="skeleton-avatar skeleton-block" />
                        <view class="skeleton-meta">
                            <view class="skeleton-line short skeleton-block" />
                            <view class="skeleton-line tiny skeleton-block" />
                        </view>
                    </view>
                    <view class="skeleton-line skeleton-block" />
                    <view class="skeleton-line medium skeleton-block" />
                </view>
            </view>

            <!-- 评价列表 -->
            <view v-else-if="commentList.length > 0" class="comment-list">
                <view v-for="item in commentList" :key="item.commentId || item.content" class="comment-card">
                    <view class="comment-head">
                        <view class="avatar-wrap">
                            <image v-if="item.avatar" class="avatar" :src="imageFormat(item.avatar)" mode="aspectFill" />
                            <view v-else class="avatar avatar-fallback">{{ avatarText(item.username) }}</view>
                        </view>
                        <view class="user-meta">
                            <view class="user-line">
                                <text class="username">{{ item.username || $t("匿名用户") }}</text>
                                <text v-if="item.isTop === 1" class="badge">{{ $t("置顶") }}</text>
                            </view>
                            <uni-rate :value="item.commentRank || 0" :readonly="true" size="13" :color="themeColors.accentFaint" :active-color="themeColors.accent" />
                        </view>
                        <text class="comment-time">{{ formatTime(item.addTime) }}</text>
                    </view>

                    <view v-if="skuText(item)" class="sku-line">{{ skuText(item) }}</view>

                    <view class="comment-body">{{ item.content }}</view>

                    <view v-if="tagList(item).length" class="tag-list">
                        <text v-for="(tag, tagIndex) in tagList(item)" :key="tagIndex" class="tag">{{ tag }}</text>
                    </view>

                    <view v-if="picList(item).length" class="pic-grid">
                        <view
                            v-for="(pic, picIndex) in picList(item)"
                            :key="picIndex"
                            class="pic-box"
                            @click="previewPics(item, picIndex)"
                        >
                            <image :src="pic" mode="aspectFill" lazy-load />
                        </view>
                    </view>

                    <view v-if="item.reply && item.reply.content" class="reply-box">
                        <view class="reply-title">
                            <text class="reply-tag">{{ $t("商家回复") }}</text>
                            <text class="reply-time">{{ formatTime(item.reply.addTime) }}</text>
                        </view>
                        <view class="reply-content">{{ item.reply.content }}</view>
                    </view>

                    <view v-if="item.usefull" class="comment-foot">
                        <view class="useful-pill">
                            <uni-icons type="hand-up-filled" size="13" :color="themeColors.accent" />
                            <text>{{ item.usefull }} {{ $t("人觉得有用") }}</text>
                        </view>
                    </view>
                </view>

                <view class="list-footer">
                    <view v-if="loadingMore" class="footer-loading">
                        <image class="loading-icon" lazy-load :src="staticResource('common/loading.gif')" />
                        <text>{{ $t("加载中") }}...</text>
                    </view>
                    <text v-else-if="hasMore">{{ $t("上拉加载更多") }}</text>
                    <text v-else>{{ $t("没有更多评价了") }}</text>
                </view>
            </view>

            <!-- 空状态 -->
            <empty-box v-else mode="message" :text="$t('暂无评价')" height="420rpx" background="transparent" />
        </view>
    </tig-layout>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { imageFormat } from "@/utils/format";
import { onLoad, onReachBottom, onUnload } from "@dcloudio/uni-app";
import { getComment, getCommentList } from "@/api/product/product";
import type { CommentDetail, CommentItem } from "@/types/product/product";
import { staticResource } from "@/utils";
import { useI18n } from "vue-i18n";
import { useThemeStore } from "@/store/theme";
import { buildThemeSurfaceStyle, colorToRgba } from "@/utils/themeColor";

const { t } = useI18n();
const themeStore = useThemeStore();

const cmStyle = computed(() => buildThemeSurfaceStyle(themeStore.themeStyle, "cm"));
const themeColors = computed(() => {
    const theme = (themeStore.themeStyle || {}) as Record<string, string>;
    const ink = theme["--main-text"] || "#1f2329";
    const accent = theme["--price"] || theme["--icon"] || theme["--vice-text"] || "#816837";
    return {
        ink,
        inkFaint: colorToRgba(ink, 0.28) || ink,
        accent,
        accentFaint: colorToRgba(accent, 0.22) || accent
    };
});

const productId = ref<any>("");
const summary = ref<CommentDetail>({});
const activeType = ref(1);
const commentList = ref<CommentItem[]>([]);
const page = ref(1);
const size = 10;
const total = ref(0);
const firstLoading = ref(true);
const loadingMore = ref(false);

const tabs = computed(() => [
    { type: 1, label: t("全部"), count: summary.value.total ?? 0 },
    { type: 2, label: t("好评"), count: summary.value.goodCount ?? 0 },
    { type: 3, label: t("中评"), count: summary.value.moderateCount ?? 0 },
    { type: 4, label: t("差评"), count: summary.value.badCount ?? 0 },
    { type: 5, label: t("有图"), count: summary.value.showCount ?? 0 }
]);
const hasMore = computed(() => commentList.value.length < total.value);

const loadSummary = async () => {
    try {
        summary.value = (await getComment(productId.value)) || {};
    } catch (error) {
        // 概览加载失败不影响评价列表展示
    }
};

const fetchList = async (reset = false) => {
    if (loadingMore.value && !reset) return;
    if (reset) {
        page.value = 1;
        commentList.value = [];
        total.value = 0;
        firstLoading.value = true;
    } else {
        loadingMore.value = true;
    }
    try {
        const result = await getCommentList(productId.value, {
            type: activeType.value,
            page: page.value,
            size
        });
        const records = Array.isArray(result?.records) ? result.records : [];
        commentList.value = [...commentList.value, ...records];
        total.value = Number(result?.total || 0);
    } catch (error: any) {
        uni.showToast({
            title: error?.message || t("加载失败"),
            icon: "none"
        });
    } finally {
        firstLoading.value = false;
        loadingMore.value = false;
    }
};

const switchTab = (type: number) => {
    if (activeType.value === type && !firstLoading.value) return;
    activeType.value = type;
    fetchList(true);
};

const tagList = (item: CommentItem): string[] => {
    let tags: any = item.commentTag;
    if (!tags) return [];
    if (typeof tags === "string") {
        try {
            tags = JSON.parse(tags);
        } catch {
            return [];
        }
    }
    return Array.isArray(tags) ? tags.filter((tag) => typeof tag === "string" && tag.trim()).slice(0, 4) : [];
};

const picList = (item: CommentItem, useThumb = true): string[] => {
    let pics: any = item.showPics;
    if (!pics) return [];
    if (typeof pics === "string") {
        try {
            pics = JSON.parse(pics);
        } catch {
            return [];
        }
    }
    if (!Array.isArray(pics)) return [];
    return pics
        .map((pic: any) => {
            const url = typeof pic === "string" ? pic : useThumb ? pic?.picThumb || pic?.picUrl : pic?.picUrl || pic?.picThumb;
            return imageFormat(url || "");
        })
        .filter(Boolean);
};

const previewPics = (item: CommentItem, index: number) => {
    const urls = picList(item, false);
    if (!urls.length) return;
    uni.previewImage({
        urls,
        current: urls[index] || urls[0]
    });
};

const skuText = (item: CommentItem): string => {
    const data: any = item.skuData;
    if (!Array.isArray(data) || !data.length) return "";
    return data.map((pair: any) => pair?.value || pair?.attrValue || "").filter(Boolean).join(" / ");
};

const avatarText = (name?: string) => (name ? name.trim().slice(0, 1) : "匿");

const formatTime = (time?: string) => (time ? String(time).slice(0, 10) : "");

onLoad((option) => {
    const id = option?.id;
    if (id) {
        productId.value = id;
        loadSummary();
        fetchList(true);
    } else {
        firstLoading.value = false;
    }
});

onReachBottom(() => {
    if (firstLoading.value || loadingMore.value || !hasMore.value) return;
    page.value++;
    fetchList();
});

// 关闭预览图片
onUnload(() => {
    // #ifdef  H5 || APP
    uni.closePreviewImage();
    // #endif
});
</script>

<style lang="scss" scoped>
/* ===== 主题化：浅底 + 白色圆角卡 + 主题渐变色块（与购物车/订单页一致） ===== */
.comment-page {
    min-height: 100vh;
    background: var(--vice-bg, #f7f8fa);
    padding: 24rpx 24rpx 8rpx;
    box-sizing: border-box;
}

.summary-card {
    position: relative;
    overflow: hidden;
    display: flex;
    align-items: center;
    padding: 32rpx 28rpx;
    border-radius: 28rpx;
    margin-bottom: 24rpx;
    background: linear-gradient(135deg, var(--cm-start, #d7c8aa) 0%, var(--cm-end, #aca088) 100%);
    box-shadow: 0 10rpx 28rpx var(--cm-shadow, rgba(129, 104, 55, 0.28));
    color: var(--cm-ink, #1f2329);

    &::after {
        content: "";
        position: absolute;
        right: -80rpx;
        top: -90rpx;
        width: 240rpx;
        height: 240rpx;
        border-radius: 50%;
        background: rgba(255, 255, 255, 0.18);
        pointer-events: none;
    }

    .summary-score {
        position: relative;
        z-index: 1;
        width: 210rpx;
        display: flex;
        flex-direction: column;
        align-items: center;
        flex-shrink: 0;

        .score-value {
            display: flex;
            align-items: baseline;
            color: var(--cm-ink, #1f2329);
            line-height: 1;
        }

        .score-num {
            font-size: 68rpx;
            font-weight: 700;
        }

        .score-unit {
            font-size: 26rpx;
            font-weight: 600;
            margin-left: 4rpx;
        }

        .score-label {
            font-size: 22rpx;
            color: var(--cm-ink-soft, rgba(31, 35, 41, 0.72));
            margin: 12rpx 0 14rpx;
        }
    }

    .summary-split {
        position: relative;
        z-index: 1;
        width: 1rpx;
        align-self: stretch;
        background: var(--cm-ink-faint, rgba(31, 35, 41, 0.3));
        margin: 6rpx 24rpx;
    }

    .summary-stats {
        position: relative;
        z-index: 1;
        flex: 1;
        display: flex;
        flex-direction: column;

        .stat-row {
            display: flex;
            justify-content: space-between;
            align-items: center;
            padding: 8rpx 0;

            .stat-label {
                font-size: 24rpx;
                color: var(--cm-ink-soft, rgba(31, 35, 41, 0.72));
            }

            .stat-num {
                font-size: 27rpx;
                font-weight: 700;
                color: var(--cm-ink, #1f2329);
            }
        }
    }
}

.filter-bar {
    display: flex;
    align-items: center;
    gap: 6rpx;
    background: #fff;
    border-radius: 999rpx;
    padding: 8rpx;
    margin-bottom: 24rpx;
    box-shadow: 0 6rpx 20rpx var(--cm-tint, rgba(17, 24, 39, 0.05));

    .filter-item {
        flex: 1;
        display: flex;
        align-items: center;
        justify-content: center;
        height: 64rpx;
        border-radius: 999rpx;
        font-size: 24rpx;
        color: #6b7078;
        transition: all 0.2s ease;

        .filter-count {
            font-size: 19rpx;
            color: #a6abb5;
            margin-left: 4rpx;
        }

        &.active {
            background: linear-gradient(135deg, var(--cm-start, #d7c8aa) 0%, var(--cm-end, #aca088) 100%);
            color: var(--cm-ink, #1f2329);
            font-weight: 600;
            box-shadow: 0 4rpx 12rpx var(--cm-shadow, rgba(129, 104, 55, 0.24));

            .filter-count {
                color: var(--cm-ink, #1f2329);
                opacity: 0.78;
            }
        }
    }
}

.comment-list {
    .comment-card {
        background: #fff;
        border-radius: 28rpx;
        padding: 28rpx 26rpx;
        margin-bottom: 24rpx;
        box-shadow: 0 8rpx 24rpx var(--cm-tint, rgba(17, 24, 39, 0.05));

        .comment-head {
            display: flex;
            align-items: center;

            .avatar-wrap {
                width: 72rpx;
                height: 72rpx;
                margin-right: 20rpx;
                flex-shrink: 0;

                .avatar {
                    width: 72rpx;
                    height: 72rpx;
                    border-radius: 50%;
                    display: block;
                }

                .avatar-fallback {
                    display: flex;
                    align-items: center;
                    justify-content: center;
                    font-size: 30rpx;
                    font-weight: 600;
                    color: var(--cm-accent, #816837);
                    background: var(--cm-tint, #f2f3f7);
                    border: 1rpx solid var(--cm-tint-strong, transparent);
                    box-sizing: border-box;
                }
            }

            .user-meta {
                flex: 1;
                min-width: 0;

                .user-line {
                    display: flex;
                    align-items: center;
                    margin-bottom: 8rpx;

                    .username {
                        font-size: 28rpx;
                        font-weight: 600;
                        color: #1f2329;
                        max-width: 320rpx;
                        overflow: hidden;
                        text-overflow: ellipsis;
                        white-space: nowrap;
                    }

                    .badge {
                        font-size: 19rpx;
                        font-weight: 600;
                        color: var(--cm-accent, #816837);
                        background: var(--cm-tint, #faf4e9);
                        border: 1rpx solid var(--cm-tint-strong, rgba(129, 104, 55, 0.18));
                        border-radius: 999rpx;
                        padding: 2rpx 12rpx;
                        margin-left: 12rpx;
                        line-height: 1.5;
                    }
                }
            }

            .comment-time {
                font-size: 21rpx;
                color: #a6abb5;
                align-self: flex-start;
                margin-top: 4rpx;
                flex-shrink: 0;
            }
        }

        .sku-line {
            display: inline-block;
            font-size: 21rpx;
            color: var(--cm-accent, #816837);
            background: var(--cm-tint, #faf4e9);
            border: 1rpx solid var(--cm-tint-strong, transparent);
            border-radius: 999rpx;
            padding: 6rpx 18rpx;
            margin-top: 20rpx;
            line-height: 1.4;
        }

        .comment-body {
            font-size: 28rpx;
            color: #2b2f36;
            line-height: 1.75;
            margin: 20rpx 0;
            word-break: break-all;
        }

        .tag-list {
            display: flex;
            flex-wrap: wrap;
            margin-bottom: 14rpx;

            .tag {
                font-size: 21rpx;
                color: var(--cm-accent, #816837);
                background: var(--cm-tint, #fff7eb);
                border-radius: 999rpx;
                padding: 6rpx 18rpx;
                margin-right: 12rpx;
                margin-bottom: 12rpx;
                line-height: 1.4;
            }
        }

        .pic-grid {
            display: flex;
            flex-wrap: wrap;

            .pic-box {
                width: 204rpx;
                height: 204rpx;
                margin-right: 14rpx;
                margin-bottom: 14rpx;
                border-radius: 16rpx;
                overflow: hidden;
                background: var(--cm-tint, #f6f7f9);

                image {
                    width: 100%;
                    height: 100%;
                    display: block;
                }
            }
        }

        .reply-box {
            background: var(--cm-tint, #f7f8fa);
            border-left: 6rpx solid var(--cm-accent, #816837);
            border-radius: 8rpx 16rpx 16rpx 8rpx;
            padding: 20rpx 22rpx;
            margin-top: 10rpx;

            .reply-title {
                display: flex;
                align-items: center;
                justify-content: space-between;
                margin-bottom: 10rpx;

                .reply-tag {
                    font-size: 22rpx;
                    font-weight: 700;
                    color: var(--cm-accent, #816837);
                }

                .reply-time {
                    font-size: 20rpx;
                    color: #a6abb5;
                }
            }

            .reply-content {
                font-size: 24rpx;
                color: #4a4f57;
                line-height: 1.65;
            }
        }

        .comment-foot {
            display: flex;
            align-items: center;
            justify-content: flex-end;
            margin-top: 18rpx;

            .useful-pill {
                display: flex;
                align-items: center;
                padding: 6rpx 18rpx;
                border-radius: 999rpx;
                background: var(--cm-tint, #f7f8fa);
                font-size: 21rpx;
                color: var(--cm-accent, #816837);
                line-height: 1.4;

                text {
                    margin-left: 6rpx;
                }
            }
        }
    }

    .list-footer {
        display: flex;
        align-items: center;
        justify-content: center;
        padding: 26rpx 0 40rpx;
        font-size: 22rpx;
        color: #a6abb5;

        .footer-loading {
            display: flex;
            align-items: center;

            .loading-icon {
                width: 30rpx;
                height: 30rpx;
                margin-right: 10rpx;
            }
        }
    }
}

.skeleton-list {
    .skeleton-card {
        background: #fff;
        border-radius: 28rpx;
        padding: 28rpx 26rpx;
        margin-bottom: 24rpx;
        box-shadow: 0 8rpx 24rpx var(--cm-tint, rgba(17, 24, 39, 0.05));

        .skeleton-head {
            display: flex;
            align-items: center;
            margin-bottom: 24rpx;

            .skeleton-avatar {
                width: 72rpx;
                height: 72rpx;
                border-radius: 50%;
                margin-right: 20rpx;
            }

            .skeleton-meta {
                flex: 1;
            }
        }
    }

    .skeleton-block {
        background: var(--cm-tint-strong, #eef0f4);
        border-radius: 8rpx;
        animation: pulse 1.2s ease-in-out infinite;
    }

    .skeleton-line {
        height: 24rpx;
        margin-bottom: 16rpx;

        &.short {
            width: 180rpx;
        }

        &.tiny {
            width: 120rpx;
            height: 18rpx;
        }

        &.medium {
            width: 70%;
        }
    }
}

@keyframes pulse {
    0%,
    100% {
        opacity: 1;
    }
    50% {
        opacity: 0.45;
    }
}
</style>
