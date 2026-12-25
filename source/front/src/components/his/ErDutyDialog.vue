<template>
  <el-dialog
      v-model="visible"
      destroy-on-close
      title="急诊值班表"
      top="6vh"
      width="980px"
      @open="load"
  >
    <div class="mb-3 flex flex-wrap items-center gap-2">
      <el-date-picker
          v-model="queryDate"
          :clearable="false"
          format="YYYY-MM-DD"
          placeholder="选择日期"
          style="width: 160px"
          type="date"
          value-format="YYYY-MM-DD"
          @change="load"
      />
      <el-button :icon="Search" :loading="loading" type="primary" @click="load">查询</el-button>
      <el-button :icon="Printer" :loading="printing" @click="printDuty">打印</el-button>
    </div>
    <el-table
        :data="rows"
        border
        empty-text="当日暂无已发布的急诊值班排班"
        max-height="560"
        size="small"
        stripe
        v-loading="loading"
    >
      <el-table-column label="科室" width="150">
        <template #default="{ row }">{{ row.deptName || row.orgName || '' }}</template>
      </el-table-column>
      <el-table-column label="班次" width="110">
        <template #default="{ row }">
          <el-tag :type="shiftTagType(row)" size="small">{{ row.shiftName || '' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="起止时间" width="130">
        <template #default="{ row }">{{ row.startTime }} – {{ row.endTime }}</template>
      </el-table-column>
      <el-table-column label="值班医生" min-width="110">
        <template #default="{ row }">{{ row.employeeName || '' }}</template>
      </el-table-column>
      <el-table-column label="联系电话" width="140">
        <template #default="{ row }">{{ row.phone || '' }}</template>
      </el-table-column>
      <el-table-column label="响应形态" width="100">
        <template #default="{ row }">{{ row.attendModeText || '' }}</template>
      </el-table-column>
    </el-table>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref} from 'vue'
import {Printer, Search} from '@element-plus/icons-vue'
import {ElMessage} from 'element-plus'
import {getErDutyPdf, getErDutyPublic} from '@/api/staffSchedule'

const props = defineProps({modelValue: {type: Boolean, default: false}})
const emit = defineEmits(['update:modelValue'])
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

// 默认今天：按本地时区取，不能用 toISOString（UTC，早八点前会落到前一天）
const todayLocal = () => {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
const queryDate = ref(todayLocal())
const rows = ref([])
const loading = ref(false)
const printing = ref(false)

// 班次标签色：白班=success，前夜=warning，后夜=danger；其余按班次名兜底
const shiftTagType = (row) => {
  const name = row.shiftName || ''
  if (name.includes('白班')) return 'success'
  if (name.includes('前夜') || name.includes('小夜')) return 'warning'
  if (name.includes('后夜') || name.includes('大夜')) return 'danger'
  return 'info'
}

const load = async () => {
  loading.value = true
  try {
    const res = await getErDutyPublic(queryDate.value)
    rows.value = res?.data || []
  } finally {
    loading.value = false
  }
}

// 打印：后端按日期生成并落盘急诊值班表 PDF（已存在则复用），返回直链后新开标签页供打印/保存
const printDuty = async () => {
  printing.value = true
  try {
    const res = await getErDutyPdf(queryDate.value)
    const url = res?.data?.url
    if (!url) {
      ElMessage.error('生成值班表 PDF 失败：未返回文件地址')
      return
    }
    window.open(url, '_blank')
  } catch (e) {
    ElMessage.error('生成值班表 PDF 失败，请稍后重试')
  } finally {
    printing.value = false
  }
}
</script>
