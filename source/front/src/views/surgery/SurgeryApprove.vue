<template>
  <!-- 手术审批（科主任 / 医务科） -->
  <el-dialog v-model="visible" data-testid="p4-op-approve-dialog" title="手术审批" width="560px">
    <div v-if="target" class="space-y-3">
      <div class="rounded border border-slate-200 bg-slate-50 p-3 text-sm">
        <div class="text-slate-900">{{ text(target.patientName) }} · {{ text(target.plannedOperationName) }}</div>
        <div class="text-[12px] text-slate-500">
          {{ text(target.applyNo) }} · 申请科室 {{ text(target.applyDeptName) }} ·
          级别 {{ levelText(target.operationLevel) }} ·
          <span v-if="target.isEmergency === 1" class="text-red-600">急诊</span>
          <span v-else>择期</span>
        </div>
        <div class="text-[12px] text-slate-500">
          主刀 {{ text(target.surgeonName) || '未指派' }} ·
          麻醉 {{ text(target.anesthetistName) || '未指派' }}
        </div>
      </div>
      <el-form label-width="92px">
        <el-form-item label="审批层级">
          <!-- 只出现本人有权的那一级：科主任批一级、医务科批二级，后端同样按岗位拦截 -->
          <el-radio-group v-model="form.approvalLevel" data-testid="p4-op-approve-level">
            <el-radio v-if="canPickDept" :value="1">科主任（本科）</el-radio>
            <el-radio v-if="canPickMedical" :value="2">医务科（全院）</el-radio>
          </el-radio-group>
          <div v-if="canPickDept && target.operationLevel >= 4" class="text-[11px] text-amber-600">
            四级手术须医务科复核：科主任通过后仍要医务科过一道才能定版
          </div>
        </el-form-item>
        <el-form-item label="结论">
          <el-radio-group v-model="form.approveResult" data-testid="p4-op-approve-result">
            <el-radio :value="1">通过</el-radio>
            <el-radio :value="2">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="form.approveResult === 2 ? '驳回意见' : '审批意见'">
          <el-input
              v-model="form.opinion"
              :placeholder="form.approveResult === 2 ? '必填：缺什么资料 / 为什么不放行' : '选填'"
              :rows="3"
              data-testid="p4-op-approve-opinion"
              maxlength="200"
              show-word-limit
              type="textarea"
          />
        </el-form-item>
      </el-form>
      <div v-if="form.approveResult === 2" class="text-[12px] text-slate-500">
        驳回后该单已占的手术间与时段会立即释放，申请人需按意见修改后重新提交。
      </div>
    </div>
    <template #footer>
      <el-button
          :loading="submitting"
          data-testid="p4-op-approve-submit"
          type="primary"
          @click="submitApprove"
      >
        提交审批
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {approveOperation} from '@/api/inpatientOperation';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 当前要审批的那一条手术申请
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const text = (v) => (v === null || v === undefined || v === '' ? '' : String(v));
const levelText = (v) => (v ? `${v} 级` : '未定级');

const target = computed(() => props.row);
const submitting = ref(false);
const form = reactive({
  approvalLevel: 1,
  approveResult: 1,
  opinion: '',
});

/** 当前这条单本人能批哪一级（后端按当前岗位算好，前端只渲染，不自判角色） */
const canPickDept = computed(() => target.value?.canDeptApprove === true);
const canPickMedical = computed(() => target.value?.canMedicalApprove === true);

watch(visible, (open) => {
  if (!open) return;
  form.approvalLevel = canPickDept.value ? 1 : 2;
  form.approveResult = 1;
  form.opinion = '';
});

const submitApprove = async () => {
  if (!target.value) return;
  if (form.approveResult === 2 && !form.opinion.trim()) {
    ElMessage.warning('驳回必须填写意见，否则申请人不知道要改什么');
    return;
  }
  submitting.value = true;
  try {
    await approveOperation({
      applyId: target.value.id,
      approvalLevel: form.approvalLevel,
      approveResult: form.approveResult,
      opinion: form.opinion.trim() || undefined,
    });
    ElMessage.success(form.approveResult === 1 ? '审批已通过' : '已驳回并释放占位');
    visible.value = false;
    emit('saved');
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
  } finally {
    submitting.value = false;
  }
};
</script>