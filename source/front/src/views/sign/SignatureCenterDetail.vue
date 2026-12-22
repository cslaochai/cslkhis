<template>
  <!-- ---------------- 签名详情弹框（纯只读证据展示；验签/作废动作在列表操作列发起） ---------------- -->
  <el-dialog v-model="visible" width="900px" top="6vh" title="签名详情与验签">
    <div v-loading="detailLoading">
      <template v-if="detail">
        <div class="flex flex-wrap items-center gap-4 text-sm">
          <span>签名编号：<b>{{ detail.signNo }}</b></span>
          <span>对象：<b>{{ detail.bizTypeText }}</b> · {{ detail.bizNo || '' }}</span>
          <span>患者：<b>{{ detail.patientName || '' }}</b></span>
          <span>场景：<b>{{ detail.signSceneText }}</b>（第 {{ detail.chainNo }} 次）</span>
        </div>

        <div class="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div class="rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs leading-6">
            <p class="font-medium text-slate-900">签名人</p>
            <p>姓名：{{ text(detail.signerName) }}<span v-if="detail.signerTitleText || detail.signerTitle"> · {{ detail.signerTitleText || detail.signerTitle }}</span>
            </p>
            <p>科室：{{ text(detail.signerDeptName) }}</p>
            <p>证书：{{ text(detail.certNo) }}</p>
            <p>算法：{{ text(detail.signAlgo) }} / {{ text(detail.digestAlgo) }}</p>
          </div>
          <div class="rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs leading-6">
            <p class="font-medium text-slate-900">签名时间与来源</p>
            <p data-testid="p5-sign-detail-signedtime">{{ text(detail.signedTime) }}</p>
            <p>
              来源：
              <el-tag :type="timeSourceTag(detail.timeSource)" data-testid="p5-sign-detail-timesource" size="small">
                {{ detail.timeSourceText }}
              </el-tag>
            </p>
            <p class="text-amber-700">{{ text(detail.timeSourceNote) }}</p>
          </div>
        </div>

        <div class="mt-3 rounded-lg border border-slate-200 bg-white p-3 text-xs leading-6">
          <p class="font-medium text-slate-900">内容摘要（SHA-256）</p>
          <p class="break-all font-mono text-slate-700" data-testid="p5-sign-detail-digest">
            {{ text(detail.contentDigest) }}</p>
          <p class="mt-1 text-slate-500">留存快照：{{ detail.hasSnapshot ? '是（可独立复算，不依赖业务表）' : '否' }}</p>
        </div>

        <!-- 验签结果：两个断言分开展示，绝不合成一个"通过/不通过"；结果由列表操作列发起验签后传入 -->
        <div v-if="verifyResult" class="mt-4 rounded-lg border border-slate-200 bg-white p-4"
             data-testid="p5-sign-verify-result">
          <div class="flex flex-wrap items-center gap-2 text-xs">
            <el-tag :type="conclusionTag(verifyResult.conclusionLevel)" data-testid="p5-sign-verify-conclusion"
                    size="small">
              {{ verifyResult.conclusion }}
            </el-tag>
            <span class="text-slate-500">核查时刻 {{ text(verifyResult.checkedAt) }}</span>
          </div>
          <div class="grid grid-cols-1 gap-2 sm:grid-cols-2">
            <div
                :class="verifyResult.signatureValid ? 'border-emerald-200 bg-emerald-50' : 'border-red-200 bg-red-50'"
                class="rounded border px-3 py-2 text-xs">
              <p :class="verifyResult.signatureValid ? 'text-emerald-700' : 'text-red-700'"
                 :data-testid="'p5-sign-verify-sigvalid'"
                 class="font-medium">
                ① 签名值校验：{{ verifyResult.signatureValid ? '通过' : '不通过' }}
              </p>
              <p class="mt-1 text-slate-600">用证书公钥验签名值。不通过 = 这份<b>证据本身</b>被换过，性质最严重。</p>
            </div>
            <div
                :class="verifyResult.contentMatched ? 'border-emerald-200 bg-emerald-50' : 'border-amber-200 bg-amber-50'"
                class="rounded border px-3 py-2 text-xs">
              <p :class="verifyResult.contentMatched ? 'text-emerald-700' : 'text-amber-700'"
                 :data-testid="'p5-sign-verify-contentmatched'"
                 class="font-medium">
                ② 内容比对：{{ verifyResult.contentMatched ? '一致' : '已变更' }}
              </p>
              <p class="mt-1 text-slate-600">重算当前内容摘要并与签名时摘要比对。不一致 =
                签名之后这份<b>病历被改过</b>。</p>
            </div>
          </div>
          <div class="rounded border border-slate-200 bg-slate-50 px-3 py-2 text-xs leading-6">
            <p>签名时摘要：<span class="break-all font-mono">{{ text(verifyResult.digestAtSign) }}</span></p>
            <p>当前重算：<span class="break-all font-mono"
                              data-testid="p5-sign-verify-digestnow">{{ text(verifyResult.digestNow) }}</span></p>
          </div>
        </div>

        <!-- 被签内容快照 -->
        <div class="mt-4 rounded-lg border border-slate-200 bg-white p-3">
          <p class="text-xs font-medium text-slate-900">被签内容快照（签名当时的原始内容）</p>
          <pre
              class="mt-2 max-h-72 overflow-auto whitespace-pre-wrap rounded bg-slate-50 p-3 text-xs leading-6 text-slate-700"
              data-testid="p5-sign-detail-snapshot">{{
              detail.hasSnapshot ? detail.contentSnapshot : '本条签名未留存内容快照'
            }}</pre>
        </div>

        <div class="mt-4 flex justify-end">
          <el-button :loading="exporting" size="small" type="primary" plain
                     data-testid="p5-sign-detail-export" @click="doExport">
            导出证据包
          </el-button>
        </div>

        <div v-if="!readonly && detail.actionHint"
             class="mt-4 rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs text-slate-500">
          {{ detail.actionHint }}
        </div>
        <div v-if="detail.invalidTime"
             class="mt-3 rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs leading-6 text-slate-600">
          <p>作废人：{{ text(detail.invalidByName) }} · {{ text(detail.invalidTime) }}</p>
          <p>作废理由：{{ text(detail.invalidReason) }}</p>
        </div>
      </template>
    </div>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {downloadEvidencePackage, getSignatureDetail} from '@/api/signature';
import {text, timeSourceTag} from '@/lib/sign';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 当前查看的签名记录 id，弹框打开时按 id 自取详情
  id: {type: [String, Number], default: null},
  // 只读模式（日志审计等纯查看入口）：不出现动作提示
  readonly: {type: Boolean, default: false},
  // 外部传入的本次验签结果（操作列发起验签后回传展示）；无则不渲染结果区
  verifyResult: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const detailLoading = ref(false);
const detail = ref(null);
const exporting = ref(false);

// 导出证据包 ZIP：清单 + 快照 + 签名值 + 公钥/证书/链 + 本次核验报告，供第三方离线复算
const doExport = async () => {
  if (!detail.value) return;
  exporting.value = true;
  try {
    await downloadEvidencePackage(detail.value.id);
    ElMessage.success('证据包已导出');
  } catch (e) {
    console.error('导出证据包失败', e);
    ElMessage.error(e?.message || '导出证据包失败');
  } finally {
    exporting.value = false;
  }
};

// 结论级别：1-通过 2-警告 3-失败
const conclusionTag = (l) => (l === 1 ? 'success' : l === 2 ? 'warning' : 'danger');

watch(visible, async (open) => {
  if (!open || !props.id) return;
  detail.value = null;
  detailLoading.value = true;
  try {
    const res = await getSignatureDetail(props.id);
    detail.value = res.data;
  } catch (e) {
    console.error('取签名详情失败', e);
  } finally {
    detailLoading.value = false;
  }
});
</script>
