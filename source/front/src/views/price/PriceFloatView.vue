<template>
  <div>
    <el-alert
        :closable="false"
        class="mb-3"
        show-icon
        title="价格只能通过调价单变更：政府指导价（手术、治疗等）在省定区间内申报执行价；药品耗材检查检验按挂网价/集采/目录文件发起直接调价。单据按调整幅度自动定审批层级（≤5% 物价科负责人复核、≤15% 分管副院长、更高上价格管理委员会），审批通过才回写执行价。"
        type="info"
    />

    <div class="flex flex-wrap items-center gap-3">
      <el-select v-model="changeTypeFilter" class="!w-32" clearable placeholder="单据类型">
        <el-option label="直接调价" :value="0"/>
        <el-option label="区间浮动" :value="1"/>
      </el-select>
      <el-select v-model="statusFilter" class="!w-32" clearable placeholder="状态">
        <el-option v-for="s in STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value"/>
      </el-select>
      <el-input
          v-model="keyword"
          :prefix-icon="Search"
          class="!w-64"
          clearable
          placeholder="申请单号 / 项目编码 / 项目名称"
          @keyup.enter="handleSearch"
      />
      <el-button :icon="Search" type="primary" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      <div class="ml-auto flex gap-2">
        <el-button v-perm="'finance:price:edit'" :icon="Setting" @click="openRange()">区间维护</el-button>
        <el-button v-perm="'finance:price:edit'" :icon="Plus" type="primary" @click="openApply()">新建申请</el-button>
      </div>
    </div>

    <el-table v-loading="loading" :data="rows" class="mt-3" style="width: 100%">
      <el-table-column class-name="font-mono text-xs" label="单号" prop="applyNo" width="150"/>
      <el-table-column label="类型" width="96">
        <template #default="{ row }">
          <el-tag :type="row.changeType === 0 ? 'info' : 'primary'" effect="plain" size="small">
            {{ row.changeTypeDesc }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="项目" min-width="200">
        <template #default="{ row }">
          <span class="font-mono text-xs text-slate-500">{{ row.itemCode }}</span>
          <span class="ml-1">{{ row.itemName }}</span>
        </template>
      </el-table-column>
      <el-table-column align="right" label="原执行价" width="104">
        <template #default="{ row }">¥{{ formatMoney(row.currentPrice) }}</template>
      </el-table-column>
      <el-table-column align="right" label="允许区间" width="150">
        <template #default="{ row }">
          <span v-if="row.changeType === 1" class="text-xs text-slate-500">
            ¥{{ formatMoney(row.lowPrice) }} ~ ¥{{ formatMoney(row.highPrice) }}
          </span>
          <span v-else class="text-xs text-slate-400">按文件执行</span>
        </template>
      </el-table-column>
      <el-table-column align="right" label="申请价" width="110">
        <template #default="{ row }">
          <span class="font-semibold text-[#1269B5]">¥{{ formatMoney(row.applyPrice) }}</span>
          <el-tag v-if="row.floatText" class="ml-1" effect="plain" size="small"
                  :type="row.floatText.startsWith('+') ? 'warning' : 'info'">{{ row.floatText }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="审批层级" min-width="150">
        <template #default="{ row }">
          <span class="text-xs text-slate-600">{{ row.approvalLevelDesc || '—' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="依据文号" min-width="180" prop="basisDoc" show-overflow-tooltip>
        <template #default="{ row }">{{ row.basisDoc || '' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="94">
        <template #default="{ row }">
          <el-tag :class="statusClass(row.status)" class="border" effect="plain" size="small">
            {{ row.statusDesc }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="提交 / 审批" min-width="170">
        <template #default="{ row }">
          <div class="text-xs leading-5 text-slate-600">
            <div>{{ row.submitBy || '—' }} {{ row.submitTime || '' }}</div>
            <div>{{ row.approveBy || '—' }} {{ row.approveTime || '' }}</div>
          </div>
        </template>
      </el-table-column>
      <el-table-column fixed="right" label="操作" width="150">
        <template #default="{ row }">
          <el-button :icon="CircleCheck" v-if="row.status === 0" v-perm="'finance:price:edit'" link type="primary"
                     @click="handleSubmit(row)">提交
          </el-button>
          <el-button :icon="CircleCheck" v-if="row.status === 1" v-perm="'finance:price:approve'" link type="primary"
                     @click="openAudit(row)">审批
          </el-button>
          <el-button :icon="CircleClose" v-if="row.status === 0 || row.status === 1" v-perm="'finance:price:edit'" link
                     type="danger" @click="handleWithdraw(row)">撤回
          </el-button>
          <el-button :icon="View" link type="primary" @click="openAudit(row, true)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div v-if="!loading && rows.length === 0" class="py-12 text-center text-sm text-slate-400">
      暂无调价单
    </div>
    <div class="mt-4 flex justify-end">
      <el-pagination
          v-model:current-page="pagination.pageNum"
          v-model:page-size="pagination.pageSize"
          :page-sizes="PAGE_SIZES"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="loadList"
      />
    </div>

    <!-- 新建申请 -->
    <el-dialog v-model="applyVisible" :close-on-click-modal="false" title="新建调价单" width="620px">
      <el-form :model="applyForm" label-width="96px">
        <el-form-item label="单据类型">
          <el-radio-group v-model="applyForm.changeType" @change="handleChangeTypeChange">
            <el-radio :value="0">直接调价</el-radio>
            <el-radio :value="1">区间浮动</el-radio>
          </el-radio-group>
          <span class="ml-3 text-xs text-slate-400">
            {{ applyForm.changeType === 0 ? '凭集采/挂网/目录文件调价，无区间' : '政府指导价，在省定区间内选价' }}
          </span>
        </el-form-item>
        <el-form-item v-if="applyForm.changeType === 0" label="项目类别">
          <el-radio-group v-model="applyForm.itemType" @change="handleItemTypeChange">
            <el-radio v-for="t in ITEM_TYPE_OPTIONS" :key="t.key" :value="t.key">{{ t.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="项目">
          <el-select
              v-model="applyForm.itemId"
              :loading="projectLoading"
              :remote-method="searchProject"
              class="w-full"
              filterable
              placeholder="输入项目编码或名称搜索"
              remote
              @change="handleProjectChange"
          >
            <el-option
                v-for="p in projectOptions"
                :key="p.itemId"
                :label="`${p.itemCode} ${p.itemName}`"
                :value="p.itemId"
            >
              <div class="flex items-center justify-between">
                <span>{{ p.itemCode }} {{ p.itemName }}</span>
                <span class="ml-3 text-xs text-slate-500">¥{{ formatMoney(p.price) }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item v-if="selectedProject && applyForm.changeType === 1" label="基准 / 区间">
          <div class="text-sm text-slate-600">
            基准价 <span class="font-semibold">¥{{ formatMoney(selectedProject.basePrice ?? selectedProject.price) }}</span>
            ，可申报
            <span class="font-semibold text-[#1269B5]">
              ¥{{ formatMoney(rangeLow) }} ~ ¥{{ formatMoney(rangeHigh) }}
            </span>
            <span class="ml-2 text-xs text-slate-400">（当前执行 ¥{{ formatMoney(selectedProject.price) }}）</span>
          </div>
        </el-form-item>
        <el-form-item v-else-if="selectedProject" label="当前执行价">
          <span class="text-sm font-semibold text-slate-700">¥{{ formatMoney(selectedProject.price) }}</span>
        </el-form-item>
        <el-form-item :required="applyForm.changeType === 0" label="申请执行价">
          <el-input-number v-model="applyForm.applyPrice" :min="0" :precision="2" :step="10" class="!w-48"/>
          <span class="ml-2 text-xs text-slate-400">
            {{ applyForm.changeType === 0 ? '审批通过后生效' : '超出区间将被拒收' }}
          </span>
        </el-form-item>
        <el-form-item :required="applyForm.changeType === 0" label="依据文号">
          <el-input v-model="applyForm.basisDoc" maxlength="200"
                    placeholder="如 湘医保发〔2026〕XX 号 / 第七批集采中选价"/>
        </el-form-item>
        <el-form-item label="调价理由" required>
          <el-input v-model="applyForm.reason" :rows="3" maxlength="500" placeholder="说明为何按此价位执行" show-word-limit
                    type="textarea"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSaveApply">保存草稿</el-button>
      </template>
    </el-dialog>

    <!-- 审批 / 详情 -->
    <el-dialog v-model="auditVisible" :close-on-click-modal="false"
               :title="auditReadonly ? '调价单详情' : (current && current.approvalLevelDesc ? '调价审批 · ' + current.approvalLevelDesc : '调价审批')"
               width="620px">
      <el-descriptions v-if="current" :column="2" border size="small">
        <el-descriptions-item label="单号">{{ current.applyNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ current.statusDesc }}</el-descriptions-item>
        <el-descriptions-item label="单据类型">{{ current.changeTypeDesc }}</el-descriptions-item>
        <el-descriptions-item label="审批层级">
          <span class="font-medium text-amber-700">{{ current.approvalLevelDesc || '—' }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="项目">{{ current.itemCode }} {{ current.itemName }}</el-descriptions-item>
        <el-descriptions-item label="价格属性">{{ current.priceTypeDesc }}</el-descriptions-item>
        <el-descriptions-item label="原执行价">¥{{ formatMoney(current.currentPrice) }}</el-descriptions-item>
        <el-descriptions-item label="允许区间">
          <span v-if="current.changeType === 1">¥{{ formatMoney(current.lowPrice) }} ~ ¥{{ formatMoney(current.highPrice) }}</span>
          <span v-else class="text-slate-400">按文件执行</span>
        </el-descriptions-item>
        <el-descriptions-item label="申请价">
          <span class="font-semibold text-[#1269B5]">¥{{ formatMoney(current.applyPrice) }}</span>
          （{{ current.floatText }}）
        </el-descriptions-item>
        <el-descriptions-item label="依据文号">{{ current.basisDoc || '—' }}</el-descriptions-item>
        <el-descriptions-item label="调价理由">{{ current.reason || '—' }}</el-descriptions-item>
        <el-descriptions-item label="提交">{{ current.submitBy || '—' }} {{ current.submitTime || '' }}</el-descriptions-item>
        <el-descriptions-item label="审批">
          {{ current.approveBy || '—' }} {{ current.approveTime || '' }}
        </el-descriptions-item>
        <el-descriptions-item :span="2" label="审批意见">{{ current.approveOpinion || '—' }}</el-descriptions-item>
      </el-descriptions>
      <el-form v-if="!auditReadonly" :model="auditForm" class="mt-4" label-width="96px">
        <el-form-item label="审批结论">
          <el-radio-group v-model="auditForm.pass">
            <el-radio :value="true">通过（回写执行价）</el-radio>
            <el-radio :value="false">驳回（价格不变）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :required="auditForm.pass === false" label="审批意见">
          <el-input v-model="auditForm.opinion" :rows="3" maxlength="500" show-word-limit type="textarea"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditVisible = false">{{ auditReadonly ? '关闭' : '取消' }}</el-button>
        <el-button v-if="!auditReadonly" type="primary" @click="handleAudit">确定</el-button>
      </template>
    </el-dialog>

    <!-- 区间维护 -->
    <el-dialog v-model="rangeVisible" :close-on-click-modal="false" title="价格属性与浮动区间维护" width="620px">
      <el-form :model="rangeForm" label-width="110px">
        <el-form-item label="项目">
          <el-select
              v-model="rangeForm.itemId"
              :loading="projectLoading"
              :remote-method="searchProject"
              class="w-full"
              filterable
              placeholder="输入项目编码或名称搜索"
              remote
              @change="handleRangeProjectChange"
          >
            <el-option
                v-for="p in projectOptions"
                :key="p.itemId"
                :label="`${p.itemCode} ${p.itemName}`"
                :value="p.itemId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="价格属性">
          <el-radio-group v-model="rangeForm.priceType">
            <el-radio :value="1">政府指导价</el-radio>
            <el-radio :value="2">市场调节价</el-radio>
            <el-radio :value="3">试行价</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="省级基准价">
          <el-input-number v-model="rangeForm.basePrice" :min="0" :precision="2" :step="10" class="!w-48"/>
        </el-form-item>
        <el-form-item label="浮动区间">
          <el-input-number v-model="rangeForm.lowRate" :max="1" :min="0.01" :precision="4" :step="0.01"
                           class="!w-32"/>
          <span class="mx-2">~</span>
          <el-input-number v-model="rangeForm.highRate" :min="0.01" :precision="4" :step="0.01" class="!w-32"/>
          <span class="ml-2 text-xs text-slate-400">1.0000 表示不允许浮动</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rangeVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSaveRange">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Plus, Refresh, Search, Setting, View, CircleClose, CircleCheck} from '@element-plus/icons-vue';
import {
  auditPriceFloat,
  getPriceFloatList,
  getPriceList,
  savePriceFloat,
  savePriceFloatRange,
  submitPriceFloat,
  withdrawPriceFloat,
} from '@/api/price';
import {formatMoney} from '@/lib/utils';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';

const STATUS_OPTIONS = [
  {value: 0, label: '草稿'},
  {value: 1, label: '待审批'},
  {value: 2, label: '已通过'},
  {value: 3, label: '已驳回'},
  {value: 4, label: '已撤回'},
];

/** 直接调价可覆盖的价表类别；区间浮动只允许治疗/手术类 */
const ITEM_TYPE_OPTIONS = [
  {key: 'TREATMENT', label: '治疗/手术'},
  {key: 'DRUG', label: '药品'},
  {key: 'CONSUMABLE', label: '耗材'},
  {key: 'INSPECTION', label: '检查'},
  {key: 'LABORATORY', label: '检验'},
];

const loading = ref(true);
const rows = ref([]);
const keyword = ref('');
const statusFilter = ref(null);
const changeTypeFilter = ref(null);
const pagination = reactive({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});

const projectOptions = ref([]);
const projectLoading = ref(false);

const applyVisible = ref(false);
const applyForm = reactive({
  changeType: 1,
  itemType: 'TREATMENT',
  itemId: null,
  applyPrice: null,
  basisDoc: '',
  reason: '',
});
const selectedProject = ref(null);

const auditVisible = ref(false);
const auditReadonly = ref(false);
const auditForm = reactive({id: null, pass: true, opinion: ''});
const current = ref(null);

const rangeVisible = ref(false);
const rangeForm = reactive({itemId: null, priceType: 1, basePrice: null, lowRate: 1, highRate: 1});

const rangeLow = computed(() => {
  const p = selectedProject.value;
  if (!p) return null;
  const base = Number(p.basePrice ?? p.price ?? 0);
  return base * Number(p.floatLowRate ?? 1);
});
const rangeHigh = computed(() => {
  const p = selectedProject.value;
  if (!p) return null;
  const base = Number(p.basePrice ?? p.price ?? 0);
  return base * Number(p.floatHighRate ?? 1);
});

function statusClass(status) {
  switch (status) {
    case 2:
      return 'bg-emerald-100 text-emerald-700';
    case 1:
      return 'bg-amber-100 text-amber-700';
    case 3:
      return 'bg-rose-100 text-rose-700';
    default:
      return 'bg-slate-200 text-slate-500';
  }
}

async function loadList() {
  loading.value = true;
  try {
    const res = await getPriceFloatList({
      keyword: keyword.value || undefined,
      status: statusFilter.value === null ? undefined : statusFilter.value,
      changeType: changeTypeFilter.value === null ? undefined : changeTypeFilter.value,
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
    });
    const data = res.data || {};
    rows.value = data.records || [];
    pagination.total = Number(data.total || 0);
  } catch (e) /* 错误已由全局拦截器统一提示 */ {
    rows.value = [];
    pagination.total = 0;
  } finally {
    loading.value = false;
  }
}

async function searchProject(kw) {
  projectLoading.value = true;
  try {
    const res = await getPriceList({
      itemType: applyForm.itemType || 'TREATMENT',
      keyword: kw || undefined,
      status: 1,
      pageNum: 1,
      pageSize: 50,
    });
    projectOptions.value = (res.data && res.data.records) || [];
  } catch (e) {
    projectOptions.value = [];
  } finally {
    projectLoading.value = false;
  }
}

function openApply() {
  applyForm.changeType = 1;
  applyForm.itemType = 'TREATMENT';
  applyForm.itemId = null;
  applyForm.applyPrice = null;
  applyForm.basisDoc = '';
  applyForm.reason = '';
  selectedProject.value = null;
  applyVisible.value = true;
  searchProject('');
}

/** 切换单据类型：项目类别与已选项目都要清掉，否则会拿治疗项目去建药品调价单 */
function handleChangeTypeChange() {
  applyForm.itemType = 'TREATMENT';
  resetProject();
}

function handleItemTypeChange() {
  resetProject();
}

function resetProject() {
  applyForm.itemId = null;
  applyForm.applyPrice = null;
  selectedProject.value = null;
  searchProject('');
}

function handleProjectChange(itemId) {
  selectedProject.value = projectOptions.value.find(p => p.itemId === itemId) || null;
  if (selectedProject.value) {
    applyForm.applyPrice = Number(selectedProject.value.price || 0);
  }
}

async function handleSaveApply() {
  if (!applyForm.itemId) {
    ElMessage.warning('请先选择项目');
    return;
  }
  if (applyForm.applyPrice === null || applyForm.applyPrice === undefined) {
    ElMessage.warning('请填写申请执行价');
    return;
  }
  if (applyForm.changeType === 0 && !applyForm.basisDoc) {
    ElMessage.warning('直接调价必须填写政策依据');
    return;
  }
  if (!applyForm.reason) {
    ElMessage.warning('请填写调价理由');
    return;
  }
  try {
    await savePriceFloat({
      changeType: applyForm.changeType,
      itemType: applyForm.itemType,
      itemId: applyForm.itemId,
      applyPrice: applyForm.applyPrice,
      basisDoc: applyForm.basisDoc || undefined,
      reason: applyForm.reason,
    });
    ElMessage.success('草稿已保存，提交后按幅度进入对应审批层级');
    applyVisible.value = false;
    await loadList();
  } catch (e) /* 错误已由全局拦截器统一提示 */ {
  }
}

async function handleSubmit(row) {
  try {
    await ElMessageBox.confirm(`提交申请单 ${row.applyNo} 进入审批？`, '提交审批', {
      confirmButtonText: '确定提交',
      cancelButtonText: '取消',
    });
  } catch {
    return;
  }
  try {
    await submitPriceFloat(row.id);
    ElMessage.success('已提交审批');
    await loadList();
  } catch (e) {
  }
}

async function handleWithdraw(row) {
  try {
    await ElMessageBox.confirm(`撤回申请单 ${row.applyNo}？价格不会变动。`, '撤回申请', {
      confirmButtonText: '确定撤回',
      cancelButtonText: '取消',
      type: 'warning',
    });
  } catch {
    return;
  }
  try {
    await withdrawPriceFloat(row.id);
    ElMessage.success('已撤回');
    await loadList();
  } catch (e) {
  }
}

function openAudit(row, readonly = false) {
  current.value = row;
  auditReadonly.value = readonly || row.status !== 1;
  auditForm.id = row.id;
  auditForm.pass = true;
  auditForm.opinion = '';
  auditVisible.value = true;
}

async function handleAudit() {
  if (auditForm.pass === false && !auditForm.opinion) {
    ElMessage.warning('驳回必须填写审批意见');
    return;
  }
  try {
    await auditPriceFloat({id: auditForm.id, pass: auditForm.pass, opinion: auditForm.opinion || undefined});
    ElMessage.success(auditForm.pass ? '已通过，执行价已回写' : '已驳回，价格未变动');
    auditVisible.value = false;
    await loadList();
  } catch (e) {
  }
}

function openRange() {
  rangeForm.itemId = null;
  rangeForm.priceType = 1;
  rangeForm.basePrice = null;
  rangeForm.lowRate = 1;
  rangeForm.highRate = 1;
  rangeVisible.value = true;
  searchProject('');
}

function handleRangeProjectChange(itemId) {
  const p = projectOptions.value.find(x => x.itemId === itemId);
  if (!p) return;
  rangeForm.priceType = p.priceType ?? 1;
  rangeForm.basePrice = Number(p.basePrice ?? p.price ?? 0);
  rangeForm.lowRate = Number(p.floatLowRate ?? 1);
  rangeForm.highRate = Number(p.floatHighRate ?? 1);
}

async function handleSaveRange() {
  if (!rangeForm.itemId) {
    ElMessage.warning('请先选择项目');
    return;
  }
  try {
    await savePriceFloatRange({
      itemId: rangeForm.itemId,
      priceType: rangeForm.priceType,
      basePrice: rangeForm.basePrice,
      lowRate: rangeForm.lowRate,
      highRate: rangeForm.highRate,
    });
    ElMessage.success('已保存');
    rangeVisible.value = false;
    await loadList();
  } catch (e) {
  }
}

function handleSearch() {
  pagination.pageNum = 1;
  loadList();
}

function handleReset() {
  keyword.value = '';
  statusFilter.value = null;
  changeTypeFilter.value = null;
  handleSearch();
}

function handleSizeChange(size) {
  pagination.pageSize = size;
  pagination.pageNum = 1;
  loadList();
}

onMounted(loadList);
</script>