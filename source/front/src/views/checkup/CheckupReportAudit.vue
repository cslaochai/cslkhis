<template>
  <!-- 终审（签发 / 退回） -->
  <el-dialog v-model="visible" :title="`报告终审 - ${form.recordNo}`" width="620px">
    <div v-loading="loading">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="体检人">{{ form.patientName }}</el-descriptions-item>
        <el-descriptions-item label="报告编号">{{ form.reportNo || '—' }}</el-descriptions-item>
        <el-descriptions-item label="总检医师">{{ form.writeBy || '—' }}</el-descriptions-item>
        <el-descriptions-item label="提交时间">{{ fmtTime(form.writeTime) }}</el-descriptions-item>
      </el-descriptions>

      <div v-if="form.abnormalSummary" class="mt-3 rounded bg-red-50 p-2 text-sm text-red-700">
        {{ form.abnormalSummary }}
      </div>
      <div v-if="form.infectiousSummary" class="mt-2 rounded bg-amber-50 p-2 text-sm text-amber-700">
        {{ form.infectiousSummary }}
      </div>

      <el-form class="mt-3" label-width="80px">
        <el-form-item label="总检结论">
          <div class="whitespace-pre-wrap text-sm text-gray-800">{{ form.conclusion || '—' }}</div>
        </el-form-item>
        <el-form-item label="健康建议">
          <div class="whitespace-pre-wrap text-sm text-gray-800">{{ form.suggestion || '—' }}</div>
        </el-form-item>
        <el-form-item label="审核意见">
          <el-input v-model="form.opinion" :rows="2" maxlength="500" placeholder="退回时必填；签发可留空"
                    type="textarea"/>
        </el-form-item>
      </el-form>
      <p class="text-xs text-gray-500">
        签发前系统会校验：医技结果已审核、防疫/传染病阳性已开报卡、总检医师与终审医师不是同一人。
      </p>
    </div>
    <template #footer>
      <el-button v-perm="'checkup:report:reject'" :loading="rejecting" type="danger" plain @click="doReject">
        退回修改
      </el-button>
      <el-button v-perm="'checkup:report:audit'" :loading="issuing" data-testid="checkup-report-audit-submit"
                 type="primary" @click="doAudit">
        审核签发
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>

  <SignPinDialog ref="pinRef" title="终审签发签名"/>
</template>

<script setup>
/**
 * 终审：报告待审核（1）→ 已签发（2）/ 已退回（3）。
 *
 * 签发要落签名 PDF，所以先弹 PIN；退回只改报告状态、留意见，不动登记进度。
 * 校验都在服务端做，前端只负责把意见与 PIN 送上去。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {checkupReportAudit, checkupReportReject, getCheckupRecord} from '@/api/checkup';
import SignPinDialog from '@/components/his/SignPinDialog.vue';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const pinRef = ref(null);
const loading = ref(false);
const issuing = ref(false);
const rejecting = ref(false);
const form = reactive({
  recordId: null, recordNo: '', patientName: '', reportNo: '', writeBy: '', writeTime: null,
  conclusion: '', suggestion: '', abnormalSummary: '', infectiousSummary: '', opinion: '',
});

const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '—');

watch(
  () => props.modelValue,
  async (v) => {
    if (!v) return;
    form.recordId = props.row?.id ?? null;
    form.recordNo = props.row?.recordNo ?? '';
    form.opinion = '';
    loading.value = true;
    try {
      const res = await getCheckupRecord(props.row?.id);
      const d = res?.data || {};
      if (d.reportStatus !== 1) {
        ElMessage.warning('该报告不在待审核状态');
        visible.value = false;
        return;
      }
      Object.assign(form, {
        recordId: d.id,
        recordNo: d.recordNo,
        patientName: d.patientName,
        reportNo: d.reportNo,
        writeBy: d.writeBy,
        writeTime: d.writeTime,
        conclusion: d.conclusion,
        suggestion: d.suggestion,
        abnormalSummary: d.abnormalSummary,
        infectiousSummary: d.infectiousSummary,
      });
    } catch (e) {
      visible.value = false;
    } finally {
      loading.value = false;
    }
  }
);

const doAudit = async () => {
  const pin = await pinRef.value?.askPin();
  if (pin == null) return;
  issuing.value = true;
  try {
    await checkupReportAudit({recordId: form.recordId, opinion: form.opinion, pin});
    ElMessage.success('报告已签发');
    visible.value = false;
    emit('saved');
  } catch (e) {
    // 全局拦截器已提示（医技未审核 / 未开报卡 / 同一人签发）
  } finally {
    issuing.value = false;
  }
};

const doReject = async () => {
  if (!form.opinion.trim()) {
    ElMessage.warning('退回意见必填');
    return;
  }
  rejecting.value = true;
  try {
    await checkupReportReject({recordId: form.recordId, opinion: form.opinion});
    ElMessage.success('已退回总检医师');
    visible.value = false;
    emit('saved');
  } catch (e) {
    // 全局拦截器已提示
  } finally {
    rejecting.value = false;
  }
};
</script>