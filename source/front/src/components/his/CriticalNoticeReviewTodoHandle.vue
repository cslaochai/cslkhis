<!--
  病危/重通知「上级审签」的就地处置（统一待办弹框内，biz_id = 病危通知单 id）。

  为什么必须在弹框内办完：收件人是同科室主治及以上医师，多数只有医生站/病历菜单，
  没有「病危重通知」台账页；把人从收件箱踢到台账页会让上级审签这条待办形同虚设。
  这里显示告知事实（患者/住院号/病区床位/类别/诊断/告知医师）与两级签名状态，
  点「上级审签」走本人 PIN，落第二条电子签名（scene=14），签完由后端 closeTodoByBiz 收口。

  口径与台账页的「上级审签」同一个接口（/patient/criticalNotice/seniorReview）：
  职称 201/301/401、同科室、非告知医师本人，四条门禁全在后端，前端只负责别把不可能的点亮出来。
-->
<template>
  <div v-loading="loading" class="space-y-3 text-sm">
    <MessageBizInfo :message="message"/>

    <div v-if="detail" class="rounded-lg border border-rose-200 bg-rose-50/70 p-3">
      <div class="mb-2 flex items-center gap-2">
        <span class="text-xs font-semibold text-slate-700">{{ typeText(detail.noticeType) }}通知 · 签署状态</span>
        <el-tag :type="reviewed ? 'success' : 'danger'" size="small" effect="plain">
          {{ reviewed ? '上级审签已完成' : '待上级审签' }}
        </el-tag>
      </div>
      <div class="grid grid-cols-2 gap-x-6 gap-y-1 text-xs text-slate-600">
        <p class="col-span-2"><span class="text-slate-400">目前诊断：</span>{{ detail.clinicalDiagnosis || '—' }}</p>
        <p><span class="text-slate-400">告知医师：</span>{{ detail.doctorName || '—' }}　{{ fmt(detail.notifyTime) || '' }}</p>
        <p><span class="text-slate-400">告知签名：</span>{{ signText(detail.signStatus) }}</p>
        <p class="col-span-2"><span class="text-slate-400">上级审签：</span>
          <template v-if="reviewed">{{ detail.seniorDoctorName }}　{{ fmt(detail.seniorReviewTime) }}</template>
          <template v-else>未完成</template>
        </p>
      </div>
    </div>

    <div v-if="detail" class="space-y-2 border-t pt-3">
      <template v-if="reviewed">
        <p class="text-sm text-slate-500">
          该通知单已由 {{ detail.seniorDoctorName }} 完成上级审签（{{ fmt(detail.seniorReviewTime) }}），本条待办已闭环。
        </p>
      </template>
      <template v-else-if="!waitingReview">
        <p class="text-sm text-slate-500">
          通知单当前为「{{ statusText(detail.noticeStatus) }}」，不在等待上级审签的状态（{{ blockReason }}）。
        </p>
      </template>
      <template v-else>
        <el-button v-perm="'ipd:criticalNotice:edit'" :loading="submitting" type="primary" @click="doReview">
          上级审签（本人签名）
        </el-button>
        <p class="text-xs text-slate-400">
          复签即确认「已由主治及以上医师核实病情并同意告知」，须由本人输入签名 PIN；告知医师本人不能自审。
        </p>
      </template>
    </div>

    <SignPinDialog ref="pinDialogRef" v-model="pinVisible"/>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from 'vue';
import {ElMessage} from 'element-plus';
import {getNoticeById, noticeSeniorReview} from '@/api/criticalNotice';
import {DICT_TYPE, loadDictDataMap} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {NS, fmt, signTagText, gate} from '@/lib/criticalNotice';
import MessageBizInfo from '@/components/his/MessageBizInfo.vue';
import SignPinDialog from '@/components/his/SignPinDialog.vue';

const props = defineProps({
  message: {type: Object, required: true},
});
const emit = defineEmits(['processed']);

const loading = ref(false);
const submitting = ref(false);
const pinVisible = ref(false);
const pinDialogRef = ref(null);
const detail = ref(null);
const dict = ref({type: [], status: []});

const typeText = (v) => dictLabelText(dict.value.type, v);
const statusText = (v) => dictLabelText(dict.value.status, v);
const signText = (v) => signTagText(v);
const reviewed = computed(() => Number(detail.value?.seniorSignStatus) === 1);
const waitingReview = computed(() => Number(detail.value?.noticeStatus) === NS.ISSUED
    && Number(detail.value?.signStatus) === 1);
const blockReason = computed(() => {
  const s = Number(detail.value?.noticeStatus);
  if (s === NS.DRAFT) return '告知医师尚未签发';
  if (s === NS.ACKED) return '家属已签收，告知已闭环';
  if (s === NS.VOID) return '通知单已作废';
  if (Number(detail.value?.signStatus) !== 1) return '告知医师签发签名未生效或已作废';
  return '无须处理';
});

const load = async () => {
  loading.value = true;
  try {
    const [map, res] = await Promise.all([
      loadDictDataMap([DICT_TYPE.NOTICE_TYPE, DICT_TYPE.NOTICE_STATUS]),
      getNoticeById(props.message?.bizId),
    ]);
    dict.value.type = map[DICT_TYPE.NOTICE_TYPE] || [];
    dict.value.status = map[DICT_TYPE.NOTICE_STATUS] || [];
    detail.value = res?.data || null;
  } catch (e) {
    console.error('加载病危通知详情失败', e);
  } finally {
    loading.value = false;
  }
};

onMounted(load);

const doReview = async () => {
  if (!detail.value) return;
  submitting.value = true;
  try {
    const pin = await pinDialogRef.value?.askPin();
    // 判取消只能比 null：askPin 返 '' 表示该证书免输口令，不是取消
    if (pin == null) {
      ElMessage.info('已取消签名，通知单未提交上级审签');
      return;
    }
    const res = await gate(noticeSeniorReview({id: detail.value.id, pin}), '上级审签失败');
    if (!res) return;
    ElMessage.success(res.message || '上级审签完成');
    emit('processed');
  } catch (e) {
    console.error('上级审签失败', e);
  } finally {
    submitting.value = false;
  }
};
</script>
