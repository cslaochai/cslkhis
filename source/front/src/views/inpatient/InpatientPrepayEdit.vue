<template>
  <el-dialog
      :model-value="modelValue"
      :title="`收/退预交金${row?.patientName ? ' - ' + row.patientName : ''}`"
      width="480px"
      @update:model-value="(v) => emit('update:modelValue', v)"
      @closed="onDialogClosed"
  >
    <el-descriptions :column="2" border size="small">
      <el-descriptions-item label="住院号">{{ row?.admissionNo || '—' }}</el-descriptions-item>
      <el-descriptions-item label="当前余额">{{ balanceText }}</el-descriptions-item>
    </el-descriptions>

    <el-form v-if="!qr" class="mt-4" label-width="100px">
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
          <!-- 退款不从渠道出码：原路退回由收退流水自动按原收款渠道走，这里只用于正向充值 -->
          <el-option v-if="form.prepayType === 1" :value="8" label="扫码支付"/>
        </el-select>
        <div v-if="form.payMethod === 8" class="mt-1 text-xs text-slate-400">
          出码后由患者用手机扫码付款，到账自动记入住院账户
        </div>
      </el-form-item>
      <el-form-item label="票据号">
        <el-input v-model="form.receiptNo" placeholder="可留空"/>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" placeholder="退款建议写清原因" type="textarea"/>
      </el-form-item>
    </el-form>

    <!-- 出码：医院出码、患者扫。到账靠轮询兜底（渠道回调断了也不会漏账），关闭时关单 -->
    <div v-else class="mt-4 flex flex-col items-center">
      <div class="text-sm text-slate-500">请患者使用手机扫码支付</div>
      <img :src="qr.qrImage" alt="收款二维码" class="my-3 h-56 w-56 border border-slate-200"/>
      <div class="text-lg font-semibold text-slate-800">￥{{ money(qr.amount) }}</div>
      <div class="mt-1 text-sm" :class="remaining > 0 ? 'text-slate-500' : 'text-red-500'">
        {{ remaining > 0 ? `二维码 ${remaining} 秒后失效` : '二维码已失效，请刷新' }}
      </div>
      <div class="mt-3 text-xs text-slate-400">付款成功后本窗口会自动关闭，余额自动刷新</div>
    </div>

    <template #footer>
      <template v-if="!qr">
        <el-button :loading="saving" type="primary" @click="submit">保存</el-button>
        <el-button @click="emit('update:modelValue', false)">取消</el-button>
      </template>
      <template v-else>
        <el-button :loading="refreshing" @click="refreshQr">刷新二维码</el-button>
        <el-button type="primary" @click="cancelQr">取消收款</el-button>
      </template>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, onBeforeUnmount, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {
  closePrepayQr,
  createPrepayQr,
  getPrepayBalance,
  getPrepayQrResult,
  savePrepay,
} from '@/api/inpatientSettlement';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

/** 扫码支付（财付宝收款）在支付方式里的码值，与后端 PaymentMethodEnum.CHAIPAY 一致 */
const PAY_METHOD_QR = 8;
const POLL_INTERVAL_MS = 2000;

const saving = ref(false);
const refreshing = ref(false);
const balance = ref(null);
const form = ref({prepayType: 1, payMethod: 1, amount: undefined, receiptNo: '', remark: ''});

/** 当前挂在收银台上的押金码：null 表示还在填单阶段 */
const qr = ref(null);
const remaining = ref(0);
let pollTimer = null;
let countdownTimer = null;

const money = (v) => Number(v ?? 0).toFixed(2);
const balanceText = computed(() =>
    balance.value === null || balance.value === undefined ? '—' : `${money(balance.value)} 元`);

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

// ---------------------------------------------------------------- 出码与轮询

const stopTimers = () => {
  if (pollTimer) clearInterval(pollTimer);
  if (countdownTimer) clearInterval(countdownTimer);
  pollTimer = null;
  countdownTimer = null;
};

/** 倒计时以服务端 expireTime / serverTime 为准，客户端时钟不准也不会把新码显示成已过期 */
const startCountdown = (vo) => {
  if (countdownTimer) clearInterval(countdownTimer);
  const anchor = vo.serverTime ? new Date(vo.serverTime.replace(/-/g, '/')).getTime() : Date.now();
  const expire = vo.expireTime ? new Date(vo.expireTime.replace(/-/g, '/')).getTime() : 0;
  const startAt = Date.now();
  const tick = () => {
    remaining.value = Math.max(0, Math.round((expire - (anchor + (Date.now() - startAt))) / 1000));
    if (remaining.value <= 0 && countdownTimer) {
      clearInterval(countdownTimer);
      countdownTimer = null;
    }
  };
  tick();
  countdownTimer = setInterval(tick, 1000);
};

const startPolling = () => {
  if (pollTimer) clearInterval(pollTimer);
  pollTimer = setInterval(async () => {
    if (!qr.value?.payNo) return;
    try {
      const res = await getPrepayQrResult(qr.value.payNo);
      const vo = res.data;
      if (!vo) return;
      if (vo.payStatus === 1) {
        // 已到账：钱已入住院账户，关窗并让父页面刷新余额与流水
        stopTimers();
        qr.value = null;
        ElMessage.success('扫码支付成功，预交金已入账');
        emit('update:modelValue', false);
        emit('saved');
      } else if (vo.payStatus === 2) {
        stopTimers();
        remaining.value = 0;
      }
    } catch { /* 轮询失败静默，下一轮再试；不打断收银员等待 */ }
  }, POLL_INTERVAL_MS);
};

const applyQr = (vo) => {
  qr.value = vo;
  startCountdown(vo);
  startPolling();
};

const createQr = async () => {
  const res = await createPrepayQr({
    admissionId: String(props.row.admissionId),
    amount: form.value.amount,
  });
  applyQr(res.data);
};

const refreshQr = async () => {
  refreshing.value = true;
  try {
    await createQr();
  } catch { /* 错误已由全局拦截器提示 */ } finally {
    refreshing.value = false;
  }
};

/** 收银员改成现金/取消：本地关窗之前先把渠道侧的码关掉，否则它还挂在那里能被扫 */
const cancelQr = async () => {
  const payNo = qr.value?.payNo;
  stopTimers();
  qr.value = null;
  if (payNo) {
    try {
      await closePrepayQr(payNo);
    } catch { /* 关单失败只留痕：码到期也会被服务端关掉，不阻塞收银员收现金 */ }
  }
  emit('update:modelValue', false);
};

// ---------------------------------------------------------------- 提交

const submit = async () => {
  if (!form.value.amount || Number(form.value.amount) <= 0) {
    ElMessage.warning('请输入大于 0 的金额（退款也填正数，方向由流水类型决定）');
    return;
  }
  // 扫码只用于正向充值：钱先进渠道，再由渠道回调/轮询入账
  if (form.value.payMethod === PAY_METHOD_QR && form.value.prepayType === 1) {
    saving.value = true;
    try {
      await createQr();
    } catch { /* 错误已由全局拦截器统一提示 */ } finally {
      saving.value = false;
    }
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

// ---------------------------------------------------------------- 生命周期

const onDialogClosed = () => {
  // 弹层被动关闭（点右上角 / Esc）时同样要关单，不然码还活着
  const payNo = qr.value?.payNo;
  stopTimers();
  qr.value = null;
  if (payNo) {
    closePrepayQr(payNo).catch(() => { /* 到期会由服务端关单，不打扰用户 */ });
  }
};

watch(() => props.modelValue, (v) => {
  if (!v) return;
  resetForm();
  qr.value = null;
  remaining.value = 0;
  stopTimers();
  loadBalance();
});

// 切到退款时把扫码方式退回现金：退款不走渠道出码（原路退回按原收款流水自动判渠道）
watch(() => form.value.prepayType, (type) => {
  if (type === 2 && form.value.payMethod === PAY_METHOD_QR) {
    form.value.payMethod = 1;
  }
});

onBeforeUnmount(() => {
  stopTimers();
});
</script>