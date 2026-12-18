<!--
  签名资格复核 / 需办证书 的就地处置（统一待办弹框内）。

  两类消息共用 bizType=sign-review，biz_id = 员工 id：
    · 「新岗位需要电子签名资格，请办理证书」→ 办理证书（复用证书中心的签发弹框，含 PIN 与 CA 申请）；
    · 「签名资格复核：新岗位已不需要电子签名」→ 吊销该员工的有效证书（写原因，留痕）。
  不再跳证书管理页：收件人是信息科/人事，跳过去还得按姓名重搜一遍，搜不到还以为是数据丢了。
-->
<template>
  <div v-loading="loading" class="space-y-3 text-sm">
    <MessageBizInfo :message="message"/>

    <div class="rounded-lg border border-sky-200 bg-sky-50/70 p-3">
      <div class="flex flex-wrap items-center gap-x-4 gap-y-1.5">
        <span class="font-semibold text-slate-800">{{ emp.empName || '—' }}</span>
        <span v-if="emp.empCode" class="text-slate-500">工号 {{ emp.empCode }}</span>
        <span v-if="emp.deptName" class="text-slate-500">{{ emp.deptName }}</span>
        <el-tag v-if="cert" :type="certTagType" effect="plain" size="small">
          {{ cert.certStatusText || '证书' }}
        </el-tag>
        <el-tag v-else-if="certLoadFailed" size="small" type="info">证书信息不可见（无证书台账权限）</el-tag>
        <el-tag v-else-if="loaded" size="small" type="danger">无有效证书</el-tag>
      </div>
      <div v-if="cert" class="mt-2 grid grid-cols-2 gap-x-6 gap-y-1 text-slate-600">
        <p>证书号：{{ cert.certNo || '—' }}</p>
        <p>CA 状态：{{ cert.caApplyStatusText || '—' }}</p>
        <p>有效期：{{ fmtTime(cert.validFrom) }} 至 {{ fmtTime(cert.validTo) }}</p>
        <p>最近使用：{{ fmtTime(cert.lastUsedTime) || '—' }}</p>
      </div>
      <p v-if="cert?.actionHint" class="mt-1 text-xs text-slate-500">{{ cert.actionHint }}</p>
    </div>

    <div class="space-y-2 border-t pt-3">
      <div v-if="needIssue" class="flex items-center gap-3">
        <el-button v-perm="'sign:cert:edit'" type="primary" @click="issueVisible = true">办理签名证书</el-button>
        <span class="text-xs text-slate-400">在本弹框内生成密钥并提交 CA 申请，办完这条待办即可办结。</span>
      </div>

      <div v-else-if="needRevoke" class="space-y-2">
        <el-input v-model="revokeReason" :rows="2" maxlength="200"
                  placeholder="吊销原因（必填，如：岗位调整后不再承担签名职责）" show-word-limit type="textarea"/>
        <el-button v-perm="'sign:cert:edit'" :loading="revoking" type="danger" @click="doRevoke">吊销证书</el-button>
        <p class="text-xs text-slate-400">吊销后历史签名仍可验通；需要重新签发时再办一张证书。</p>
      </div>

      <div class="flex items-center gap-3">
        <el-button v-if="message.handleStatus === 0" v-perm="'portal:messages:edit'" :loading="closing"
                   plain type="primary" @click="closeTodo">
          办结本条待办
        </el-button>
        <span class="text-xs text-slate-400">证书已办妥 / 已吊销后，这条待办只做留痕，办结即可。</span>
      </div>
    </div>

    <SignatureCenterCertIssue v-model="issueVisible" :preset-emp="presetEmp" @saved="onIssued"/>
  </div>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getSignCertByEmp, revokeSignCert} from '@/api/signature';
import {closeTodoMessage, getEmployeeDetail} from '@/api/system';
import MessageBizInfo from '@/components/his/MessageBizInfo.vue';
import SignatureCenterCertIssue from '@/views/sign/SignatureCenterCertIssue.vue';

const props = defineProps({
  message: {type: Object, required: true},
});
const emit = defineEmits(['processed']);

const loading = ref(false);
const loaded = ref(false);
const closing = ref(false);
const revoking = ref(false);
const issueVisible = ref(false);
const emp = ref({});
const cert = ref(null);
const certLoadFailed = ref(false);
const revokeReason = ref('');

const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '');

/** 标题口径即动作口径（后端两处发消息的标题固定，见 SignQualReviewServiceImpl） */
const isNeedIssue = computed(() => String(props.message?.title || '').includes('请办理证书'));
const needIssue = computed(() => isNeedIssue.value);
const needRevoke = computed(() => !isNeedIssue.value && !!cert.value && cert.value.canRevoke !== false);

const certTagType = computed(() => {
  const s = cert.value?.certStatus;
  if (s === 1) return 'success';
  if (s === 2) return 'info';
  return 'warning';
});

/** 证书签发弹框的预选持有人：员工档案拿不到时退回消息正文里的姓名 */
const presetEmp = computed(() => ({
  id: props.message?.bizId,
  empName: emp.value.empName || '',
  deptId: emp.value.deptId,
  deptName: emp.value.deptName || '',
}));

const load = async () => {
  const empId = props.message?.bizId;
  if (!empId) return;
  loading.value = true;
  loaded.value = false;
  cert.value = null;
  certLoadFailed.value = false;
  try {
    const [empRes, certRes] = await Promise.allSettled([
      getEmployeeDetail(empId),
      getSignCertByEmp(empId),
    ]);
    if (empRes.status === 'fulfilled') emp.value = empRes.value?.data || {};
    if (certRes.status === 'fulfilled') {
      const data = certRes.value?.data;
      cert.value = Array.isArray(data) ? (data[0] || null) : (data || null);
    } else {
      // 没有证书台账权限时不能显示成「无有效证书」——那是两回事
      certLoadFailed.value = true;
      console.error('查询签名证书失败', certRes.reason);
    }
    loaded.value = true;
  } catch (e) {
    console.error('加载签名资格复核信息失败', e);
  } finally {
    loading.value = false;
  }
};

watch(() => props.message?.bizId, (id) => {
  if (id) load();
}, {immediate: true});

const doRevoke = async () => {
  if (!revokeReason.value.trim()) {
    ElMessage.warning('请填写吊销原因');
    return;
  }
  revoking.value = true;
  try {
    await revokeSignCert(cert.value.id, revokeReason.value.trim());
    ElMessage.success('证书已吊销');
    revokeReason.value = '';
    await load();
  } catch (e) {
    console.error('吊销证书失败', e);
  } finally {
    revoking.value = false;
  }
};

/** 证书办妥：刷新证书现状，待办留给操作者自己办结（凭证要留在他手上） */
const onIssued = async () => {
  issueVisible.value = false;
  await load();
  ElMessage.success('证书已办理，可办结本条待办');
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
