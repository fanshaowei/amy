<script setup lang="ts">
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import type { NoticeDetail } from '@/types'
import { getAboutUsNotice } from '@/api/notice'
import { showError } from '@/utils/request'
import PageHero from '@/components/PageHero.vue'

/**
 * 「关于我们」正文取自后台系统公告：noticeTitle=AboutUs 且 noticeType=2，
 * noticeContent 为 HTML 富文本，交给 rich-text 渲染。
 */
const detail = ref<NoticeDetail | null>(null)
const loading = ref(true)

async function loadAboutUs() {
  loading.value = true
  try {
    detail.value = await getAboutUsNotice()
  } catch (e) {
    detail.value = null
    showError(e, '关于我们内容加载失败')
  } finally {
    loading.value = false
  }
}

onShow(loadAboutUs)
</script>

<template>
  <view class="about" :style="themeStyle">
    <PageHero title="关于我们" eyebrow="ABOUT · SUN PALACE" subtitle="服务说明与预约规则" compact flush />

    <view v-if="loading" class="about__card about__state">
      <view class="about__skeleton about__skeleton--title"></view>
      <view class="about__skeleton"></view>
      <view class="about__skeleton"></view>
      <view class="about__skeleton about__skeleton--short"></view>
    </view>

    <view v-else-if="detail && detail.noticeContent" class="about__card">
      <rich-text class="about__rich" :nodes="detail.noticeContent"></rich-text>
    </view>

    <view v-else class="about__card about__state">
      <text>暂无关于我们内容</text>
    </view>
  </view>
</template>

<style scoped lang="scss">
.about {
  min-height: 100vh;
  /* 顶部交给页头自身的 16rpx 上边距，与其它内页一致；底部留足滚动呼吸 */
  padding: 0 24rpx $art-page-bottom;
}
.about__card {
  @include art-card(0.62, 20px, 32rpx);
  /* 与「我的」页的「页头 → 首张卡」保持同一节奏，不再贴在页头底部 */
  margin-top: $art-gap;
  padding: 40rpx 28rpx;
  line-height: 1.9;
  font-size: 28rpx;
  color: $art-text;
}
.about__rich {
  display: block;
  width: 100%;
  word-break: break-all;
}
.about__state {
  text-align: center;
  font-size: 26rpx;
  color: $art-text-dim;
}
@keyframes skeleton-flow {
  0% { background-position: 100% 0; }
  100% { background-position: -100% 0; }
}
.about__skeleton {
  height: 24rpx;
  width: 100%;
  border-radius: 10rpx;
  background: rgba(255, 255, 255, 0.1);
  margin-bottom: 20rpx;
  animation: skeleton-flow 1.6s linear infinite;
}
.about__skeleton--title {
  height: 34rpx;
  width: 60%;
  margin-top: 6rpx;
}
.about__skeleton--short {
  width: 40%;
  margin-bottom: 0;
}
</style>
