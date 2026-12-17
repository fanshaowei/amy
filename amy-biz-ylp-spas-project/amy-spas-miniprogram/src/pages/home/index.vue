<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import type { Activity, NextDayReservation, NoticeItem } from '@/types'
import { getActivities } from '@/api/activity'
import { getNextDayReservations } from '@/api/reserve'
import { getNotices } from '@/api/notice'
import { useUserStore } from '@/stores/user'
import { maskName } from '@/utils'
import { showError } from '@/utils/request'
import { clearLoginPending, LOGIN_URL } from '@/utils/authGuard'
import ActivityCard from '@/components/ActivityCard.vue'
import EmptyState from '@/components/EmptyState.vue'
import AppIcon from '@/components/AppIcon.vue'
import ArtEmblem from '@/components/ArtEmblem.vue'

const userStore = useUserStore()
const activities = ref<Activity[]>([])
const loading = ref(true)
const keyword = ref('')

/* 首页「预约动态」：当前生效放号日期下的已预约名单（公开信息，姓名脱敏） */
const nextDayReservations = ref<NextDayReservation[]>([])

/** 顶部日期胶囊：本地时区，不依赖后端 */
const todayLabel = computed(() => {
  const d = new Date()
  const week = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][d.getDay()]
  return `${d.getMonth() + 1}月${d.getDate()}日 · ${week}`
})

/** 搜索框是真过滤，不再是装饰：按项目名称模糊匹配 */
const filteredActivities = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return activities.value
  return activities.value.filter((a) => (a.projectName || '').toLowerCase().includes(kw))
})

function clearKeyword() {
  keyword.value = ''
}

/**
 * 首页「预约动态」渲染项。
 * 原来把三个字段拼成一整句「陈*杰(185****5064) 预约了 12-04 09:00 场次」，
 * 三条平铺、只靠一个 8rpx 小圆点区分，信息没有层次。这里拆成三段：
 * 首字头像 / 姓名 + 手机 / 场次时间胶囊，让姓名与时间各自成锚点。
 */
const noticeItems = computed(() =>
  nextDayReservations.value.map((item) => {
    const rt = item.reservationTime || ''
    return {
      /** 头像首字：后端已脱敏（如「陈*杰」），取首字即可 */
      initial: (item.name || '').slice(0, 1),
      name: maskName(item.name),
      phone: item.phone || '',
      /** 场次时间 HH:mm */
      time: rt.slice(11, 16),
      /** 场次日期 MM-DD */
      date: rt.slice(5, 10),
    }
  })
)

/** 动态都来自同一个生效放号日期，日期提到头部只显示一次，不在每行重复 */
const noticeDate = computed(() => noticeItems.value[0]?.date || '')

/**
 * 预约动态列表区高度：swiper 的 height 必须严格等于「可见行数 × 行高」，
 * 否则会裁掉行尾。行高在 CSS 的 .notice__row 里，这里用同一份常量算出高度，
 * 避免改了行数忘改高度。
 */
const NOTICE_ROW_HEIGHT = 72 // rpx，与 .notice__row 的 height 一致
const NOTICE_VISIBLE_COUNT = 5 // 默认展示 5 条
const noticeSwiperStyle = {
  height: `${NOTICE_ROW_HEIGHT * NOTICE_VISIBLE_COUNT}rpx`,
}

/** 拉取预约动态（日期由后端生效放号库存决定）：公开接口，游客同样展示；失败静默降级 */
async function loadNotice() {
  try {
    const list = await getNextDayReservations()
    // 人数（右上角「X 人已约」）取自 noticeItems.length，必须展示接口返回的完整条数，
    // 不能在这里 slice 截断——否则接口 60 条只会显示 50。列表轮播由 swiper 可见行数控制，无需另做数量限制。
    nextDayReservations.value = list
      .filter((item) => !!item.name)
      .sort((a, b) => (a.reservationTime || '').localeCompare(b.reservationTime || ''))
  } catch (e) {
    nextDayReservations.value = []
  }
}

async function load() {
  loading.value = true
  try {
    activities.value = await getActivities()
  } catch (e) {
    // 展示后端返回的真实原因（如网关限流「操作过于频繁，请稍候再试」）
    showError(e, '加载失败')
  } finally {
    loading.value = false
    uni.stopPullDownRefresh()
  }
  loadNotice()
  loadAnnouncements()
}

/* ---------- 通知公告：封面卡片横向自动轮播 ---------- */
const announcements = ref<NoticeItem[]>([])

/** 拉取通知公告：公开接口，未登录也可看；失败静默，不影响首页 */
async function loadAnnouncements() {
  try {
    announcements.value = await getNotices(5)
  } catch (e) {
    announcements.value = []
  }
}

/** 点击「更多」→ 公告列表页 */
function goNoticeList() {
  uni.navigateTo({ url: '/pages/notice/list/index' })
}

/** 点击轮播卡片 → 对应公告详情 */
function goNoticeDetail(id: number) {
  uni.navigateTo({ url: `/pages/notice/detail/index?id=${id}` })
}

/** 点击预约：先在首页完成登录/实名校验，通过后才进预约详情页 */
async function onBook(id: number) {
  // 未登录 → 授权登录页。登录成功由登录页统一回首页；
  // 不授权返回本来就是回到首页（本页即为首页）。redirect 参数已废弃，不再传。
  if (!userStore.loggedIn) {
    uni.navigateTo({ url: LOGIN_URL })
    return
  }
  // 已登录 → 校验实名状态（静默刷新，缓存兜底；失败不阻断，详情页仍会兜底校验）
  try {
    const user = (await userStore.fetchProfile(true)) || userStore.user
    if (!user?.isVerified) {
      // 未实名不自动跳转，先让用户确认
      uni.showModal({
        title: '需要实名认证',
        content: '预约前需先完成实名认证，认证完成将自动返回继续预约',
        confirmText: '去认证',
        cancelText: '取消',
        success: (res) => {
          if (res.confirm) {
            uni.navigateTo({
              url: `/pages/verify/index?redirect=${encodeURIComponent(`/pages/home/index`)}`,
            })
          }
        },
      })
      return
    }
  } catch (e) {
    // 忽略，交由详情页兜底
  }
  uni.navigateTo({ url: `/pages/detail/index?id=${id}` })
}

/* ---------- 快捷入口 ---------- */
function goRecords() {
  uni.switchTab({ url: '/pages/records/index' })
}
function goVerify() {
  uni.navigateTo({ url: '/pages/verify/index' })
}
function goAbout() {
  uni.navigateTo({ url: '/pages/about/index' })
}
function goProfile() {
  uni.navigateTo({ url: userStore.loggedIn ? '/pages/edit/index' : LOGIN_URL })
}

onShow(() => {
  // 回到首页时清掉「待授权」标记：用户从任意入口放弃登录后都收敛到首页，
  // 下一次进入需登录的子页面才会重新拉起登录页
  clearLoginPending()
  load()
})

onPullDownRefresh(() => {
  load()
})
</script>

<template>

  
  
  <view class="home" :style="themeStyle">
    
    <!-- ============ 通知公告：封面大图横向轮播 ============ -->
    <view class="notice notice--banner anim-up--3">
      
      <swiper
        v-if="announcements.length"
        class="announce-carousel"
        autoplay
        :circular="announcements.length > 1"
        :indicator-dots="announcements.length > 1"
        indicator-color="rgba(255, 255, 255, 0.55)"
        indicator-active-color="#ffffff"
        :interval="3200"
        :duration="480"
      >
        <swiper-item v-for="item in announcements" :key="item.noticeId">
          <view class="announce-slide" @tap="goNoticeDetail(item.noticeId)">
            <image
              v-if="item.coverImage"
              class="announce-slide__bg"
              :src="item.coverImage"
              mode="aspectFill"
            />
            <view v-else class="announce-slide__bg announce-slide__bg--empty">
              <AppIcon name="horn" :size="72" color="#ffffff" />
            </view>
            <view class="announce-slide__shade"></view>
            <text v-if="item.showTitle !== '0'" class="announce-slide__title">{{ item.noticeTitle }}</text>
          </view>
        </swiper-item>
      </swiper>
      <view v-else class="notice__item text-ellipsis">
        <text class="notice__bullet"></text>
        <text>暂无公告</text>
      </view>
      <view class="notice__head" style="top: -290rpx;position: relative;margin-top: -110rpx;">
        <view class="notice__icon">
          <AppIcon name="horn" :size="28" color="#a8791f" />
        </view>
        <view class="notice__titles">
          <text class="notice__title">通知公告</text>
          <text class="notice__en">ANNOUNCEMENTS</text>
        </view>
        <view class="notice__count activity-card__badge" :class="`badge--plenty`"  @tap="goNoticeList">
          <text class="activity-card__badge-dot"></text>
          <text style="font-size: 22rpx;">更多</text>
        </view>
      </view>
    </view>
    

    <!-- ============ 搜索 ============ -->
    <!-- 
    <view class="home__search anim-up--1">
      <view class="search-box">
        <AppIcon name="search" :size="30" color="#8a93b2" />
        <input
          class="search-box__input"
          v-model="keyword"
          type="text"
          confirm-type="search"
          placeholder="搜索活动名称"
          placeholder-class="search-box__ph"
        />
        <view v-if="keyword" class="search-box__clear" @tap="clearKeyword">
          <AppIcon name="close" :size="24" color="#8a93b2" />
        </view>
      </view>
    </view>
     -->

    <!-- ============ 快捷入口 ============ -->
    <!-- <view class="quick anim-up--1">
      <view class="quick__item" @tap="goRecords">
        <view class="quick__icon quick__icon--gold">
          <AppIcon name="ticket" :size="36" color="#b07d24" />
        </view>
        <text class="quick__label">我的预约</text>
        <text class="quick__en">RECORDS</text>
      </view>
      <view class="quick__item" @tap="goVerify">
        <view class="quick__icon quick__icon--jade">
          <AppIcon name="shield" :size="36" color="#1f8a68" />
        </view>
        <text class="quick__label">实名认证</text>
        <text class="quick__en">VERIFY</text>
      </view>
      <view class="quick__item" @tap="goAbout">
        <view class="quick__icon quick__icon--indigo">
          <AppIcon name="info" :size="36" color="#4a6fd4" />
        </view>
        <text class="quick__label">关于我们</text>
        <text class="quick__en">ABOUT</text>
      </view>
      <view class="quick__item" @tap="goProfile">
        <view class="quick__icon quick__icon--rose">
          <AppIcon name="user" :size="36" color="#c2537e" />
        </view>
        <text class="quick__label">我的资料</text>
        <text class="quick__en">PROFILE</text>
      </view>
    </view> -->

    <!-- ============ 项目卡片 ============ -->
    <view v-if="loading" class="home__skeletons">
      <view v-for="i in 2" :key="i" class="skeleton">
        <view class="skeleton__pic"></view>
        <view class="skeleton__line skeleton__line--title"></view>
        <view class="skeleton__line"></view>
        <view class="skeleton__block"></view>
      </view>
    </view>
    <view v-else-if="filteredActivities.length" class="activity-list">
      <view
        v-for="(a, i) in filteredActivities"
        :key="a.projectId"
        class="anim-up"
        :style="{ animationDelay: i * 0.07 + 's' }"
      >
        <ActivityCard :activity="a" :index="i" @book="onBook" />
      </view>
    </view>
    <EmptyState v-else name="feather" :text="keyword ? '没有找到相关项目' : '暂无活动'" />

    <!-- ============ 预约动态 ============ -->
    <view v-if="noticeItems.length" class="notice anim-up--3">
      <view class="notice__head">
        <view class="notice__icon">
          <AppIcon name="bell" :size="28" color="#a8791f" />
        </view>
        <view class="notice__titles">
          <text class="notice__title">预约动态</text>
          <text class="notice__en">UPCOMING RESERVATIONS</text>
        </view>
        <view class="notice__meta">
          <text v-if="noticeDate" class="notice__date">{{ noticeDate }}</text>
          <text class="notice__count">{{ noticeItems.length }} 人已约</text>
        </view>
      </view>
      <view class="notice__divider"></view>
      <swiper
        v-if="noticeItems.length > NOTICE_VISIBLE_COUNT"
        class="notice__swiper"
        :style="noticeSwiperStyle"
        vertical
        autoplay
        circular
        :interval="2600"
        :duration="480"
        :display-multiple-items="NOTICE_VISIBLE_COUNT"
      >
        <swiper-item v-for="(item, i) in noticeItems" :key="i">
          <view class="notice__row">
            <view class="notice__avatar">{{ item.initial }}</view>
            <text class="notice__name">{{ item.name }}</text>
            <view class="notice__phone-cell">
              <AppIcon name="phone" :size="28" color="rgba(21, 29, 51, 0.42)" />
              <text class="notice__phone">{{ item.phone }}</text>
            </view>
            <view class="notice__gap"></view>
            <view class="notice__slot">
              <text class="notice__slot-time">{{ item.time }}</text>
            </view>
          </view>
        </swiper-item>
      </swiper>
      <view v-else class="notice__list">
        <view v-for="(item, i) in noticeItems" :key="i" class="notice__row">
          <view class="notice__avatar">{{ item.initial }}</view>
          <text class="notice__name">{{ item.name }}</text>
          <view class="notice__phone-cell">
            <AppIcon name="phone" :size="28" color="rgba(21, 29, 51, 0.42)" />
            <text class="notice__phone">{{ item.phone }}</text>
          </view>
          <view class="notice__gap"></view>
          <view class="notice__slot">
            <text class="notice__slot-time">{{ item.time }}</text>
          </view>
        </view>
      </view>
    </view>
    <view v-else class="notice anim-up--3">
      <view class="notice__head">
        <view class="notice__icon">
          <AppIcon name="bell" :size="28" color="#a8791f" />
        </view>
        <view class="notice__titles">
          <text class="notice__title">预约动态</text>
          <text class="notice__en">UPCOMING RESERVATIONS</text>
        </view>
        <text class="notice__count">{{ noticeItems.length }} 人已约</text>
      </view>
      <view class="notice__divider"></view>
      <view class="notice__item text-ellipsis">
        <text class="notice__bullet"></text>
        <text>暂无预约动态</text>
      </view>
    </view>


    <!-- 页脚落款 -->
    <view class="home__footer">
      <view class="home__footer-rule"></view>
      <text class="home__footer-star">✦</text>
      <text>与自然共舞 · 艺术与山海入怀</text>
      <view class="home__footer-rule"></view>
    </view>
  </view>
</template>

<style scoped lang="scss">
.home {
  min-height: 100vh;
  padding-bottom: 60rpx;
}

/* ==================== Hero ==================== */
.hero {
  position: relative;
  margin: 16rpx 24rpx 0;
  border-radius: 36rpx;
  overflow: hidden;
  box-sizing: border-box;
  /* 高度交给内容：公告条是 Hero 的最后一行，固定高度会把它裁掉半截 */
  padding: 32rpx 30rpx 24rpx;
  background-color: var(--spas-card-glass, rgba(255, 255, 255, 0.88));
  background-image: linear-gradient(118deg, rgba(255, 255, 255, 0.9) 0%, var(--spas-card-glow, rgba(255, 255, 255, 0.55)) 52%, var(--spas-accent-soft, rgba(95, 184, 154, 0.18)) 100%);
  -webkit-backdrop-filter: blur(20px) saturate(170%);
  backdrop-filter: blur(20px) saturate(170%);
  box-shadow: 0 20rpx 52rpx var(--spas-card-shadow, rgba(46, 125, 99, 0.14)), inset 0 1rpx 0 rgba(255, 255, 255, 0.8);
}
/* 底部水波弧：两层半透明椭圆叠出洱海水光 */
.hero__wave {
  position: absolute;
  left: -30%;
  right: -30%;
  bottom: -230rpx;
  height: 300rpx;
  border-radius: 50%;
  background: rgba(21, 29, 51, 0.03);
  box-shadow: 0 -30rpx 0 rgba(21, 29, 51, 0.02);
}
.hero__corner {
  position: absolute;
  right: -60rpx;
  top: -80rpx;
  width: 260rpx;
  height: 260rpx;
  border-radius: 50%;
  border: 1rpx solid rgba(240, 207, 148, 0.28);
}
.hero__body {
  position: relative;
  z-index: 2;
  width: 66%;
}
.hero__eyebrow {
  display: flex;
  align-items: center;
  gap: 12rpx;
  font-size: 18rpx;
  letter-spacing: 2rpx;
  color: rgba(168, 121, 31, 0.94);
  margin-bottom: 12rpx;
}
.hero__rule {
  @include art-rule(40rpx);
}
.hero__title {
  font-size: 42rpx;
  font-weight: 700;
  line-height: 1.24;
  letter-spacing: 2rpx;
  color: #151d33;
}
.hero__title-accent {
  display: block;
  font-size: 26rpx;
  font-weight: 500;
  letter-spacing: 6rpx;
  color: #a8791f;
  margin-top: 4rpx;
}
.hero__slogan {
  margin-top: 10rpx;
  font-size: 20rpx;
  letter-spacing: 1rpx;
  color: rgba(27, 35, 64, 0.74);
}
.hero__chips {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-top: 18rpx;
}
.hero__chip {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding: 8rpx 16rpx;
  border-radius: 24rpx;
  font-size: 20rpx;
  color: rgba(21, 29, 51, 0.82);
  /* 近白底上用 0.14 的白几乎等于隐形，改成能压住背景的实白 + 细投影 */
  background: rgba(255, 255, 255, 0.72);
  box-shadow: 0 2rpx 8rpx rgba(21, 29, 51, 0.06);
  -webkit-backdrop-filter: blur(8px);
  backdrop-filter: blur(8px);
}
.hero__live-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: #12a37a;
  box-shadow: 0 0 10rpx rgba(18, 163, 122, 0.6);
  animation: notice-pulse 1.8s ease-in-out infinite;
}
.hero__emblem {
  position: absolute;
  right: -8rpx;
  top: 58rpx;
  z-index: 1;
  opacity: 0.96;
}

/* ==================== 搜索 ==================== */
.home__search {
  padding: 24rpx 24rpx 0;
}
.search-box {
  @include glass-inset(36rpx);
  background: rgba(255, 255, 255, 0.82);
  box-shadow: 0 2rpx 6rpx rgba(21, 29, 51, 0.04),
    0 8rpx 20rpx rgba(21, 29, 51, 0.04);
  height: 76rpx;
  display: flex;
  align-items: center;
  padding: 0 26rpx;
  gap: 16rpx;
}
.search-box__input {
  flex: 1;
  min-width: 0;
  height: 76rpx;
  font-size: 26rpx;
  color: $uni-text-color;
}
.search-box__ph {
  color: $uni-text-color-placeholder;
  font-size: 26rpx;
}
.search-box__clear {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  background: rgba(138, 147, 178, 0.14);
  display: flex;
  align-items: center;
  justify-content: center;
}

/* ==================== 快捷入口：与 Hero / 海报卡同色系 ==================== */
.quick {
  display: flex;
  margin: 24rpx 24rpx 0;
  @include art-dark-glass(28rpx);
  padding: 26rpx 10rpx 22rpx;
}
.quick__item {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4rpx;
}
.quick__icon {
  @include art-icon-well(rgba(255, 255, 255, 0.1));
  width: 84rpx;
  height: 84rpx;
  border-radius: 28rpx;
  margin-bottom: 10rpx;
  box-shadow: inset 0 1rpx 0 rgba(255, 255, 255, 0.14);
}
.quick__icon--gold { background: rgba(200, 163, 92, 0.2); }
.quick__icon--jade { background: rgba(31, 158, 154, 0.14); }
.quick__icon--indigo { background: rgba(94, 124, 226, 0.14); }
.quick__icon--rose { background: rgba(216, 120, 158, 0.14); }
.quick__label {
  font-size: 24rpx;
  font-weight: 600;
  color: $art-text-strong;
}
.quick__en {
  font-size: 16rpx;
  letter-spacing: 1rpx;
  color: $art-text-dim;
}

/* ==================== 骨架屏 ==================== */
.home__skeletons {
  padding: 32rpx 24rpx 0;
}
.skeleton {
  @include art-dark-glass(32rpx);
  padding-bottom: 32rpx;
  margin-bottom: 28rpx;
  overflow: hidden;
}
.skeleton__pic {
  height: 300rpx;
  background: linear-gradient(100deg, rgba(21, 29, 51, 0.03) 20%, rgba(21, 29, 51, 0.07) 50%, rgba(21, 29, 51, 0.03) 80%);
  background-size: 300% 100%;
  animation: skeleton-flow 1.6s linear infinite;
}
.skeleton__line {
  height: 24rpx;
  margin: 28rpx 32rpx 0;
  border-radius: 12rpx;
  background: rgba(21, 29, 51, 0.06);
  width: 60%;
}
.skeleton__line--title {
  width: 78%;
  height: 34rpx;
}
.skeleton__block {
  height: 120rpx;
  margin: 28rpx 32rpx 0;
  border-radius: 20rpx;
  background: rgba(21, 29, 51, 0.045);
}
@keyframes skeleton-flow {
  0% { background-position: 100% 0; }
  100% { background-position: -100% 0; }
}

.activity-list {
  padding: 32rpx 24rpx 0;
}

/* ==================== 预约动态 ==================== */
.notice {
  padding: 24rpx 26rpx 20rpx;
  margin: 36rpx 24rpx 0;
  /* 背景渐变已下沉到 art-dark-glass，与 Hero / 快捷入口 / 骨架同款，此处不再单独覆盖 */
  @include art-dark-glass(28rpx);
  overflow: hidden;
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

/* 公告大图轮播：封面铺满做底图，标题浮在图片底部正中 */
.notice--banner {
  padding: 0;
}
.notice--banner .notice__head {
  padding: 24rpx 26rpx 16rpx;
}
.notice--banner .notice__item {
  padding: 0 26rpx 24rpx;
}
.announce-carousel {
  width: 100%;
  height: 400rpx;
  border-radius: 0 0 28rpx 28rpx;
  overflow: hidden;
}
.announce-slide {
  position: relative;
  width: 100%;
  height: 400rpx;
  overflow: hidden;
}
.announce-slide__bg {
  position: absolute;
  left: 0;
  top: 0;
  width: 100%;
  height: 100%;
}
.announce-slide__bg--empty {
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #8fd3f4 0%, #4a90d9 45%, #2f6a56 100%);
}
.announce-slide__shade {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 220rpx;
  background: linear-gradient(to top, rgba(0, 0, 0, 0.62), rgba(0, 0, 0, 0));
}
.announce-slide__title {
  position: absolute;
  left: 40rpx;
  right: 40rpx;
  bottom: 64rpx;
  text-align: center;
  color: #ffffff;
  font-size: 30rpx;
  font-weight: 700;
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  text-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.55);
}

/* 预约动态 swiper 高度由脚本里的 NOTICE_ROW_HEIGHT × NOTICE_VISIBLE_COUNT 内联给出，
 * 保证与 .notice__row 的 72rpx 行高严格一致，否则 swiper 会裁掉行尾 */
.notice__list {
  display: flex;
  flex-direction: column;
}

/* 动态行：首字头像 / 姓名 + 手机 / 场次时间胶囊
 * 三段各自成锚点，替代原来「一句话 + 8rpx 小圆点」的平铺写法。
 * 头像与胶囊用同一主题色相的两档透明度（.14 / .07）分层，不引入第二个色相。 */
.notice__row {
  height: 72rpx;
  display: flex;
  align-items: center;
  gap: 14rpx;
}
.notice__avatar {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 23rpx;
  font-weight: 600;
  line-height: 1;
  color: $art-status;
  background: var(--spas-status-soft, rgba(47, 106, 86, 0.14));
  box-shadow: inset 0 1rpx 0 rgba(255, 255, 255, 0.5);
}
.notice__name {
  /* 定宽 + 框内左对齐：号码列要对齐，前面这一列就不能按内容取宽。
   * 之前用 flex:0 0 auto，2 字（张*）到 4 字（欧阳*华）宽度差半个字，
   * 后面整列号码就跟着逐行漂。104rpx = 4 字姓名(96rpx) + 8rpx 缓冲，
   * 再长（5 字未脱敏）才会走省略号。 */
  flex: 0 0 104rpx;
  overflow: hidden;
  text-overflow: ellipsis;
  font-size: 24rpx;
  font-weight: 600;
  line-height: 1.3;
  color: $art-text-strong;
  white-space: nowrap;
}
.notice__gap {
  /* 只剩一个空位：把时间胶囊推到行尾。空白总量没变，
   * 只是从「姓名后 + 电话后」两处收拢到「电话后」一处，号码列因此齐平。 */
  flex: 1;
  min-width: 8rpx;
}
.notice__phone-cell {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  /* 图标与号码之间留 10rpx：图标本身是细线，贴太近会和第一个数字粘成一团 */
  gap: 10rpx;
}
.notice__phone {
  font-size: 21rpx;
  line-height: 1.3;
  /* 不再用 $art-text-dim(.56)：它和主题卡底只有约 3.8:1，21rpx 的小字偏虚。
   * 电话已从「第二行附属信息」变成独立一列，提到 .68（约 5.1:1），
   * 仍明显浅于姓名，层级不丢。 */
  color: rgba(21, 29, 51, 0.68);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}
.notice__slot {
  flex-shrink: 0;
  min-width: 92rpx;
  padding: 6rpx 12rpx;
  border-radius: 12rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--spas-status-soft-weak, rgba(47, 106, 86, 0.07));
}
.notice__slot-time {
  font-size: 24rpx;
  font-weight: 700;
  line-height: 1.2;
  letter-spacing: 1rpx;
  color: $art-status;
  font-variant-numeric: tabular-nums;
}

/* 仅空态使用：一条带小圆点的纯文字 */
.notice__item {
  height: 44rpx;
  line-height: 44rpx;
  font-size: 22rpx;
  color: $art-text;
  display: flex;
  align-items: center;
}
.notice__bullet {
  width: 8rpx;
  height: 8rpx;
  border-radius: 50%;
  background: $art-accent;
  margin-right: 12rpx;
  flex-shrink: 0;
  opacity: 0.7;
}
@keyframes notice-pulse {
  0%,
  100% { opacity: 1; transform: scale(1); }
  50% { opacity: 0.4; transform: scale(0.7); }
}

/* ==================== 通知公告条（Hero 内的最后一行） ==================== */
.announce {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 10rpx;
  margin-top: 24rpx;
  padding: 0 14rpx 0 10rpx;
  height: 66rpx;
  box-sizing: border-box;
  border-radius: 16rpx;
  /* Hero 本身是 0.88 的浅色磨砂，公告条要比它更透一点、更亮一点，
     靠顶部高光和一层极淡投影区分层次，不用彩色渐变、不描白边 */
  background-color: rgba(255, 255, 255, 0.6);
  -webkit-backdrop-filter: blur(12px) saturate(160%);
  backdrop-filter: blur(12px) saturate(160%);
  box-shadow: inset 0 1rpx 0 rgba(255, 255, 255, 0.92),
    0 2rpx 10rpx rgba(21, 29, 51, 0.045);
  overflow: hidden;
}
/* 公告图标底座：主题色淡底圆角方块，把黄色小喇叭从白底上托起来 */
.announce__mark {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40rpx;
  height: 40rpx;
  border-radius: 12rpx;
  background: var(--spas-accent-soft, rgba(46, 125, 99, 0.14));
}
.announce__icon {
  width: 24rpx;
  height: 30rpx;
}
.announce__titles {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 2rpx;
}
.announce__title {
  font-size: 27rpx;
  font-weight: 700;
  line-height: 1.2;
  letter-spacing: 1rpx;
  color: $art-text-strong;
}
.announce__en {
  font-size: 16rpx;
  line-height: 1.2;
  letter-spacing: 1.6rpx;
  color: $art-text-dim;
}
.announce__divider {
  flex-shrink: 0;
  width: 1rpx;
  height: 22rpx;
  background: rgba(21, 29, 51, 0.1);
}
.announce__swiper {
  flex: 1;
  min-width: 0;
  height: 66rpx;
}
.announce__item {
  flex: 1;
  min-width: 0;
  height: 66rpx;
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.announce__text {
  flex: 1;
  min-width: 0;
  font-size: 22rpx;
  color: $art-text;
}
/* 日期做成小胶囊：定宽，不再因为右侧被裁而露出半个 "11-1" */
.announce__date {
  flex-shrink: 0;
  padding: 0 8rpx;
  height: 28rpx;
  line-height: 28rpx;
  border-radius: 8rpx;
  font-size: 18rpx;
  color: $art-text-dim;
  background: rgba(255, 255, 255, 0.66);
}
.announce__more {
  flex-shrink: 0;
  opacity: 0.62;
}

/* ==================== 页脚 ==================== */
.home__footer {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 16rpx;
  margin-top: 56rpx;
  font-size: 20rpx;
  letter-spacing: 2rpx;
  color: $uni-text-color-grey;
}
.home__footer-rule {
  @include art-rule(56rpx);
  opacity: 0.6;
}
.home__footer-star {
  color: $art-gold;
  font-size: 22rpx;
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
</style>
