<template>
  <!-- 模板详情（只读） -->
  <el-dialog v-model="visible" :title="`模板 ${tplView?.pathwayName || ''} ${tplView?.version || ''}`"
             width="900px">
    <div v-if="tplView" class="space-y-3">
      <div class="flex items-center gap-6 text-sm text-slate-600 flex-wrap">
        <span>编码：<b class="text-slate-800">{{ tplView.pathwayCode }}</b></span>
        <span>科室：<b class="text-slate-800">{{ tplView.deptName || '' }}</b></span>
        <span>总日数：<b class="text-slate-800">{{ tplView.totalDays }}</b></span>
        <span>状态：<el-tag :type="pathwayStatusTag(tplView.status)" size="small">{{
            statusText(tplView.status)
          }}</el-tag></span>
        <span>适用病种：{{ tplView.diagnosis || '' }}</span>
        <span>准入ICD-10：<b class="text-slate-800">{{ tplView.icd10Prefix || '—' }}</b></span>
      </div>
      <div v-if="tplView.enrollCriteria || tplView.excludeCriteria"
           class="grid grid-cols-2 gap-3 rounded border border-slate-200 bg-slate-50 px-3 py-2 text-xs text-slate-600">
        <div><span class="font-semibold text-slate-700">准入标准：</span>{{ tplView.enrollCriteria || '—' }}</div>
        <div><span class="font-semibold text-slate-700">排除标准：</span>{{ tplView.excludeCriteria || '—' }}</div>
      </div>

      <!-- 出院标准：文本版对应国家路径文本「出院标准」一节，可核对项取自出院评估的病种标准 -->
      <div class="rounded border border-slate-200 px-3 py-2">
        <div class="mb-1 flex items-center gap-2 text-xs">
          <span class="font-semibold text-slate-700">出院标准</span>
          <span v-if="!criteriaRows.length" class="text-slate-400">未配置可核对项，走通用出院评估</span>
        </div>
        <div v-if="tplView.dischargeCriteriaText" class="mb-2 text-xs leading-5 text-slate-600">
          {{ tplView.dischargeCriteriaText }}
        </div>
        <div v-else class="mb-2 text-xs text-slate-400">未填写出院标准文本</div>
        <el-table v-if="criteriaRows.length" :data="criteriaRows" border max-height="220" size="small">
          <el-table-column label="标准项" min-width="220" prop="criteriaName"/>
          <el-table-column align="center" label="要求" width="72">
            <template #default="{ row }">
              <el-tag :type="row.isRequired === 1 ? 'danger' : 'info'" effect="plain" size="small">
                {{ row.isRequired === 1 ? '必需' : '参考' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="90">
            <template #default="{ row }">{{ criteriaTypeText(row.itemType) }}</template>
          </el-table-column>
        </el-table>
      </div>
      <el-table :data="tplView.steps || []" border max-height="420" size="small">
        <el-table-column align="center" label="路径日" prop="dayNo" width="80"/>
        <el-table-column label="类型" width="110">
          <template #default="{ row }">{{ itemTypeText(row.itemType) }}</template>
        </el-table-column>
        <el-table-column label="项目" min-width="170">
          <template #default="{ row }">
            {{ row.itemName }}
            <el-tag v-if="row.criteriaCode" class="ml-1" effect="plain" size="small" type="warning">出院标准</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="路径要求" min-width="260" prop="content" show-overflow-tooltip/>
      </el-table>
    </div>
  </el-dialog>
</template>

<script setup>
/**
 * 路径模板详情（只读）：步骤清单不在列表行里，组件按 id 自取 getPathwayDetail。
 */
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getPathwayDetail} from '@/api/pathway';
import {dictLabelText} from '@/lib/utils';
import {pathwayStatusTag} from '@/lib/pathway';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [String, Number], default: ''},
  // 状态/项目类型文案与列表同一份字典，由页面加载一次传下来
  statusDict: {type: Array, default: () => []},
  itemTypeDict: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const statusText = (v) => dictLabelText(props.statusDict, v);
const itemTypeText = (v) => dictLabelText(props.itemTypeDict, v);

/** 出院标准项类型文案（与住院出院评估同一口径，不在前端另立字典） */
const CRITERIA_TYPE_TEXT = {
  1: '体温/生命体征', 2: '疗程', 3: '给药途径', 4: '管路',
  5: '检验影像', 6: '评分', 7: '人工确认',
};
const criteriaTypeText = (v) => CRITERIA_TYPE_TEXT[v] || '—';

const tplView = ref(null);
const criteriaRows = computed(() => tplView.value?.dischargeCriteria || []);

const loadDetail = async () => {
  try {
    const res = await getPathwayDetail(props.id);
    if (res.code === 200)
      tplView.value = res.data;
    
  } catch (e) {
    console.error(e);
    
  }
};

watch(visible, async (open) => {
  if (!open || !props.id) return;
  tplView.value = null;
  await loadDetail();
});
</script>
