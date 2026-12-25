<template>
  <div class="space-y-4">
    <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <div class="mb-4 flex flex-wrap items-center gap-3">
        <el-input v-model="filters.itemCode" :prefix-icon="Search" class="!w-40" clearable
                  placeholder="术式编码" @keyup.enter="loadList"/>
        <el-input v-model="filters.itemName" :prefix-icon="Search" class="!w-48" clearable
                  placeholder="术式名称" @keyup.enter="loadList"/>
        <el-select v-model="filters.operationLevel" class="!w-32" clearable placeholder="级别" @change="loadList">
          <el-option v-for="d in LEVEL_OPTIONS" :key="d.value" :label="d.label" :value="d.value"/>
        </el-select>
        <el-select v-model="filters.deptId" :fit-input-width="false" class="!w-44" clearable filterable
                   placeholder="主责科室" @change="loadList">
          <el-option v-for="d in deptOptions" :key="d.id" :label="d.displayName" :value="d.id"/>
        </el-select>
        <el-select v-model="filters.isLimitedTech" class="!w-32" clearable placeholder="限制类" @change="loadList">
          <el-option label="限制类技术" :value="1"/>
          <el-option label="非限制类" :value="0"/>
        </el-select>
        <el-select v-model="filters.status" class="!w-28" clearable placeholder="状态" @change="loadList">
          <el-option label="启用" :value="1"/>
          <el-option label="停用" :value="0"/>
        </el-select>
        <el-button :icon="Search" type="primary" @click="loadList">查询</el-button>
        <el-button :icon="Refresh" @click="resetFilters">重置</el-button>
        <el-button v-perm="'org:operationCatalog:edit'" :icon="Plus" data-testid="oc-create-btn" type="success"
                   @click="openCreate">新增术式
        </el-button>
      </div>

      <el-table v-loading="loading" :data="list" data-testid="oc-table" data-fill-table :height="tableMaxHeight"
                style="width: 100%">
        <el-table-column label="术式编码" prop="itemCode" show-overflow-tooltip width="150"/>
        <el-table-column label="术式名称" min-width="220" prop="itemName" show-overflow-tooltip/>
        <el-table-column align="center" label="级别" width="100">
          <template #default="{ row }">
            <span :class="['inline-block rounded px-2 py-0.5 text-xs font-medium', levelClass(row.operationLevel)]">
              {{ row.operationLevelText }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="主责科室" prop="deptName" show-overflow-tooltip width="150"/>
        <el-table-column label="可开展科室" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span :class="row.deptScopeText ? '' : 'text-slate-400'">{{ row.deptScopeText || '全院' }}</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="限制类" width="86">
          <template #default="{ row }">
            <span v-if="row.isLimitedTech === 1" class="text-xs font-medium text-amber-600">限制类</span>
            <span v-else class="text-xs text-slate-400">—</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="备案 / 公示" width="130">
          <template #default="{ row }">
            <span :class="stampClass(row.filingStatus === 1)">{{ row.filingStatusText }}</span>
            <span :class="['ml-1', stampClass(row.publishStatus === 1)]">{{ row.publishStatusText }}</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="调整批次" prop="adjustRound" width="96"/>
        <el-table-column align="center" label="状态" width="86">
          <template #default="{ row }">
            <span :class="row.status === 1 ? 'bg-emerald-100 text-emerald-700' : 'bg-slate-200 text-slate-600'"
                  class="inline-block rounded px-2 py-0.5 text-xs font-medium">{{ row.statusText }}</span>
          </template>
        </el-table-column>
        <el-table-column label="更新人" prop="updateBy" width="90"/>
        <el-table-column align="center" label="更新时间" width="150">
          <template #default="{ row }">{{ fmtTime(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="180">
          <template #default="{ row }">
            <OpCell :actions="opActions(row)"/>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="list.length === 0 && !loading" class="py-12 text-center text-sm text-slate-400">
        目录里还没有术式：新增后手术申请单只能开目录内的术式
      </div>
      <div class="mt-4 flex justify-end">
        <el-pagination v-model:current-page="pagination.pageNum" v-model:page-size="pagination.pageSize"
                       :page-sizes="PAGE_SIZES" :total="pagination.total" layout="total, sizes, prev, pager, next"
                       @size-change="loadList" @current-change="loadList"/>
      </div>
    </div>

    <!-- 新增 / 修改（编码建后不许改：授权明细与申请单都按它对齐） -->
    <el-dialog v-model="editVisible" :title="editForm.id ? '修改术式' : '新增术式'" data-testid="oc-edit-dialog"
               width="720px">
      <el-form :model="editForm" label-width="100px">
        <div class="grid grid-cols-2 gap-x-4">
          <el-form-item label="术式编码" required>
            <el-input v-model="editForm.itemCode" :disabled="!!editForm.id" maxlength="32"
                      placeholder="ICD-9-CM-3 编码"/>
          </el-form-item>
          <el-form-item label="手术级别" required>
            <el-select v-model="editForm.operationLevel" class="!w-full">
              <el-option v-for="d in LEVEL_OPTIONS" :key="d.value" :label="d.label" :value="d.value"/>
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="术式名称" required>
          <el-input v-model="editForm.itemName" maxlength="128"/>
        </el-form-item>
        <el-form-item label="主责科室">
          <el-select v-model="editForm.deptId" :fit-input-width="false" class="!w-full" clearable filterable
                     placeholder="留空=全院通用">
            <el-option v-for="d in deptOptions" :key="d.id" :label="d.displayName" :value="d.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="可开展科室">
          <el-select v-model="editForm.deptScopeList" :fit-input-width="false" class="!w-full" collapse-tags
                     collapse-tags-tooltip filterable multiple placeholder="留空=全院可开展">
            <el-option v-for="d in deptOptions" :key="d.id" :label="d.displayName" :value="d.id"/>
          </el-select>
        </el-form-item>
        <div class="grid grid-cols-3 gap-x-4">
          <el-form-item label="限制类技术">
            <el-select v-model="editForm.isLimitedTech" class="!w-full">
              <el-option label="否" :value="0"/>
              <el-option label="是" :value="1"/>
            </el-select>
          </el-form-item>
          <el-form-item label="卫健备案">
            <el-select v-model="editForm.filingStatus" class="!w-full">
              <el-option label="未备案" :value="0"/>
              <el-option label="已备案" :value="1"/>
            </el-select>
          </el-form-item>
          <el-form-item label="院内公示">
            <el-select v-model="editForm.publishStatus" class="!w-full">
              <el-option label="未公示" :value="0"/>
              <el-option label="已公示" :value="1"/>
            </el-select>
          </el-form-item>
        </div>
        <div class="grid grid-cols-2 gap-x-4">
          <el-form-item label="调整批次">
            <el-input v-model="editForm.adjustRound" maxlength="16" placeholder="如 2026Q4"/>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="editForm.status" class="!w-full">
              <el-option label="启用" :value="1"/>
              <el-option label="停用" :value="0"/>
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="备注">
          <el-input v-model="editForm.remark" :rows="2" maxlength="500" type="textarea"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :loading="saving" type="primary" @click="handleSave">保存</el-button>
        <el-button @click="editVisible = false">取消</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 手术分级管理目录：全院术式级别账。
 *
 * 三个作用：① 手术申请单的术式只能从这里选，级别以本条为准（申请单不许自填级别）；
 * ② 三、四级手术的技术授权按这里逐项勾选；③ 备案/公示状态决定该术式能不能授给医师。
 * 维护归口医务科，病案质控只读。
 */
import {onMounted, ref} from 'vue';
import {Edit, Plus, Refresh, Search} from '@element-plus/icons-vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {
  changeOperationCatalogStatus,
  getOperationCatalogDetail,
  getOperationCatalogListPage,
  operationCatalogUpsert,
} from '@/api/operationCatalog';
import {flattenDeptTree, loadDeptTreeOptions} from '@/lib/deptOptions';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import OpCell from '@/components/his/OpCell.vue';
import {hasPerm} from '@/lib/perm';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const LEVEL_OPTIONS = [
  {value: 1, label: '一级手术'},
  {value: 2, label: '二级手术'},
  {value: 3, label: '三级手术'},
  {value: 4, label: '四级手术'},
];
const levelClass = (v) => ({
  1: 'bg-slate-100 text-slate-600',
  2: 'bg-sky-100 text-sky-700',
  3: 'bg-violet-100 text-violet-700',
  4: 'bg-rose-100 text-rose-700',
}[v] || 'bg-slate-100 text-slate-500');
const stampClass = (on) => (on ? 'text-xs text-emerald-600' : 'text-xs text-amber-600');

// 目录是全院账，科室下拉必须看全量（树拍平成候选，服务端标 disabled 的分组/停用节点不进候选）
const deptOptions = ref([]);

const fmtTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '');

const list = ref([]);
const loading = ref(false);
const filters = ref({itemCode: '', itemName: '', operationLevel: null, deptId: null, isLimitedTech: null, status: null});
const pagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});

const loadList = async () => {
  loading.value = true;
  try {
    const params = {pageNum: pagination.value.pageNum, pageSize: pagination.value.pageSize};
    if (filters.value.itemCode.trim()) params.itemCode = filters.value.itemCode.trim();
    if (filters.value.itemName.trim()) params.itemName = filters.value.itemName.trim();
    if (filters.value.operationLevel != null) params.operationLevel = filters.value.operationLevel;
    if (filters.value.deptId != null) params.deptId = filters.value.deptId;
    if (filters.value.isLimitedTech != null) params.isLimitedTech = filters.value.isLimitedTech;
    if (filters.value.status != null) params.status = filters.value.status;
    const res = await getOperationCatalogListPage(params);
    list.value = res.data?.records || [];
    pagination.value.total = res.data?.total || 0;
  } catch (e) {
    console.error('加载手术分级目录失败:', e);
  } finally {
    loading.value = false;
  }
};
const resetFilters = () => {
  filters.value = {itemCode: '', itemName: '', operationLevel: null, deptId: null, isLimitedTech: null, status: null};
  pagination.value.pageNum = 1;
  loadList();
};

const editVisible = ref(false);
const saving = ref(false);
const emptyForm = () => ({
  id: null,
  itemCode: '',
  itemName: '',
  operationLevel: 2,
  deptId: null,
  deptScopeList: [],
  isLimitedTech: 0,
  filingStatus: 0,
  publishStatus: 0,
  adjustRound: '',
  status: 1,
  remark: '',
});
const editForm = ref(emptyForm());

const openCreate = () => {
  editForm.value = emptyForm();
  editVisible.value = true;
};
const openEdit = async (row) => {
  editForm.value = emptyForm();
  editVisible.value = true;
  try {
    const res = await getOperationCatalogDetail(row.id);
    const d = res.data || {};
    editForm.value = {
      id: d.id,
      itemCode: d.itemCode,
      itemName: d.itemName,
      operationLevel: d.operationLevel,
      deptId: d.deptId ? String(d.deptId) : null,
      deptScopeList: d.deptScope ? String(d.deptScope).split(',').filter(Boolean) : [],
      isLimitedTech: d.isLimitedTech ?? 0,
      filingStatus: d.filingStatus ?? 0,
      publishStatus: d.publishStatus ?? 0,
      adjustRound: d.adjustRound || '',
      status: d.status ?? 1,
      remark: d.remark || '',
    };
  } catch (e) {
    console.error('加载术式详情失败:', e);
  }
};

const handleSave = async () => {
  if (!editForm.value.itemCode.trim()) return ElMessage.warning('术式编码不能为空');
  if (!editForm.value.itemName.trim()) return ElMessage.warning('术式名称不能为空');
  if (editForm.value.operationLevel == null) return ElMessage.warning('请选择手术级别');
  saving.value = true;
  try {
    const {deptScopeList, ...rest} = editForm.value;
    const res = await operationCatalogUpsert({
      ...rest,
      itemCode: rest.itemCode.trim(),
      itemName: rest.itemName.trim(),
      deptScope: deptScopeList.length ? deptScopeList.join(',') : null,
    });
    ElMessage.success(res.message || '已保存');
    editVisible.value = false;
    loadList();
  } catch (e) {
    /* 错误已由全局拦截器统一提示 */
  } finally {
    saving.value = false;
  }
};

const handleToggleStatus = async (row) => {
  const next = row.status === 1 ? 0 : 1;
  try {
    await ElMessageBox.confirm(
        next === 1
            ? `启用「${row.itemName}」后，该术式可开单、可纳入三、四级技术授权。`
            : `停用「${row.itemName}」后，该术式不能开单、不再纳入新授权（已授出的历史授权不受影响）。`,
        next === 1 ? '启用术式' : '停用术式',
        {confirmButtonText: next === 1 ? '启用' : '停用', cancelButtonText: '取消', type: 'warning'});
    const res = await changeOperationCatalogStatus(row.id, next);
    ElMessage.success(res.message || '已处理');
    loadList();
  } catch (e) {
    /* 取消或全局拦截器已提示 */
  }
};

const opActions = (row) => [
  {label: '编辑', icon: Edit, type: 'primary', show: hasPerm('org:operationCatalog:edit'), on: () => openEdit(row)},
  {
    label: row.status === 1 ? '停用' : '启用',
    icon: Edit,
    type: row.status === 1 ? 'danger' : 'success',
    show: hasPerm('org:operationCatalog:edit'),
    on: () => handleToggleStatus(row),
  },
];

onMounted(async () => {
  loadList();
  try {
    deptOptions.value = flattenDeptTree(await loadDeptTreeOptions({scope: 'ALL'}));
  } catch (e) {
    console.error('加载科室下拉失败:', e);
  }
});
</script>
