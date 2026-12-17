<template>
  <!-- 签到接单：护士按医生已缴费的处方接一瓶，患者与药品由后端按处方带出，这里只选座位 -->
  <el-dialog v-model="visible" title="签到接单" width="720px">
    <el-descriptions v-if="bottle" :column="3" border size="small">
      <el-descriptions-item label="患者">{{ bottle.patientName }}</el-descriptions-item>
      <el-descriptions-item label="性别/年龄">
        {{ bottle.gender === 1 ? '男' : bottle.gender === 2 ? '女' : '未知' }} /
        {{ bottle.age ?? '—' }}
      </el-descriptions-item>
      <el-descriptions-item label="患者号">{{ bottle.patientNo || '—' }}</el-descriptions-item>
      <el-descriptions-item label="处方号">{{ bottle.prescriptionNo }}</el-descriptions-item>
      <el-descriptions-item label="组合组">第 {{ (bottle.comboGroup ?? 0) + 1 }} 组</el-descriptions-item>
      <el-descriptions-item label="开单科室">{{ bottle.deptName || '—' }}</el-descriptions-item>
      <el-descriptions-item label="开单医师">{{ bottle.doctorName || '—' }}</el-descriptions-item>
      <el-descriptions-item label="缴费时间">{{ bottle.payTime || '—' }}</el-descriptions-item>
      <el-descriptions-item label="皮试">
        <el-tag v-if="bottle.needSkinTest === 1" type="warning">需皮试</el-tag>
        <span v-else>不需要</span>
      </el-descriptions-item>
    </el-descriptions>

    <el-table :data="bottle?.drugs || []" class="drug-table" data-testid="ir-sign-drugs" size="small">
      <el-table-column label="药品" min-width="180" prop="drugName"/>
      <el-table-column label="规格" prop="specification" width="120"/>
      <el-table-column label="单次剂量" prop="singleDosage" width="110"/>
      <el-table-column label="数量" width="100">
        <template #default="{ row }">{{ row.quantity ?? '' }}{{ row.unit || '' }}</template>
      </el-table-column>
      <el-table-column label="途径" prop="route" width="110"/>
    </el-table>

    <el-form class="mt-3" label-width="90px">
      <el-form-item label="座位">
        <el-select v-model="form.seatId" clearable data-testid="ir-sign-seat" filterable placeholder="可不选（先签到后等座）"
                   style="width:260px">
          <el-option v-for="s in freeSeats" :key="s.id" :label="`${s.seatNo}（${s.area}）`" :value="s.id"/>
        </el-select>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" data-testid="ir-sign-remark"/>
      </el-form-item>
    </el-form>

    <div class="tip">
      {{ bottle?.needSkinTest === 1
          ? '签到后先进「待皮试」，皮试判读阴性才能开始输注。'
          : '签到后进「待输注」，核对药品与患者身份后开始输注。' }}
    </div>

    <template #footer>
      <el-button v-perm="'medtech:infusion:edit'" data-testid="ir-sign-save" type="primary" @click="save">
        确认签到
      </el-button>
      <el-button data-testid="ir-sign-cancel" @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {signInInfusion} from '@/api/infusionRoom';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 待接单行（含处方、患者、药品明细）
  bottle: {type: Object, default: null},
  // 全部座位（组件内只取空闲的）
  seats: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});
const freeSeats = computed(() => (props.seats || []).filter((s) => s.seatStatus === 1));

const form = ref({seatId: null, remark: ''});
watch(visible, (open) => {
  if (open) form.value = {seatId: null, remark: ''};
});

const save = async () => {
  if (!props.bottle) return;
  const res = await signInInfusion({
    prescriptionId: props.bottle.prescriptionId,
    comboGroup: props.bottle.comboGroup ?? 0,
    seatId: form.value.seatId || null,
    remark: form.value.remark,
  });
  if (res?.code === 200) {
    ElMessage.success(props.bottle.needSkinTest === 1 ? '已签到，请打皮试' : '已签到，等待输注');
    visible.value = false;
    emit('saved');
  }
};
</script>

<style scoped>
.drug-table {
  margin-top: 12px;
}

.tip {
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>