<template>
  <!-- 作废签名：只追加作废人/时间/理由，历史行与原签名值、快照全部保留；解除内容锁定后可重新编辑再签 -->
  <el-dialog v-model="visible" width="480px" title="作废签名" @closed="reset">
    <div v-if="record" class="text-xs leading-6">
      <p>签名编号：<b>{{ record.signNo }}</b></p>
      <p>对象：{{ record.bizTypeText }} · {{ record.bizNo || '' }}</p>
      <p>签名人：{{ record.signerName || '' }}<span v-if="record.signerDeptName"> · {{ record.signerDeptName }}</span></p>
    </div>
    <el-alert class="mt-3" type="warning" :closable="false" show-icon
      title="作废不删历史：只追加作废人/时间/理由，并解除内容锁定，文书可重新编辑后再次签名。"/>
    <el-input v-model="reason" class="mt-3" type="textarea" :rows="3" maxlength="500"
              data-testid="p5-sign-invalid-reason" placeholder="作废理由（必填）"/>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button :loading="submitting" type="danger" data-testid="p5-sign-invalid-submit"
                 @click="doInvalidate">确认作废
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref} from 'vue';
import {ElMessage} from 'element-plus';
import {invalidateSignature} from '@/api/signature';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 当前要作废的签名行（列表行数据，展示用；提交只取 id）
  record: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const reason = ref('');
const submitting = ref(false);

const reset = () => {
  reason.value = '';
  submitting.value = false;
};

const doInvalidate = async () => {
  if (!props.record) return;
  const text = reason.value.trim();
  if (!text) {
    ElMessage.warning('作废必须写理由 —— 事后要能回答「是谁撤了这份签名、为什么」');
    return;
  }
  submitting.value = true;
  try {
    await invalidateSignature(props.record.id, text);
    ElMessage.success('已作废该签名（历史行保留，内容锁定已解除）');
    visible.value = false;
    emit('saved');
  } catch (e) {
    console.error('作废签名失败', e);
  } finally {
    submitting.value = false;
  }
};
</script>
