<template>
  <!-- 不入径原因修改弹窗（质检台账行「修改原因」） -->
  <el-dialog v-model="visible" title="修改不入径原因" width="440px">
    <el-form label-width="80px">
      <el-form-item label="患者">
        <span>{{ editRow?.patientName }}（{{ editRow?.admissionNo || editRow?.patientNo }}）</span>
      </el-form-item>
      <el-form-item label="原因类型" required>
        <el-select v-model="editForm.reasonType" :fit-input-width="false" class="w-full" placeholder="选择原因类型">
          <el-option v-for="d in reasonDict" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
        </el-select>
      </el-form-item>
      <el-form-item label="原因说明">
        <el-input v-model="editForm.reason" :rows="3" maxlength="200" show-word-limit type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button :loading="saving" type="primary" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 不入径原因修改弹窗：原因类型与说明在组件内提交 noEnrollUpsert（同一住院按已有记录更新），
 * 原因类型字典由页面加载一次下传，保存后 emit saved 由页面刷新台账。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {noEnrollUpsert} from '@/api/pathway';
import {NO_ENROLL_OTHER} from '@/lib/pathway';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
  reasonDict: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const saving = ref(false);
const editForm = reactive({reasonType: null, reason: ''});
const editRow = computed(() => props.row);

watch(visible, (open) => {
  if (!open) return;
  editForm.reasonType = props.row?.reasonType ?? null;
  editForm.reason = props.row?.reason || '';
});

const submit = async () => {
  if (!editForm.reasonType) {
    ElMessage.warning('请选择原因类型');
    return;
  }
  // 原因类型选「其他」时须写说明（后端同样校验）
  if (Number(editForm.reasonType) === NO_ENROLL_OTHER && !editForm.reason.trim()) {
    ElMessage.warning('原因选择「其他」时须填写说明');
    return;
  }
  saving.value = true;
  try {
    const res = await noEnrollUpsert({
      admissionId: props.row?.admissionId,
      reasonType: editForm.reasonType,
      reason: editForm.reason.trim() || undefined,
    });
    if (res.code === 200) {
      ElMessage.success('已更新');
      visible.value = false;
      emit('saved');
    }
  } catch (e) {
    console.error(e);
  } finally {
    saving.value = false;
  }
};
</script>