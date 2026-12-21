<template>
  <el-dialog v-model="visible" :title="dialogTitle" destroy-on-close top="4vh" width="880px">
    <div v-loading="loading" class="invoice-preview">
      <iframe :srcdoc="previewHtml" class="invoice-frame" title="医疗收费票据预览"/>
    </div>
    <template #footer>
      <div class="flex items-center justify-between">
        <span class="text-xs text-slate-500">
          {{ tipText }}
        </span>
        <div class="flex items-center gap-2">
          <el-button @click="visible = false">关闭</el-button>
          <el-button :icon="Printer" :loading="printing" type="primary" @click="handlePrint">
            {{ primaryLabel }}
          </el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * L4 票据：发票票面预览与打印
 *
 * 票面 = 发票头 + 结算账单明细 + 收款流水。以前只有 InvoiceDetail 的元数据表，
 * 「已打印」也只是把 invoice_status 翻成 2，患者拿不到任何可看的票 —— 这里补齐真正的票面。
 * 打印走浏览器（另存为 PDF 即导出），打印后未登记的发票才回写「已打印」。
 */
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {Printer} from '@element-plus/icons-vue';
import {getInvoiceDetail, printInvoice} from '@/api/invoice';
import {getBillDetailById} from '@/api/settlementBill';
import {getHospitalConfig} from '@/api/system';
import {DICT_TYPE, loadDictDataMap} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {buildInvoiceBody, INVOICE_CSS, printInvoicePaper} from '@/lib/invoicePrint';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  /** 发票 id */
  id: {type: [String, Number], default: null},
  /** 列表当前行（详情未回前的兜底展示） */
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'printed']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const loading = ref(false);
const printing = ref(false);
const invoice = ref(null);
const bill = ref(null);

// 医院名称与支付方式字典整个会话不变，模块级缓存，不随每次开票请求
let hospitalCache = null;
let payDictCache = null;

const dialogTitle = computed(() => `医疗收费票据 ${invoice.value?.invoiceNo || ''}`);

const primaryLabel = computed(() =>
    Number(invoice.value?.invoiceStatus) === 1 ? '打印并登记' : '打印副本');

const tipText = computed(() => {
  const s = Number(invoice.value?.invoiceStatus);
  if (s === 3) return '该发票已作废，票面仅作留存查看，不可再用于收费。';
  if (s === 2) return `已打印于 ${invoice.value?.printTime || '—'}，此处可再次打印或另存 PDF。`;
  return '打印后票据状态将登记为「已打印」，浏览器打印框里选「另存为 PDF」即可导出。';
});

const bodyHtml = computed(() => buildInvoiceBody({
  invoice: invoice.value,
  bill: bill.value,
  hospitalName: hospitalCache || '',
  payMethodLabel: (code) => dictLabelText(payDictCache || [], code),
}));

const previewHtml = computed(() => `<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8">
  <style>${INVOICE_CSS}</style></head><body>${bodyHtml.value}</body></html>`);

async function loadHospitalAndDict() {
  if (hospitalCache === null) {
    try {
      const res = await getHospitalConfig();
      hospitalCache = res.data?.hospitalName || '';
    } catch (e) {
      hospitalCache = '';
      console.error('加载医院配置失败', e);
    }
  }
  if (!payDictCache) {
    const map = await loadDictDataMap(DICT_TYPE.PAY_METHOD);
    payDictCache = map[DICT_TYPE.PAY_METHOD] || [];
  }
}

async function load() {
  loading.value = true;
  invoice.value = props.row || null;
  bill.value = null;
  await loadHospitalAndDict();
  try {
    if (props.id) {
      const res = await getInvoiceDetail(props.id);
      if (res.data) invoice.value = res.data;
    }
    const billId = invoice.value?.billId || props.row?.billId;
    if (billId) {
      const res = await getBillDetailById(billId);
      bill.value = res.data || null;
    }
  } catch (e) {
    ElMessage.warning(e?.message || '票据明细加载失败，票面仅显示合计金额');
  } finally {
    loading.value = false;
  }
}

async function handlePrint() {
  if (!invoice.value) return;
  printing.value = true;
  try {
    const opened = printInvoicePaper(bodyHtml.value, invoice.value.invoiceNo);
    if (!opened) {
      ElMessage.warning('浏览器拦截了打印窗口，请允许本站弹窗后重试');
      return;
    }
    if (Number(invoice.value.invoiceStatus) === 1) {
      await printInvoice(invoice.value.id);
      invoice.value = {...invoice.value, invoiceStatus: 2, printTime: new Date().toISOString().slice(0, 19).replace('T', ' ')};
      emit('printed');
      ElMessage.success('已打印，票据状态登记为「已打印」');
    }
  } catch (e) {
    console.error('打印发票失败', e);
  } finally {
    printing.value = false;
  }
}

watch(() => props.modelValue, (v) => {
  if (v) {
    invoice.value = props.row || null;
    bill.value = null;
    load();
  }
});
</script>

<style scoped>
.invoice-preview {
  min-height: 320px;
}

.invoice-frame {
  width: 100%;
  height: 66vh;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
}
</style>
