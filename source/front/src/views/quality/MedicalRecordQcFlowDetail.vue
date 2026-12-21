<template>
  <el-dialog v-model="visible" data-testid="g18-drawer" title="三级质控流转详情" width="560px">
    <div v-loading="flowDetailLoading">
      <template v-if="flowDetail">
        <div class="grid grid-cols-2 gap-2 text-sm">
          <div><span class="text-slate-400">流转单号：</span>{{ flowDetail.flowNo }}</div>
          <div><span class="text-slate-400">状态：</span>
            <el-tag :type="flowStatusTag(flowDetail.flowStatus)" data-testid="g18-drawer-status" size="small">
              {{ flowStatusText(flowDetail.flowStatus) }}
            </el-tag>
          </div>
          <div><span class="text-slate-400">患者：</span>{{ flowDetail.patientName }}</div>
          <div><span class="text-slate-400">科室：</span>{{ flowDetail.deptName || '' }}</div>
          <div><span class="text-slate-400">当前级：</span>{{ flowDetail.currentLevelText }}</div>
          <div class="col-span-2"><span class="text-slate-400">终审定级：</span>
            <template v-if="flowDetail.grade">
              <span data-testid="g18-drawer-grade">{{ flowGradeText(flowDetail.grade) }}</span><span
                v-if="flowDetail.finalScore !== null && flowDetail.finalScore !== undefined">（{{
                flowDetail.finalScore
              }} 分）</span>
              <span class="ml-2 text-xs text-slate-500">{{ flowDetail.finalBy }}<template
                  v-if="flowDetail.finalTime"> · {{ fmtTime(flowDetail.finalTime) }}</template></span>
            </template>
            <span v-else class="text-slate-400">未定级</span>
          </div>
          <div class="col-span-2 rounded border border-slate-200 px-2 py-1 text-xs" data-testid="g18-base">
            <span class="text-slate-400">机器质控：</span>
            <template v-if="flowDetail.baseQcId">
              <span class="font-medium text-slate-700">{{ flowDetail.baseScore ?? '—' }} 分</span>
              <span class="ml-1 text-slate-500">/ {{ flowDetail.baseErrorCount ?? 0 }} 条缺陷</span>
              <el-tag v-if="flowDetail.baseSeverityMax >= 3" class="ml-1" size="small" type="danger">含否决项</el-tag>
              <span v-if="flowDetail.baseSummary" class="ml-2 text-slate-500">{{ flowDetail.baseSummary }}</span>
            </template>
            <span v-else class="text-slate-400">无机器质控单（按人工全量审核）</span>
          </div>
        </div>
        <div v-if="flowDetail.flowStatus === 5"
             class="mt-3 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-700"
             data-testid="g18-rework-box">
          <p class="font-medium">整改中（{{ flowDetail.returnLevelText }}退回）</p>
          <p class="mt-1">缺陷：{{ flowDetail.returnReason }}</p>
          <p class="mt-1">要求：{{ flowDetail.returnRequirement }}<span
              v-if="flowDetail.returnDeadline">（期限 {{ flowDetail.returnDeadline }}）</span></p>
        </div>

        <!-- 缺陷清单：机器命中的（随 base_qc_id 快照）+ 各级人工补录的，同表混排 -->
        <div class="mt-3 rounded-lg border border-slate-200 p-3" data-testid="g18-issues">
          <div class="flex items-center justify-between">
            <p class="text-sm font-medium text-slate-700">缺陷清单（机器 + 人工，共 {{ flowIssues.length }} 条）</p>
            <el-button v-if="flowDetail.flowStatus !== 4" v-perm="'qc:recordQc:edit'" data-testid="g18-issue-toggle"
                       size="small" text type="primary" @click="issueFormVisible = !issueFormVisible">
              {{ issueFormVisible ? '收起' : '补录缺陷' }}
            </el-button>
          </div>
          <el-table :data="flowIssues" class="mt-2" max-height="220" size="small">
            <el-table-column label="来源" width="86">
              <template #default="{ row }">
                <el-tag :type="row.source === 2 ? 'warning' : 'info'" size="small">{{ row.sourceText }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="问题" min-width="140" prop="ruleName"/>
            <el-table-column label="维度" prop="dimensionText" width="70"/>
            <el-table-column label="严重度" width="74">
              <template #default="{ row }">
                <span
                    :class="row.severity >= 3 ? 'text-red-600' : (row.severity === 2 ? 'text-amber-600' : 'text-slate-500')">{{
                    row.severityText
                  }}</span>
              </template>
            </el-table-column>
            <el-table-column label="扣分" prop="deduct" width="54"/>
            <el-table-column label="描述" min-width="200" prop="errorDetail" show-overflow-tooltip/>
          </el-table>
          <div v-if="issueFormVisible" class="mt-2 rounded border border-slate-200 bg-slate-50 p-2"
               data-testid="g18-issue-form">
            <div class="flex flex-wrap gap-2">
              <el-input v-model="issueForm.ruleName" placeholder="问题名称（如 主诊断与性别不符）" style="width: 240px"/>
              <el-select v-model="issueForm.dimension" placeholder="维度" style="width: 100px">
                <el-option :value="1" label="完整性"/>
                <el-option :value="2" label="规范性"/>
                <el-option :value="3" label="逻辑性"/>
              </el-select>
              <el-select v-model="issueForm.severity" placeholder="严重度" style="width: 110px">
                <el-option :value="1" label="提示"/>
                <el-option :value="2" label="重要"/>
                <el-option :value="3" label="否决"/>
              </el-select>
              <el-input-number v-model="issueForm.deduct" :max="100" :min="0" placeholder="扣分" style="width: 96px"/>
            </div>
            <el-input v-model="issueForm.errorDetail" :rows="2" class="mt-2" placeholder="缺陷描述（必填，写清哪里不对）"
                      type="textarea"/>
            <el-input v-model="issueForm.suggestion" class="mt-2" placeholder="整改建议（可空）"/>
            <div class="mt-2 flex justify-end">
              <el-button :loading="issueBusy" data-testid="g18-issue-save" size="small" type="primary"
                         @click="doAddIssue">保存缺陷
              </el-button>
            </div>
          </div>
        </div>

        <!-- 分级操作：按钮显隐按 flowStatus / currentLevel，状态判断在后端 -->
        <div class="mt-4 rounded-lg border border-slate-200 bg-slate-50 p-3">
          <el-input v-model="flowOpinion" data-testid="g18-opinion" placeholder="审核 / 整改意见（可空）"/>
          <template v-if="flowDetail.flowStatus === 1 || flowDetail.flowStatus === 2">
            <div class="mt-2 flex gap-2">
              <el-button v-perm="'qc:recordQc:edit'" :loading="flowBusy" data-testid="g18-approve" size="small"
                         type="primary" @click="doApprove">
                通过，送{{ flowDetail.currentLevel === 1 ? '病案室' : '医务处' }}
              </el-button>
            </div>
            <el-input v-model="flowDefect" :rows="2" class="mt-2" data-testid="g18-defect" placeholder="缺陷明细（退回必填）"
                      type="textarea"/>
            <el-input v-model="flowRequirement" class="mt-2" data-testid="g18-requirement"
                      placeholder="整改要求（退回必填）"/>
            <div class="mt-2 flex items-center gap-2">
              <el-date-picker v-model="flowDeadline" placeholder="整改期限（可空）" style="width: 180px"
                              type="date" value-format="YYYY-MM-DD"/>
              <el-button v-perm="'qc:recordQc:edit'" :loading="flowBusy" data-testid="g18-return" size="small"
                         type="warning" @click="doReturn">退回整改
              </el-button>
            </div>
          </template>
          <template v-else-if="flowDetail.flowStatus === 5">
            <el-button v-perm="'qc:recordQc:edit'" :loading="flowBusy" class="mt-2" data-testid="g18-resubmit" size="small"
                       type="primary" @click="doResubmit">整改完成，提交{{ flowDetail.currentLevelText }}
            </el-button>
          </template>
          <template v-else-if="flowDetail.flowStatus === 3">
            <div class="mt-2 flex items-center gap-2">
              <el-select v-model="flowGrade" data-testid="g18-grade" placeholder="定级（必填）" style="width: 130px">
                <el-option :value="1" label="甲级"/>
                <el-option :value="2" label="乙级"/>
                <el-option :value="3" label="丙级"/>
              </el-select>
              <el-input-number v-model="flowScore" :max="flowDetail.baseScore ?? 100" :min="0"
                               data-testid="g18-score" placeholder="评分" style="width: 120px"/>
            </div>
            <p v-if="flowDetail.baseScore !== null && flowDetail.baseScore !== undefined" class="mt-1 text-xs text-slate-500">
              机器分 {{ flowDetail.baseScore }} 为基线，只能往下调（不填即沿用机器分）；机器已扣的缺陷不能靠加分补回来。
            </p>
            <el-button v-perm="'qc:recordQc:edit'" :loading="flowBusy" class="mt-2" data-testid="g18-final" size="small"
                       type="primary" @click="doFinal">终审通过（终态）
            </el-button>
          </template>
          <div v-else-if="flowDetail.flowStatus === 4" class="mt-2 text-xs text-slate-500">
            已终审通过（{{ flowGradeText(flowDetail.grade) }}）——终态，不可再操作。
          </div>
        </div>

        <!-- 时间线 -->
        <p class="mt-4 mb-2 text-sm font-medium text-slate-700">流转时间线</p>
        <el-timeline>
          <el-timeline-item v-for="a in flowActions" :key="a.id" :timestamp="fmtTime(a.actionTime)" placement="top">
            <p class="text-sm"><span class="font-medium text-slate-700">{{ a.actionText }}</span><span
                class="ml-1 text-xs text-slate-400">{{ a.levelText }} · {{ a.operatorName }}</span></p>
            <p v-if="a.opinion" class="text-xs text-slate-500">{{ a.opinion }}</p>
            <p v-if="a.defectDetail" class="text-xs text-amber-600">缺陷：{{ a.defectDetail }}</p>
            <p v-if="a.requirement" class="text-xs text-amber-600">要求：{{ a.requirement }}</p>
          </el-timeline-item>
        </el-timeline>
      </template>
    </div>
  </el-dialog>
</template>

<script setup>
// 三级质控流转详情抽屉：按 id 自取数（时间线 + 分级操作），操作成功后 emit('saved') 由页面关抽屉、刷新并重开
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {
  addQcFlowIssue,
  approveQcFlow,
  finalQcFlow,
  getQcFlowActions,
  getQcFlowDetail,
  resubmitQcFlow,
  returnQcFlow,
} from '@/api/qualityControl';
import {flowGradeText, flowStatusTag, flowStatusText} from '@/lib/recordQcFlow';
import {fmtTime} from '@/lib/quality';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [Number, String], default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const flowDetailLoading = ref(false);
const flowDetail = ref(null);
const flowActions = ref([]);
const flowBusy = ref(false);
const flowOpinion = ref('');
const flowDefect = ref('');
const flowRequirement = ref('');
const flowDeadline = ref('');
const flowGrade = ref(undefined);
const flowScore = ref(undefined);

// 缺陷清单：机器命中 + 人工补录（后端 loadIssues 混排好，这里只渲染）
const flowIssues = computed(() => flowDetail.value?.issues || []);
const issueFormVisible = ref(false);
const issueBusy = ref(false);
const issueForm = ref(emptyIssueForm());

function emptyIssueForm() {
  return {ruleName: '', dimension: 3, severity: 2, deduct: undefined, errorDetail: '', suggestion: ''};
}

const load = async () => {
  flowDetailLoading.value = true;
  flowOpinion.value = '';
  flowDefect.value = '';
  flowRequirement.value = '';
  flowDeadline.value = '';
  flowGrade.value = undefined;
  flowScore.value = undefined;
  issueFormVisible.value = false;
  issueForm.value = emptyIssueForm();
  try {
    const [d, a] = await Promise.all([getQcFlowDetail(props.id), getQcFlowActions(props.id)]);
    flowDetail.value = d.data;
    flowActions.value = a.data || [];
    // 终审评分默认取机器分（基线），医务处只需在下调时改
    flowScore.value = d.data?.baseScore ?? undefined;
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    console.error(e);
  } finally {
    flowDetailLoading.value = false;
  }
};

watch(visible, (open) => {
  if (open && props.id)
    load();
});

const doApprove = async () => {
  flowBusy.value = true;
  try {
    await approveQcFlow({flowId: flowDetail.value.id, opinion: flowOpinion.value || undefined});
    ElMessage.success('审核通过，已送下一级');
    emit('saved');
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    flowBusy.value = false;
  }
};
const doReturn = async () => {
  if (!flowDefect.value.trim() || !flowRequirement.value.trim()) {
    ElMessage.warning('缺陷明细与整改要求必填——退回必须写清缺陷');
    return;
  }
  flowBusy.value = true;
  try {
    await returnQcFlow({
      flowId: flowDetail.value.id,
      defectDetail: flowDefect.value,
      requirement: flowRequirement.value,
      returnDeadline: flowDeadline.value || undefined,
      opinion: flowOpinion.value || undefined,
    });
    ElMessage.success('已退回整改');
    emit('saved');
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    flowBusy.value = false;
  }
};
const doResubmit = async () => {
  flowBusy.value = true;
  try {
    await resubmitQcFlow({flowId: flowDetail.value.id, opinion: flowOpinion.value || undefined});
    ElMessage.success('整改已提交');
    emit('saved');
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    flowBusy.value = false;
  }
};
const doFinal = async () => {
  if (!flowGrade.value) {
    ElMessage.warning('终审必须定级（甲/乙/丙）');
    return;
  }
  flowBusy.value = true;
  try {
    await finalQcFlow({
      flowId: flowDetail.value.id,
      grade: flowGrade.value,
      // 未填就沿用机器分（后端同样按基线兜底，两边口径一致）
      finalScore: flowScore.value ?? flowDetail.value.baseScore ?? undefined,
      finalOpinion: flowOpinion.value || undefined,
    });
    ElMessage.success('终审通过');
    emit('saved');
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    console.error(e);
  } finally {
    flowBusy.value = false;
  }
};

// 人工补录缺陷：就地刷新详情，不关抽屉（审核还要继续）
const doAddIssue = async () => {
  const f = issueForm.value;
  if (!f.ruleName.trim() || !f.errorDetail.trim()) {
    ElMessage.warning('问题名称与缺陷描述必填');
    return;
  }
  issueBusy.value = true;
  try {
    await addQcFlowIssue({
      flowId: flowDetail.value.id,
      ruleName: f.ruleName.trim(),
      dimension: f.dimension,
      severity: f.severity,
      deduct: f.deduct ?? undefined,
      errorDetail: f.errorDetail.trim(),
      suggestion: f.suggestion.trim() || undefined,
    });
    ElMessage.success('缺陷已补录');
    issueFormVisible.value = false;
    issueForm.value = emptyIssueForm();
    const [d, a] = await Promise.all([getQcFlowDetail(props.id), getQcFlowActions(props.id)]);
    flowDetail.value = d.data;
    flowActions.value = a.data || [];
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    console.error(e);
  } finally {
    issueBusy.value = false;
  }
};
</script>
