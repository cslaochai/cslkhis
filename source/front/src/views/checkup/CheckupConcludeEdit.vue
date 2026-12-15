<template>
  <!-- 总检提交弹窗（写结论/建议，交终检审核） -->
  <el-dialog v-model="visible" :title="`总检提交 - ${form.recordNo}`" width="520px">
    <el-form label-width="90px">
      <el-form-item label="总检结论" required>
        <el-input v-model="form.conclusion" :rows="4" data-testid="checkup-conclusion-input"
                  placeholder="例如：本次体检未见明显异常" type="textarea"/>
      </el-form-item>
      <el-form-item label="健康建议">
        <el-input v-model="form.suggestion" :rows="3" maxlength="1000" placeholder="饮食、运动、复查建议（可选）"
                  type="textarea"/>
      </el-form-item>
      <el-form-item v-if="form.auditOpinion" label="退回意见">
        <div class="whitespace-pre-wrap text-sm text-red-600">{{ form.auditOpinion }}</div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button v-perm="'checkup:record:conclude'" :loading="submitting" data-testid="checkup-conclude-submit"
                 type="primary" @click="submit">
        提交终检
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 总检提交：3-待总检 → 报告待审核（1）。
 *
 * 提交后登记仍停在 3，要等另一名医师终检签发才写 4-已出报告。
 * 被退回（3）时回显审核意见，并把上次结论/建议带出来改。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {checkupReportSubmit, getCheckupRecord} from '@/api/checkup';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const submitting = ref(false);
const form = reactive({
  recordId: null, recordNo: '', conclusion: '', suggestion: '', auditOpinion: '', reportStatus: null,
});

watch(
  () => props.modelValue,
  async (v) => {
    if (!v) return;
    form.recordId = props.row?.id ?? null;
    form.recordNo = props.row?.recordNo ?? '';
    form.conclusion = '';
    form.suggestion = '';
    form.auditOpinion = '';
    try {
      const res = await getCheckupRecord(props.row?.id);
      const d = res?.data;
      if (d?.recordStatus !== 3) {
        ElMessage.warning('存在未回传/未录入的结果项，不能提交总检');
        visible.value = false;
        return;
      }
      if (d.reportStatus === 1) {
        ElMessage.warning('报告已提交，等待终检医师审核');
        visible.value = false;
        return;
      }
      form.recordId = d.id;
      form.recordNo = d.recordNo;
      form.reportStatus = d.reportStatus;
      form.conclusion = d.conclusion || '';
      form.suggestion = d.suggestion || '';
      form.auditOpinion = d.reportStatus === 3 ? (d.auditOpinion || '') : '';
    } catch (e) {
      visible.value = false;
    }
  }
);

const submit = async () => {
  if (!form.conclusion.trim()) {
    ElMessage.warning('总检结论必填');
    return;
  }
  submitting.value = true;
  try {
    await checkupReportSubmit({recordId: form.recordId, conclusion: form.conclusion, suggestion: form.suggestion});
    ElMessage.success('已提交终检，等待审核签发');
    visible.value = false;
    emit('saved');
  } catch (e) {
    // 错误已由全局拦截器统一提示
  } finally {
    submitting.value = false;
  }
};
</script>