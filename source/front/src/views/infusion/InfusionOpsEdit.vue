<template>
  <!-- 输液护理操作弹框：判读 / 开始 / 巡视 / 结束 / 取消，按 mode 出对应表单（全部选择项，不再让护士背码值） -->
  <el-dialog v-model="visible" :title="TITLE[mode] || '操作'" width="460px">
    <el-form label-width="100px">
      <template v-if="mode === 'judge'">
        <el-form-item label="判读结果">
          <el-radio-group v-model="form.result" data-testid="ir-judge-result">
            <el-radio :value="1">阴性（可开始输注）</el-radio>
            <el-radio :value="2">阳性（取消输液单）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" data-testid="ir-judge-remark"/>
        </el-form-item>
      </template>

      <template v-else-if="mode === 'start'">
        <el-form-item label="起始滴速">
          <el-input-number v-model="form.dripRate" :max="200" :min="1" data-testid="ir-start-drip"/>
          <span class="unit">滴/分</span>
        </el-form-item>
      </template>

      <template v-else-if="mode === 'round'">
        <el-form-item label="滴速">
          <el-input-number v-model="form.dripRate" :max="200" :min="1" data-testid="ir-round-drip"/>
          <span class="unit">滴/分</span>
        </el-form-item>
        <el-form-item label="余量">
          <el-input-number v-model="form.remainingVolume" :max="5000" :min="0" data-testid="ir-round-volume"/>
          <span class="unit">ml</span>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" data-testid="ir-round-remark"/>
        </el-form-item>
      </template>

      <template v-else-if="mode === 'finish'">
        <el-form-item label="不良反应">
          <el-radio-group v-model="form.adverseFlag" data-testid="ir-finish-adverse">
            <el-radio :value="0">无</el-radio>
            <el-radio :value="1">有</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.adverseFlag === 1" label="不良反应">
          <el-input v-model="form.adverseDesc" :rows="2" data-testid="ir-finish-adverse-desc" type="textarea"/>
        </el-form-item>
      </template>

      <template v-else-if="mode === 'cancel'">
        <el-form-item label="取消原因">
          <el-input v-model="form.cancelReason" :rows="2" data-testid="ir-cancel-reason" type="textarea"/>
        </el-form-item>
      </template>
    </el-form>

    <template #footer>
      <el-button v-perm="'medtech:infusion:edit'" :data-testid="'ir-ops-save-' + mode" type="primary" @click="save">
        确定
      </el-button>
      <el-button :data-testid="'ir-ops-cancel-' + mode" @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {cancelInfusion, finishInfusion, judgeSkinTest, roundInfusion, startInfusion} from '@/api/infusionRoom';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // judge / start / round / finish / cancel
  mode: {type: String, default: 'start'},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const TITLE = {
  judge: '皮试判读',
  start: '开始输注',
  round: '输液巡视',
  finish: '结束输注',
  cancel: '取消输液单',
};

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const form = ref({});
watch(visible, (open) => {
  if (!open) return;
  form.value = {
    result: 1,
    dripRate: props.row?.dripRate || 60,
    remainingVolume: 100,
    remark: '',
    adverseFlag: 0,
    adverseDesc: '',
    cancelReason: '',
  };
});

const save = async () => {
  const row = props.row;
  if (!row) return;
  const f = form.value;
  let res;
  if (props.mode === 'judge') {
    res = await judgeSkinTest({skinTestId: row.skinTestId, result: f.result, remark: f.remark});
    if (res?.code === 200) ElMessage.success(f.result === 1 ? '判读阴性，可开始输注' : '判读阳性，输液单已取消');
  } else if (props.mode === 'start') {
    res = await startInfusion({infusionId: row.id, dripRate: f.dripRate});
    if (res?.code === 200) ElMessage.success('输注已开始');
  } else if (props.mode === 'round') {
    res = await roundInfusion({
      infusionId: row.id,
      dripRate: f.dripRate,
      remainingVolume: f.remainingVolume,
      remark: f.remark,
    });
    if (res?.code === 200) ElMessage.success('巡视已记录');
  } else if (props.mode === 'finish') {
    if (f.adverseFlag === 1 && !(f.adverseDesc || '').trim()) {
      ElMessage.warning('有不良反应时描述必填');
      return;
    }
    res = await finishInfusion({infusionId: row.id, adverseFlag: f.adverseFlag, adverseDesc: f.adverseDesc});
    if (res?.code === 200) {
      const data = res.data || {};
      if (data.chargeStatus === 1) {
        ElMessage.success(`输注已结束，已记静脉输液费 ${data.chargeAmount ?? ''} 元`);
      } else if (data.chargeStatus === 2) {
        ElMessage.warning(`输注已结束，但输液费未记上：${data.chargeFailReason || '请到收费台补记'}`);
      } else {
        ElMessage.success('输注已结束');
      }
    }
  } else if (props.mode === 'cancel') {
    if (!(f.cancelReason || '').trim()) {
      ElMessage.warning('取消原因必填');
      return;
    }
    res = await cancelInfusion({infusionId: row.id, cancelReason: f.cancelReason});
    if (res?.code === 200) ElMessage.success('已取消，座位已释放');
  }
  if (res?.code === 200) {
    visible.value = false;
    emit('saved');
  }
};
</script>

<style scoped>
.unit {
  margin-left: 8px;
  color: var(--el-text-color-secondary);
}
</style>