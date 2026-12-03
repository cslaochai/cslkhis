<template>
  <el-dialog
      :model-value="modelValue"
      :title="`收/退预交金${row?.patientName ? ' - ' + row.patientName : ''}`"
      width="480px"
      @update:model-value="(v) => emit('update:modelValue', v)"
  >
    <el-descriptions :column="2" border size="small">
      <el-descriptions-item label="住院号">{{ row?.admissionNo || '—' }}</el-descriptions-item>
      <el-descriptions-item label="当前余额">{{ balanceText }}</el-descriptions-item>
    </el-descriptions>

    <el-form class="mt-4" label-width="100px">
      <el-form-item label="流水类型" required>
        <el-select v-model="form.prepayType" class="!w-full">
          <el-option :value="1" label="充值"/>
          <el-option :value="2" label="退款"/>
        </el-select>
      </el-form-item>
      <el-form-item label="金额" required>
        <el-input-number v-model="form.amount" :min="0" :precision="2" :step="100" class="!w-full"
                         controls-position="right"/>
        <div class="mt-1 text-xs text-slate-400">退款也填正数（方向由流水类型决定），不能超过当前余额</div>
      </el-form-item>
      <el-form-item label="支付方式">
        <el-select v-model="form.payMethod" class="!w-full">
          <!-- 4-医保个账 / 5-院内余额 由服务端拒绝：统筹不是支付方式，余额抵扣只由出院结算动 -->
          <el-option :value="1" label="现金"/>
          <el-option :value="2" label="微信"/>
          <el-option :value="3" label="支付宝"/>
          <el-option :value="6" label="银行卡"/>
          <el-option :value="7" label="转账"/>
        </el-select>
      </el-form-item>
      <el-form-item label="票据号">
        <el-input v-model="form.receiptNo" placeholder="可留空"/>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" placeholder="退款建议写清原因" type="textarea"/>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button :loading="saving" type="primary" @click="submit">保存</el-button>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getPrepayBalance, savePrepay} from '@/api/inpatientSettlement';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const saving = ref(false);
const balance = ref(null);
const form = ref({prepayType: 1, payMethod: 1, amount: undefined, receiptNo: '', remark: ''});

const balanceText = computed(() =>
    balance.value === null || balance.value === undefined ? '—' : `${Number(balance.value).toFixed(2)} 元`);

const resetForm = () => {
  form.value = {prepayType: 1, payMethod: 1, amount: undefined, receiptNo: '', remark: ''};
};

const loadBalance = async () => {
  balance.value = null;
  if (!props.row?.admissionId) return;
  try {
    const res = await getPrepayBalance(String(props.row.admissionId));
    balance.value = res.data?.balance ?? res.data ?? null;
  } catch { /* 余额读取失败不阻塞收款，错误已由全局拦截器提示 */ }
};

watch(() => props.modelValue, (v) => {
  if (!v) return;
  resetForm();
  loadBalance();
});

const submit = async () => {
  if (!form.value.amount || Number(form.value.amount) <= 0) {
    ElMessage.warning('请输入大于 0 的金额（退款也填正数，方向由流水类型决定）');
    return;
  }
  saving.value = true;
  try {
    // 退款按 FIFO 可能摊成多笔流水（微信收的退回微信、现金收的退现金），返回数组
    const res = await savePrepay({...form.value, admissionId: String(props.row.admissionId)});
    const rows = res.data || [];
    ElMessage.success(rows.length > 1 ? `已登记 ${rows.length} 笔流水` : '预交金已登记');
    emit('update:modelValue', false);
    emit('saved');
  } catch { /* 错误已由全局拦截器统一提示 */ } finally {
    saving.value = false;
  }
};
</script>
