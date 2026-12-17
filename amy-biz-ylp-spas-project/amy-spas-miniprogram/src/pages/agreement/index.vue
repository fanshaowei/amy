<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import PageHero from '@/components/PageHero.vue'

type AgreementType = 'user' | 'privacy'

interface Section {
  heading: string
  paragraphs: string[]
}

/** 用户协议通用文本：无后台配置时使用，可按实际业务替换 */
const userSections: Section[] = [
  {
    heading: '服务说明',
    paragraphs: [
      '本小程序由太阳宫艺术空间运营，为用户提供活动浏览、预约申请、预约记录查询、扫码核销等服务。',
      '使用本小程序即表示您已阅读并同意本协议。若您不同意本协议，请停止使用相关服务。',
    ],
  },
  {
    heading: '账号与登录',
    paragraphs: [
      '本小程序通过微信授权登录识别您的身份。您应保证所使用的微信账号为本人合法持有，并妥善保管账号安全。',
      '头像、昵称等资料由您自愿补充填写，未完成填写不影响浏览、预约等基础功能的使用。',
    ],
  },
  {
    heading: '预约与核销',
    paragraphs: [
      '活动名额有限，预约结果以系统显示及通知为准；具体预约条件、时间要求以各活动页面说明为准。',
      '预约成功后请按约定时间到场核销，逾期未核销的凭证将自动失效。禁止伪造、倒卖预约凭证或冒用他人身份预约、核销。',
    ],
  },
  {
    heading: '使用规范',
    paragraphs: [
      '您承诺使用本小程序时遵守法律法规，不从事侵犯他人合法权益、干扰系统正常运行或破坏网络安全的行为。',
      '如发现违规行为，我们有权限制相关账号使用本小程序，并依法保留追究责任的权利。',
    ],
  },
  {
    heading: '知识产权',
    paragraphs: [
      '本小程序内的图文、标识、界面设计等内容的知识产权归我们或原权利人所有。未经书面许可，不得复制、传播、改编或用于商业用途。',
    ],
  },
  {
    heading: '免责与责任限制',
    paragraphs: [
      '因网络故障、设备原因或不可抗力等非我们原因造成的服务中断或损失，我们将在法律法规允许的范围内尽力协助处理。',
      '活动由相关主办方提供，我们不对活动本身的真实性、安全性承担超出法律要求的担保责任。',
    ],
  },
  {
    heading: '协议变更',
    paragraphs: [
      '我们可能因业务调整或法律法规要求更新本协议。更新后的协议将在本页面公示，您继续使用本小程序即视为接受更新后的协议。',
    ],
  },
  {
    heading: '联系我们',
    paragraphs: [
      '如对本协议有任何疑问或意见，请通过小程序「关于我们」页面提供的联系方式与我们联系。',
    ],
  },
]

/** 隐私政策通用文本：无后台配置时使用，可按实际业务替换 */
const privacySections: Section[] = [
  {
    heading: '我们收集的信息',
    paragraphs: [
      '登录时，我们会获取微信提供的身份标识（如 openid）等完成身份识别所必需的信息。',
      '您主动填写的头像、昵称，以及实名认证所需的姓名、证件号码等信息，仅用于身份核验与预约规则校验。',
      '使用过程中产生的预约记录、核销记录等业务数据，用于向您提供服务与客服支持。',
    ],
  },
  {
    heading: '信息的使用目的',
    paragraphs: [
      '您的信息用于身份识别、预约与核销、活动通知、客服响应以及服务体验优化。',
      '我们不会将您的个人信息用于上述目的之外的用途，法律法规另有规定的除外。',
    ],
  },
  {
    heading: '信息的共享与披露',
    paragraphs: [
      '我们不会出售您的个人信息。',
      '仅在为您提供服务所必需、或法律法规要求的情况下，向关联服务方或有权机关提供必要信息，并要求接收方承担相应保密义务。',
    ],
  },
  {
    heading: '信息的存储与保护',
    paragraphs: [
      '您的个人信息存储于境内服务器。我们采用访问控制、加密传输等合理技术与管理措施保护信息安全。',
      '我们仅在实现服务目的所必需的期限内保留您的信息，法律法规另有规定的从其规定。',
    ],
  },
  {
    heading: '您的权利',
    paragraphs: [
      '您可在「我的」页面查看和修改个人资料；如需删除账号及相关信息，可通过「关于我们」中的联系方式向我们提出请求。',
      '您有权撤回相关授权，但撤回后可能无法继续使用依赖该授权的功能。',
    ],
  },
  {
    heading: '第三方服务',
    paragraphs: [
      '本小程序使用微信提供的基础登录能力，微信可能依据其隐私政策处理必要的设备与网络技术信息。',
    ],
  },
  {
    heading: '政策更新',
    paragraphs: [
      '本政策可能随业务调整而更新，更新后的内容将在本页面公示，请您留意查阅。',
    ],
  },
  {
    heading: '联系我们',
    paragraphs: [
      '如对个人信息处理有任何疑问、意见或投诉，请通过小程序「关于我们」页面提供的联系方式与我们联系。',
    ],
  },
]

const type = ref<AgreementType>('user')
const isPrivacy = computed(() => type.value === 'privacy')
const title = computed(() => (isPrivacy.value ? '隐私政策' : '用户协议'))
const eyebrow = computed(() => (isPrivacy.value ? 'PRIVACY · SUN PALACE' : 'AGREEMENT · SUN PALACE'))
const intro = computed(() =>
  isPrivacy.value
    ? '本政策说明我们如何收集、使用和保护您的个人信息。使用本小程序前，请您仔细阅读并理解本政策。'
    : '本协议是您与太阳宫艺术空间之间就使用本小程序所订立的约定。使用本小程序前，请您仔细阅读并理解本协议。'
)
const sections = computed(() => (isPrivacy.value ? privacySections : userSections))

onLoad((query) => {
  type.value = query?.type === 'privacy' ? 'privacy' : 'user'
  uni.setNavigationBarTitle({ title: title.value })
})
</script>

<template>
  <view class="agreement" :style="themeStyle">
    <PageHero :title="title" :eyebrow="eyebrow" compact flush />
    <view class="agreement__card">
      <view class="agreement__intro">{{ intro }}</view>
      <view
        v-for="(section, index) in sections"
        :key="section.heading"
        class="agreement__section"
      >
        <view class="agreement__heading">{{ index + 1 }}. {{ section.heading }}</view>
        <view
          v-for="(paragraph, i) in section.paragraphs"
          :key="i"
          class="agreement__paragraph"
        >
          {{ paragraph }}
        </view>
      </view>
      <view class="agreement__foot">
        <view>太阳宫艺术空间</view>
        <view>本文为通用参考文本，正式运营前请结合实际业务完善。</view>
      </view>
    </view>
  </view>
</template>

<style scoped lang="scss">
.agreement {
  min-height: 100vh;
  padding: 0 24rpx $art-page-bottom;
}
.agreement__card {
  @include art-card(0.62, 16px, 32rpx);
  margin-top: $art-gap;
  padding: 40rpx 28rpx;
  font-size: 27rpx;
  line-height: 1.85;
  color: $art-text;
}
.agreement__intro {
  font-size: 26rpx;
  line-height: 1.8;
  color: $art-text-dim;
  padding-bottom: 24rpx;
  border-bottom: 1rpx solid $art-divider;
}
.agreement__section {
  margin-top: 32rpx;
}
.agreement__heading {
  font-size: 30rpx;
  font-weight: 600;
  line-height: 1.5;
  color: $art-text-strong;
  margin-bottom: 10rpx;
}
.agreement__paragraph {
  margin-bottom: 12rpx;
}
.agreement__foot {
  margin-top: 40rpx;
  padding-top: 24rpx;
  border-top: 1rpx solid $art-divider;
  font-size: 22rpx;
  line-height: 1.7;
  color: $art-text-dim;
}
</style>
