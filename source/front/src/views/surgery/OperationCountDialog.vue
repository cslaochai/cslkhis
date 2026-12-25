<template>
  <!-- 手术清点记录：随台次打开，不设独立页面（归属手术护理记录，入口在手术台次行上/待办深链） -->
  <el-dialog v-model="visible" data-testid="op-count-dialog" destroy-on-close width="920px" :title="title">
    <div v-loading="loading" class="min-h-[160px]">
      <div v-if="!apply" class="py-8 text-center text-sm text-slate-400">未指定手术台次</div>

      <div v-else-if="!loading && !sheet" class="py-8 text-center text-sm text-slate-500">
        该台手术尚未建立器械清点单。
      </div>

      <div v-else-if="sheet" class="space-y-4">
        <div v-if="sheet.warningText"
             class="rounded border border-amber-200 bg-amber-50 px-3 py-2 text-[12px] text-amber-700">
          <el-icon class="mr-1 align-middle">
            <Warning/>
          </el-icon>
          {{ sheet.warningText }}
        </div>
        <el-descriptions :column="4" border data-testid="g15-count-desc" size="small">
          <el-descriptions-item label="清点单号">{{ text(sheet.countNo) }}</el-descriptions-item>
          <el-descriptions-item label="患者">{{ text(sheet.patientName) }}</el-descriptions-item>
          <el-descriptions-item label="术式">{{ text(sheet.plannedOperationName) }}</el-descriptions-item>
          <el-descriptions-item label="手术间">{{ text(sheet.operationRoom) }}</el-descriptions-item>
          <el-descriptions-item label="当前阶段">{{ text(sheet.phaseText) }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ text(sheet.statusText) }}</el-descriptions-item>
          <el-descriptions-item label="洗手护士">{{ text(sheet.instrumentNurseName) }}</el-descriptions-item>
          <el-descriptions-item label="巡回护士">{{ text(sheet.circulateNurseName) }}</el-descriptions-item>
        </el-descriptions>

        <el-table :data="sheet.items || []" data-testid="g15-count-item-table" size="small" style="width: 100%">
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
          合计：术前 {{ sheet.totalBefore }} / 关体前 {{ sheet.totalClosure }} / 关体后 {{ sheet.totalFinal }}
        </div>
        <div v-if="sheet.diffNote"
             class="rounded border border-red-200 bg-red-50 px-3 py-2 text-[12px] text-red-700">
          差异说明：{{ sheet.diffNote }}
        </div>
      </div>
    </div>

    <template #footer>
      <el-button v-if="apply && !sheet && canCreate"
                 v-perm="'ipd:operationCount:add'"
                 data-testid="g15-count-create"
                 :disabled="loading"
                 type="primary"
                 @click="createVisible = true">
        建立清点单
      </el-button>
      <el-button v-if="sheet && (sheet.canCountBefore || sheet.canCountClosure || sheet.canCountFinal)"
                 v-perm="'ipd:operationCount:edit'"
                 data-testid="g15-count-phase"
                 type="warning"
                 @click="phaseVisible = true">
        登记清点
      </el-button>
      <el-button @click="visible = false">关闭</el-button>
    </template>

    <OperationCountAdd
        v-model="createVisible"
        :applies="applyList"
        :employees="employees"
        :preset-apply-id="applyIdStr"
        @saved="onSaved"
    />

    <OperationCountPhaseEdit
        v-model="phaseVisible"
        :employees="employees"
        :row="sheet"
        @saved="onSaved"
    />
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {Warning} from '@element-plus/icons-vue';
import {getOperationCountByApply} from '@/api/operationCount';
import {getEmployeeList} from '@/api/system';
import {text} from '@/lib/operationCount';
import OperationCountAdd from './OperationCountAdd.vue';
import OperationCountPhaseEdit from './OperationCountPhaseEdit.vue';
import {STAFF_TYPE_NURSE} from '@/lib/staffLabel';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 台次行（手术申请单 VO 或最小行对象，至少有 id）
  apply: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const loading = ref(false);
const sheet = ref(null);
const employees = ref([]);
const employeesLoaded = ref(false);
const createVisible = ref(false);
const phaseVisible = ref(false);

const applyIdStr = computed(() => (props.apply?.id ? String(props.apply.id) : ''));
const applyList = computed(() => (props.apply ? [props.apply] : []));
const title = computed(() => {
  const a = props.apply;
  if (!a) return '手术清点记录';
  return `手术清点记录 · ${text(a.patientName)} ${text(a.plannedOperationName)}`.trim();
});
/** 已取消/已完成的手术不能再建清点单 */
const canCreate = computed(() => {
  const st = Number(props.apply?.operationStatus);
  return st !== 3 && st !== 4;
});

const load = async () => {
  if (!props.apply?.id) {
    sheet.value = null;
    return;
  }
  loading.value = true;
  try {
    const res = await getOperationCountByApply(props.apply.id);
    sheet.value = res.data || null;
  } catch (e) {
    console.error('加载清点单失败:', e);
    sheet.value = null;
  } finally {
    loading.value = false;
  }
};

watch(visible, async (v) => {
  if (!v) return;
  sheet.value = null;
  await load();
  if (!employeesLoaded.value) {
    try {
      const res = await getEmployeeList({staffType: STAFF_TYPE_NURSE, status: 1});
      employees.value = res.data || [];
      employeesLoaded.value = true;
    } catch (e) {
      console.error('加载员工失败:', e);
    }
  }
});

const onSaved = async () => {
  await load();
  emit('saved');
  // 三轮全部登记完（没有可再登记的阶段）后稍作停留展示终态表格，再自动关闭外层；
  // 前两轮提交后外层保留，护士直接再点「登记清点」进下一阶段。
  const s = sheet.value;
  if (s && Number(s.phase) >= 3
      && !s.canCountBefore && !s.canCountClosure && !s.canCountFinal) {
    window.setTimeout(() => {
      if (sheet.value === s) visible.value = false;
    }, 900);
  }
};
</script>