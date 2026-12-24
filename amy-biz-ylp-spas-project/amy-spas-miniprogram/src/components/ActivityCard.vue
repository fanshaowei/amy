<script setup lang="ts">
import { computed } from 'vue'
import type { Activity } from '@/types'
import { hmsToHm } from '@/utils'
import AppIcon from '@/components/AppIcon.vue'

const props = withDefaults(defineProps<{ activity: Activity; index?: number }>(), { index: 0 })
const emit = defineEmits<{ (e: 'book', id: number): void }>()

/** 可预约日期区间（后端直接下发开始/结束日期） */
const dateRange = computed(() => {
  const { reservationStartDate, reservationEndDate } = props.activity
  if (!reservationStartDate || !reservationEndDate) return ''
  if(reservationStartDate == reservationEndDate) return `${reservationStartDate}`
  return `${reservationStartDate} ~ ${reservationEndDate}`
})

/** 每日开放时段 */
const timeRange = computed(() =>
  hmsToHm(props.activity.reservationStartTime) == hmsToHm(props.activity.reservationEndTime) ? `${hmsToHm(props.activity.reservationStartTime)}`:
  `${hmsToHm(props.activity.reservationStartTime)} ~ ${hmsToHm(props.activity.reservationEndTime)}`
)

/** 号源总数与剩余号数均由后端下发 */
const totalNum = computed(() => props.activity.totalNum || 0)//computed(() => props.activity.totalReservationCount || 0)
const remainNum = computed(() => Math.max(0, props.activity.remainingReservationCount || 0))
const bookedNum = computed(() => Math.max(0, totalNum.value - remainNum.value))

const bookedPercent = computed(() => {
  if (!totalNum.value) return 0
  return Math.round((bookedNum.value / totalNum.value) * 100)
})

/**
 * 号源状态由后端判定：1充足 2紧张 3已满 4当天已截止 5尚未放号（4/5 都不是「号被约完」）
 */
const remainState = computed<'plenty' | 'tight' | 'soldout' | 'closed' | 'notopen'>(() => {
  // 4/5 要放在最前面：这两种状态余号也都是 0，不能落到「已约满」的口径里
  if (props.activity.reservationStatus === 5) return 'notopen'
  if (props.activity.reservationStatus === 4) return 'closed'
  if (props.activity.reservationStatus === 3 || remainNum.value <= 0) return 'soldout'
  if (props.activity.reservationStatus === 2) return 'tight'
  return 'plenty'
})

const remainStateLabel = computed(() => {
  if (remainState.value === 'notopen') return '尚未放号'
  if (remainState.value === 'closed') return '预约已截止'
  if (remainState.value === 'soldout') return '已约满'
  if (remainState.value === 'tight') return '号源紧张'
  return '充足号源'
})

/**
 * 尚未放号时详情接口没有任何时段，点进去是空白页，按钮不给点；
 * 已截止/已约满仍可进详情看当天的时段状态。
 */
const canOpenDetail = computed(() => remainState.value !== 'notopen')

const actionLabel = computed(() => {
  if (remainState.value === 'notopen') return '尚未放号'
  if (remainState.value === 'closed') return '查看时段'
  if (remainState.value === 'soldout') return '已约满'
  return '立即预约'
})

const handleBook = () => {
  if (!canOpenDetail.value) return
  emit('book', props.activity.projectId)
}
</script>

<template>
  <view class="activity-card" :class="`activity-card--${remainState}`">
    <!-- 封面图铺满整张卡做底，上面盖一层「上透下实」的浅色磨砂： -->
    <!-- 上半透出画面做氛围，下半压到近实白，深墨文字始终可读 -->
    <image class="activity-card__bg" :src="activity.coverArtUrl" mode="aspectFill" />
    <view class="activity-card__scrim"></view>

    <view class="activity-card__inner">
      <view class="notice anim-up--3">
        <view class="notice__head">
          <view class="notice__icon">
            <AppIcon name="appointment" :size="28" color="#a8791f" />
          </view>
          <view class="notice__titles">
            <text class="notice__title">预约详情</text>
            <text class="notice__en">APPOINTMENT DETAILS</text>
          </view>
          <view class="notice__count activity-card__badge" :class="`badge--${remainState}`">
            <text class="activity-card__badge-dot"></text>
            <text>{{ remainStateLabel }}</text>
          </view>
        </view>
        <view class="notice__divider"></view>
      </view>


      <view class="activity-card__main">
        <view class="activity-card__eyebrow">
          <AppIcon name="location" :size="20" color="#a8791f" />
          <text>大理·双廊·玉几岛</text>
        </view>
        <view class="activity-card__title">{{ activity.projectName }}</view>

        <view class="activity-card__meta">
          <view class="meta-row">
            <AppIcon name="calendar" :size="22" color="#a8791f" />
            <text>{{ dateRange }}</text>
          </view>
          <view class="meta-row">
            <AppIcon name="clock" :size="22" color="#2f8f7d" />
            <text>{{ timeRange }}</text>
          </view>
        </view>

        <view class="activity-card__rule"></view>

        <view class="activity-card__bottom">
          <view class="stats">
            <view class="stats__line">
              <text class="stats__num">{{ remainNum }}</text>
              <text class="stats__total">/ {{ totalNum }} 余号</text>
              <!-- <text class="stats__pct">{{ bookedPercent }}% 已约</text> -->
            </view>
            <view class="stats__deadline">
              <text>预约截止 {{ hmsToHm(activity.cutOffTime) }}</text>
              <text class="stats__deadline-dot">·</text>
              <text>次日放号 {{ hmsToHm(activity.reservationEndTime) }}</text>
            </view>
          </view>
          <!-- 已约满 / 当天已截止时按钮仍可点：进详情页看当天各时段的不可预约状态；
               尚未放号时详情为空，按钮禁用，避免点进去看到空列表 -->
          <view
            class="activity-card__btn"
            :style="goldButtonStyle"
            :class="{
              'activity-card__btn--muted': remainState === 'soldout' || remainState === 'closed' || remainState === 'notopen',
              'activity-card__btn--disabled': remainState === 'notopen'
            }"
            @tap="handleBook"
          >
            <text>{{ actionLabel }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 底部一条主色→主题强调色的号源进度 -->
    <view class="activity-card__progress">
      <view class="activity-card__progress-fill" :style="{ width: bookedPercent + '%' }"></view>
    </view>
  </view>
</template>

<style scoped lang="scss">
.activity-card {
  position: relative;
  overflow: hidden;
  border-radius: 32rpx;
  margin-bottom: 32rpx;
  /* 高度只由 .activity-card__inner 的 min-height 决定（单一来源），
   * 外层再写一次会变成两处要同步维护的魔法数字。 */
  /* 图片未加载完时的兜底色 */
  background-color: #e9eff3;
  box-shadow: 0 2rpx 6rpx rgba(21, 29, 51, 0.05),
    0 18rpx 44rpx var(--spas-card-shadow, rgba(46, 125, 99, 0.14));
}
.activity-card__bg {
  position: absolute;
  left: 0;
  top: 0;
  width: 100%;
  height: 100%;
}
/* 关键的一层：0~36% 基本不挡（照片原样透出来），46% 起压到主题色淡染，
   58% 起接近实白托住文字。刻意不加 backdrop-filter：一模糊照片就糊成色块，
   用户要的是「图片当背景」，不是「磨砂色块」，所以只靠明度渐变做过渡。 */
.activity-card__scrim {
  position: absolute;
  left: 0;
  top: 0;
  right: 0;
  bottom: 0;
  background-image: linear-gradient(
    178deg,
    rgba(255, 255, 255, 0) 0%,
    rgba(255, 255, 255, 0.04) 22%,
    rgba(255, 255, 255, 0.3) 36%,
    var(--spas-card-glass, rgba(255, 255, 255, 0.86)) 46%,
    var(--spas-card-solid, rgba(255, 255, 255, 0.95)) 58%,
    var(--spas-card-solid, rgba(255, 255, 255, 0.96)) 100%
  );
}
.activity-card--soldout .activity-card__bg,
.activity-card--closed .activity-card__bg,
.activity-card--notopen .activity-card__bg {
  opacity: 0.72;
}

.activity-card__inner {
  position: relative;
  z-index: 2;
  box-sizing: border-box;
  /* 480rpx 是这版卡片一直以来的高度；主题改造时被连带抬到 560rpx，
   * 多出的 80rpx 会被 space-between 全部塞进「编号行 ↔ 标题」之间，
   * 表现为一块莫名的空白，故改回原值。 */
  min-height: 480rpx;
  padding: 26rpx 30rpx 34rpx;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

/* ---------- 顶部：编号 + 状态（压在画面上，用玻璃胶囊保证可读） ---------- */
.activity-card__top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}
.activity-card__serial {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2rpx;
  padding: 8rpx 16rpx 8rpx 14rpx;
  border-radius: 18rpx;
  background: rgba(255, 255, 255, 0.78);
  -webkit-backdrop-filter: blur(12px) saturate(160%);
  backdrop-filter: blur(12px) saturate(160%);
  box-shadow: 0 4rpx 14rpx rgba(21, 29, 51, 0.12),
    inset 0 1rpx 0 rgba(255, 255, 255, 0.9);
}
.activity-card__serial-title {
  font-size: 26rpx;
  font-weight: 700;
  line-height: 1.2;
  letter-spacing: 1rpx;
  color: $art-text-strong;
}
.activity-card__serial-en {
  font-size: 14rpx;
  line-height: 1.2;
  letter-spacing: 1.4rpx;
  color: rgba(21, 29, 51, 0.5);
}
.activity-card__badge {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding: 8rpx 18rpx;
  border-radius: 24rpx;
  font-size: 20rpx;
  font-weight: 600;
  color: #1b2340;
  background: rgba(255, 255, 255, 0.78);
  -webkit-backdrop-filter: blur(12px) saturate(160%);
  backdrop-filter: blur(12px) saturate(160%);
  box-shadow: 0 4rpx 14rpx rgba(21, 29, 51, 0.12),
    inset 0 1rpx 0 rgba(255, 255, 255, 0.9);
}
.activity-card__badge-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: #12a37a;
}
.badge--tight .activity-card__badge-dot { background: #e08a28; }
.badge--soldout .activity-card__badge-dot,
.badge--closed .activity-card__badge-dot,
.badge--notopen .activity-card__badge-dot { background: #98a2b8; }

/* ---------- 主信息 ---------- */
.activity-card__main {
  min-width: 0;
}
.activity-card__eyebrow {
  display: flex;
  align-items: center;
  gap: 8rpx;
  font-size: 20rpx;
  letter-spacing: 2rpx;
  color: #8a5f0f;
  margin-bottom: 10rpx;
}
.activity-card__title {
  /* 自定义组件内不能使用 App.vue 的全局 text-ellipsis，这里内聚一份 */
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  font-size: 40rpx;
  font-weight: 700;
  letter-spacing: 1rpx;
  line-height: 1.32;
  color: $art-text-strong;
  margin-bottom: 14rpx;
}
.activity-card__meta {
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}
.meta-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
  font-size: 22rpx;
  color: rgba(21, 29, 51, 0.72);
}
.activity-card__rule {
  /* 高度走 art-hairline：1rpx 在真机会被取整成 0，开发工具却能看见 */
  margin: 18rpx 0 16rpx;
  @include art-hairline(rgba(200, 163, 92, 0.6), rgba(200, 163, 92, 0.1));
}

/* ---------- 底部：号源 + 按钮 ---------- */
.activity-card__bottom {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20rpx;
}
.stats {
  min-width: 0;
}
.stats__line {
  display: flex;
  align-items: baseline;
  gap: 8rpx;
}
.stats__num {
  font-size: 46rpx;
  font-weight: 700;
  line-height: 1;
  color: var(--spas-card-accent, #2e7d63);
  font-family: 'DIN Alternate', 'Helvetica Neue', sans-serif;
}
.activity-card--tight .stats__num { color: #b8721c; }
.activity-card--soldout .stats__num,
.activity-card--closed .stats__num,
.activity-card--notopen .stats__num { color: rgba(21, 29, 51, 0.4); }
.stats__total {
  font-size: 20rpx;
  color: rgba(21, 29, 51, 0.52);
}
.stats__pct {
  font-size: 19rpx;
  color: rgba(21, 29, 51, 0.45);
  margin-left: 4rpx;
}
.stats__deadline {
  /* 截止 + 次日放号并排一行：两处时间都是 HH:mm，宽度远小于按钮左侧的可用空间，
   * nowrap 保证不会被挤断行；不新增行也就不会动到 480rpx 的卡片高度。 */
  display: flex;
  align-items: center;
  flex-wrap: nowrap;
  gap: 8rpx;
  margin-top: 8rpx;
  font-size: 19rpx;
  color: rgba(21, 29, 51, 0.45);
  white-space: nowrap;
}
.stats__deadline-dot {
  color: rgba(21, 29, 51, 0.25);
}

.activity-card__btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  flex-shrink: 0;
  padding: 16rpx 32rpx;
  border-radius: 44rpx;
  font-size: 25rpx;
  font-weight: 600;
  letter-spacing: 1rpx;
  @include art-gold-button();
  /* 浅底上不再需要压图用的深投影，换成主题色淡投影 */
  box-shadow: 0 8rpx 20rpx var(--spas-card-shadow, rgba(46, 125, 99, 0.18)),
    inset 0 1rpx 0 rgba(255, 255, 255, 0.5);
}
/* 灰底只是「号源没了 / 当天已截止」的状态提示，按钮本身仍可点击进详情看时段，
   所以这里只改配色不改交互（点击态用 active 给一点按下反馈）。 */
.activity-card__btn--muted {
  background: rgba(21, 29, 51, 0.08) !important;
  color: rgba(21, 29, 51, 0.4) !important;
  box-shadow: none;
}
/* 尚未放号：按钮纯展示，去掉按压反馈，不进详情看空白时段 */
.activity-card__btn--disabled {
  pointer-events: none;
  cursor: default;
}
.activity-card__btn:active {
  transform: scale(0.97);
  opacity: 0.9;
}
.activity-card__btn--disabled:active {
  transform: none;
  opacity: 1;
}

/* ---------- 底部号源进度 ---------- */
.activity-card__progress {
  position: absolute;
  z-index: 3;
  left: 0;
  right: 0;
  bottom: 0;
  height: 6rpx;
  background: rgba(21, 29, 51, 0.08);
}
.activity-card__progress-fill {
  height: 100%;
  background: linear-gradient(90deg, var(--spas-primary, #5fb89a) 0%, var(--spas-card-accent, #2e7d63) 100%);
  transition: width 0.6s cubic-bezier(0.16, 1, 0.3, 1);
}
.activity-card--soldout .activity-card__progress-fill,
.activity-card--closed .activity-card__progress-fill,
.activity-card--notopen .activity-card__progress-fill {
  background: rgba(21, 29, 51, 0.22);
}
/* ==================== 预约动态 ==================== */
.notice {
 
}
.notice__head {
  display: flex;
  align-items: center;
  gap: 16rpx;
}
.notice__icon {
  @include art-icon-well(rgba(240, 207, 148, 0.14));
  width: 56rpx;
  height: 56rpx;
  box-shadow: inset 0 1rpx 0 rgba(255, 255, 255, 0.14);
}
.notice__titles {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 2rpx;
}
.notice__title {
  font-size: 27rpx;
  font-weight: 700;
  letter-spacing: 1rpx;
  color: $art-text-strong;
}
.notice__en {
  font-size: 16rpx;
  letter-spacing: 1.6rpx;
  color: $art-text-dim;
}
/* 头部右侧：日期（所有动态同一天，只在这里出现一次）+ 人数 */
.notice__meta {
  flex-shrink: 0;
  display: flex;
  align-items: baseline;
  gap: 8rpx;
}
.notice__date {
  font-size: 20rpx;
  color: $art-text-dim;
  font-variant-numeric: tabular-nums;
}
.notice__count {
  font-size: 22rpx;
  color: $art-status;
  font-weight: 600;
}
.notice__divider {
  margin: 20rpx 0 12rpx;
  /* 高度走 art-hairline：1rpx 在真机会被取整成 0，开发工具却能看见。
   * 注意不要传 $art-gradient-gold（它本身是渐变，嵌套会整条声明失效）。 */
  @include art-hairline(#cf9f52, rgba(200, 163, 92, 0.1));
}
</style>
