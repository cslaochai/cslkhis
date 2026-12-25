<template>
  <el-dialog v-model="visible" title="口腔牙位图-详情" width="1120px">
    <div v-loading="loading">
      <el-descriptions :column="3" border size="small">
        <el-descriptions-item label="检查单号">{{ detail.examNo }}</el-descriptions-item>
        <el-descriptions-item label="患者">{{ detail.patientName }}</el-descriptions-item>
        <el-descriptions-item label="患者编号">{{ detail.patientNo }}</el-descriptions-item>
        <el-descriptions-item label="科室">{{ detail.deptName }}</el-descriptions-item>
        <el-descriptions-item label="牙列">{{ detail.dentitionLabel }}</el-descriptions-item>
        <el-descriptions-item label="检查时间">{{ detail.examTime }}</el-descriptions-item>
        <el-descriptions-item label="检查医师">{{ detail.doctorName }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ detail.statusLabel }}</el-descriptions-item>
        <el-descriptions-item label="异常牙数">{{ detail.abnormalCount }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.remark" label="备注" :span="3">{{ detail.remark }}</el-descriptions-item>
      </el-descriptions>

      <div class="mt-4">
        <DentalToothChart :dentition="Number(detail.dentition) || 1" :teeth="detail.teeth" readonly/>
      </div>

      <!-- 有备注的牙位单列出来：图上只看得到颜色，牙面与探诊深度要能读文字 -->
      <div v-if="notedTeeth.length" class="mt-4">
        <div class="mb-1 text-sm text-gray-500">牙位备注</div>
        <div class="flex flex-wrap gap-2">
          <el-tag v-for="item in notedTeeth" :key="item.toothCode" type="info">
            {{ item.toothCode }} {{ item.statusLabel }}：{{ item.note }}
          </el-tag>
        </div>
      </div>
    </div>

    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script lang="js" setup>
import {computed, reactive, ref, watch} from 'vue'
import {getDentalExamDetail} from '@/api/dental'
import DentalToothChart from '@/components/his/DentalToothChart.vue'

/**
 * 口腔牙位图详情（只读）：图上颜色看状态，备注集中列在下面。
 */
const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [String, Number], default: null},
})
const emit = defineEmits(['update:modelValue'])

const visible = computed({
  get: () => props.modelValue,
  set: v => emit('update:modelValue', v),
})

const loading = ref(false)
const detail = reactive({
  examNo: '',
  patientName: '',
  patientNo: '',
  deptName: '',
  dentition: 1,
  dentitionLabel: '',
  examTime: '',
  doctorName: '',
  status: 1,
  statusLabel: '',
  abnormalCount: 0,
  remark: '',
  teeth: [],
})

const notedTeeth = computed(() => (detail.teeth || []).filter(t => t.note))

const loadDetail = async (id) => {
  loading.value = true
  try {
    const res = await getDentalExamDetail(id)
    if (res.code === 200 && res.data) {
      Object.assign(detail, res.data)
      detail.teeth = res.data.teeth || []
    }
  } catch (e) {
    console.error('加载牙位检查单详情失败', e)
  } finally {
    loading.value = false
  }
}

watch(visible, v => {
  if (v && props.id) {
    loadDetail(props.id)
  }
})
</script>
