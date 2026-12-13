<template>
  <div class="operation-count-page" data-testid="operation-count-view">
    <!-- 台次清单：器械清点是「一台一单」，所以入口必须先是今天的台次，
         护士按台次建单、按台次签三轮；只给一个下拉框选申请单，屏上就是一片空白。 -->
    <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <div class="mb-3 flex flex-wrap items-center gap-3">
        <el-date-picker v-model="queryDate" :clearable="false" data-testid="g15-count-date" placeholder="手术日期"
                        type="date" value-format="YYYY-MM-DD" @change="loadApplies"/>
        <el-select v-model="roomFilter" class="!w-40" clearable data-testid="g15-count-room" placeholder="全部手术间">
          <el-option v-for="r in roomOptions" :key="r" :label="r" :value="r"/>
        </el-select>
        <el-input v-model="keyword" class="!w-56" clearable data-testid="g15-count-keyword"
                  placeholder="患者 / 术式">
          <template #prefix>
            <el-icon>
              <Search/>
            </el-icon>
          </template>
        </el-input>
        <el-checkbox v-model="onlyNeedCount" data-testid="g15-count-only-need">只看需要清点的台（二级及以上）</el-checkbox>
        <div class="flex-1"/>
        <el-button :icon="Refresh" data-testid="g15-count-refresh" @click="reload">刷新</el-button>
        <el-button v-perm="'ipd:operationCount:add'" :disabled="!countApplyId" :icon="Plus"
                   data-testid="g15-count-create" type="primary" @click="openCountCreate">
          建立清点单
        </el-button>
      </div>

      <el-table v-loading="applyLoading" :data="pageRows" border data-testid="g15-count-apply-table"
                highlight-current-row row-key="id" size="small" style="width: 100%" @row-click="selectRow">
        <el-table-column label="时间" width="70">
          <template #default="{ row }">{{ hhmm(row.plannedStartTime) }}</template>
        </el-table-column>
        <el-table-column label="手术间" prop="operationRoom" width="100"/>
        <el-table-column label="患者" width="90" prop="patientName"/>
        <el-table-column label="术式" min-width="200" show-overflow-tooltip prop="plannedOperationName"/>
        <el-table-column label="级别" width="72">
          <template #default="{ row }">{{ text(row.operationLevelText) || levelText(row.operationLevel) }}</template>
        </el-table-column>
        <!-- 台次状态只用文字着色，不用 el-tag：表格每页重渲染时 tag 的入场动画会让整列看起来是空的 -->
        <el-table-column label="台次状态" width="96">
          <template #default="{ row }">
            <span :class="['text-[12px]', statusClass(row.operationStatus)]">
              {{ text(row.operationStatusText) || statusText(row.operationStatus) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="清点单" width="132">
          <template #default="{ row }">
            <span v-if="!needCount(row)" class="text-[12px] text-slate-400">一级不需清点</span>
            <span v-else-if="sheetOf(row.id) === undefined" class="text-[12px] text-slate-400">查询中…</span>
            <span v-else-if="sheetOf(row.id) === null" class="text-[12px] font-medium text-red-500">待建单</span>
            <span v-else class="text-[12px] text-slate-700">{{ sheetOf(row.id).countNo }}</span>
          </template>
        </el-table-column>
        <!-- 三轮用三个小圆点表示：签过是绿的、没签是灰的，差异轮次亮红点，鼠标悬停看阶段名 -->
        <el-table-column label="清点进度" width="150">
          <template #default="{ row }">
            <div v-if="needCount(row) && sheetOf(row.id)" class="flex items-center gap-2">
              <span v-for="n in 3" :key="n" :title="phaseTitle(row.id, n)"
                    :class="['phase-dot', phaseClass(row.id, n)]"/>
              <span v-if="sheetOf(row.id).status === 2" class="text-[12px] font-medium text-red-600">有差异</span>
              <span v-else class="text-[12px] text-slate-500">{{ phaseDoneText(row.id) }}</span>
            </div>
            <span v-else class="text-[12px] text-slate-300">—</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="mt-3 flex items-center justify-between">
        <div class="text-[12px] text-slate-500">
          今日 {{ applies.length }} 台，其中需要器械清点（二级及以上）{{ needCountRows.length }} 台
        </div>
        <el-pagination v-model:current-page="page" :page-size="pageSize" :total="filteredRows.length"
                       layout="total, prev, pager, next" small/>
      </div>
    </div>

    <!-- 选中台次的清点单 -->
    <div class="mt-4 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <div v-if="!countApplyId" class="py-8 text-center text-sm text-slate-400" data-testid="g15-count-empty">
        点上面的一台手术看它的清点单。二级及以上手术必须先建单，并走完术前 → 关体前 → 关体后三轮，才能登记手术完成；
        一旦建了单，三轮对不上会锁死完成登记。
      </div>

      <div v-else-if="!countRow" v-loading="countLoading" class="py-8 text-center text-sm text-slate-500">
        该台手术尚未建立器械清点单，点右上角「建立清点单」按台次建单。
      </div>

      <div v-else class="space-y-4">
        <div v-if="countRow.warningText"
             class="rounded border border-amber-200 bg-amber-50 px-3 py-2 text-[12px] text-amber-700">
          <el-icon class="mr-1 align-middle">
            <Warning/>
          </el-icon>
          {{ countRow.warningText }}
        </div>
        <el-descriptions :column="4" border data-testid="g15-count-desc" size="small">
          <el-descriptions-item label="清点单号">{{ text(countRow.countNo) }}</el-descriptions-item>
          <el-descriptions-item label="患者">{{ text(countRow.patientName) }}</el-descriptions-item>
          <el-descriptions-item label="术式">{{ text(countRow.plannedOperationName) }}</el-descriptions-item>
          <el-descriptions-item label="手术间">{{ text(countRow.operationRoom) }}</el-descriptions-item>
          <el-descriptions-item label="当前阶段">{{ text(countRow.phaseText) }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ text(countRow.statusText) }}</el-descriptions-item>
          <el-descriptions-item label="洗手护士">{{ text(countRow.instrumentNurseName) }}</el-descriptions-item>
          <el-descriptions-item label="巡回护士">{{ text(countRow.circulateNurseName) }}</el-descriptions-item>
        </el-descriptions>

        <div class="flex justify-end">
          <el-button v-if="countRow.canCountBefore || countRow.canCountClosure || countRow.canCountFinal"
                     v-perm="'ipd:operationCount:edit'" data-testid="g15-count-phase" type="warning"
                     @click="openPhase">
            登记清点
          </el-button>
        </div>

        <el-table :data="countRow.items || []" data-testid="g15-count-item-table" size="small" style="width: 100%">
          <el-table-column label="#" prop="seqNo" width="50"/>
          <el-table-column label="类别" width="90">
            <template #default="{ row }">{{ text(row.itemCategoryText) }}</template>
          </el-table-column>
          <el-table-column label="名称 / 规格" min-width="180">
            <template #default="{ row }">
              <div class="text-slate-900">{{ text(row.itemName) }}</div>
              <div class="text-[11px] text-slate-400">{{ text(row.spec) }}</div>
            </template>
          </el-table-column>
          <el-table-column align="center" label="术前" width="90">
            <template #default="{ row }">{{
                row.beforeQty === null || row.beforeQty === undefined ? '' : row.beforeQty
              }}
            </template>
          </el-table-column>
          <el-table-column align="center" label="关体前" width="90">
            <template #default="{ row }">
              {{ row.closureQty === null || row.closureQty === undefined ? '' : row.closureQty }}
            </template>
          </el-table-column>
          <el-table-column align="center" label="关体后" width="90">
            <template #default="{ row }">{{
                row.finalQty === null || row.finalQty === undefined ? '' : row.finalQty
              }}
            </template>
          </el-table-column>
          <el-table-column label="关体后 vs 术前" min-width="150">
            <template #default="{ row }">
              <span v-if="row.consistent === null || row.consistent === undefined" class="text-[11px] text-slate-400">尚未比对</span>
              <span v-else-if="row.consistent" class="text-[11px] text-green-600">一致</span>
              <span v-else class="text-[11px] font-medium text-red-600">差异 {{
                  row.diffQty > 0 ? '+' : ''
                }}{{ row.diffQty }}</span>
            </template>
          </el-table-column>
        </el-table>

        <div class="text-[12px] text-slate-500">
          合计：术前 {{ countRow.totalBefore }} / 关体前 {{ countRow.totalClosure }} / 关体后 {{ countRow.totalFinal }}
        </div>
        <div v-if="countRow.diffNote"
             class="rounded border border-red-200 bg-red-50 px-3 py-2 text-[12px] text-red-700">
          差异说明：{{ countRow.diffNote }}
        </div>
      </div>
    </div>

    <OperationCountAdd
        v-model="countCreateVisible"
        :applies="applies"
        :employees="employees"
        :preset-apply-id="countApplyId"
        @saved="onCountCreated"
    />

    <OperationCountPhaseEdit
        v-model="phaseVisible"
        :employees="employees"
        :row="countRow"
        @saved="onPhaseSaved"
    />
  </div>
</template>

<script setup>
import {computed, onMounted, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {Plus, Refresh, Search, Warning} from '@element-plus/icons-vue';
import {getOperationCountByApply} from '@/api/operationCount';
import {getOperationApplyListPage} from '@/api/inpatientOperation';
import {getEmployeeList} from '@/api/system';
import {applyLabel, text} from '@/lib/operationCount';
import OperationCountAdd from './OperationCountAdd.vue';
import OperationCountPhaseEdit from './OperationCountPhaseEdit.vue';
import {STAFF_TYPE_NURSE} from '@/lib/staffLabel';

// ==================== 台次清单 ====================
const todayStr = () => {
  const d = new Date();
  const p = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
};
const queryDate = ref(todayStr());
const roomFilter = ref('');
const keyword = ref('');
const onlyNeedCount = ref(true);
const applies = ref([]);
const employees = ref([]);
const applyLoading = ref(false);
const page = ref(1);
const pageSize = 10;
/** applyId → 清点单（null = 还没建单，undefined = 还没查） */
const sheets = ref({});

const loadApplies = async () => {
  applyLoading.value = true;
  try {
    const res = await getOperationApplyListPage({
      pageNum: 1,
      pageSize: 300,
      plannedDateFrom: queryDate.value,
      plannedDateTo: queryDate.value,
    });
    applies.value = (res.data?.records || []).filter((a) => a.operationStatus !== 4);
    sheets.value = {};
    page.value = 1;
    await loadSheetsForPage();
  } catch (e) {
    console.error('加载手术台次失败:', e);
  } finally {
    applyLoading.value = false;
  }
};

const roomOptions = computed(() => {
  const set = new Set();
  applies.value.forEach((a) => a.operationRoom && set.add(a.operationRoom));
  return Array.from(set).sort((a, b) => parseInt(a, 10) - parseInt(b, 10));
});

const needCount = (row) => Number(row.operationLevel || 1) >= 2;
const needCountRows = computed(() => applies.value.filter(needCount));

const filteredRows = computed(() => {
  const kw = keyword.value.trim();
  return applies.value.filter((a) => {
    if (roomFilter.value && a.operationRoom !== roomFilter.value) return false;
    if (onlyNeedCount.value && !needCount(a)) return false;
    if (kw && !`${a.patientName || ''}${a.plannedOperationName || ''}`.includes(kw)) return false;
    return true;
  });
});

const pageRows = computed(() => {
  const start = (page.value - 1) * pageSize;
  return filteredRows.value.slice(start, start + pageSize);
});

/** 只查当前页的清点单：一页十几台，不必把 300 台全查一遍 */
const loadSheetsForPage = async () => {
  const targets = pageRows.value.filter((r) => needCount(r) && sheets.value[r.id] === undefined);
  if (!targets.length) return;
  await Promise.all(targets.map(async (r) => {
    try {
      const res = await getOperationCountByApply(r.id);
      sheets.value = {...sheets.value, [r.id]: res.data || null};
    } catch (e) {
      sheets.value = {...sheets.value, [r.id]: null};
    }
  }));
};

const sheetOf = (applyId) => sheets.value[applyId];

/** 已签的轮次：术前/关体前/关体后（看单上的时间字段，不看进度文案） */
const phaseDone = (applyId, n) => {
  const s = sheets.value[applyId];
  if (!s) return false;
  return n === 1 ? !!s.beforeTime : n === 2 ? !!s.closureTime : !!s.finalTime;
};
const phaseResult = (applyId, n) => {
  const s = sheets.value[applyId];
  if (!s) return 1;
  return n === 1 ? s.beforeResult : n === 2 ? s.closureResult : s.finalResult;
};
const phaseClass = (applyId, n) => {
  if (!phaseDone(applyId, n)) return 'phase-dot--todo';
  return phaseResult(applyId, n) === 2 ? 'phase-dot--diff' : 'phase-dot--done';
};
const phaseName = (n) => (n === 1 ? '术前' : n === 2 ? '关体前' : '关体后');
const phaseTitle = (applyId, n) => `${phaseName(n)}：${phaseDone(applyId, n) ? '已清点' : '未清点'}`;
const phaseDoneText = (applyId) => {
  const done = [1, 2, 3].filter((n) => phaseDone(applyId, n)).length;
  return done === 0 ? '未开始' : `${done}/3 轮`;
};

watch(page, () => loadSheetsForPage());

const levelText = (lv) => ({1: '一级', 2: '二级', 3: '三级', 4: '四级'}[Number(lv)] || '—');
const statusText = (st) => ({0: '待排期', 1: '已排期', 2: '术前核对', 3: '已完成', 4: '已取消'}[Number(st)] || '—');
const statusClass = (st) => ({
  0: 'text-slate-400',
  1: 'text-amber-600',
  2: 'text-sky-600',
  3: 'text-green-600',
  4: 'text-slate-400',
}[Number(st)] || 'text-slate-500');
const hhmm = (t) => (t ? String(t).substring(11, 16) : '');

// ==================== 选中的台次 / 清点单明细 ====================
const countApplyId = ref('');
const countRow = ref(null);
const countLoading = ref(false);
const loadCount = async () => {
  if (!countApplyId.value) {
    countRow.value = null;
    return;
  }
  countLoading.value = true;
  try {
    const res = await getOperationCountByApply(countApplyId.value);
    countRow.value = (res.data || null);
    sheets.value = {...sheets.value, [countApplyId.value]: res.data || null};
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {
  } finally {
    countLoading.value = false;
  }
};
const selectRow = async (row) => {
  countApplyId.value = String(row.id);
  await loadCount();
};

const countCreateVisible = ref(false);
const openCountCreate = () => {
  if (!countApplyId.value) {
    ElMessage.warning('先在上面选一台手术');
    return;
  }
  countCreateVisible.value = true;
};
const onCountCreated = async (applyId) => {
  countApplyId.value = String(applyId);
  delete sheets.value[applyId];
  await loadCount();
};
const phaseVisible = ref(false);
const openPhase = () => {
  phaseVisible.value = true;
};
const onPhaseSaved = async () => {
  delete sheets.value[countApplyId.value];
  await loadCount();
};

const reload = async () => {
  await loadApplies();
  if (countApplyId.value) await loadCount();
};

onMounted(async () => {
  await loadApplies();
  try {
    const res = await getEmployeeList({staffType: STAFF_TYPE_NURSE, status: 1});
    employees.value = (res.data || []);
  } catch (e) {
    console.error('加载员工失败:', e);
  }
});
</script>

<style scoped>
/* 清点进度圆点：灰=未签、绿=已签相符、红=该轮有差异 */
.phase-dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 50%;
}

.phase-dot--todo {
  background: #e2e8f0;
  border: 1px solid #cbd5e1;
}

.phase-dot--done {
  background: #16a34a;
}

.phase-dot--diff {
  background: #dc2626;
}
</style>