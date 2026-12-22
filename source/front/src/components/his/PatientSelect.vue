<template>
  <el-select
      v-model="selectedId"
      :clearable="clearable"
      :disabled="disabled"
      fit-input-width
      :loading="loading"
      :no-data-text="noDataText"
      :placeholder="placeholder"
      :remote-method="handleSearch"
      :size="size"
      :style="{width}"
      class="patient-select"
      filterable
      popper-class="patient-search-popper"
      remote
      reserve-keyword
      @change="handleSelect"
      @clear="handleClear"
  >
    <!-- 放大镜放在输入框内部左侧（EP 2.14 的 prefix 插槽；此前只能绝对定位在框外右侧，
         遮挡 clear 按钮且不随尺寸自适应） -->
    <template v-if="searchIcon" #prefix>
      <el-icon class="ps-prefix-icon">
        <Search/>
      </el-icon>
    </template>

    <!-- 分组渲染：今日就诊排最前（后端已按「我的今日 → 今日其他科室 → 其余」排序）。
         option 内容只写一份，靠 v-for over groups 复用。 -->
    <!-- 直达回显：外部只给了 ID（如 `/cdr?patientId=xxx`）时，搜索结果集里没有这条患者，
         el-select 会退化成 placeholder。调用方把已取到的患者明文经 selectedPatient 传入，
         这里作为一条静态 option 注入，保证框内回显「姓名 (患者号)」。 -->
    <el-option
        v-if="staticOption"
        :label="`${staticOption.patientName} (${staticOption.patientNo})`"
        :value="staticOption.id"
    />

    <el-option-group
        v-for="g in groupedResults"
        :key="g.key"
        :label="g.label"
    >
      <el-option
          v-for="p in g.list"
          :key="p.id"
          :label="`${p.patientName} (${p.patientNo})`"
          :value="p.id"
          @click="handleOptionClick(p)"
      >
        <div class="ps-item">
          <!-- 头像 -->
          <div
              :class="[
            'ps-avatar',
            'ps-avatar-' + patientAvatarTone(p.gender),
            p.status === 0 ? 'ps-avatar-disabled' : '',
          ]"
          >
            {{ p.patientName?.charAt(0) || '患' }}
          </div>

          <div class="ps-main">
            <!-- 今日就诊标注：只在今天确实有门诊就诊时出现。
                 没有今日就诊的患者**不写「无就诊」**——未判定 ≠ 正常，
                 这类患者直接归到下方「全院档案」组里，不伪造一个看似合法的状态。 -->
            <div
                v-if="p.todayVisitStatus != null"
                :class="['ps-today', p.todayVisitMine ? 'ps-today-mine' : '']"
            >
              <span class="ps-today-dot"></span>
              <span class="ps-today-text">{{ todayVisitLabel(p) }}</span>
            </div>

            <!-- 第一行：姓名 + 性别 + 年龄 + 患者号 + 医保 -->
            <div class="ps-line ps-line-title">
              <span class="ps-name" v-html="highlight(p.patientName)"></span>
              <span :class="['ps-gender', patientAvatarTone(p.gender)]">
              {{ patientGenderSymbol(p.gender) }}
            </span>
              <span class="ps-age">{{ patientAge(p) }}岁</span>
              <span class="ps-chip ps-chip-code" v-html="highlight(p.patientNo)"></span>
              <span v-if="insuranceLabel(p)" class="ps-chip ps-chip-insurance">
              {{ insuranceLabel(p) }}
            </span>
              <span v-if="p.status === 0" class="ps-chip ps-chip-off">已停用</span>
              <span v-if="p.deathFlag === 1" class="ps-chip ps-chip-death">已死亡</span>
            </div>

            <!-- 第二行：标签 + 过敏 -->
            <div class="ps-line ps-tags">
            <span
                v-for="tag in (p.tags || [])"
                :key="tag.tagId"
                :style="tagChipStyle(tag)"
                class="ps-tag"
            >{{ tagChipText(tag) }}</span>
              <span v-if="p.allergyHistory && p.allergyHistory !== '无'" class="ps-tag ps-tag-danger">
              过敏史
            </span>
              <span v-if="!(p.tags || []).length" class="ps-empty-tip">无标签</span>
            </div>

            <!-- 第三行：联系方式 -->
            <div class="ps-line ps-meta">
            <span class="ps-meta-item">
              <span class="ps-meta-key">手机</span>{{ p.phoneMasked || '' }}
            </span>
              <span class="ps-meta-sep">|</span>
              <span class="ps-meta-item">
              <span class="ps-meta-key">证件</span>{{ p.idCardMasked || '' }}
            </span>
              <span class="ps-meta-sep">|</span>
              <span class="ps-meta-item">
              <span class="ps-meta-key">联系人</span>{{
                  p.contactNameMasked || ''
                }}{{ p.contactPhoneMasked ? ' ' + p.contactPhoneMasked : '' }}
            </span>
            </div>

            <!-- 第四行：地址 + 就诊统计 -->
            <div class="ps-line ps-meta">
            <span class="ps-meta-item ps-address">
              <span class="ps-meta-key">住址</span>{{ p.addressMasked || '' }}
            </span>
              <span class="ps-stats">
              <span class="ps-stat"><b>{{ p.appointCount ?? 0 }}</b>次预约</span>
              <span class="ps-stat"><b>{{ p.visitCount ?? 0 }}</b>次就诊</span>
              <span v-if="p.lastVisitTime" class="ps-stat">最近 {{ formatDate(p.lastVisitTime) }}</span>
            </span>
            </div>
          </div>
        </div>
      </el-option>
    </el-option-group>
  </el-select>
</template>

<script lang="js" setup>
import {computed, onBeforeUnmount, ref, watch} from 'vue'
import {Search} from '@element-plus/icons-vue'
import {getPatientSelectList} from '@/api/patient'
import {patientAvatarTone, patientGenderSymbol} from '@/lib/patientGender'
import {tagChipText} from '@/lib/patientTag'

const props = defineProps({
  modelValue: {type: [String, Number], default: null},
  placeholder: {type: String, default: '姓名开头 / 患者号 / 手机号 / 身份证号'},
  size: {type: String, default: 'default'},
  disabled: {type: Boolean, default: false},
  clearable: {type: Boolean, default: true},
  pageSize: {type: Number, default: 10},
  width: {type: String, default: '100%'},
  searchIcon: {type: Boolean, default: false},
  /** 直达回显用的已选患者明文 `{id, patientName, patientNo}`；搜索结果集已含该患者时不重复注入 */
  selectedPatient: {type: Object, default: null},
  /**
   * 输入防抖窗口（毫秒）。打字期间每个按键都会调 remote-method，不去抖就是
   * 「一敲一个 /patient/selectListPage」——该接口要按角色算今日就诊队列、回填标签与预约次数，
   * 单次几十毫秒，连打三四个字也会把后端压成排队，用户看到的是「越打越慢」。
   * 350ms 是停顿即出结果的常用档位（再长会让扫患者号/身份证的人等一个明显的空档）。
   */
  debounce: {type: Number, default: 350},
})

const emit = defineEmits(['update:modelValue', 'select', 'clear'])

const selectedId = ref(props.modelValue)
const results = ref([])
const loading = ref(false)
const keyword = ref('')

/**
 * 直达回显的静态已选项：仅当外部传了 selectedPatient、id 与当前选中一致、且不在搜索结果集里时，
 * 才注入一条独立 option，避免与下拉结果重复渲染。
 */
const staticOption = computed(() => {
  const sp = props.selectedPatient
  if (!sp || sp.id == null) return null
  if (String(sp.id) !== String(selectedId.value)) return null
  if (results.value.some((p) => String(p.id) === String(selectedId.value))) return null
  return sp
})

/**
 * 外部直接赋值时的回显：下拉选项来自「搜索关键字」的结果集。若调用方只给了 ID
 * （典型场景：从患者详情弹框跳 `/cdr?patientId=xxx`，或上游页面回填），选项里没有
 * 这条记录时，由调用方把已取到的患者明文经 selectedPatient 传入做静态回显；
 * 不在此按 ID 反查主档接口——该接口只开放给主档维护岗。
 */
const syncLabel = (id) => {
  if (!id) return
  // 静态回显由 staticOption 处理；选项集已含该患者则无需处理
}

// 双向同步
watch(() => props.modelValue, v => {
  selectedId.value = v
  syncLabel(v)
}, {immediate: true})
watch(selectedId, v => {
  emit('update:modelValue', v)
})

/* ---------- 搜索 ---------- */
/*
 * 三条约束，缺一条都会「慢 + 结果乱跳」：
 * ① 防抖：连续输入只在停顿 debounce 毫秒后发一次请求（props.debounce，默认 350ms）；
 * ② 竞态丢弃：请求带自增序号，晚到的旧响应不许覆盖新结果（打字快时后端返回可能乱序，
 *    否则会出现「已经停在张三，列表又跳回张」）；
 * ③ 同关键字复用：同一个关键字在本页内命中过就不再请求（退格再打回来是高频动作）。
 *    缓存按角色丢掉（reset），因为置顶与分组是后端按当前岗位算的。
 */
let searchTimer = null
let reqSeq = 0
const cache = new Map()
const CACHE_MAX = 30
/** 已排队、尚未发请求：用于把「未找到」换成「正在匹配」，避免防抖窗口里闪一句假结论 */
const pending = ref(false)

const noDataText = computed(() => {
  if (pending.value) return '正在匹配患者…'
  // 后端只做前缀匹配（kw% 才吃得到 idx_patient_name / uk_patient_no 等索引）。
  // 搜不到时必须点明「从第一个字开始」，否则输入名字中间的字会被当成「查无此人」。
  return keyword.value ? '未找到，姓名请从第一个字输入（如「张」）' : '输入姓名开头 / 患者号 / 手机号 / 身份证号'
})

const runSearch = async (query) => {
  const seq = ++reqSeq
  pending.value = false
  loading.value = true
  try {
    const res = await getPatientSelectList({keyword: query, pageNum: 1, pageSize: props.pageSize})
    if (seq !== reqSeq) return
    const records = res.data || []
    cache.set(query, records)
    if (cache.size > CACHE_MAX) cache.delete(cache.keys().next().value)
    results.value = records
  } catch (e) {
    // 旧请求失败不打扰当前这次搜索：只有最新一次才把错误落日志
    if (seq === reqSeq) console.error('搜索患者失败:', e)
  } finally {
    if (seq === reqSeq) loading.value = false
  }
}

const handleSearch = (query) => {
  keyword.value = query || ''
  clearTimeout(searchTimer)
  pending.value = false
  if (!query) {
    // 清空立即收口：已经排队的请求一起作废，避免清空后列表又跳回上一次结果
    reqSeq++
    loading.value = false
    results.value = []
    return
  }
  const hit = cache.get(query)
  if (hit) {
    reqSeq++ // 作废在途请求，防止它晚到覆盖缓存命中
    loading.value = false
    results.value = hit
    return
  }
  pending.value = true
  searchTimer = setTimeout(() => runSearch(query), props.debounce)
}

/**
 * 选中并回调。
 *
 * 为什么不能只靠 el-select 的 @change：
 *   el-select 在「值没有变化」时不触发 change —— 当前患者已经就是这个人时，
 *   再搜一次并点选它，界面毫无反应（顶部搜索最容易撞上：搜到自己正在看的患者，
 *   人明明在别的页面，期望是切回工作台，结果点了没动静）。
 * 所以在 option 上直接接一次点击，并做 400ms 去重，避免和 @change 重复回调。
 */
let lastEmitted = {id: null, at: 0}
const emitSelect = (patient) => {
  const now = Date.now()
  if (lastEmitted.id === patient.id && now - lastEmitted.at < 400) return
  lastEmitted = {id: patient.id, at: now}
  emit('select', patient)
}

const handleOptionClick = (p) => {
  if (p?.id != null) emitSelect(p)
}

const handleSelect = (patientId) => {
  if (!patientId) return
  // 用字符串比较：id 出参是雪花 ID 序列化后的字符串，两端口径不一致时会静默找不到人
  const patient = results.value.find(p => String(p.id) === String(patientId))
  if (patient) emitSelect(patient)
}

const handleClear = () => {
  clearTimeout(searchTimer)
  reqSeq++
  pending.value = false
  loading.value = false
  results.value = []
  keyword.value = ''
  emit('clear')
}

/**
 * 丢弃已缓存的结果集（供外部在「身份变了」之后调用）。
 *
 * 什么时候必须调：切换角色 / 切换科室。分组与置顶是**后端按当前角色**算出来的
 * （只有门诊岗位才带 todayVisit* 标注），旧结果里那一组「今日就诊」是按上一个岗位的
 * 口径算的；留着它，用户切完岗位再打开下拉看到的还是旧分组 —— 就是「切了啥都没变」。
 * 不在这里重新请求：此时关键字往往已清空，白打一次接口；下次输入自然会按新身份取数。
 */
const reset = () => {
  clearTimeout(searchTimer)
  reqSeq++
  pending.value = false
  cache.clear() // 结果集带岗位口径（今日就诊分组/置顶），换角色必须连缓存一起丢
  results.value = []
  keyword.value = ''
  loading.value = false
}

defineExpose({reset})

// 弹框每开一次就新建一个组件实例：定时器不随卸载清掉，就会在组件已销毁后打接口
onBeforeUnmount(() => clearTimeout(searchTimer))

/* ---------- 展示辅助 ---------- */
const calcAge = (birthDate) => {
  if (!birthDate) return ''
  const b = new Date(birthDate), n = new Date()
  let age = n.getFullYear() - b.getFullYear()
  const m = n.getMonth() - b.getMonth()
  if (m < 0 || (m === 0 && n.getDate() < b.getDate())) age--
  return age >= 0 ? age : ''
}
const patientAge = (p) => (p.age != null && p.age !== '' ? p.age : calcAge(p.birthDate))

const insuranceShortLabel = (type) => {
  const t = String(type || '')
  if (!t) return ''
  // 自费是默认态，不打医保角标（避免满屏「自费」）
  if (t.includes('自费')) return ''
  if (t.includes('职工')) return '职工医保'
  if (t.includes('居民')) return '居民医保'
  if (t.includes('农村') || t.includes('新农合')) return '新农合'
  if (t.includes('公费')) return '公费医疗'
  if (t.includes('商业')) return '商业保险'
  return t
}
const insuranceLabel = (p) => insuranceShortLabel(p.medicalInsuranceType) || (p.medicalInsuranceNo ? '医保' : '')

const tagChipStyle = (tag) => {
  const color = tag.tagColor || '#0E9488'
  return {backgroundColor: `${color}14`, color, borderColor: `${color}40`}
}

const formatDate = (v) => (v ? String(v).replace('T', ' ').slice(0, 10) : '')

/* ---------- 今日就诊分组 ---------- */
/*
 * 后端已把今日就诊患者排在分页结果最前（排序发生在 SQL 的 LIMIT 之前），
 * 这里只负责「分组 + 标注」。
 * 【不能改成前端排序】下拉是分页的（默认 10 条），前端只能重排当前这一页 ——
 * 今天就诊的患者若按建档时间落在第 3 页，前端再怎么排也提不上来。
 *
 * 【要不要分组由后端按当前角色定，前端不判岗位】只有门诊岗位（医生/急诊医生/
 * 分诊护士/前台导诊）的返回里才有 todayVisit*；非门诊岗位后端根本不查今日队列，
 * 于是这里两组塌成一组、标题为空，自然退化成纯「全院档案」列表。
 * 所以**别在这里加角色判断**：那是第二处口径，一旦与后端白名单不一致，
 * 就会出现「顶上几个人没有标题也没标注，看着像随机排序」。
 */
const todayResults = computed(() => results.value.filter(p => p.todayVisitStatus != null))
const historyResults = computed(() => results.value.filter(p => p.todayVisitStatus == null))

const groupedResults = computed(() => {
  const groups = []
  if (todayResults.value.length) {
    groups.push({
      key: 'today',
      label: `今日就诊（${todayResults.value.length}）`,
      list: todayResults.value,
    })
  }
  if (historyResults.value.length) {
    // 只有一组时不打标题：「全院档案」这四个字比内容还长，纯干扰
    groups.push({
      key: 'history',
      label: todayResults.value.length ? `全院档案（${historyResults.value.length}）` : '',
      list: historyResults.value,
    })
  }
  return groups
})

/** 今日就诊标注：状态 · 科室 · 医生 · 序号（缺项不占位，避免出现一连串「·」） */
const todayVisitLabel = (p) => {
  const parts = [p.todayVisitText, p.todayVisitDept, p.todayVisitDoctor, p.todayVisitQueueNo]
  return parts.filter(Boolean).join(' · ')
}

// 关键字高亮
const escapeHtml = (s) => String(s ?? '').replace(/[&<>"']/g, c => (
    {'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c]
))
const highlight = (text) => {
  const raw = String(text ?? '')
  if (!keyword.value) return escapeHtml(raw)
  const idx = raw.toLowerCase().indexOf(keyword.value.toLowerCase())
  if (idx < 0) return escapeHtml(raw)
  const hit = raw.slice(idx, idx + keyword.value.length)
  return `${escapeHtml(raw.slice(0, idx))}<em class="ps-hit">${escapeHtml(hit)}</em>${escapeHtml(raw.slice(idx + hit.length))}`
}
</script>
