<template>
  <!-- 详情 -->
  <el-dialog v-model="visible" class="op-detail-dialog" data-testid="p4-op-detail-dialog" title="手术详情" width="900px">
    <div v-if="detail" class="space-y-4">
      <div class="flex items-center gap-3">
        <el-icon class="text-slate-400">
          <Scissor/>
        </el-icon>
        <span class="text-lg font-semibold text-slate-900">{{ text(detail.applyNo) }}</span>
        <el-tag :type="statusTagType(detail.operationStatus)" size="small">
          {{ text(detail.operationStatusText) }}
        </el-tag>
      </div>
      <el-descriptions :column="2" border label-width="112px">
        <el-descriptions-item label="患者">{{ text(detail.patientName) }}</el-descriptions-item>
        <el-descriptions-item label="入院号">{{ text(detail.admissionNo) }}</el-descriptions-item>
        <el-descriptions-item label="申请科室">{{ text(detail.applyDeptName) }}</el-descriptions-item>
        <el-descriptions-item label="申请时床位">{{ applyBedText }}</el-descriptions-item>
        <el-descriptions-item label="申请医生">{{ text(detail.applyDoctorName) }}</el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ fmt(detail.applyTime) }}</el-descriptions-item>
        <el-descriptions-item label="拟施手术">{{ text(detail.plannedOperationName) }}</el-descriptions-item>
        <el-descriptions-item label="手术编码">{{ text(detail.plannedOperationCode) }}</el-descriptions-item>
        <el-descriptions-item label="手术级别">{{ text(detail.operationLevelText) }}</el-descriptions-item>
        <el-descriptions-item label="切口等级">{{ text(detail.incisionLevelText) }}</el-descriptions-item>
        <el-descriptions-item label="麻醉方式">{{ text(detail.anesthesiaTypeText) }}</el-descriptions-item>
        <el-descriptions-item label="急诊 / 主次">
          {{ text(detail.isEmergencyText) }} / {{ text(detail.isMainText) }}
        </el-descriptions-item>
        <el-descriptions-item :span="2" label="术前诊断">{{ text(detail.preopDiagnosis) }}</el-descriptions-item>
        <el-descriptions-item :span="2" label="手术指征">{{ text(detail.operationReason) }}</el-descriptions-item>
        <el-descriptions-item label="手术间">{{ text(detail.operationRoom) }}</el-descriptions-item>
        <el-descriptions-item label="计划时段">{{ text(detail.plannedTimeText) }}</el-descriptions-item>
        <el-descriptions-item label="主刀医师">{{ text(detail.surgeonName) }}</el-descriptions-item>
        <el-descriptions-item label="助手">{{ text(detail.assistantName) }}</el-descriptions-item>
        <el-descriptions-item label="麻醉医师">{{ text(detail.anesthetistName) }}</el-descriptions-item>
        <el-descriptions-item label="排台人 / 时间">{{ scheduleText }}</el-descriptions-item>
        <el-descriptions-item :span="2" label="术前核对">
          <span>{{ detail.preopCheckItems ? detail.preopCheckItemsText : '尚未核对' }}</span>
          <span v-if="detail.preopCheckDoctorName" class="ml-2 text-xs text-slate-400">
            {{ detail.preopCheckDoctorName }} · {{ fmt(detail.preopCheckTime) }}
          </span>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.preopNote" :span="2" label="核对异常说明">
          {{ detail.preopNote }}
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.actualOperationName" :span="2" label="实际手术">
          {{ detail.actualOperationName }}
          <span class="ml-2 text-xs text-slate-400">
            {{ fmt(detail.operationStartTime) }} ~ {{ fmt(detail.operationEndTime) }}
            （{{ text(detail.durationText) }}）
          </span>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.bloodLoss !== undefined && detail.bloodLoss !== null" label="术中出血量">
          {{ detail.bloodLoss }} ml
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.specimenSent" label="标本送检">{{
            detail.specimenSent
          }}
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.intraopFindings" :span="2" label="术中所见">
          {{ detail.intraopFindings }}
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.intraopProcedure" :span="2" label="手术经过">
          {{ detail.intraopProcedure }}
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.postopNote" :span="2" label="术后处理">
          {{ detail.postopNote }}
        </el-descriptions-item>
        <el-descriptions-item :span="2" label="病历回写">
          <span>{{ text(detail.recordNo) }}</span>
          <span v-if="detail.recordNo && !detail.operationId" class="ml-2 text-xs text-red-600">明细缺失</span>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.cancelReason" :span="2" label="取消原因">
          {{ detail.cancelReason }}（{{ text(detail.cancelDoctorName) }} {{ fmt(detail.cancelTime) }}）
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.remark" :span="2" label="备注">{{ detail.remark }}</el-descriptions-item>
      </el-descriptions>

      <!-- 器械包：排台定版按术式带出，供应室配包/发放，手术间签收；没有包时整块不显示 -->
      <div v-if="demandRows.length" class="rounded-lg border border-slate-200 px-3 py-2" data-testid="p4-op-cssd-packs">
        <div class="mb-2 flex items-center gap-2 text-sm font-medium text-slate-700">
          <el-icon class="text-slate-400">
            <Box/>
          </el-icon>
          器械包
        </div>
        <div class="flex flex-wrap gap-2">
          <el-tag v-for="d in demandRows" :key="d.id" :type="demandTagType(d.status)" effect="plain">
            {{ text(d.packName) }} · {{ text(d.statusText) }}<template v-if="d.packNo"> · {{ d.packNo }}</template>
          </el-tag>
        </div>
      </div>
    </div>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {Box, Scissor} from '@element-plus/icons-vue';
import {getOperationApplyDetail} from '@/api/inpatientOperation';
import {cssdDemandListByApply} from '@/api/cssdDemand';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [String, Number], default: ''},
  // 父页面把当前行一并传进来，打开瞬间不闪白
  row: {type: Object, default: null},
});

const emit = defineEmits(['update:modelValue']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const fmt = (v) => (v ? String(v).replace('T', ' ') : '');
const text = (v) => (v === null || v === undefined || v === '' ? '' : String(v));
const statusTagType = (status) => {
  if (status === 0)
    return 'info';
  if (status === 1)
    return 'warning';
  if (status === 2)
    return 'primary';
  if (status === 3)
    return 'success';
  return 'info';
};

const detail = ref(null);

// 器械包需求单：这台手术该备哪几只包、到没到、谁签的
const demandRows = ref([]);
const demandTagType = (status) => {
  if (status === 0) return 'info';
  if (status === 1 || status === 2) return 'warning';
  if (status === 3) return 'success';
  return 'info';
};
const loadDemand = async () => {
  try {
    const res = await cssdDemandListByApply(props.id);
    demandRows.value = res.code === 200 ? (res.data || []) : [];
  } catch (e) {
    console.error('加载器械包失败', e);
    demandRows.value = [];
  }
};

/** 床位：病区与床号都可能缺，缺哪段就少哪段，不留孤零零的「床」字 */
const applyBedText = computed(() => {
  const ward = text(detail.value?.applyWardName);
  const bed = text(detail.value?.applyBedNo);
  if (!ward && !bed) return '';
  return [ward, bed ? `${bed}床` : ''].filter(Boolean).join(' ');
});
/** 排台人 / 时间：两边都空时整格留空，不渲染孤立的斜杠 */
const scheduleText = computed(() => {
  const who = text(detail.value?.scheduleDoctorName);
  const when = fmt(detail.value?.scheduleTime);
  if (!who && !when) return '';
  return [who, when].filter(Boolean).join(' / ');
});

watch(visible, async (open) => {
  if (!open) return;
  detail.value = props.row || null;
  demandRows.value = [];
  if (!props.id) return;
  try {
    const res = await getOperationApplyDetail(props.id);
    detail.value = (res.data || props.row);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
  loadDemand();
});
</script>
