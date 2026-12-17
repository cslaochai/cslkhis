<template>
  <div>
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <!-- 两个页签是设备科 PM 的两个环节：先有计划，才有派工单；不是两套数据 -->
      <el-tabs v-model="activeTab" @tab-change="onTabChange">
        <el-tab-pane label="维保计划" name="plan"/>
        <el-tab-pane label="派工单" name="order"/>
      </el-tabs>

      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="年度">
            <el-select v-model="query.planYear" :fit-input-width="false" style="width: 110px" @change="reload">
              <el-option v-for="y in yearOptions" :key="y" :label="y + ' 年'" :value="y"/>
            </el-select>
          </el-form-item>
          <el-form-item v-if="activeTab === 'plan'" label="月份">
            <el-select v-model="query.planMonth" :fit-input-width="false" clearable placeholder="全年"
                       style="width: 100px" @change="reload">
              <el-option v-for="m in 12" :key="m" :label="m + ' 月'" :value="m"/>
            </el-select>
          </el-form-item>
          <el-form-item label="科室">
            <DeptTreeSelect v-model="query.deptId" mode="ORG" scope="ALL" width="180px" @change="reload"/>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" :fit-input-width="false" clearable placeholder="全部"
                       style="width: 110px" @change="reload">
              <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value"/>
            </el-select>
          </el-form-item>
          <el-form-item label="关键字">
            <el-input v-model="query.keyword" clearable placeholder="设备编码/名称/工单号" style="width: 200px"
                      @keyup.enter="reload"/>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" type="primary" @click="reload">查询</el-button>
            <el-button :icon="Refresh" @click="reset">重置</el-button>
          </el-form-item>
        </el-form>

        <div class="flex shrink-0 items-start gap-2">
          <template v-if="activeTab === 'plan'">
            <el-checkbox v-model="query.overdueOnly" class="mr-1" @change="reload">只看逾期</el-checkbox>
            <el-button v-perm="'asset:equipment:plan:generate'" :icon="Calendar" plain type="primary"
                       @click="openGenerate">
              生成年度计划
            </el-button>
            <el-button v-perm="'asset:equipment:order:assign'" :icon="Promotion" type="primary"
                       :disabled="!planSelection.length" @click="openAssign">
              派工{{ planSelection.length ? `（${planSelection.length}）` : '' }}
            </el-button>
          </template>
        </div>
      </div>
    </el-card>

    <!-- ========== 计划 ========== -->
    <el-card v-if="activeTab === 'plan'" class="table-card" shadow="never">
      <el-table v-loading="loading" :data="planRows" :height="tableMaxHeight" row-key="id" stripe
                @selection-change="onPlanSelection">
        <el-table-column type="selection" width="44" :selectable="(r) => r.status === 1"/>
        <el-table-column label="计划日期" prop="planDate" width="110">
          <template #default="{ row }">
            <span :class="row.overdueDays ? 'text-red-600 font-medium' : ''">{{ row.planDate }}</span>
          </template>
        </el-table-column>
        <el-table-column label="逾期" width="80" align="right">
          <template #default="{ row }">
            <span v-if="row.overdueDays" class="text-red-600">{{ row.overdueDays }} 天</span>
            <span v-else class="text-gray-300">—</span>
          </template>
        </el-table-column>
        <el-table-column label="设备" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="font-mono text-gray-500 mr-2">{{ row.equipmentCode }}</span>{{ row.equipmentName }}
          </template>
        </el-table-column>
        <el-table-column label="使用科室" prop="deptName" width="130" show-overflow-tooltip/>
        <el-table-column label="类型" prop="maintainTypeText" width="70"/>
        <el-table-column label="周期" width="90" align="right">
          <template #default="{ row }">{{ row.cycleDays }} 天</template>
        </el-table-column>
        <el-table-column label="责任方" prop="responsibleText" width="100"/>
        <el-table-column label="预算" width="108" align="right">
          <template #default="{ row }">
            <span v-if="row.budget != null" class="whitespace-nowrap">¥{{ Number(row.budget).toFixed(2) }}</span>
            <span v-else class="text-gray-300">—</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="planTagType(row.status)" effect="plain" size="small">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 1" v-perm="'asset:equipment:plan:generate'" link type="danger"
                       @click.stop="cancelPlan(row)">
              取消
            </el-button>
            <span v-else class="text-gray-300">—</span>
          </template>
        </el-table-column>
      </el-table>
      <div ref="footerRef" class="mt-3 flex justify-end">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                       :page-sizes="PAGE_SIZES" :total="planTotal"
                       layout="total, sizes, prev, pager, next, jumper" @change="loadPlan"/>
      </div>
    </el-card>

    <!-- ========== 派工单 ========== -->
    <el-card v-else class="table-card" shadow="never">
      <el-table v-loading="loading" :data="orderRows" :height="tableMaxHeight" stripe>
        <el-table-column label="工单号" prop="orderNo" width="180">
          <template #default="{ row }">
            <span class="font-mono">{{ row.orderNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="设备" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="font-mono text-gray-500 mr-2">{{ row.equipmentCode }}</span>{{ row.equipmentName }}
          </template>
        </el-table-column>
        <el-table-column label="科室" prop="deptName" width="130" show-overflow-tooltip/>
        <el-table-column label="计划日期" prop="planDate" width="110"/>
        <el-table-column label="责任方" prop="responsibleText" width="100"/>
        <el-table-column label="执行人" prop="handlerName" width="100"/>
        <el-table-column label="逾期" width="80" align="right">
          <template #default="{ row }">
            <span v-if="row.overdueDays" class="text-red-600">{{ row.overdueDays }} 天</span>
            <span v-else class="text-gray-300">—</span>
          </template>
        </el-table-column>
        <el-table-column label="完工日期" width="110">
          <template #default="{ row }">
            <span v-if="row.finishDate">{{ row.finishDate }}</span>
            <span v-else class="text-gray-300">—</span>
          </template>
        </el-table-column>
        <el-table-column label="费用" width="108" align="right">
          <template #default="{ row }">
            <span v-if="row.cost != null" class="whitespace-nowrap">¥{{ Number(row.cost).toFixed(2) }}</span>
            <span v-else class="text-gray-300">—</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="orderTagType(row.status)" effect="plain" size="small">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 2">
              <el-button v-perm="'asset:equipment:order:finish'" link type="primary" @click.stop="openFinish(row)">
                完工
              </el-button>
              <el-button v-perm="'asset:equipment:order:void'" link type="danger" @click.stop="voidOrder(row)">
                作废
              </el-button>
            </template>
            <span v-else class="text-gray-300">—</span>
          </template>
        </el-table-column>
      </el-table>
      <div ref="footerRef" class="mt-3 flex justify-end">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                       :page-sizes="PAGE_SIZES" :total="orderTotal"
                       layout="total, sizes, prev, pager, next, jumper" @change="loadOrder"/>
      </div>
    </el-card>

    <!-- 生成年度计划 -->
    <el-dialog v-model="genVisible" title="生成年度维保计划" width="440px">
      <el-form :model="genForm" label-width="100px">
        <el-form-item label="计划年度">
          <el-select v-model="genForm.planYear" style="width: 100%">
            <el-option v-for="y in yearOptions" :key="y" :label="y + ' 年'" :value="y"/>
          </el-select>
        </el-form-item>
        <el-form-item label="范围">
          <span class="text-gray-600">全部在用设备（生命支持/监护急救 180 天，其余 365 天）</span>
        </el-form-item>
        <el-form-item label="重建">
          <el-checkbox v-model="genForm.rebuild">清掉该年度未派工的旧计划后重排</el-checkbox>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="genVisible = false">取消</el-button>
        <el-button :loading="submitting" type="primary" @click="doGenerate">生成</el-button>
      </template>
    </el-dialog>

    <!-- 派工 -->
    <el-dialog v-model="assignVisible" title="派工" width="440px">
      <el-form :model="assignForm" label-width="90px">
        <el-form-item label="计划条数">{{ planSelection.length }}</el-form-item>
        <el-form-item label="执行人">
          <el-input v-model="assignForm.handlerName" placeholder="不填默认本人" clearable/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button :loading="submitting" type="primary" @click="doAssign">派工</el-button>
      </template>
    </el-dialog>

    <!-- 完工登记 -->
    <el-dialog v-model="finishVisible" title="完工登记" width="520px">
      <el-form :model="finishForm" label-width="96px">
        <el-form-item label="设备">
          <span class="text-gray-700">{{ finishTarget?.equipmentCode }} {{ finishTarget?.equipmentName }}</span>
        </el-form-item>
        <el-form-item label="完工日期">
          <el-date-picker v-model="finishForm.finishDate" type="date" value-format="yyyy-MM-dd"
                          style="width: 100%"/>
        </el-form-item>
        <el-form-item label="维保结果">
          <el-radio-group v-model="finishForm.maintainResult">
            <el-radio :value="1">正常</el-radio>
            <el-radio :value="0">异常</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="费用（元）">
          <el-input-number v-model="finishForm.cost" :min="0" :precision="2" :step="20" controls-position="right"
                           style="width: 100%"/>
        </el-form-item>
        <el-form-item label="执行人">
          <el-input v-model="finishForm.handlerName" placeholder="不填沿用派工单" clearable/>
        </el-form-item>
        <el-form-item label="处理结果">
          <el-input v-model="finishForm.handleResult" :rows="3" type="textarea"
                    placeholder="做了哪些项目、发现问题、更换配件"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="finishVisible = false">取消</el-button>
        <el-button :loading="submitting" type="primary" @click="doFinish">确认完工</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 维保计划与派工单（设备科 PM）：计划 → 派工 → 完工。
 * 完工才生成维保记录并回写设备档案最近维保日期，计划同步置已完成——
 * 大屏上的「待保养 / 逾期」就是这张计划表算出来的，不是另外维护的数字。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Calendar, Promotion, Refresh, Search} from '@element-plus/icons-vue';
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue';
import {
  maintainOrderAssign,
  maintainOrderFinish,
  maintainOrderListPage,
  maintainOrderVoid,
  maintainPlanCancel,
  maintainPlanGenerate,
  maintainPlanListPage
} from '@/api/equipment';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const activeTab = ref('plan');
const loading = ref(false);
const submitting = ref(false);

const thisYear = new Date().getFullYear();
const yearOptions = [thisYear, thisYear + 1, thisYear + 2];
// 11-12 月是排下一年计划的窗口：这时进来先看明年全年，而不是只剩两周的今年
const defaultYear = new Date().getMonth() + 1 >= 11 ? thisYear + 1 : thisYear;

const query = reactive({
  planYear: defaultYear, planMonth: null, deptId: null, status: null, keyword: '', overdueOnly: false,
  pageNum: 1, pageSize: DEFAULT_PAGE_SIZE
});

const planRows = ref([]);
const planTotal = ref(0);
const orderRows = ref([]);
const orderTotal = ref(0);
const planSelection = ref([]);

const statusOptions = computed(() => activeTab.value === 'plan'
  ? [{value: 1, label: '待执行'}, {value: 2, label: '已派工'}, {value: 3, label: '已完成'}, {value: 4, label: '已取消'}]
  : [{value: 1, label: '待派工'}, {value: 2, label: '已派工'}, {value: 3, label: '已完成'}, {value: 4, label: '已作废'}]);

const planTagType = (s) => ({1: 'warning', 2: 'primary', 3: 'success', 4: 'info'}[s] || 'info');
const orderTagType = (s) => ({1: 'warning', 2: 'primary', 3: 'success', 4: 'info'}[s] || 'info');

const loadPlan = async () => {
  loading.value = true;
  try {
    const {data} = await maintainPlanListPage({
      planYear: query.planYear, planMonth: query.planMonth, deptId: query.deptId,
      status: query.status, keyword: query.keyword || undefined, overdueOnly: query.overdueOnly,
      pageNum: query.pageNum, pageSize: query.pageSize
    });
    planRows.value = data.records || [];
    planTotal.value = Number(data.total || 0);
  } catch (e) {
    console.error(e);
  } finally {
    loading.value = false;
  }
};

const loadOrder = async () => {
  loading.value = true;
  try {
    const {data} = await maintainOrderListPage({
      planYear: query.planYear, deptId: query.deptId, status: query.status,
      keyword: query.keyword || undefined,
      pageNum: query.pageNum, pageSize: query.pageSize
    });
    orderRows.value = data.records || [];
    orderTotal.value = Number(data.total || 0);
  } catch (e) {
    console.error(e);
  } finally {
    loading.value = false;
  }
};

const reload = () => {
  query.pageNum = 1;
  activeTab.value === 'plan' ? loadPlan() : loadOrder();
};

const onTabChange = () => {
  query.status = null;
  query.pageNum = 1;
  activeTab.value === 'plan' ? loadPlan() : loadOrder();
};

const reset = () => {
  query.planYear = defaultYear;
  query.planMonth = null;
  query.deptId = null;
  query.status = null;
  query.keyword = '';
  query.overdueOnly = false;
  reload();
};

const onPlanSelection = (rows) => {
  planSelection.value = rows.filter(r => r.status === 1);
};

// ---------- 生成计划 ----------
const genVisible = ref(false);
const genForm = reactive({planYear: thisYear + 1, rebuild: false});

const openGenerate = () => {
  genForm.planYear = defaultYear >= thisYear + 1 ? defaultYear : thisYear + 1;
  genForm.rebuild = false;
  genVisible.value = true;
};

const doGenerate = async () => {
  submitting.value = true;
  try {
    const {data, message} = await maintainPlanGenerate({planYear: genForm.planYear, rebuild: genForm.rebuild});
    ElMessage.success(`${message}：新增 ${data.generated} 条，跳过 ${data.skipped} 条（${data.equipmentCount} 台在用设备）`);
    genVisible.value = false;
    query.planYear = genForm.planYear;
    query.pageNum = 1;
    await loadPlan();
  } catch (e) {
    console.error(e);
  } finally {
    submitting.value = false;
  }
};

// ---------- 派工 ----------
const assignVisible = ref(false);
const assignForm = reactive({handlerName: ''});

const openAssign = () => {
  assignForm.handlerName = '';
  assignVisible.value = true;
};

const doAssign = async () => {
  submitting.value = true;
  try {
    const {data} = await maintainOrderAssign({
      planIds: planSelection.value.map(r => r.id),
      handlerName: assignForm.handlerName || undefined
    });
    ElMessage.success(`已派工 ${data} 单`);
    assignVisible.value = false;
    await loadPlan();
  } catch (e) {
    console.error(e);
  } finally {
    submitting.value = false;
  }
};

const cancelPlan = async (row) => {
  await ElMessageBox.confirm(`取消「${row.equipmentName}」${row.planDate} 的维保计划？`, '取消计划', {type: 'warning'});
  await maintainPlanCancel({ids: [row.id]});
  ElMessage.success('已取消');
  await loadPlan();
};

// ---------- 完工 ----------
const finishVisible = ref(false);
const finishTarget = ref(null);
const finishForm = reactive({finishDate: '', maintainResult: 1, cost: 0, handlerName: '', handleResult: ''});

const openFinish = (row) => {
  finishTarget.value = row;
  const d = new Date();
  finishForm.finishDate = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  finishForm.maintainResult = 1;
  finishForm.cost = 0;
  finishForm.handlerName = row.handlerName || '';
  finishForm.handleResult = '按维保周期保养：清洁除尘、功能与安全性能检查，附件齐全，运行正常';
  finishVisible.value = true;
};

const doFinish = async () => {
  submitting.value = true;
  try {
    await maintainOrderFinish({orderId: finishTarget.value.id, ...finishForm});
    ElMessage.success('完工登记成功，维保记录已生成');
    finishVisible.value = false;
    await loadOrder();
  } catch (e) {
    console.error(e);
  } finally {
    submitting.value = false;
  }
};

const voidOrder = async (row) => {
  await ElMessageBox.confirm(`作废工单 ${row.orderNo}？计划会退回待执行。`, '作废派工单', {type: 'warning'});
  await maintainOrderVoid({ids: [row.id]});
  ElMessage.success('已作废');
  await loadOrder();
};

onMounted(loadPlan);
</script>
