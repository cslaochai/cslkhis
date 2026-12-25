<template>
  <div class="space-y-4">
    <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <el-tabs v-model="activeTab" data-testid="ta-tabs" @tab-change="onTabChange">
        <!-- ============ 授权台账 ============ -->
        <el-tab-pane label="授权台账" name="ledger">
          <div class="mb-4 flex flex-wrap items-center gap-3">
            <el-input v-model="filters.employeeName" :prefix-icon="Search" class="!w-40" clearable
                      placeholder="医师姓名" @keyup.enter="loadList"/>
            <el-select v-model="filters.authCategory" :fit-input-width="false" class="!w-36" clearable
                       placeholder="授权类别" @change="loadList">
              <el-option v-for="d in categoryOptions" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
            <el-select v-model="filters.techLevel" class="!w-32" clearable placeholder="级别上限" @change="loadList">
              <el-option v-for="d in levelOptions" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
            <el-select v-model="filters.authStatus" class="!w-28" clearable placeholder="状态" @change="loadList">
              <el-option v-for="d in statusOptions" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
            <el-checkbox v-model="filters.onlyEffective" @change="loadList">只看生效中</el-checkbox>
            <el-button :icon="Search" type="primary" @click="loadList">查询</el-button>
            <el-button :icon="Refresh" @click="resetFilters">重置</el-button>
            <el-button v-perm="'org:techAuth:add'" :icon="Plus" data-testid="ta-create-btn" type="success"
                       @click="openCreate">登记授权
            </el-button>
            <el-button v-perm="'org:techAuth:edit'" :icon="MagicStick" :loading="backfilling"
                       data-testid="ta-backfill-btn" @click="handleBackfill">回填术式明细
            </el-button>
          </div>

          <el-table v-loading="loading" :data="list" data-testid="ta-ledger-table" style="width: 100%" data-fill-table :height="tableMaxHeight">
            <el-table-column label="医师" prop="employeeName" width="150"/>
            <el-table-column label="科室" prop="deptName" show-overflow-tooltip width="150"/>
            <el-table-column label="职称" prop="title" width="120"/>
            <el-table-column align="center" label="授权类别" width="110">
              <template #default="{ row }">{{ row.authCategoryText }}</template>
            </el-table-column>
            <el-table-column align="center" label="级别上限" width="100">
              <template #default="{ row }">
                <span
                    :class="['inline-block rounded px-2 py-0.5 text-xs font-medium', pillClass(levelColor, row.techLevel)]">
                  {{ row.techLevelText }}
                </span>
              </template>
            </el-table-column>
            <el-table-column align="center" label="授权方式" width="100">
              <template #default="{ row }">{{ row.authTypeText }}</template>
            </el-table-column>
            <el-table-column label="术式明细" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">
                <span v-if="row.itemScope">{{ scopeText(row) }}</span>
                <span v-else-if="row.authCategory === 1 && row.techLevel >= 3" class="text-xs font-medium text-rose-600">
                  未登记（三、四级不可开单）
                </span>
                <span v-else class="text-slate-400">不限</span>
              </template>
            </el-table-column>
            <el-table-column align="center" label="有效期" width="300">
              <template #default="{ row }">
                {{ row.validFrom }} ~ {{ row.validUntil || '长期' }}
                <span v-if="row.effective" class="ml-1 text-xs text-emerald-600">生效中</span>
              </template>
            </el-table-column>
            <el-table-column align="center" label="状态" width="86">
              <template #default="{ row }">
                <span
                    :class="['inline-block rounded px-2 py-0.5 text-xs font-medium', pillClass(statusColor, row.authStatus)]">
                  {{ row.authStatusText }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="审批人" prop="approverName" width="90"/>
            <el-table-column label="授权依据" min-width="160" prop="authBasis" show-overflow-tooltip/>
            <el-table-column fixed="right" label="操作" width="260">
              <template #default="{ row }">
                <OpCell :actions="opActions(row)"/>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="list.length === 0 && !loading" class="py-12 text-center text-sm text-slate-400">
            暂无授权记录：右上「登记授权」按人按类别授到 1~4 级
          </div>
          <div class="mt-4 flex justify-end">
            <el-pagination v-model:current-page="pagination.pageNum" v-model:page-size="pagination.pageSize"
                           :page-sizes="PAGE_SIZES" :total="pagination.total" layout="total, sizes, prev, pager, next"
                           @size-change="loadList" @current-change="loadList"/>
          </div>
        </el-tab-pane>

        <!-- ============ 我的授权 ============ -->
        <el-tab-pane label="我的授权" name="mine">
          <el-table v-loading="mineLoading" :data="mineList" data-testid="ta-mine-table" style="width: 100%" data-fill-table :height="tableMaxHeight">
            <el-table-column label="授权类别" width="140">
              <template #default="{ row }">{{ row.authCategoryText }}</template>
            </el-table-column>
            <el-table-column align="center" label="级别上限" width="120">
              <template #default="{ row }">
                <span
                    :class="['inline-block rounded px-2 py-0.5 text-xs font-medium', pillClass(levelColor, row.techLevel)]">
                  {{ row.techLevelText }}
                </span>
              </template>
            </el-table-column>
            <el-table-column align="center" label="授权方式" width="120">
              <template #default="{ row }">{{ row.authTypeText }}</template>
            </el-table-column>
            <el-table-column label="术式明细" min-width="150">
              <template #default="{ row }">
                <span v-if="row.itemScope">{{ scopeText(row) }}</span>
                <span v-else-if="row.authCategory === 1 && row.techLevel >= 3" class="text-xs font-medium text-rose-600">
                  未登记（三、四级不可开单）
                </span>
                <span v-else class="text-slate-400">不限</span>
              </template>
            </el-table-column>
            <el-table-column align="center" label="有效期" width="220">
              <template #default="{ row }">{{ row.validFrom }} ~ {{ row.validUntil || '长期' }}</template>
            </el-table-column>
            <el-table-column align="center" label="状态" width="120">
              <template #default="{ row }">
                <span
                    :class="['inline-block rounded px-2 py-0.5 text-xs font-medium', pillClass(statusColor, row.authStatus)]">
                  {{ row.authStatusText }}
                </span>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="mineList.length === 0 && !mineLoading" class="py-12 text-center text-sm text-slate-400">
            你还没有任何技术授权记录，请联系医务科/系统管理员登记
          </div>
        </el-tab-pane>

        <!-- ============ 越权登记 ============ -->
        <el-tab-pane label="急诊越权登记" name="override">
          <div class="mb-4 flex flex-wrap items-center gap-3">
            <el-input v-model="ovFilters.employeeName" :prefix-icon="Search" class="!w-40" clearable
                      placeholder="医师姓名" @keyup.enter="loadOverride"/>
            <el-select v-model="ovFilters.overrideStatus" :fit-input-width="false" class="!w-36" clearable
                       placeholder="确认状态" @change="loadOverride">
              <el-option v-for="d in overrideStatusOptions" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
            <el-button :icon="Search" type="primary" @click="loadOverride">查询</el-button>
          </div>
          <el-table v-loading="ovLoading" :data="ovList" data-testid="ta-override-table" style="width: 100%" data-fill-table :height="tableMaxHeight">
            <el-table-column label="来源单据" width="200">
              <template #default="{ row }">{{ row.sourceTypeText }} {{ row.sourceNo || '' }}</template>
            </el-table-column>
            <el-table-column label="越权医师" prop="employeeName" width="110"/>
            <el-table-column align="center" label="类别" width="110">
              <template #default="{ row }">{{ row.authCategoryText }}</template>
            </el-table-column>
            <el-table-column align="center" label="要求 / 现有" width="180">
              <template #default="{ row }">
                <span class="font-medium text-rose-600">{{ row.requiredLevelText }}</span>
                <span class="mx-1 text-slate-400">/</span>
                <span>{{ row.heldLevelText }}</span>
              </template>
            </el-table-column>
            <el-table-column label="越权原因" min-width="220" prop="reason" show-overflow-tooltip/>
            <el-table-column label="发生时间" prop="occurTime" width="160"/>
            <el-table-column align="center" label="状态" width="110">
              <template #default="{ row }">
                <span :class="['inline-block rounded px-2 py-0.5 text-xs font-medium',
                  row.overrideStatus === 2 ? 'bg-emerald-100 text-emerald-700' : 'bg-amber-100 text-amber-700']">
                  {{ row.overrideStatusText }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="确认人" prop="supervisorName" width="100"/>
            <el-table-column fixed="right" label="操作" width="110">
              <template #default="{ row }">
                <el-button v-if="row.canConfirm" v-perm="'org:techAuth:override'" :icon="Check" link type="success"
                           @click="handleConfirmOverride(row)">确认
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="ovList.length === 0 && !ovLoading" class="py-12 text-center text-sm text-slate-400">
            暂无越权登记：说明目前没有「级别不够但急诊先做了」的记录
          </div>
          <div class="mt-4 flex justify-end">
            <el-pagination v-model:current-page="ovPagination.pageNum" v-model:page-size="ovPagination.pageSize"
                           :page-sizes="PAGE_SIZES" :total="ovPagination.total" layout="total, sizes, prev, pager, next"
                           @size-change="loadOverride" @current-change="loadOverride"/>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- ============ 登记 / 修改弹框（表单逻辑在 TechAuthEdit.vue，页面只控显隐与传行） ============ -->
    <TechAuthEdit
        v-model="editVisible"
        :auth-type-options="authTypeOptions"
        :category-options="categoryOptions"
        :level-options="levelOptions"
        :row="editRow"
        @saved="loadList"
    />
  </div>
</template>

<script setup>
import {onMounted, ref} from 'vue';
import {Check, CircleClose, Close, Delete, Edit, MagicStick, Plus, Refresh, Search} from '@element-plus/icons-vue'
import {ElMessage, ElMessageBox} from 'element-plus';
import {
  approveTechAuth,
  backfillTechAuthItemScope,
  confirmTechAuthOverride,
  deleteTechAuth,
  getMyTechAuth,
  getTechAuthListPage,
  getTechAuthOverrideListPage,
  revokeTechAuth,
} from '@/api/employeeTechAuth';
import {getOperationCatalogSelectList} from '@/api/operationCatalog';
import {loadDictDataMap} from '@/lib/dict-cache';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import TechAuthEdit from './TechAuthEdit.vue';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import OpCell from '@/components/his/OpCell.vue';

import {hasPerm} from '@/lib/perm';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const activeTab = ref('ledger');
const loading = ref(false);
// 码值权威在 his-common/enums，字典在 sql/155
const categoryOptions = ref([]);
const authTypeOptions = ref([]);
const statusOptions = ref([]);
const overrideStatusOptions = ref([]);
const levelOptions = [
  {dictValue: '1', dictLabel: '一级手术'},
  {dictValue: '2', dictLabel: '二级手术'},
  {dictValue: '3', dictLabel: '三级手术'},
  {dictValue: '4', dictLabel: '四级手术'},
];
const statusColor = {
  1: 'bg-amber-100 text-amber-700',
  2: 'bg-emerald-100 text-emerald-700',
  3: 'bg-slate-200 text-slate-600',
  4: 'bg-red-100 text-red-600',
};
const levelColor = {
  1: 'bg-slate-100 text-slate-600',
  2: 'bg-sky-100 text-sky-700',
  3: 'bg-violet-100 text-violet-700',
  4: 'bg-rose-100 text-rose-700',
};
const pillClass = (map, v) => (v != null && map[v]) || 'bg-slate-100 text-slate-500';

// ========== 术式明细回显：编码 → 名称（目录一次拉齐，授权台账只按编码存） ==========
const catalogNameByCode = ref(new Map());
const loadCatalogNames = async () => {
  try {
    const res = await getOperationCatalogSelectList({authCategory: 1, includeStopped: true});
    const m = new Map();
    (res.data || []).forEach((c) => m.set(c.itemCode, c.itemName));
    catalogNameByCode.value = m;
  } catch (e) {
    console.error('加载术式目录失败:', e);
  }
};
// 明细列：2 项以内列全名，多了给「N 项」并把全名放进 tooltip
const scopeText = (row) => {
  const codes = String(row.itemScope || '').split(',').filter(Boolean);
  if (!codes.length) return '';
  const names = codes.map((c) => catalogNameByCode.value.get(c) || c);
  return names.length <= 2 ? names.join('、') : `已授 ${names.length} 项：${names.join('、')}`;
};
// ========== 台账 ==========
const list = ref([]);
const filters = ref({
  employeeName: '',
  authCategory: null,
  techLevel: null,
  authStatus: null,
  onlyEffective: false,
});
const pagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
const loadList = async () => {
  loading.value = true;
  try {
    const params = {pageNum: pagination.value.pageNum, pageSize: pagination.value.pageSize};
    if (filters.value.employeeName.trim())
      params.employeeName = filters.value.employeeName.trim();
    if (filters.value.authCategory != null)
      params.authCategory = filters.value.authCategory;
    if (filters.value.techLevel != null)
      params.techLevel = filters.value.techLevel;
    if (filters.value.authStatus != null)
      params.authStatus = filters.value.authStatus;
    if (filters.value.onlyEffective)
      params.onlyEffective = 1;
    const res = await getTechAuthListPage(params);
    list.value = res.data?.records || [];
    pagination.value.total = res.data?.total || 0;
  } catch (e) {
    console.error('加载技术授权台账失败:', e);
    
  } finally {
    loading.value = false;
  }
};
const resetFilters = () => {
  filters.value = {employeeName: '', authCategory: null, techLevel: null, authStatus: null, onlyEffective: false};
  pagination.value.pageNum = 1;
  loadList();
};
// ========== 新增 / 编辑 ==========
// 表单状态与提交整体搬进 TechAuthEdit.vue，这里只控显隐与传行
const editVisible = ref(false);
const editRow = ref(null);
const openCreate = () => {
  editRow.value = null;
  editVisible.value = true;
};
const openEdit = (row) => {
  editRow.value = row;
  editVisible.value = true;
};
// ========== 存量治理：回填术式明细 ==========
// 历史授权只登记了级别上限、没有术式明细，逐项闸门一开这批人三、四级台会被整批拦死。
// 先试算给医务科看会回填多少条，确认后再落库。
const backfilling = ref(false);
const handleBackfill = async () => {
  let preview;
  try {
    backfilling.value = true;
    const res = await backfillTechAuthItemScope({dryRun: true});
    preview = res.data || [];
  } catch (e) {
    backfilling.value = false;
    return;
  } finally {
    backfilling.value = false;
  }
  if (!preview.length) {
    ElMessage.info('没有需要回填的三、四级手术授权');
    return;
  }
  const filled = preview.filter((r) => r.applied === false && !r.skipReason);
  const skipped = preview.filter((r) => r.skipReason);
  const msg = `待回填 ${filled.length} 条（按「本科室可开展且不超上限」的目录术式铺基线）`
      + (skipped.length ? `；${skipped.length} 条无法回填，如 ${skipped[0].employeeName}：${skipped[0].skipReason}` : '')
      + '。已有明细的授权不动。';
  try {
    await ElMessageBox.confirm(msg, '回填术式明细', {
      confirmButtonText: '确认回填',
      cancelButtonText: '取消',
      type: 'warning',
    });
  } catch {
    return;
  }
  backfilling.value = true;
  try {
    const res = await backfillTechAuthItemScope({dryRun: false});
    const done = (res.data || []).filter((r) => r.applied).length;
    ElMessage.success(`已回填 ${done} 条授权`);
    loadList();
  } catch (e) {
    /* 错误已由全局拦截器统一提示 */
  } finally {
    backfilling.value = false;
  }
};
// ========== 审批 / 驳回 / 收回 / 删除 ==========
const handleApprove = async (row, approved) => {
  let opinion = '';
  try {
    if (approved) {
      await ElMessageBox.confirm(`确认授予「${row.employeeName}」「${row.authCategoryText}」${row.techLevelText}（${row.validFrom} 起${row.validUntil ? ' 至 ' + row.validUntil : ' 长期有效'}）？通过后该医师即可在有效期内独立开展同级及以下操作。`, '审批确认', {
        confirmButtonText: '通过',
        cancelButtonText: '取消',
        type: 'warning'
      });
    } else {
      const {value} = await ElMessageBox.prompt(`驳回「${row.employeeName}」的这条授权申请，理由会记入台账留痕。`, '驳回授权', {
        confirmButtonText: '确认驳回',
        cancelButtonText: '取消',
        inputPattern: /^.{2,}$/,
        inputErrorMessage: '驳回理由至少 2 个字',
        inputPlaceholder: '驳回理由（如：培训学时不足）',
      });
      opinion = value;
    }
  } catch {
    return;
  }
  try {
    const res = await approveTechAuth({id: row.id, approved, approveOpinion: opinion});
    ElMessage.success(res.message || '已处理');
    loadList();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const handleRevoke = async (row) => {
  try {
    const {value} = await ElMessageBox.prompt(`收回后「${row.employeeName}」立即不能再以「${row.authCategoryText}」开单排台（历史单据不受影响）。`, '收回授权', {
      confirmButtonText: '确认收回', cancelButtonText: '取消',
      inputType: 'textarea', inputPattern: /^.{2,}$/, inputErrorMessage: '收回原因至少 2 个字',
      inputPlaceholder: '收回原因（如：年度再授权未通过 / 重大不良事件）',
    });
    const res = await revokeTechAuth({id: row.id, revokeReason: value});
    ElMessage.success(res.message || '已收回');
    loadList();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm(`删除「${row.employeeName}」的这条${row.authCategoryText}申请？只有「待审批/已驳回」可删（本表不留软删）。`, '删除授权记录', {
      confirmButtonText: '确认删除',
      cancelButtonText: '取消',
      type: 'warning'
    });
    await deleteTechAuth(row.id);
    ElMessage.success('已删除');
    loadList();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
// ========== 我的授权 ==========
const mineList = ref([]);
const mineLoading = ref(false);
const loadMine = async () => {
  mineLoading.value = true;
  try {
    const res = await getMyTechAuth();
    mineList.value = res.data || [];
  } catch (e) {
    console.error('加载我的技术授权失败:', e);
    
  } finally {
    mineLoading.value = false;
  }
};
// ========== 急诊越权登记 ==========
const ovList = ref([]);
const ovLoading = ref(false);
const ovFilters = ref({employeeName: '', overrideStatus: null});
const ovPagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
const loadOverride = async () => {
  ovLoading.value = true;
  try {
    const params = {pageNum: ovPagination.value.pageNum, pageSize: ovPagination.value.pageSize};
    if (ovFilters.value.employeeName.trim())
      params.employeeName = ovFilters.value.employeeName.trim();
    if (ovFilters.value.overrideStatus != null)
      params.overrideStatus = ovFilters.value.overrideStatus;
    const res = await getTechAuthOverrideListPage(params);
    ovList.value = res.data?.records || [];
    ovPagination.value.total = res.data?.total || 0;
  } catch (e) {
    console.error('加载越权登记失败:', e);
    
  } finally {
    ovLoading.value = false;
  }
};
const handleConfirmOverride = async (row) => {
  try {
    const {value} = await ElMessageBox.prompt(`确认「${row.employeeName}」在 ${row.sourceTypeText} ${row.sourceNo || ''} 上的越权（要求${row.requiredLevelText}，现有${row.heldLevelText}）？`, '越权事后确认', {
      confirmButtonText: '确认追认', cancelButtonText: '取消', inputType: 'textarea',
      inputPlaceholder: '确认意见（如：抢救及时，同意追认；已安排补培训）',
    });
    const res = await confirmTechAuthOverride({id: row.id, confirmOpinion: value});
    ElMessage.success(res.message || '已确认');
    loadOverride();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const onTabChange = (name) => {
  if (name === 'mine' && mineList.value.length === 0)
    loadMine();
  if (name === 'override' && ovList.value.length === 0)
    loadOverride();
};
onMounted(async () => {
  loadList();
  loadCatalogNames();
  try {
    const map = await loadDictDataMap('his_tech_auth_category,his_tech_auth_type,his_tech_auth_status,his_tech_override_status');
    categoryOptions.value = map.his_tech_auth_category || [];
    authTypeOptions.value = map.his_tech_auth_type || [];
    statusOptions.value = map.his_tech_auth_status || [];
    overrideStatusOptions.value = map.his_tech_override_status || [];
  } catch (e) {
    console.error('加载授权字典失败:', e);
  }
});

// 操作列动作：按行给（同一页面不同状态/角色可用的动作数不同），内联/更多由 OpCell 按 3 个收口
const opActions = (row) => [
  {label: '编辑', icon: Edit, type: 'primary', show: (row.canEdit) && (hasPerm('org:techAuth:add')), on: () => openEdit(row)},
  {label: '通过', icon: Check, type: 'success', show: (row.canApprove) && (hasPerm('org:techAuth:edit')), on: () => handleApprove(row, true)},
  {label: '驳回', icon: Close, type: 'warning', show: (row.canApprove) && (hasPerm('org:techAuth:edit')), on: () => handleApprove(row, false)},
  {label: '收回', icon: CircleClose, show: (row.canRevoke) && hasPerm('org:techAuth:edit'), on: () => handleRevoke(row)},
  {label: '删除', icon: Delete, show: (row.canEdit) && hasPerm('org:techAuth:delete'), on: () => handleDelete(row)},
];
</script>
