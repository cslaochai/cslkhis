<template>
  <div class="space-y-4">
    <!-- 查询条：只有日期，人由后端按登录人自匹配 -->
    <div class="flex flex-wrap items-center gap-3 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <el-date-picker
          v-model="day"
          :clearable="false"
          class="!w-40"
          placeholder="日期"
          type="date"
          value-format="YYYY-MM-DD"
          @change="load"
      />
      <span class="text-xs text-slate-500">共 {{ rows.length }} 台</span>
      <span class="text-xs text-slate-400">五类身份自动匹配</span>
      <div class="ml-auto">
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <el-empty v-if="!loading && rows.length === 0" description="这一天没有我的台次"/>

    <div v-loading="loading" class="space-y-3">
      <div
          v-for="c in rows"
          :key="c.id"
          class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm"
      >
        <!-- 第一行：时间 · 手术间 · 我的身份 · 状态 -->
        <div class="flex flex-wrap items-center gap-x-4 gap-y-2">
          <span class="text-base font-semibold text-slate-900">{{ c.plannedTimeText || '未排时段' }}</span>
          <span class="text-sm text-slate-600">{{ c.operationRoom || '未定手术间' }}</span>
          <el-tag v-for="r in c.myRoles || []" :key="r" :type="r === '主刀' ? 'primary' : 'info'" effect="light" size="small">
            {{ r }}
          </el-tag>
          <el-tag :type="statusType(c.operationStatus)" effect="plain" size="small">{{ c.operationStatusText }}</el-tag>
          <span class="ml-auto font-mono text-[11px] text-slate-400">{{ c.applyNo }}</span>
        </div>

        <!-- 第二行：患者 -->
        <div class="mt-2 text-sm text-slate-700">
          {{ c.patientName || '—' }}
          <span class="text-slate-500">{{ c.genderText }}{{ c.age == null ? '' : ' ' + c.age + '岁' }}</span>
          <span v-if="c.applyWardName || c.applyBedNo" class="text-slate-500">
            · {{ c.applyWardName }}{{ c.applyBedNo ? ' ' + c.applyBedNo : '' }}
          </span>
          <span v-if="c.admissionNo" class="text-slate-400"> · 住院号 {{ c.admissionNo }}</span>
        </div>

        <!-- 第三行：术式 -->
        <div class="mt-1 text-sm text-slate-700">
          {{ c.plannedOperationName || '—' }}
          <span v-if="c.operationLevelText" class="text-slate-500">· {{ c.operationLevelText }}</span>
          <span v-if="c.anesthesiaTypeText" class="text-slate-500">· {{ c.anesthesiaTypeText }}</span>
        </div>

        <!-- 第四行：团队 -->
        <div class="mt-1 text-xs text-slate-500">
          主刀 {{ c.surgeonName || '—' }}
          <span v-if="c.assistantName"> · 助手 {{ c.assistantName }}</span>
          <span v-if="c.anesthetistName"> · 麻醉 {{ c.anesthetistName }}</span>
          <span> · 巡 {{ c.circulatingNurseName || '未定' }}</span>
          <span> · 洗 {{ c.scrubNurseName || '未定' }}</span>
        </div>

        <!-- 第五行：接台（上下两台各一行，不挤成一句话） -->
        <div
            v-if="c.prevHandoverText || c.nextHandoverText"
            class="mt-2 space-y-0.5 border-t border-slate-100 pt-2 text-xs text-slate-600"
        >
          <div v-if="c.prevHandoverText">{{ c.prevHandoverText }}</div>
          <div v-if="c.nextHandoverText">{{ c.nextHandoverText }}</div>
        </div>

        <!-- 第六行：术前核对只给「已核几项」，逐项清单在核对弹框里 -->
        <div v-if="checkedCount(c) !== null" class="mt-1 text-xs"
             :class="checkedCount(c) === 0 ? 'text-amber-600' : 'text-slate-500'">
          术前核对：{{ checkedCount(c) === 0 ? '未核' : '已核 ' + checkedCount(c) + ' 项' }}
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import {onMounted, ref} from 'vue'
import {Refresh} from '@element-plus/icons-vue'
import {getMyOperationCases} from '@/api/inpatientOperation'

// 本机日期（不用 toISOString，那是 UTC，东八区 0-8 点会差一天）
function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

const day = ref(today())
const rows = ref([])
const loading = ref(false)

function statusType(code) {
  if (code === 3) return 'success'
  if (code === 4) return 'info'
  if (code === 2) return 'primary'
  return 'warning'
}

// preop_check_items 是逗号分隔的核对项码值；空 = 还没核，返回 null 让整行不渲染
function checkedCount(c) {
  const raw = (c.preopCheckItems || '').trim()
  if (!raw) return null
  return raw.split(',').filter(s => s.trim()).length
}

async function load() {
  loading.value = true
  try {
    const res = await getMyOperationCases(day.value)
    rows.value = res.data || []
  } catch (error) {
    // 错误已由全局拦截器统一提示
    console.error('加载我的台次失败:', error)
    rows.value = []
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>
