<script setup lang="ts">
import { computed } from 'vue'
import { RESERVE_STATUS } from '@/types'

const props = defineProps<{ status: number }>()

const info = computed(() => RESERVE_STATUS[props.status] || { text: '未知', type: 'expired' })
</script>

<template>
  <text class="badge" :class="`badge--${info.type}`">{{ info.text }}</text>
</template>

<style scoped lang="scss">
/* 浅色磨砂卡上的状态胶囊。
 * 配色原则：只保留两个色相 —— 主题色（待核销 / 预约中）与低饱和砖红（已取消 / 失败），
 * 其余用墨色深浅表达「完成 / 失效」。
 * 早前给深靛卡写的淡色字 + 白色 alpha 底在浅底上只有 1.1~1.4；改成固定琥珀/深绿后
 * 又与主题（如薄荷 #5FB89A）撞色，所以待核销改吃主题派生的 --spas-status-text。 */
.badge {
  padding: 6rpx 20rpx;
  border-radius: 24rpx;
  font-size: 22rpx;
  line-height: 1.4;
  font-weight: 500;
  flex-shrink: 0;
}
/* 待核销：当前要办的事，实底 + 主题深色字，是唯一的「活跃」标签 */
.badge--pending {
  background: var(--spas-status-soft, rgba(47, 106, 86, 0.14));
  color: $art-status;
}
/* 预约中：同一色相但走描边，与待核销区分「已确认 / 尚未到核销点」 */
.badge--booking {
  background: transparent;
  color: $art-status;
  box-shadow: inset 0 0 0 1rpx var(--spas-status-line, rgba(47, 106, 86, 0.42));
}
/* 已核销：完成态，弱化为墨色，不再抢主题色 */
.badge--done {
  background: rgba(21, 29, 51, 0.07);
  color: $art-text-strong;
}
/* 已过期：更淡一档，视觉上"退到后排" */
.badge--expired {
  background: rgba(21, 29, 51, 0.05);
  color: rgba(21, 29, 51, 0.66);
}
/* 已取消 / 预约失败：负向语义必须独立于主题色，但压饱和度 */
.badge--cancel,
.badge--fail {
  background: $art-danger-soft;
  color: $art-danger;
}
</style>
