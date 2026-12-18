<!--
  急诊交班接收提醒的就地处置（统一待办弹框内，biz_id = 交班单 id）。

  交班提交即生效（患者按班次自动承接，没有"接受/拒绝"的回执接口），这条消息要的是
  「接班人核对这几位患者的病情与去向」。所以弹框把移交清单逐条摊开，核对完直接办结；
  跳急诊医生工作站反而是把 10 个患者再翻一遍。
-->
<template>
  <div v-loading="loading" class="space-y-3 text-sm">
    <template v-if="detail">
      <div class="flex flex-wrap items-center gap-x-4 gap-y-1.5 rounded-lg border border-rose-200 bg-rose-50/70 px-3 py-2">
        <span class="font-semibold text-slate-800">{{ handover.handoverNo || '交班单' }}</span>
        <span class="text-slate-500">{{ handover.deptName || '' }} {{ handover.shiftName || '' }}</span>
        <span class="text-slate-500">{{ handover.fromEmpName || '' }} → {{ handover.takeEmpName || '未指定' }}</span>
        <span class="text-slate-500">{{ fmtTime(handover.periodBegin) }} - {{ fmtTime(handover.periodEnd) }}</span>
        <el-tag size="small" type="warning">移交 {{ handover.pendingCount ?? items.length }} 人</el-tag>
        <el-tag v-if="handover.overdueCount" size="small" type="danger">超时 {{ handover.overdueCount }}</el-tag>
        <el-tag v-if="handover.observationCount" size="small" type="info">留观 {{ handover.observationCount }}</el-tag>
      </div>

      <el-table :data="items" border size="small">
        <el-table-column label="患者" min-width="90">
          <template #default="{ row }">{{ row.patientName }}</template>
        </el-table-column>
        <el-table-column label="急诊号" min-width="140">
          <template #default="{ row }">{{ row.emergencyNo }}</template>
        </el-table-column>
        <el-table-column label="分诊" width="80">
          <template #default="{ row }">{{ row.triageLevelText || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">{{ row.emergencyStatusText || '—' }}</template>
        </el-table-column>
        <el-table-column label="候诊/留观" width="120">
          <template #default="{ row }">
            <span :class="row.overdueLevel ? 'text-red-600' : ''">
              {{ row.obsHours != null && row.obsHours > 0 ? row.obsHours + ' 小时留观' : (row.waitMinutes != null ? row.waitMinutes + ' 分钟' : '—') }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="处置" min-width="120">
          <template #default="{ row }">{{ row.disposition || row.handoverNote || '—' }}</template>
        </el-table-column>
      </el-table>

      <p v-if="handover.remark" class="rounded bg-slate-50 p-2 text-xs text-slate-600">交班备注：{{ handover.remark }}</p>
    </template>

    <MessageBizInfo v-else-if="!loading" :message="message"/>

    <div class="flex items-center gap-3 border-t pt-3">
      <el-button v-if="message.handleStatus === 0" v-perm="'portal:messages:edit'" :loading="closing"
                 type="primary" @click="closeTodo">
        已接手，办结本条待办
      </el-button>
      <span class="text-xs text-slate-400">患者已按班次自动转到你名下，这里确认的是「已核对病情与去向」。</span>
    </div>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from 'vue';
import {ElMessage} from 'element-plus';
import {getEmergencyHandoverDetail} from '@/api/emergency';
import {closeTodoMessage} from '@/api/system';
import MessageBizInfo from '@/components/his/MessageBizInfo.vue';

const props = defineProps({
  message: {type: Object, required: true},
});
const emit = defineEmits(['processed']);

const loading = ref(false);
const closing = ref(false);
const detail = ref(null);
const handover = computed(() => detail.value?.handover || {});
const items = computed(() => detail.value?.items || []);

const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(5, 16) : '');

const load = async () => {
  const id = props.message?.bizId;
  if (!id) return;
  loading.value = true;
  try {
    const res = await getEmergencyHandoverDetail(id);
    detail.value = res.data || null;
  } catch (e) {
    console.error('加载急诊交班详情失败', e);
    detail.value = null;
  } finally {
    loading.value = false;
  }
};

onMounted(load);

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
