<template>
  <!-- 新建配送任务单：调度台（RobotDispatchView）与全局叫车浮窗（RobotCallFloat）共用，
       表单/校验/提交都在这里，调用方只控显隐 -->
  <el-dialog v-model="visible" title="新建配送任务单" width="600px" @closed="resetForm">
    <el-form ref="formRef" v-loading="optionsLoading" :model="form" :rules="rules" label-width="96px">
      <el-form-item label="取送路线" required>
        <div class="route-row">
          <el-form-item prop="fromStationId" label-width="0" class="route-cell">
            <el-select v-model="form.fromStationId" :fit-input-width="false" class="w-full" filterable
                       placeholder="取货点">
              <el-option v-for="s in pickStations" :key="s.id" :label="stationLabel(s)" :value="s.id"/>
            </el-select>
          </el-form-item>
          <span class="route-arrow">→</span>
          <el-form-item prop="toStationId" label-width="0" class="route-cell">
            <el-select v-model="form.toStationId" :fit-input-width="false" class="w-full" filterable
                       placeholder="收货点">
              <el-option v-for="s in receiveStations" :key="s.id" :label="stationLabel(s)" :value="s.id"/>
            </el-select>
          </el-form-item>
        </div>
      </el-form-item>
      <el-form-item label="物品品类" prop="goodsType">
        <el-select v-model="form.goodsType" :fit-input-width="false" class="w-full" @change="onGoodsChange">
          <el-option v-for="g in goodsTypes" :key="g.code" :value="g.code" :label="g.label">
            <div class="flex items-center justify-between gap-3">
              <span>{{ g.label }}</span>
              <span class="text-[12px] text-gray-400">{{ g.spec }}</span>
            </div>
          </el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="物品明细" prop="goodsName">
        <el-input v-model="form.goodsName" placeholder="如 0.9%氯化钠注射液 250ml×24 瓶" maxlength="200"/>
      </el-form-item>
      <el-form-item label="优先级" prop="priority">
        <el-radio-group v-model="form.priority">
          <el-radio v-for="p in priorities" :key="p.value" :value="p.value">{{ p.label }}</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="箱数" prop="boxCount">
        <div class="flex items-center gap-3">
          <el-input-number v-model="form.boxCount" :min="1" :max="maxBox" style="width: 130px"/>
          <span class="text-[13px] text-gray-500">
            预计总重 <b class="text-gray-800">{{ estWeight }}</b> kg
            <span class="text-[12px] text-gray-400">
              · 1 箱 {{ selectedGoods?.unitWeightKg ?? '—' }}kg，单趟最多 {{ maxBox }} 箱
            </span>
          </span>
        </div>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">提交并派车</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {robotDispatchCreate} from '@/api/robotDispatch'
import {loadRobotOptions} from '@/lib/robotDispatchOptions'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  /** 当前岗位科室名：打开时把取货点预填成本科室站点（发起站点不让人选，由后端按岗位科室归因） */
  presetDeptName: {type: String, default: ''},
})
const emit = defineEmits(['update:modelValue', 'saved'])
const visible = computed({get: () => props.modelValue, set: (v) => emit('update:modelValue', v)})

const optionsLoading = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const stations = ref([])
const goodsTypes = ref([])
const priorities = ref([])

const form = reactive({
  goodsType: '药品',
  goodsName: '',
  fromStationId: null,
  toStationId: null,
  priority: 1,
  boxCount: 1,
  remark: '',
})

const rules = {
  goodsType: [{required: true, message: '请选择物品品类', trigger: 'change'}],
  goodsName: [{required: true, message: '请填写物品明细', trigger: 'blur'}],
  fromStationId: [{required: true, message: '请选择取货点', trigger: 'change'}],
  toStationId: [{required: true, message: '请选择收货点', trigger: 'change'}],
  priority: [{required: true, message: '请选择优先级', trigger: 'change'}],
  boxCount: [{required: true, message: '请填写箱数', trigger: 'change'}],
}

const pickStations = computed(() => stations.value.filter((s) => s.pickupEnabled === 1))
const receiveStations = computed(() => stations.value.filter((s) => s.receiveEnabled === 1))
const selectedGoods = computed(() => goodsTypes.value.find((g) => g.code === form.goodsType))
const maxBox = computed(() => selectedGoods.value?.maxBoxCount || 1)
const estWeight = computed(() => {
  const unit = selectedGoods.value?.unitWeightKg || 0
  return Math.round(unit * (form.boxCount || 0) * 10) / 10
})

/** 楼层文本：-1 → B1，12 → 12F */
const positionText = (s) => {
  if (!s) return ''
  const floor = s.floorNo == null ? '' : s.floorNo < 0 ? `B${Math.abs(s.floorNo)}` : `${s.floorNo}F`
  return [s.building, floor].filter(Boolean).join(' ')
}
const stationLabel = (s) => {
  const pos = positionText(s)
  // 站点名本身已带楼层（如「6F 老年病科护士站」）时不重复追加
  if (!pos || (s.stationName || '').includes(pos.split(' ').pop())) return s.stationName
  return `${s.stationName} · ${pos}`
}

const loadOptions = async () => {
  optionsLoading.value = true
  try {
    const data = await loadRobotOptions()
    stations.value = data.stations || []
    goodsTypes.value = data.goodsTypes || []
    priorities.value = data.priorities || []
    if (!goodsTypes.value.find((g) => g.code === form.goodsType) && goodsTypes.value.length) {
      form.goodsType = goodsTypes.value[0].code
    }
  } catch (e) {
    console.error('加载叫车候选项失败', e)
    ElMessage.error('站点主数据加载失败，请稍后重试')
  } finally {
    optionsLoading.value = false
  }
}

const onGoodsChange = () => {
  if (form.boxCount > maxBox.value) form.boxCount = maxBox.value
}

/**
 * 按岗位科室名匹配取货点：先按站点归属科室名精确匹配，再退到站点名包含科室名。
 * 匹配不上就留空让用户选，不塞假默认。
 */
const presetStations = () => {
  const dept = (props.presetDeptName || '').trim()
  if (!dept || !stations.value.length) return
  const hit = stations.value.find((s) => (s.deptName || '').trim() === dept)
      || stations.value.find((s) => (s.stationName || '').includes(dept))
  if (hit && hit.pickupEnabled === 1) {
    form.fromStationId = hit.id
  }
}

const resetForm = () => {
  Object.assign(form, {
    goodsType: '药品', goodsName: '',
    fromStationId: null, toStationId: null, priority: 1, boxCount: 1, remark: '',
  })
  formRef.value?.clearValidate()
}

watch(() => props.modelValue, async (v) => {
  if (!v) return
  resetForm()
  await loadOptions()
  presetStations()
})

const submit = async () => {
  const ok = await formRef.value.validate().catch(() => false)
  if (!ok) return
  submitting.value = true
  try {
    // autoAssign=true：提交即由后端派单算法选车，不需要人工先派
    const res = await robotDispatchCreate({...form, autoAssign: true})
    const created = res?.data || {}
    // 回执按落单后的真实状态说：没派到车就是排队，不能一律报「已派车」——
    // 曾经的「已提交并派车」在无空闲车时是假话，用户以为车已经来了
    if (created.status === 2) {
      ElMessage.success(`已派车 ${created.robotName || created.robotNo || ''} · 单号 ${created.orderNo}`)
    } else {
      ElMessage.warning(`已受理 ${created.orderNo || ''}：当前无空闲车，排队中，有车后自动派车`)
    }
    visible.value = false
    emit('saved', created)
  } catch (e) {
    console.error('新建配送任务单失败', e)
    ElMessage.error(e?.response?.data?.message || '提交失败')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
/* 取货点 → 收货点 合成一行，校验仍挂各自字段 */
.route-row {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  width: 100%;
}

.route-row .route-cell {
  flex: 1;
  min-width: 0;
}

.route-row :deep(.el-form-item__content) {
  margin-left: 0;
}

.route-arrow {
  flex: none;
  line-height: 32px;
  color: var(--el-text-color-placeholder);
  font-size: 15px;
}
</style>
