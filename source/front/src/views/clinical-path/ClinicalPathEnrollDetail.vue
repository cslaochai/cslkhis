<template>
  <!-- 入径详情弹窗（工作区） -->
  <el-dialog v-model="visible" :title="`入径 ${detail?.enrollNo || ''}`" data-testid="cp-enroll-detail-dialog"
             width="1080px">
    <div v-if="detail" v-loading="detailLoading" class="space-y-3">
      <div class="flex items-center gap-5 text-sm text-slate-600 flex-wrap">
        <span>路径：<b class="text-slate-800">{{ detail.pathwayName }} {{ detail.version }}</b>（共 {{
            detail.totalDays
          }} 天）</span>
        <span>患者：<b class="text-slate-800">{{ detail.patientName }}</b>（{{ detail.patientNo }}）</span>
        <span>科室：{{ detail.deptName || '' }}</span>
        <span>入院时间：{{ detail.admitTime || '—' }}</span>
        <span>入径日期：<b class="text-slate-800">{{ detail.enrollDate }}</b></span>
        <span v-if="detail.timely === true"><el-tag size="small" type="success">24h内入径</el-tag></span>
        <span v-else-if="detail.timely === false"><el-tag size="small" type="warning">超24h入径</el-tag></span>
        <span v-if="detail.consentSigned === 1" class="text-emerald-700">知情同意已签</span>
        <span v-else-if="detail.consentSigned === 0" class="text-rose-600">知情同意未签</span>
        <span>来源：{{ enrollSourceLabel(detail.enrollSource) }}</span>
        <span>当前路径日：<b class="text-lg font-semibold text-sky-700">{{ detail.currentDay }}</b></span>
        <span>状态：<el-tag :type="enrollStatusTag(detail.status)" size="small">{{
            enrollStatusText(detail.status)
          }}</el-tag></span>
        <span class="ml-auto flex gap-2">
          <el-button v-if="canVariance(detail.status)" v-perm="'qc:clinicalPath:edit'" :icon="Plus" data-testid="cp-variance-btn"
                     plain size="small"
                     type="warning" @click="openVariance">登记变异</el-button>
          <el-button v-if="canFinish(detail.status)" v-perm="'qc:clinicalPath:edit'" :loading="actLoading" data-testid="cp-finish-btn" plain
                     size="small"
                     type="success" @click="onFinish">完成</el-button>
          <el-button v-if="canAbort(detail.status)" v-perm="'qc:clinicalPath:edit'" :icon="CircleClose" :loading="actLoading" data-testid="cp-abort-btn"
                     plain
                     size="small" type="danger" @click="onAbort">退径</el-button>
        </span>
      </div>
      <div v-if="detail.diagnosis" class="text-xs text-slate-500">入院诊断：{{ detail.diagnosis }}（入径依据）</div>

      <!-- 出院标准：条目来自出院评估的病种标准，达标状态只读展示，判定与签名在出院评估里做 -->
      <div class="rounded border border-slate-200 px-3 py-2">
        <div class="mb-1 flex items-center gap-3 text-xs">
          <span class="font-semibold text-slate-700">出院标准</span>
          <span v-if="criteriaLoading" class="text-slate-400">加载中…</span>
          <span v-else-if="!criteriaRows.length" class="text-slate-400">该诊断未配置出院标准项，走通用出院评估</span>
          <span v-else class="text-slate-500">
            必需 {{ requiredCount }} 项，已达标 {{ metCount }} 项
            <template v-if="pendingCount">，待确认 {{ pendingCount }} 项</template>
          </span>
        </div>
        <el-table v-if="criteriaRows.length" :data="criteriaRows" border data-testid="cp-discharge-criteria" max-height="220"
                  size="small">
          <el-table-column label="标准项" min-width="220" prop="criteriaName"/>
          <el-table-column align="center" label="要求" width="68">
            <template #default="{ row }">
              <el-tag :type="row.isRequired === 1 ? 'danger' : 'info'" effect="plain" size="small">
                {{ row.isRequired === 1 ? '必需' : '参考' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column align="center" label="结果" width="96">
            <template #default="{ row }">
              <el-tag v-if="row.met === true" size="small" type="success">达标</el-tag>
              <el-tag v-else-if="row.met === false" size="small" type="danger">未达标</el-tag>
              <el-tag v-else effect="plain" size="small" type="info">待确认</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="系统取值 / 依据" min-width="230">
            <template #default="{ row }">
              <span class="text-xs text-slate-500">{{ row.value || row.evidence || '尚未生成出院评估' }}</span>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <el-table :data="detail.steps || []" :row-class-name="({ row }) => (detail.status === ENROLL_STATUS.ENROLLED && row.dayNo === detail.currentDay ? 'bg-amber-50' : '')" border data-testid="cp-detail-steps" max-height="320"
                size="small">
        <el-table-column align="center" label="路径日" prop="dayNo" width="80"/>
        <el-table-column label="类型" width="110">
          <template #default="{ row }">{{ itemTypeText(row.itemType) }}</template>
        </el-table-column>
        <el-table-column label="项目" min-width="160" prop="itemName"/>
        <el-table-column label="路径要求" min-width="240" prop="content" show-overflow-tooltip/>
      </el-table>

      <div>
        <h4 class="font-semibold text-slate-800 mb-2">变异台账（{{ (detail.variances || []).length }} 条）</h4>
        <el-table :data="detail.variances || []" border data-testid="cp-variance-table" max-height="240" size="small">
          <el-table-column align="center" label="路径日" prop="dayNo" width="80"/>
          <el-table-column label="类型" width="130">
            <template #default="{ row }">
              <el-tag size="small" type="warning">{{ varianceTypeText(row.varianceType) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="变异原因" min-width="200" prop="varianceReason" show-overflow-tooltip/>
          <el-table-column label="处理措施" min-width="160" prop="handling" show-overflow-tooltip>
            <template #default="{ row }">{{ row.handling || '' }}</template>
          </el-table-column>
          <el-table-column label="发生日期" prop="occurredDate" width="105"/>
          <el-table-column label="登记人" prop="recorderName" width="90"/>
        </el-table>
        <div v-if="!(detail.variances || []).length" class="py-2 text-sm text-slate-400">暂无变异记录</div>
      </div>
      <div v-if="detail.abortReason" class="text-xs text-red-600">退径留痕：{{ detail.abortReason }}（{{
          detail.finishBy
        }} {{ detail.finishDate }}）
      </div>
    </div>
  </el-dialog>

  <!-- 登记变异（与详情弹框并列的子弹框，保存后重取详情刷新变异台账） -->
  <ClinicalPathVarianceEdit v-model="varVisible" :default-day-no="detail?.currentDay" :enroll-id="detail?.id"
                            :max-days="detail?.totalDays" :variance-type-dict="varianceTypeDict"
                            @saved="onVarianceSaved"/>
</template>

<script setup>
/**
 * 入径详情工作区：步骤执行到哪一天、变异台账、完成/退径都在这里，
 * 所以组件按 id 自取 getEnrollDetail，动作成功后重取本详情并通知页面刷新台账。
 * 完成/退径仍用 ElMessageBox 确认（口径不变：确认弹框不拆组件）。
 */
import {computed, ref, watch} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {CircleClose, Plus} from '@element-plus/icons-vue';
import {abortEnroll, finishEnroll, getDischargeCriteriaStatus, getEnrollDetail} from '@/api/pathway';
import {dictLabelText} from '@/lib/utils';
import {
  canAbort,
  canFinish,
  canVariance,
  ENROLL_STATUS,
  enrollSourceLabel,
  enrollStatusTag,
} from '@/lib/pathway';
import ClinicalPathVarianceEdit from './ClinicalPathVarianceEdit.vue';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [String, Number], default: ''},
  // 状态/项目类型/变异类型文案与列表同一份字典，由页面加载一次传下来
  enrollStatusDict: {type: Array, default: () => []},
  itemTypeDict: {type: Array, default: () => []},
  varianceTypeDict: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'saved', 'changed']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const enrollStatusText = (v) => dictLabelText(props.enrollStatusDict, v);
const itemTypeText = (v) => dictLabelText(props.itemTypeDict, v);
const varianceTypeText = (v) => dictLabelText(props.varianceTypeDict, v);

const detailLoading = ref(false);
const actLoading = ref(false);
const detail = ref(null);

// ---- 出院标准（只读；达标结果取自已签的出院评估单） ----
const criteriaLoading = ref(false);
const criteriaRows = ref([]);
const requiredCount = computed(() => criteriaRows.value.filter((r) => r.isRequired === 1).length);
const metCount = computed(() => criteriaRows.value.filter((r) => r.isRequired === 1 && r.met === true).length);
const pendingCount = computed(() => criteriaRows.value.filter((r) => r.met == null).length);

const loadCriteria = async (admissionId) => {
  if (!admissionId) {
    criteriaRows.value = [];
    return;
  }
  criteriaLoading.value = true;
  try {
    const res = await getDischargeCriteriaStatus(admissionId);
    if (res.code === 200)
      criteriaRows.value = res.data || [];
  } catch (e) {
    console.error(e);
  } finally {
    criteriaLoading.value = false;
  }
};

const loadDetail = async () => {
  detailLoading.value = true;
  try {
    const res = await getEnrollDetail(props.id);
    if (res.code === 200)
      detail.value = res.data;
    await loadCriteria(detail.value?.admissionId);
  } catch (e) {
    console.error(e);
    
  } finally {
    detailLoading.value = false;
  }
};

watch(visible, async (open) => {
  if (!open || !props.id) return;
  detail.value = null;
  await loadDetail();
});

// ---- 登记变异 ----
const varVisible = ref(false);
const openVariance = () => {
  if (!detail.value?.id)
    return;
  varVisible.value = true;
};
const onVarianceSaved = async () => {
  await loadDetail();
  emit('saved');
};

const onFinish = async () => {
  if (!detail.value?.id)
    return;
  // 路径日未走满总日数即提前完成：必须填写提前完成说明（后端同样校验）
  const early = detail.value.currentDay != null && detail.value.totalDays != null
      && Number(detail.value.currentDay) < Number(detail.value.totalDays);
  try {
    let reason;
    if (early) {
      const {value} = await ElMessageBox.prompt(
          `当前为第 ${detail.value.currentDay} 路径日（共 ${detail.value.totalDays} 天），提前完成须填写说明。`,
          '提前完成说明（必填）', {
            confirmButtonText: '确认完成',
            cancelButtonText: '取消',
            inputPattern: /\S+/,
            inputErrorMessage: '请填写提前完成说明',
          });
      reason = value.trim();
    } else {
      await ElMessageBox.confirm('确认该患者完成临床路径？有变异记录不挡完成（完成=按计划走完或临床认可结局）。', '路径完成', {
        confirmButtonText: '确认完成',
        cancelButtonText: '取消'
      });
    }
    actLoading.value = true;
    const res = await finishEnroll({id: detail.value.id, reason});
    if (res.code === 200) {
      ElMessage.success('已完成');
      await loadDetail();
      emit('changed');
    } 
  } catch (e) {
    if (e !== 'cancel' && e?.message !== 'cancel')
      console.error(e);
  } finally {
    actLoading.value = false;
  }
};
const onAbort = async () => {
  if (!detail.value?.id)
    return;
  try {
    const {value} = await ElMessageBox.prompt('确认退出临床路径？退径后转非路径管理，该住院记录可重新入径。', '退径原因（必填）', {
      confirmButtonText: '确认退径',
      cancelButtonText: '取消',
      inputPattern: /\S+/,
      inputErrorMessage: '退径原因必填'
    });
    actLoading.value = true;
    const res = await abortEnroll({id: detail.value.id, reason: value.trim()});
    if (res.code === 200) {
      ElMessage.success('已退径');
      await loadDetail();
      emit('changed');
    } 
  } catch (e) {
    if (e !== 'cancel' && e?.message !== 'cancel')
      console.error(e);
  } finally {
    actLoading.value = false;
  }
};
</script>
