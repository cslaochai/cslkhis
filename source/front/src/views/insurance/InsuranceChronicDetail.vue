<template>
  <el-dialog
      :model-value="modelValue"
      title="慢特病申请详情"
      width="860px"
      data-testid="chronic-detail-dialog"
      @update:model-value="v => emit('update:modelValue', v)"
  >
    <div v-loading="loading" class="space-y-4">
      <section>
        <div class="mb-2 text-sm font-semibold text-slate-700">申请信息</div>
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="申请单号">{{ detail.regNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusTagType(detail.displayStatus)" size="small">{{ statusText(detail) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="来源">{{ detail.sourceText || '—' }}</el-descriptions-item>
          <el-descriptions-item label="申请人">{{ detail.applicantName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="申请科室">{{ detail.applyDeptName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ detail.submitTime || '—' }}</el-descriptions-item>
        </el-descriptions>
      </section>

      <section>
        <div class="mb-2 text-sm font-semibold text-slate-700">患者与病种</div>
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="患者姓名">{{ detail.patientName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="患者编号">{{ detail.patientNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="医保卡号">{{ detail.medicalInsuranceNoMasked || '—' }}</el-descriptions-item>
          <el-descriptions-item label="病种名称">{{ detail.diseaseName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="病种编码">{{ detail.diseaseCode || '—' }}</el-descriptions-item>
          <el-descriptions-item label="病种类别">
            {{ dictText(DICT_TYPE.CHRONIC_DISEASE_TYPE, detail.diseaseType) || '—' }}
          </el-descriptions-item>
        </el-descriptions>
      </section>

      <section>
        <div class="mb-2 text-sm font-semibold text-slate-700">诊断信息</div>
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="诊断科室">{{ detail.certifyDeptName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="诊断医师">{{ detail.certifyDoctorName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="诊断日期">{{ detail.certifyDate || '—' }}</el-descriptions-item>
          <el-descriptions-item label="诊断依据" :span="3">
            <div class="whitespace-pre-wrap break-words">{{ detail.certifyBasis || '—' }}</div>
          </el-descriptions-item>
        </el-descriptions>
      </section>

      <section>
        <div class="mb-2 text-sm font-semibold text-slate-700">医保经办</div>
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="经办机构">{{ detail.registerDeptName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="经办人">{{ detail.registerEmpName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="备案日期">{{ detail.registerDate || '—' }}</el-descriptions-item>
          <el-descriptions-item label="待遇有效期" :span="3">{{ validPeriod(detail) || '—' }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.rejectReason" label="驳回原因" :span="3">
            <div class="whitespace-pre-wrap break-words text-amber-700">{{ detail.rejectReason }}</div>
            <div class="mt-1 text-xs text-slate-400">{{ detail.rejectBy }} {{ detail.rejectTime }}</div>
          </el-descriptions-item>
          <el-descriptions-item v-if="detail.cancelReason" label="终止原因" :span="3">
            <div class="whitespace-pre-wrap break-words text-red-600">{{ detail.cancelReason }}</div>
            <div class="mt-1 text-xs text-slate-400">{{ detail.cancelBy }} {{ detail.cancelTime }}</div>
          </el-descriptions-item>
          <el-descriptions-item v-if="detail.remark" label="备注" :span="3">
            <div class="whitespace-pre-wrap break-words">{{ detail.remark }}</div>
          </el-descriptions-item>
        </el-descriptions>
      </section>
      <slot name="extra" :detail="detail"/>
    </div>

    <template #footer>
      <slot name="actions" :detail="detail"/>
      <el-button data-testid="chronic-detail-close" @click="emit('update:modelValue', false)">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {getChronicRegDetail} from '@/api/insuranceChronic';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [String, Number], default: ''},
  dicts: {type: Object, default: () => ({})},
  statusTagType: {type: Function, default: () => 'info'},
  statusText: {type: Function, default: () => ''},
  validPeriod: {type: Function, default: () => ''},
});
const emit = defineEmits(['update:modelValue']);

const loading = ref(false);
const detail = ref({});
const dictText = (type, value) => dictLabelText(props.dicts[type], value);

watch(() => props.modelValue, async (open) => {
  if (!open || !props.id) return;
  loading.value = true;
  try {
    const res = await getChronicRegDetail(props.id);
    detail.value = res.data || {};
  } catch (e) {
    console.error('加载慢特病详情失败', e);
  } finally {
    loading.value = false;
  }
});

watch(() => props.id, () => {
  if (props.modelValue && props.id) {
    detail.value = {};
  }
});
</script>
