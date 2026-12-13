<template>
  <!-- ---------------- 证书详情 ---------------- -->
  <el-dialog v-model="visible" title="证书信息" top="5vh" width="760px">
    <template v-if="certDetail">
      <div class="text-sm">
        <p>证书编号：<b>{{ certDetail.certNo }}</b></p>
        <p class="mt-1">持有人：<b>{{ certDetail.empName }}</b>（{{ text(certDetail.deptName) }}）</p>
        <p>员工编号：<span class="font-mono" data-testid="p5-sign-cert-detail-empcode">{{
            text(certDetail.empCode)
          }}</span></p>
      </div>
      <div class="mt-3 rounded-lg border border-slate-200 bg-white p-3 text-xs leading-6">
        <p>算法组合：{{ certDetail.keyAlgo }} / {{ certDetail.digestAlgo }} / {{ certDetail.signAlgo }}</p>
        <p>申请主体 DN：<span class="font-mono">{{ text(certDetail.caSubjectDn) }}</span></p>
        <p>CA 签发：<span v-if="certDetail.caSerial" class="font-mono">序列号 {{ certDetail.caSerial }}</span>
          <span v-else>{{ certDetail.caApplyNo ? '待 CA 签发' : '未回填（待线下送 CA 签发）' }}</span></p>
        <p v-if="certDetail.caApplyNo">CA 申请单：<el-button class="!p-0 font-mono" link size="small" type="primary"
                                                          @click="emit('progress', certDetail.id)">
          {{ certDetail.caApplyNo }}</el-button> · {{ text(certDetail.caApplyStatusText) }}</p>
        <p v-if="certDetail.caLastMessage" class="text-slate-600">CA 说明：{{ certDetail.caLastMessage }}</p>
        <p>状态：{{ certDetail.certStatusText }}<span v-if="certDetail.expired"
                                                     class="text-red-600"> · 已过有效期</span></p>
        <p v-if="certDetail.validityEstimated">有效期：<span
            class="text-slate-500">待 CA 签发，以 CA 实际签发证书为准</span>
          <span class="text-slate-400">（申请预期 {{ text(certDetail.validFrom) }} ~ {{
              text(certDetail.validTo)
            }}）</span></p>
        <p v-else>有效期：{{ text(certDetail.validFrom) }} ~ {{ text(certDetail.validTo) }} </p>
        <p>累计签名：{{ num(certDetail.signCount) }} 次 · 最近使用 {{ text(certDetail.lastUsedTime) }}</p>
        <p>公钥指纹：<span class="font-mono" data-testid="p5-sign-cert-detail-fp">{{
            text(certDetail.keyFingerprint)
          }}</span></p>
        <template v-if="certDetail.revokeTime">
          <p class="text-red-700">吊销：{{ text(certDetail.revokeTime) }} · {{ text(certDetail.revokeByName) }}</p>
          <p class="text-red-700">理由：{{ text(certDetail.revokeReason) }}</p>
        </template>
      </div>
      <div class="mt-3 rounded-lg border border-slate-200 bg-white p-3">
        <div class="flex items-center justify-between">
          <p class="text-xs font-medium text-slate-900">公钥（PEM）</p>
          <el-button v-if="certDetail.publicKey" data-testid="p5-sign-cert-copy-apply" link size="small"
                     type="primary" @click="copyApplyMaterial">复制公钥
          </el-button>
        </div>
        <pre
            class="mt-2 max-h-64 overflow-auto whitespace-pre-wrap rounded bg-slate-50 p-3 font-mono text-xs leading-5 text-slate-700"
            data-testid="p5-sign-cert-publickey">{{
            text(certDetail.publicKey)
          }}</pre>
        </div>
      <div v-if="certDetail.certPem" class="mt-3 rounded-lg border border-slate-200 bg-white p-3">
        <div class="flex items-center justify-between">
          <p class="text-xs font-medium text-slate-900">证书（PEM）</p>
          <el-button link size="small" type="primary" @click="copyCertPem">复制证书</el-button>
        </div>
        <pre
            class="mt-2 max-h-64 overflow-auto whitespace-pre-wrap rounded bg-slate-50 p-3 font-mono text-xs leading-5 text-slate-700"
            data-testid="p5-sign-cert-certpem">{{ certDetail.certPem }}</pre>
        <p class="mt-2 text-xs text-slate-500">CA 签发回填的证书本体（含签发链）；本区块仅展示证书，不含私钥。</p>
      </div>

      <div class="mt-4 flex justify-end">
        <el-button :loading="exporting" size="small" type="primary" plain
                   data-testid="p5-sign-cert-trust-export" @click="doExport">
          导出证书信任包
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {downloadCertTrustPackage, getSignCertDetail} from '@/api/signature';
import {num, text} from '@/lib/sign';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 当前查看的证书 id，弹框打开时按 id 自取详情
  id: {type: [String, Number], default: null},
});
const emit = defineEmits(['update:modelValue', 'saved', 'progress']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const certDetail = ref(null);
const exporting = ref(false);

// 导出证书信任包 ZIP：证书/链/公钥/签发记录/状态/链校验报告/缺口说明，供第三方离线复算
const doExport = async () => {
  if (!certDetail.value) return;
  exporting.value = true;
  try {
    await downloadCertTrustPackage(certDetail.value.id);
    ElMessage.success('证书信任包已导出');
  } catch (e) {
    console.error('导出证书信任包失败', e);
    ElMessage.error(e?.message || '导出证书信任包失败');
  } finally {
    exporting.value = false;
  }
};

watch(visible, async (open) => {
  if (!open || !props.id) return;
  certDetail.value = null;
  try {
    const res = await getSignCertDetail(props.id);
    certDetail.value = res.data;
  } catch (e) {
    console.error('加载签名证书详情失败', e);
  }
});

// 一键复制公钥 PEM：拿去 CA 平台「证书申请」粘贴提交（私钥不出 HIS）
const copyApplyMaterial = async () => {
  const material = certDetail.value.publicKey || '';
  try {
    await navigator.clipboard.writeText(material);
    ElMessage.success('已复制公钥，可到 CA 平台证书申请页粘贴提交');
  } catch (e) {
    ElMessage.warning('复制失败，请手动选中上方文本复制');
  }
};

// 一键复制 CA 回填的证书 PEM（证书本体，不含私钥）
const copyCertPem = async () => {
  const material = certDetail.value.certPem || '';
  try {
    await navigator.clipboard.writeText(material);
    ElMessage.success('已复制证书 PEM');
  } catch (e) {
    ElMessage.warning('复制失败，请手动选中上方文本复制');
  }
};
</script>
