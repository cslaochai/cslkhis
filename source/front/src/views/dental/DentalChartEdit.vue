<template>
  <el-dialog v-model="visible" :title="form.id ? '口腔牙位图-修改' : '口腔牙位图-新增'" width="1160px" @close="onClose">
    <el-form v-loading="formLoading" :model="form" label-width="86px">
      <div class="grid grid-cols-3 gap-x-4">
        <el-form-item label="患者" required>
          <PatientSelect v-if="!form.id" v-model="form.patientId" placeholder="搜索患者" @select="onPatientPicked"/>
          <span v-else class="text-sm">{{ form.patientName }}</span>
        </el-form-item>
        <el-form-item label="牙列" required>
          <el-radio-group v-model="form.dentition" :disabled="!!form.id">
            <el-radio :value="1">恒牙</el-radio>
            <el-radio :value="2">乳牙</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="检查时间">
          <el-date-picker v-model="form.examTime" :clearable="false" class="w-full" type="datetime"
                          value-format="YYYY-MM-DD HH:mm:ss"/>
        </el-form-item>
      </div>

      <el-form-item label="牙位图">
        <div class="w-full">
          <DentalToothChart :active-tooth="activeTooth" :dentition="form.dentition" :teeth="form.teeth"
                            @select="onToothClick"/>
        </div>
      </el-form-item>

      <div class="grid grid-cols-3 gap-x-4">
        <el-form-item label="选中牙位">
          <span class="text-sm" :class="activeTooth ? 'text-gray-800' : 'text-gray-400'">
            {{ activeTooth || '点上方牙齿' }}
          </span>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="activeStatus" :disabled="!activeTooth" :fit-input-width="false" class="w-full"
                     placeholder="选择状态">
            <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="异常牙数">
          <span class="text-sm text-gray-800">{{ abnormalCount }}</span>
        </el-form-item>
      </div>

      <el-form-item label="牙位备注">
        <el-input v-model="activeNote" :disabled="!activeTooth" placeholder="牙面、探诊深度等" @change="applyNote"/>
      </el-form-item>

      <div class="grid grid-cols-3 gap-x-4">
        <el-form-item label="单据状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">草稿</el-radio>
            <el-radio :value="2">已确认</el-radio>
          </el-radio-group>
        </el-form-item>
      </div>

      <el-form-item label="备注">
        <el-input v-model="form.remark" maxlength="500" placeholder="本次检查结论" rows="2" type="textarea"/>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button :loading="saving" :disabled="locked" type="primary" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>

<script lang="js" setup>
import {computed, reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {getDentalExamDetail, upsertDentalExam} from '@/api/dental'
import PatientSelect from '@/components/his/PatientSelect.vue'
import DentalToothChart from '@/components/his/DentalToothChart.vue'

/**
 * 口腔牙位检查单新增/修改。
 *
 * 牙位图点一颗牙即落一条记录（默认「正常」），再改状态与备注；未点过的牙不落库，
 * 这样「检查过、牙正常」与「没检查这颗牙」在数据上能分开。
 */
const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 修改时传检查单 id，空 = 新增
  id: {type: [String, Number], default: null},
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: v => emit('update:modelValue', v),
})

const STATUS_OPTIONS = [
  {value: 1, label: '正常'},
  {value: 2, label: '龋齿'},
  {value: 3, label: '充填体'},
  {value: 4, label: '缺失'},
  {value: 5, label: '冠修复'},
  {value: 6, label: '根管治疗后'},
  {value: 7, label: '种植体'},
  {value: 8, label: '阻生'},
  {value: 9, label: '待拔除'},
]

const formLoading = ref(false)
const saving = ref(false)
const activeTooth = ref('')
const locked = ref(false)

const emptyForm = () => ({
  id: null,
  patientId: null,
  patientNo: '',
  patientName: '',
  visitId: null,
  dentition: 1,
  examTime: '',
  teeth: [],
  status: 1,
  remark: '',
})
const form = reactive(emptyForm())

const abnormalCount = computed(() => form.teeth.filter(t => Number(t.status) !== 1).length)

const findTooth = (code) => form.teeth.find(t => t.toothCode === code)

const activeStatus = computed({
  get: () => findTooth(activeTooth.value)?.status ?? null,
  set: v => {
    const tooth = findTooth(activeTooth.value)
    if (tooth) {
      tooth.status = v
    }
  },
})

const activeNote = computed({
  get: () => findTooth(activeTooth.value)?.note ?? '',
  set: v => {
    const tooth = findTooth(activeTooth.value)
    if (tooth) {
      tooth.note = v
    }
  },
})

const applyNote = () => {
  // 输入框已通过 computed setter 写回，这里只是把空串归一，避免 JSON 里留一堆 ""
  const tooth = findTooth(activeTooth.value)
  if (tooth && !tooth.note) {
    tooth.note = ''
  }
}

const onToothClick = (code) => {
  activeTooth.value = code
  if (!findTooth(code)) {
    form.teeth.push({toothCode: code, status: 1, note: ''})
  }
}

const onPatientPicked = (p) => {
  form.patientId = p?.id ?? null
  form.patientNo = p?.patientNo || ''
  form.patientName = p?.patientName || p?.name || ''
}

// 换牙列 = 换一套牙位编码，旧的 32 格留着只会错位
watch(() => form.dentition, () => {
  form.teeth = []
  activeTooth.value = ''
})

const reset = () => {
  Object.assign(form, emptyForm())
  activeTooth.value = ''
  locked.value = false
}

const loadDetail = async (id) => {
  formLoading.value = true
  try {
    const res = await getDentalExamDetail(id)
    if (res.code === 200 && res.data) {
      Object.assign(form, {
        id: res.data.id,
        patientId: res.data.patientId,
        patientNo: res.data.patientNo || '',
        patientName: res.data.patientName || '',
        visitId: res.data.visitId,
        dentition: Number(res.data.dentition) || 1,
        examTime: res.data.examTime || '',
        teeth: (res.data.teeth || []).map(t => ({
          toothCode: t.toothCode,
          status: Number(t.status),
          note: t.note || '',
        })),
        status: Number(res.data.status) || 1,
        remark: res.data.remark || '',
      })
      // 已确认是定稿，服务端也会拒；界面先给出原因，别等保存才报错
      locked.value = Number(res.data.status) === 2
    }
  } catch (e) {
    console.error('加载牙位检查单失败', e)
  } finally {
    formLoading.value = false
  }
}

watch(visible, v => {
  if (!v) {
    return
  }
  reset()
  if (props.id) {
    loadDetail(props.id)
  } else {
    const now = new Date()
    const pad = n => String(n).padStart(2, '0')
    form.examTime = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} `
        + `${pad(now.getHours())}:${pad(now.getMinutes())}:${pad(now.getSeconds())}`
  }
})

const onClose = () => {
  reset()
}

const save = async () => {
  if (!form.patientId) {
    ElMessage.warning('请选择患者')
    return
  }
  saving.value = true
  try {
    const res = await upsertDentalExam({
      id: form.id,
      patientId: form.patientId,
      patientNo: form.patientNo,
      patientName: form.patientName,
      visitId: form.visitId,
      dentition: form.dentition,
      examTime: form.examTime || undefined,
      teeth: form.teeth,
      status: form.status,
      remark: form.remark,
    })
    if (res.code === 200) {
      ElMessage.success(form.id ? '修改成功' : '新增成功')
      visible.value = false
      emit('saved')
    }
  } catch (e) {
    console.error('保存牙位检查单失败', e)
  } finally {
    saving.value = false
  }
}
</script>
