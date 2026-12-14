import { consultApi } from '../../utils/api'

/**
 * 智能问答（患者端）。
 *
 * 走工作流 PATIENT_CONSULT：一句话先做意图识别，再落到「报告解读 / 挂号指引 / 通用回答」三个分支之一。
 * 页面纪律：
 *  1. 只回答患者自己问的那句，不主动追问、不做多轮诱导；
 *  2. AI 挂掉时后端会给兜底文案，页面不再自己编答案；
 *  3. 涉及诊断/用药的，答案里会让患者到门诊当面看——这是模板里写死的，页面不覆盖。
 * 常见问题、留言、医院电话仍在「在线客服」页，这里只给一个入口回去。
 */
Page({
  data: {
    text: '',
    messages: [],
    anchor: '',
    sending: false,
    hotQuestions: [
      '报告里的箭头是什么意思',
      '这个症状该挂哪个科',
      '抽血前需要空腹吗'
    ]
  },

  onInput(e) {
    this.setData({ text: e.detail.value })
  },

  onHotTap(e) {
    this.setData({ text: e.currentTarget.dataset.text })
    this.send()
  },

  async send() {
    const text = (this.data.text || '').trim()
    if (!text) {
      wx.showToast({ title: '请先输入要咨询的问题', icon: 'none' })
      return
    }
    if (this.data.sending) return

    const messages = this.data.messages.concat([{ role: 'q', content: text }])
    this.setData({ messages, text: '', sending: true })
    this.scrollToBottom()

    try {
      const res = await consultApi.ask(text)
      if (res?.code === 200 && res.data) {
        this.appendAnswer(res.data.answer)
      } else {
        this.appendAnswer(res?.message || '这个问题暂时答不上来，请改用在线客服留言。')
      }
    } catch (e) {
      console.error('智能问答失败', e)
      this.appendAnswer('网络异常，暂时答不上来。可以到「在线客服」留言，或直接拨打医院电话。')
    } finally {
      this.setData({ sending: false })
    }
  },

  appendAnswer(content) {
    this.setData({
      messages: this.data.messages.concat([{ role: 'a', content }])
    })
    this.scrollToBottom()
  },

  scrollToBottom() {
    const last = this.data.messages.length - 1
    if (last < 0) return
    this.setData({ anchor: 'm' + last })
  },

  goChat() {
    wx.redirectTo({ url: '/pages/chat/chat' })
  },

  goBack() {
    if (getCurrentPages().length > 1) {
      wx.navigateBack({ delta: 1 })
      return
    }
    wx.switchTab({ url: '/pages/home/home' })
  }
})