<template>
  <!-- 护士长手册「病区运行」弹窗：只看病床运行明细，不跳床位管理路由；
       入出院/调床等写操作走底部显式入口去床位中心。 -->
  <el-dialog
      :model-value="modelValue"
      title="病区运行"
      width="86%"
      top="5vh"
      destroy-on-close
      data-testid="lead-ward-dialog"
      @update:model-value="(v) => emit('update:modelValue', v)">
    <div v-loading="loading">
      <div class="mb-3 flex flex-wrap items-center gap-3">
        <el-select
            v-model="wardId"
            class="!w-56"
            placeholder="全部病区"
            data-testid="lead-ward-select"
            clearable
            @change="onWardChange">
          <el-option label="全部病区" :value="ALL_WARDS"/>
          <el-option
              v-for="w in wardOptions"
              :key="String(w.wardId)"
              :label="w.wardName"
              :value="String(w.wardId)"/>
        </el-select>
        <div class="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-slate-600">
          <span>总床 <b class="text-slate-800">{{ summary.total }}</b></span>
          <span>占用 <b class="text-slate-800">{{ summary.occupied }}</b></span>
          <span>空床 <b class="text-emerald-700">{{ summary.free }}</b></span>
          <span>锁定 <b class="text-amber-600">{{ summary.locked }}</b></span>
          <span>维修 <b class="text-slate-400">{{ summary.repair }}</b></span>
          <span>使用率 <b class="text-teal-700">{{ usageText }}</b></span>
          <span class="text-slate-400">
            新入 {{ summary.newToday }} · 危重 {{ summary.critical }}
            · 特级 {{ summary.levelSpecial }} / 一级 {{ summary.levelOne }}
          </span>
        </div>
      </div>

      <el-table :data="rows" height="56vh" size="small" border stripe data-testid="lead-ward-table">
        <el-table-column label="床号" prop="bedNo" width="90"/>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="bedTagType(row.bedStatus)" effect="plain" size="small">
              {{ row.bedStatusText || bedStatusText(row.bedStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="患者" prop="patientName" min-width="100">
          <template #default="{ row }">{{ row.patientName || '—' }}</template>
        </el-table-column>
        <el-table-column label="性别/年龄" width="90">
          <template #default="{ row }">{{ genderAge(row) }}</template>
        </el-table-column>
        <el-table-column label="护理级别" width="100">
          <template #default="{ row }">{{ row.nursingLevelText || '—' }}</template>
        </el-table-column>
        <el-table-column label="主管医生" prop="doctorName" min-width="100">
          <template #default="{ row }">{{ row.doctorName || '—' }}</template>
        </el-table-column>
        <el-table-column label="入院天数" width="90" align="center">
          <template #default="{ row }">
            {{ row.bedStatus === 2 && row.admitDays != null ? `${row.admitDays} 天` : '—' }}
          </template>
        </el-table-column>
        <el-table-column label="标记" min-width="170">
          <template #default="{ row }">
            <el-tag v-if="row.newToday" size="small" type="success" effect="plain" class="mr-1">新入</el-tag>
            <el-tag v-if="row.critical" size="small" type="danger" effect="plain" class="mr-1">危重</el-tag>
            <el-tag v-if="row.postOpDays != null && row.postOpDays >= 0 && row.postOpDays <= 3"
                    size="small" type="warning" effect="plain" class="mr-1">术后 {{ row.postOpDays }}d</el-tag>
            <el-tag v-if="row.allergyHistory" size="small" type="info" effect="plain"
                    show-overflow-tooltip class="mr-1">过敏</el-tag>
            <span v-if="!hasMark(row)" class="text-slate-300">—</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <template #footer>
      <el-button @click="emit('update:modelValue', false)">关闭</el-button>
      <el-button type="primary" plain @click="goBedCenter">去床位中心处理入出院/调床</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 护士长手册「病区运行」只读弹窗。
 * 数据与手册卡片同一条 bedMap 接口（按岗位科室收口），弹窗内按病区前端过滤，
 * 切换病区不再发请求；需要写操作时由底部显式按钮跳床位中心。
 */
import {computed, ref, watch} from 'vue'
import {useRouter} from 'vue-router'
import {getBedMap} from '@/api/inpatient'

const ALL_WARDS = 'ALL'

const props = defineProps({
  modelValue: {type: Boolean, default: false}
})
const emit = defineEmits(['update:modelValue'])

const router = useRouter()
const loading = ref(false)
const wardOptions = ref([])
const beds = ref([])
const wardId = ref(ALL_WARDS)

const bedStatusText = (code) => ({0: '维修', 1: '空闲', 2: '占用', 3: '锁定'}[Number(code)] || '未知')
const bedTagType = (code) => {
  switch (Number(code)) {
    case 1: return 'success'
    case 2: return 'danger'
    case 3: return 'warning'
    case 0: return 'info'
    default: return 'info'
  }
}
const genderText = (g) => (Number(g) === 1 ? '男' : Number(g) === 2 ? '女' : '')
const genderAge = (row) => {
  const g = genderText(row.gender)
  const a = row.age != null ? `${row.age}岁` : ''
  return [g, a].filter(Boolean).join(' / ') || '—'
}
const hasMark = (row) => Boolean(
    row.newToday || row.critical || row.allergyHistory
    || (row.postOpDays != null && row.postOpDays >= 0 && row.postOpDays <= 3))

const rows = computed(() => {
  if (wardId.value === ALL_WARDS) return beds.value
  return beds.value.filter((b) => String(b.wardId) === wardId.value)
})

const summary = computed(() => {
  const list = rows.value
  const s = {
    total: list.length, occupied: 0, free: 0, locked: 0, repair: 0,
    newToday: 0, critical: 0, levelSpecial: 0, levelOne: 0
  }
  for (const b of list) {
    const st = Number(b.bedStatus)
    if (st === 2) s.occupied += 1
    else if (st === 1) s.free += 1
    else if (st === 3) s.locked += 1
    else if (st === 0) s.repair += 1
    if (st !== 2) continue
    if (b.newToday) s.newToday += 1
    if (b.critical) s.critical += 1
    if (Number(b.nursingLevel) === 1) s.levelSpecial += 1
    else if (Number(b.nursingLevel) === 2) s.levelOne += 1
  }
  return s
})

const usageText = computed(() => {
  const denom = summary.value.total - summary.value.repair - summary.value.locked
  if (denom <= 0) return '—'
  return `${Math.round((summary.value.occupied / denom) * 1000) / 10}%`
})

const onWardChange = () => {
  // 仅前端过滤，保留方法占位便于后续按病区懒加载
}

async function load() {
  loading.value = true
  try {
    const res = await getBedMap({})
    const data = res?.data || {}
    wardOptions.value = data.wardOptions || []
    beds.value = data.beds || []
    // 只有一个病区时直接选中；多个时默认全部，护士长一眼看全
    wardId.value = wardOptions.value.length === 1 ? String(wardOptions.value[0].wardId) : ALL_WARDS
  } catch (e) {
    console.error('护士长手册-病区运行弹窗取数失败', e)
    wardOptions.value = []
    beds.value = []
  } finally {
    loading.value = false
  }
}

const goBedCenter = () => {
  emit('update:modelValue', false)
  router.push('/bed-center')
}

watch(() => props.modelValue, (open) => {
  if (open) load()
})
</script>
