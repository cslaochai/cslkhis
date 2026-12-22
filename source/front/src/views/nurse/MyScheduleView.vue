<template>
  <div class="w-full">
    <!-- 周切换：排班按周一为周首（与后端 mondayOf 同口径） -->
    <div class="mb-3 flex flex-wrap items-center gap-3">
      <span class="text-base font-medium text-slate-700">我的排班</span>
      <div class="flex items-center gap-2">
        <el-button @click="shiftWeek(-1)"><span class="px-0.5 text-base leading-none">‹</span>上一周</el-button>
        <span class="min-w-[200px] text-center text-base font-medium text-slate-600">
          {{ weekStart }} ~ {{ weekEnd }}
        </span>
        <el-button @click="shiftWeek(1)">下一周<span class="px-0.5 text-base leading-none">›</span></el-button>
        <el-button link type="primary" @click="goThisWeek">回本周</el-button>
      </div>
      <span class="ml-auto text-sm text-slate-500" data-testid="my-schedule-stat">
        上班 {{ stat.work }} 天 · 休息 {{ stat.rest }} 天 · 合计 {{ stat.hours }} 小时
      </span>
    </div>

    <el-card v-loading="loading" shadow="never" style="min-height: calc(100vh - 200px);">
      <div class="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-7">
        <div v-for="d in days" :key="d.date" class="rounded-lg border px-3 py-2"
             :class="d.isToday ? 'border-blue-300 bg-blue-50/40' : 'border-slate-200 bg-white'">
          <div class="mb-1 flex items-baseline justify-between">
            <span class="text-xs text-slate-400">{{ d.weekLabel }}</span>
            <span class="text-sm font-medium text-slate-700">{{ d.mmdd }}</span>
          </div>
          <template v-if="d.rows.length">
            <div v-for="r in d.rows" :key="r.id" class="mb-1 last:mb-0">
              <p class="text-sm font-medium" :class="statusColor(r.scheduleStatus)">
                {{ r.shiftName || r.scheduleStatusText || '已排班' }}
              </p>
              <p v-if="r.startTime" class="text-xs text-slate-400">{{ r.startTime }}-{{ r.endTime }} · {{ r.workMinutes }} 分钟</p>
              <p v-if="unitOf(r)" class="truncate text-xs text-slate-400" :title="unitOf(r)">{{ unitOf(r) }}</p>
            </div>
          </template>
          <p v-else class="py-2 text-sm text-slate-300">未排班</p>
        </div>
      </div>
      <p v-if="!loading && !days.some(d => d.rows.length)" class="mt-4 text-center text-sm text-slate-400">
        本周暂无班次。排班由所在护理单元的护士长维护，本页只读。
      </p>
    </el-card>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from 'vue'
import {listNurseSchedulePage} from '@/api/nurseSchedule'

const WEEK_DAYS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
// 本地日期口径：不要用 toISOString（UTC，北京时间 0~8 点会拿到「昨天」）
const dstr = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
const addDays = (s, n) => {
  const d = new Date(`${s}T00:00:00`)
  d.setDate(d.getDate() + n)
  return dstr(d)
}
const mondayOf = (s) => {
  const d = new Date(`${s}T00:00:00`)
  d.setDate(d.getDate() - ((d.getDay() + 6) % 7))
  return dstr(d)
}

const today = dstr(new Date())
const weekStart = ref(mondayOf(today))
const weekEnd = computed(() => addDays(weekStart.value, 6))
const rows = ref([])
const loading = ref(false)

const days = computed(() => {
  const byDate = new Map()
  for (const r of rows.value) {
    const key = r.scheduleDate
    if (!byDate.has(key)) byDate.set(key, [])
    byDate.get(key).push(r)
  }
  return WEEK_DAYS.map((label, i) => {
    const date = addDays(weekStart.value, i)
    return {
      date,
      weekLabel: label,
      mmdd: date.slice(5),
      isToday: date === today,
      rows: byDate.get(date) || [],
    }
  })
})

const stat = computed(() => {
  const all = rows.value
  const work = all.filter(r => r.scheduleStatus === 1).length
  const rest = all.filter(r => r.scheduleStatus === 2).length
  const minutes = all.reduce((sum, r) => sum + (r.scheduleStatus === 1 ? (r.workMinutes || 0) : 0), 0)
  return {work, rest, hours: Math.round(minutes / 60 * 10) / 10}
})

/** 排班单元名：门诊科室排班落 deptName，病区排班落 wardName */
const unitOf = (r) => r.deptName || r.wardName || ''

/** 状态色：上班走主色，休息灰、请假橙、培训蓝、停班红（码值见 StaffDutyStatusEnum） */
const statusColor = (code) => {
  switch (code) {
    case 1:
      return 'text-blue-700'
    case 3:
      return 'text-amber-600'
    case 4:
      return 'text-cyan-700'
    case 5:
      return 'text-red-600'
    default:
      return 'text-slate-500'
  }
}

const load = async () => {
  loading.value = true
  try {
    // selfOnly 让服务端强制只看本人：兼着护士长的护士权限并集里带 nursing:schedule:list，
    // 不带这个标记就会按科室范围把本病区所有人的周表取回来
    const res = await listNurseSchedulePage({
      pageNum: 1,
      pageSize: 50,
      selfOnly: true,
      startDate: weekStart.value,
      endDate: weekEnd.value,
    })
    rows.value = res?.data?.records || []
  } catch (e) {
    console.error('[我的排班] 取数失败', e)
    rows.value = []
  } finally {
    loading.value = false
  }
}

const setWeek = (start) => {
  weekStart.value = mondayOf(start)
  load()
}
const shiftWeek = (n) => setWeek(addDays(weekStart.value, n * 7))
const goThisWeek = () => setWeek(today)

onMounted(load)
</script>
