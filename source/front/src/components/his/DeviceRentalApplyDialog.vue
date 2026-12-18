<template>
  <el-dialog v-model="visible" append-to-body destroy-on-close title="申请借用设备" top="8vh" width="720px">
    <!-- 患者条：住院站从医嘱/执行行带入，只读；不填 = 科室公用（设备科代提场景不用本组件） -->
    <div class="mb-3 rounded border border-slate-200 bg-slate-50 px-3 py-2 text-[13px]">
      <template v-if="preset.admissionId">
        <span class="font-medium text-slate-800">{{ preset.patientName || '' }}</span>
        <span class="ml-2 text-gray-500">{{ preset.bedNo ? preset.bedNo + ' 床' : '' }} · {{ preset.wardName || '' }}</span>
      </template>
      <span v-else class="text-gray-500">科室公用（不绑患者）</span>
      <span v-if="preset.purpose" class="ml-2 text-gray-400">· {{ preset.purpose }}</span>
    </div>

    <el-form label-width="96px" label-position="right">
      <!-- 设备清单：一行 = 一台。同一设备要两台就添加两次（后端 items 一行一台） -->
      <el-form-item label="借用设备" required>
        <div class="w-full space-y-2">
          <div class="flex items-center gap-2">
            <el-select v-model="pick.equipmentId" :fit-input-width="false" :loading="catalogLoading"
                       class="!flex-1" filterable placeholder="按名称/编码/型号搜共享池设备" @change="onPickChange">
              <el-option v-for="e in catalog" :key="e.id" :disabled="!e.availableCount" :label="`${e.equipmentName} · 可借 ${e.availableCount}/${e.totalCount}`"
                         :value="String(e.id)"/>
            </el-select>
            <el-input-number v-model="pick.qty" :max="pickMax" :min="1" controls-position="right" style="width: 96px"/>
            <el-button :disabled="!pick.equipmentId" :icon="Plus" @click="addLine">添加</el-button>
          </div>
          <el-table v-if="lines.length" :data="lines" border size="small">
            <el-table-column label="设备" min-width="230">
              <template #default="{ row }">
                <span class="text-[13px]">{{ row.equipmentName }}</span>
                <span class="ml-1 text-[12px] text-gray-400">{{ row.equipmentCode }}</span>
              </template>
            </el-table-column>
            <el-table-column label="数量" width="72" align="center">
              <template #default="{ row }">{{ row.qty }}</template>
            </el-table-column>
            <el-table-column label="可借" width="90" align="center">
              <template #default="{ row }">
                <span :class="row.availableCount ? 'text-[#0E9488]' : 'text-red-600'">{{ row.availableCount }}</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="64" align="center">
              <template #default="{ $index }">
                <el-button :icon="Delete" link type="danger" @click="lines.splice($index, 1)"/>
              </template>
            </el-table-column>
          </el-table>
          <p v-else class="text-[12px] text-gray-400">还没选设备。共享池里没有想要的型号，先在「设备管理」把该设备勾成共享。</p>
        </div>
      </el-form-item>

      <el-form-item label="借用原因" required>
        <el-input v-model="form.purpose" :rows="2" maxlength="200" placeholder="例：遵医嘱 0.9%氯化钠 100ml 静滴，需控速，申请床旁输液泵" show-word-limit type="textarea"/>
      </el-form-item>

      <el-form-item label="紧急程度" required>
        <el-radio-group v-model="form.urgency">
          <el-radio :value="1">普通</el-radio>
          <el-radio :value="2">紧急</el-radio>
          <el-radio :value="3">加急（抢救/首剂）</el-radio>
        </el-radio-group>
      </el-form-item>

      <el-form-item label="预计归还">
        <el-date-picker v-model="form.expectReturnTime" placeholder="选填，批准后按此排班回收" style="width: 100%"
                         type="datetime" value-format="YYYY-MM-DD HH:mm:ss"/>
      </el-form-item>

      <el-form-item label="送达地点">
        <el-input v-model="form.deliveryPlace" maxlength="64" placeholder="例：呼吸内科 12 床"/>
      </el-form-item>

      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" maxlength="200" placeholder="选填：患者体重/泵速范围等设备科需要知道的条件" type="textarea"/>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button :loading="submitting" type="primary" @click="submit">提交申请</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 临床侧「申请借用设备」弹框。
 *
 * 入口在住院护士执行站（医嘱执行队列 / 输液执行闭环），按**患者 + 医嘱**发起：
 * 医生开了需要控速的药（泵入、静滴限速），护士执行时申请床旁输液泵，设备科审批后发放并绑定患者。
 * 设备科不从这里提申请（没有 apply 权限，后端 DeviceRentalCreateDTO 记的是申请人岗位）。
 *
 * 提交走 POST /iot/deviceRental/create：进入 DEVICE_RENTAL 审批流，设备科在统一待办处理。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {Delete, Plus} from '@element-plus/icons-vue';
import {deviceRentalCatalog, deviceRentalCreate} from '@/api/deviceRental';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  /** 由医嘱行带入：admissionId/patientName/bedNo/wardName/purpose/equipmentKeyword */
  preset: {type: Object, default: () => ({})},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const catalog = ref([]);
const catalogLoading = ref(false);
const submitting = ref(false);
const lines = ref([]);
const pick = reactive({equipmentId: '', qty: 1});
const form = reactive({
  purpose: '',
  urgency: 1,
  expectReturnTime: '',
  deliveryPlace: '',
  remark: '',
});

/** 单个设备本次最多申请几台：可借数 − 已加入清单里同设备的台数 */
const pickMax = computed(() => {
  const e = catalog.value.find(x => String(x.id) === pick.equipmentId);
  if (!e) return 1;
  const used = lines.value.filter(l => l.equipmentId === pick.equipmentId).reduce((n, l) => n + l.qty, 0);
  return Math.max(1, (e.availableCount || 0) - used);
});

const loadCatalog = async () => {
  catalogLoading.value = true;
  try {
    const res = await deviceRentalCatalog('');
    const kw = (props.preset.equipmentKeyword || '').trim();
    const rows = res.data || [];
    // 关键词命中的排前面（从输液医嘱进来默认就是「输液泵」），其余仍可选
    catalog.value = kw
        ? [...rows.filter(e => (e.equipmentName || '').includes(kw) || (e.equipmentCode || '').includes(kw)),
          ...rows.filter(e => !((e.equipmentName || '').includes(kw) || (e.equipmentCode || '').includes(kw)))]
        : rows;
  } catch (e) {
    console.error('加载共享设备目录失败', e);
    catalog.value = [];
    ElMessage.error(e?.response?.data?.message || '共享设备目录加载失败');
  } finally {
    catalogLoading.value = false;
  }
};

const onPickChange = () => {
  pick.qty = 1;
};

const addLine = () => {
  const e = catalog.value.find(x => String(x.id) === pick.equipmentId);
  if (!e) return;
  if (!e.availableCount) {
    ElMessage.warning(`「${e.equipmentName}」当前没有可借设备`);
    return;
  }
  const used = lines.value.filter(l => l.equipmentId === pick.equipmentId).reduce((n, l) => n + l.qty, 0);
  if (used + pick.qty > e.availableCount) {
    ElMessage.warning(`「${e.equipmentName}」可借 ${e.availableCount} 台，已选 ${used} 台`);
    return;
  }
  lines.value.push({
    equipmentId: pick.equipmentId,
    equipmentName: e.equipmentName,
    equipmentCode: e.equipmentCode,
    availableCount: e.availableCount,
    qty: pick.qty,
  });
  pick.equipmentId = '';
  pick.qty = 1;
};

const reset = () => {
  lines.value = [];
  pick.equipmentId = '';
  pick.qty = 1;
  form.purpose = props.preset.purpose || '';
  form.urgency = props.preset.urgency || 1;
  form.expectReturnTime = '';
  form.deliveryPlace = props.preset.bedNo ? `${props.preset.wardName || ''} ${props.preset.bedNo} 床`.trim() : '';
  form.remark = '';
};

watch(() => props.modelValue, (v) => {
  if (v) {
    reset();
    loadCatalog();
  }
});

const submit = async () => {
  if (!lines.value.length) {
    ElMessage.warning('至少添加一台设备');
    return;
  }
  if (!form.purpose.trim()) {
    ElMessage.warning('借用原因必填（设备科按原因判断要不要批）');
    return;
  }
  const items = [];
  for (const line of lines.value) {
    for (let i = 0; i < line.qty; i++) items.push({equipmentId: line.equipmentId});
  }
  submitting.value = true;
  try {
    const res = await deviceRentalCreate({
      admissionId: props.preset.admissionId ? String(props.preset.admissionId) : undefined,
      patientName: props.preset.patientName || undefined,
      bedNo: props.preset.bedNo || undefined,
      wardName: props.preset.wardName || undefined,
      purpose: form.purpose.trim(),
      urgency: form.urgency,
      expectReturnTime: form.expectReturnTime || undefined,
      deliveryPlace: form.deliveryPlace || undefined,
      remark: form.remark || undefined,
      items,
    });
    ElMessage.success(`申请已提交${res.data ? '：' + String(res.data) : ''}，设备科审批后发放`);
    visible.value = false;
    emit('saved', res.data);
  } catch (e) {
    console.error('提交设备借用申请失败', e);
    ElMessage.error(e?.response?.data?.message || e?.message || '提交失败');
  } finally {
    submitting.value = false;
  }
};
</script>
