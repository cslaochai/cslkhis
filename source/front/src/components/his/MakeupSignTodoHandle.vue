<!--
  病历待补签的就地处置（统一待办弹框内，biz_id = 病历 id）。

  补签的口径与医生站「我的待补签」完全一致：/emr/signature/myMakeup，服务端校验对象归属本人、
  签名人强制本人、必须写原因并输入签名 PIN。这里先按 bizId 在本人待补签清单里定位对象，
  拿不到就说明这条不是发给他本人的——不乱给按钮。
-->
<template>
  <div v-loading="loading" class="space-y-3 text-sm">
    <MessageBizInfo :message="message"/>

    <div v-if="target" class="rounded-lg border border-amber-200 bg-amber-50/70 p-3">
      <div class="flex flex-wrap items-center gap-x-4 gap-y-1.5">
        <span class="font-semibold text-slate-800">{{ target.patientName || '—' }}</span>
        <span class="text-slate-500">{{ target.bizTypeText || '' }} {{ target.bizNo || '' }}</span>
        <span v-if="target.deptName" class="text-slate-500">{{ target.deptName }}</span>
        <span v-if="target.visitDate" class="text-slate-500">{{ target.visitDate }}</span>
        <el-tag v-if="target.bizStatusText" effect="plain" size="small">{{ target.bizStatusText }}</el-tag>
      </div>
    </div>

    <div v-if="target" class="space-y-2 border-t pt-3">
      <el-input v-model="reason" :rows="3" maxlength="200"
                placeholder="补签原因（必填，如：结诊时证书未签发、网络中断），将写入签名备注与审计日志"
                show-word-limit type="textarea"/>
      <el-button :loading="submitting" type="primary" @click="doMakeup">补签</el-button>
    </div>
    <p v-else-if="loaded" class="rounded border border-slate-200 bg-white px-3 py-2 text-xs text-slate-500">
      这份病历不在你的待补签清单里（补签只能由签名人本人完成，不能代办）。待办可以办结，签名仍需本人补。
    </p>

    <div class="flex items-center gap-3 border-t pt-3">
      <el-button v-if="message.handleStatus === 0" v-perm="'portal:messages:edit'" :loading="closing"
                 plain type="primary" @click="closeTodo">
        办结本条待办
      </el-button>
      <span class="text-xs text-slate-400">补签成功后本待办会自动闭环；先办结只关掉这条提醒，不动签名。</span>
    </div>

    <SignPinDialog ref="pinDialogRef" v-model="pinVisible"/>
  </div>
</template>

<script setup>
import {onMounted, ref} from 'vue';
import {ElMessage} from 'element-plus';
import {getMyPendingSigns, makeupSign} from '@/api/signature';
import {closeTodoMessage} from '@/api/system';
import MessageBizInfo from '@/components/his/MessageBizInfo.vue';
import SignPinDialog from '@/components/his/SignPinDialog.vue';

const props = defineProps({
  message: {type: Object, required: true},
});
const emit = defineEmits(['processed']);

const loading = ref(false);
const loaded = ref(false);
const submitting = ref(false);
const closing = ref(false);
const pinVisible = ref(false);
const pinDialogRef = ref(null);
const target = ref(null);
const reason = ref('');

const load = async () => {
  loading.value = true;
  loaded.value = false;
  target.value = null;
  try {
    const res = await getMyPendingSigns();
    const list = Array.isArray(res.data) ? res.data : (res.data?.records || []);
    const bizId = String(props.message?.bizId ?? '');
    target.value = list.find((r) => String(r.bizId) === bizId) || null;
    loaded.value = true;
  } catch (e) {
    console.error('加载待补签清单失败', e);
  } finally {
    loading.value = false;
  }
};

onMounted(load);

const doMakeup = async () => {
  if (!target.value) return;
  if (!reason.value.trim()) {
    ElMessage.warning('补签必须写原因 —— 事后要能回答「这次为什么没签、是谁补的」');
    return;
  }
  submitting.value = true;
  try {
    const pin = await pinDialogRef.value?.askPin();
    // 判取消只能比 null：askPin 返 '' 表示该证书免输口令，不是取消
    if (pin == null) {
      ElMessage.info('已取消签名，本次未补签');
      return;
    }
    await makeupSign({bizType: target.value.bizType, bizId: target.value.bizId, reason: reason.value.trim(), pin});
    ElMessage.success('补签完成，签名人已记为本人');
    emit('processed');
  } catch (e) {
    console.error('补签失败', e);
  } finally {
    submitting.value = false;
  }
};

const closeTodo = async () => {
  closing.value = true;
  try {
    await closeTodoMessage(props.message.messageId);
    ElMessage.success('已办结');
    emit('processed');
  } catch (e) {
    console.error('办结待办失败', e);
  } finally {
    closing.value = false;
  }
};
</script>
