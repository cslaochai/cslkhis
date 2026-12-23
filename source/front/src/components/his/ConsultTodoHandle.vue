<!--
  会诊邀请/进展的就地处置面板（统一待办弹框内，无页面跳转）。

  为什么不跳「会诊管理」：会诊消息的收件人是受邀科室医师，但这条消息是给他的待办，
  不是让他去翻全院会诊列表——跳过去要么按患者找不到，要么落到别人科室的列表。
  接诊/完成的判断交给后端：VO 直接给 canAccept / canFinish，前端不自己推状态机。

  bizId = 会诊 id（InpatientConsultationServiceImpl 发消息处）；拉不到时退化为只读信息，不乱给按钮。
-->
<template>
  <div v-loading="loading" class="space-y-3 text-sm">
    <template v-if="detail">
      <div class="flex flex-wrap items-center gap-2 rounded-lg border border-sky-200 bg-sky-50 p-3">
        <span class="font-semibold text-sky-700">{{ detail.consultationNo || '会诊' }}</span>
        <el-tag size="small" :type="statusTagType">{{ detail.consultStatusText || '未知状态' }}</el-tag>
        <el-tag v-if="detail.isUrgent === 1" effect="dark" size="small" type="danger">急会诊</el-tag>
        <el-tag v-if="detail.overdue" size="small" type="warning">{{ detail.overdueText || '已超时' }}</el-tag>
      </div>

      <div class="grid grid-cols-2 gap-x-6 gap-y-1.5">
        <p><span class="text-slate-400">患者：</span>{{ detail.patientName || '' }}
          <span v-if="detail.bedNo" class="text-slate-400">（{{ detail.bedNo }} 床）</span></p>
        <p><span class="text-slate-400">住院号：</span>{{ detail.admissionNo || '' }}</p>
        <p><span class="text-slate-400">申请科室：</span>{{ detail.fromDeptName || '' }}</p>
        <p><span class="text-slate-400">会诊科室：</span>{{ detail.toDeptName || '' }}</p>
        <p><span class="text-slate-400">申请医师：</span>{{ detail.applyDoctorName || '' }}</p>
        <p><span class="text-slate-400">申请时间：</span>{{ fmtTime(detail.applyTime) }}</p>
        <p v-if="detail.acceptDoctorName"><span class="text-slate-400">接诊医师：</span>{{ detail.acceptDoctorName }}
          （{{ fmtTime(detail.acceptTime) }}）</p>
        <p v-if="detail.responseMinutes != null"><span class="text-slate-400">应答耗时：</span>{{ detail.responseMinutes }} 分钟</p>
      </div>

      <div class="border-t pt-3">
        <p class="mb-1 text-slate-400">会诊理由</p>
        <p class="whitespace-pre-wrap rounded bg-slate-50 p-2 leading-6">{{ detail.reason || '—' }}</p>
      </div>

      <div v-if="detail.conclusion" class="border-t pt-3">
        <p class="mb-1 text-slate-400">会诊结论</p>
        <p class="whitespace-pre-wrap rounded bg-emerald-50 p-2 leading-6">{{ detail.conclusion }}</p>
        <p v-if="detail.recordNo" class="mt-1 text-xs text-slate-400">已回写病历 {{ detail.recordNo }}</p>
      </div>

      <!-- 动作：待应答 → 接诊；已应答 → 填结论完成（完成即回写住院病历） -->
      <div v-if="detail.canAccept" class="space-y-2 border-t pt-3">
        <el-input v-model="acceptRemark" :rows="2" maxlength="200" placeholder="接诊备注（选填）" show-word-limit type="textarea"/>
        <el-button v-perm="editPerm" :loading="acting" type="primary" @click="doAccept">接诊</el-button>
      </div>
      <div v-else-if="detail.canFinish" class="space-y-2 border-t pt-3">
        <el-input v-model="conclusion" :rows="4" maxlength="1000" placeholder="会诊结论（必填，完成即回写住院病历）"
                  show-word-limit type="textarea"/>
        <el-button v-perm="editPerm" :loading="acting" type="primary" @click="doFinish">完成会诊</el-button>
      </div>
      <p v-else-if="detail.consultStatus === 1" class="border-t pt-3 text-xs text-slate-400">
        本次会诊已于 {{ fmtTime(detail.finishTime) }} 完成。
      </p>
      <p v-else-if="detail.consultStatus === 2" class="border-t pt-3 text-xs text-slate-400">
        本次会诊已取消{{ detail.cancelReason ? `：${detail.cancelReason}` : '' }}。
      </p>
      <p v-else class="border-t pt-3 text-xs text-slate-400">
        该会诊由受邀科室医师本人接诊，当前账号不属于受邀会诊人。
      </p>
    </template>

    <MessageBizInfo v-else-if="!loading" :message="message"/>

    <div class="border-t pt-3 text-right">
      <el-button v-if="message.handleStatus === 0" v-perm="'portal:messages:edit'" :loading="closing"
                 size="small" @click="closeTodo">
        办结本条待办
      </el-button>
    </div>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from 'vue';
import {ElMessage} from 'element-plus';
import {acceptConsultation, finishConsultation, getConsultationDetail} from '@/api/inpatientConsultation';
import {acceptNutritionConsult, finishNutritionConsult} from '@/api/nutrition';
import {closeTodoMessage} from '@/api/system';
import {hasPerm} from '@/lib/perm';
import MessageBizInfo from '@/components/his/MessageBizInfo.vue';

const props = defineProps({
  message: {type: Object, required: true},
});
const emit = defineEmits(['processed']);

const loading = ref(false);
const acting = ref(false);
const closing = ref(false);
const detail = ref(null);
const acceptRemark = ref('');
const conclusion = ref('');

/**
 * 会诊单挂在业务模块下：没有会诊权限的角色（病区护士长、住院护士等）
 * 不发这次请求——否则弹框一开就先弹「没有权限访问」，而消息正文与 payload 本来够看。
 * 收件人已按「能承接该类会诊」收口，这条只是存量消息与越权场景的兜底。
 * ipd:consultation:read 是急诊医生、临床药师、营养师这类没有会诊工作台页的岗位用的隐藏按钮码。
 */
const canReadConsult = computed(() => hasPerm('ipd:consultation:list')
  || hasPerm('ipd:nutrition:consult')
  || hasPerm('ipd:consultation:read'));
/** 营养会诊（category=2）由营养师承接，接诊/完成走营养会诊自己的接口与权限码 */
const isNutrition = computed(() => detail.value?.consultCategory === 2);
const editPerm = computed(() => (isNutrition.value ? 'ipd:nutrition:consultEdit' : 'ipd:consultation:edit'));

const statusTagType = computed(() => {
  const s = detail.value?.consultStatus;
  if (s === 1) return 'success';
  if (s === 2) return 'info';
  if (s === 3) return 'warning';
  return 'danger';
});
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '');

const load = async () => {
  if (!props.message?.bizId || !canReadConsult.value) return;
  loading.value = true;
  try {
    const res = await getConsultationDetail(props.message.bizId);
    detail.value = res.data || null;
  } catch (e) {
    // 会诊记录被清理/无权限：退化成只读信息，不在这儿给会诊动作
    console.error('加载会诊详情失败', e);
    detail.value = null;
  } finally {
    loading.value = false;
  }
};

const doAccept = async () => {
  acting.value = true;
  try {
    const payload = {consultationId: props.message.bizId, remark: acceptRemark.value.trim()};
    if (isNutrition.value)
      await acceptNutritionConsult(payload);
    else
      await acceptConsultation(payload);
    ElMessage.success('已接诊');
    await load();
    emit('processed');
  } catch (e) {
    console.error('会诊接诊失败', e);
  } finally {
    acting.value = false;
  }
};

const doFinish = async () => {
  if (!conclusion.value.trim()) {
    ElMessage.warning('请填写会诊结论');
    return;
  }
  acting.value = true;
  try {
    const payload = {consultationId: props.message.bizId, conclusion: conclusion.value.trim()};
    if (isNutrition.value)
      await finishNutritionConsult(payload);
    else
      await finishConsultation(payload);
    ElMessage.success('会诊已完成，结论已回写病历');
    await load();
    emit('processed');
  } catch (e) {
    console.error('会诊完成失败', e);
  } finally {
    acting.value = false;
  }
};

const closeTodo = async () => {
  closing.value = true;
  try {
    await closeTodoMessage(props.message.messageId);
    ElMessage.success('待办已办结');
    emit('processed');
  } catch (e) {
    console.error('办结待办失败', e);
  } finally {
    closing.value = false;
  }
};

onMounted(load);
</script>
