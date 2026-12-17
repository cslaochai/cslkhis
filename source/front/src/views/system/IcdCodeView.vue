<template>
  <div class="p-4">
    <!-- 查询卡 -->
    <el-card ref="queryCardRef" class="mb-3" shadow="never">
      <div class="flex flex-wrap items-center gap-3">
        <div class="flex items-center gap-2">
          <span class="text-xs text-slate-500">关键字</span>
          <el-input
              v-model="query.keyword"
              :prefix-icon="Search"
              class="!w-64"
              clearable
              data-testid="icd-search"
              placeholder="编码 / 名称 / 分类"
              size="small"
              @keyup.enter="onSearch"
          />
        </div>
        <div class="flex items-center gap-2">
          <span class="text-xs text-slate-500">编码口径</span>
          <el-select v-model="query.codeStd" class="!w-40" clearable placeholder="全部" size="small">
            <el-option :value="1" label="医保版贯标码"/>
            <el-option :value="0" label="历史缩写码"/>
          </el-select>
        </div>
        <div class="flex items-center gap-2">
          <span class="text-xs text-slate-500">状态</span>
          <el-select v-model="query.status" class="!w-28" clearable placeholder="全部" size="small">
            <el-option :value="1" label="正常"/>
            <el-option :value="0" label="停用"/>
          </el-select>
        </div>
        <div class="ml-auto flex items-center gap-2">
          <el-button :icon="Search" data-testid="icd-query" size="small" type="primary" @click="onSearch">查询
          </el-button>
          <el-button :icon="Refresh" size="small" @click="onReset">重置</el-button>
          <el-button
              v-perm="'system:icd:add'"
              :icon="Plus"
              data-testid="icd-add"
              plain
              size="small"
              type="primary"
              @click="openCreate"
          >
            新增{{ isOpTab ? '术式码' : '诊断码' }}
          </el-button>
        </div>
      </div>
    </el-card>

    <!-- 表格卡 -->
    <el-card shadow="never">
      <el-tabs v-model="activeTab" data-testid="icd-tabs" @tab-change="onTabChange">
        <el-tab-pane label="手术操作 ICD-9-CM-3" name="op"/>
        <el-tab-pane label="诊断 ICD-10" name="diag"/>
      </el-tabs>

      <el-table
          v-if="isOpTab"
          v-loading="loading"
          :data="opRows"
          :max-height="tableMaxHeight"
          border
          data-testid="icd-op-table"
          row-key="id"
          size="small"
          style="width: 100%"
      >
        <el-table-column label="手术操作编码" prop="opCode" width="170"/>
        <el-table-column label="手术操作名称" min-width="260" prop="opName" show-overflow-tooltip/>
        <el-table-column align="center" label="章节" prop="opCategory" width="80"/>
        <el-table-column align="center" label="编码口径" width="130">
          <template #default="{ row }">
            <el-tag :type="row.codeStd === 1 ? 'success' : 'info'" effect="plain" size="small">
              {{ row.codeStdText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column align="center" label="排序" prop="sortOrder" width="80"/>
        <el-table-column align="center" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="140" prop="remark" show-overflow-tooltip/>
        <el-table-column v-if="canWrite" fixed="right" label="操作" width="140">
          <template #default="{ row }">
            <el-button :icon="Edit" v-perm="'system:icd:add'" data-testid="icd-op-edit" link type="primary"
                       @click="openOpEdit(row)">编辑
            </el-button>
            <el-button :icon="Delete" v-perm="'system:icd:delete'" data-testid="icd-op-delete" link type="danger"
                       @click="removeOp(row)">删除
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="py-6 text-sm text-slate-400">没有匹配的术式码</div>
        </template>
      </el-table>

      <el-table
          v-else
          v-loading="loading"
          :data="diagRows"
          :max-height="tableMaxHeight"
          border
          data-testid="icd-diag-table"
          row-key="id"
          size="small"
          style="width: 100%"
      >
        <el-table-column label="ICD 编码" prop="icdCode" width="150"/>
        <el-table-column label="疾病名称" min-width="260" prop="icdName" show-overflow-tooltip/>
        <el-table-column label="分类" min-width="160" prop="icdCategory" show-overflow-tooltip/>
        <el-table-column align="center" label="编码口径" width="130">
          <template #default="{ row }">
            <el-tag :type="row.codeStd === 1 ? 'success' : 'info'" effect="plain" size="small">
              {{ row.codeStdText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column align="center" label="排序" prop="sortOrder" width="80"/>
        <el-table-column align="center" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="140" prop="remark" show-overflow-tooltip/>
        <el-table-column v-if="canWrite" fixed="right" label="操作" width="140">
          <template #default="{ row }">
            <el-button :icon="Edit" v-perm="'system:icd:add'" data-testid="icd-diag-edit" link type="primary"
                       @click="openDiagEdit(row)">编辑
            </el-button>
            <el-button :icon="Delete" v-perm="'system:icd:delete'" data-testid="icd-diag-delete" link type="danger"
                       @click="removeDiag(row)">删除
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="py-6 text-sm text-slate-400">没有匹配的诊断码</div>
        </template>
      </el-table>

      <div ref="footerRef" class="mt-3 flex items-center justify-between">
        <span class="text-xs text-slate-400">{{ tabHint }}</span>
        <el-pagination
            v-model:current-page="query.pageNum"
            v-model:page-size="query.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="total"
            layout="total, sizes, prev, pager, next"
            size="small"
            @current-change="loadList"
            @size-change="onSearch"
        />
      </div>
    </el-card>

    <!-- 新增 / 修改（子组件，row 为空走新增） -->
    <Icd9cm3Edit v-model="opEditVisible" :row="opEditRow" @saved="loadList"/>
    <Icd10Edit v-model="diagEditVisible" :row="diagEditRow" @saved="loadList"/>
  </div>
</template>

<script setup>
/**
 * 编码字典（ICD-9-CM-3 手术操作 / ICD-10 诊断）
 *
 * 两张码表是院内所有「选编码」的取数源：
 * 1. 手术操作：手术申请单的「拟施手术」下拉（/system/icd9cm3/selectList），码表没收录的术式
 *    医生仍能手输，但手输行没有编码锚点，病案首页与医保上传只能按名称比对。
 * 2. 诊断：门诊/急诊医生站、住院病历、入院登记的结构化诊断下拉（/system/icd10/selectList）。
 *
 * 本页只做码表本身的查询与维护，不碰业务单据；业务单据落的是名称+编码快照，
 * 改码表名称不会改写历史单据。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Plus, Refresh, Search, Delete, Edit} from '@element-plus/icons-vue';
import {
  deleteIcd10ById,
  deleteIcd9cm3ById,
  getIcd10Page,
  getIcd9cm3Page,
} from '@/api/system';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {hasPerm} from '@/lib/perm';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import Icd9cm3Edit from './Icd9cm3Edit.vue';
import Icd10Edit from './Icd10Edit.vue';

const activeTab = ref('op');
const isOpTab = computed(() => activeTab.value === 'op');
/** 只读角色（系统管理员/病案质控/医务科/手术室/信息科）连操作列一起不渲染，不留空列 */
const canWrite = computed(() => hasPerm('system:icd:add') || hasPerm('system:icd:delete'));
const tabHint = computed(() => (isOpTab.value
    ? '手术申请单的「拟施手术」下拉取本表；停用的术式不再出现在下拉里，历史单据不受影响'
    : '门诊/急诊/住院诊断下拉取本表；停用的诊断不再出现在下拉里，历史诊断不受影响'));

const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();

const loading = ref(false);
const total = ref(0);
const opRows = ref([]);
const diagRows = ref([]);
const query = reactive({
  keyword: '',
  codeStd: null,
  status: null,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});

const loadList = async () => {
  loading.value = true;
  try {
    const params = {
      keyword: query.keyword.trim() || undefined,
      codeStd: query.codeStd ?? undefined,
      status: query.status ?? undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    };
    const res = isOpTab.value ? await getIcd9cm3Page(params) : await getIcd10Page(params);
    const records = res?.data?.records || [];
    total.value = Number(res?.data?.total || 0);
    if (isOpTab.value) {
      opRows.value = records;
    } else {
      diagRows.value = records;
    }
  } catch (e) {
    // 错误已由全局拦截器统一提示
    console.error(e);
  } finally {
    loading.value = false;
  }
};
const onSearch = () => {
  query.pageNum = 1;
  loadList();
};
const onReset = () => {
  query.keyword = '';
  query.codeStd = null;
  query.status = null;
  query.pageNum = 1;
  loadList();
};
// Tab 切换要重置页码：两种码表总量不同，沿用上一页页码会落到空页
const onTabChange = () => {
  query.pageNum = 1;
  total.value = 0;
  loadList();
};

// ---------------- 新增 / 修改 ----------------
const opEditVisible = ref(false);
const opEditRow = ref(null);
const diagEditVisible = ref(false);
const diagEditRow = ref(null);
const openCreate = () => {
  if (isOpTab.value) {
    opEditRow.value = null;
    opEditVisible.value = true;
  } else {
    diagEditRow.value = null;
    diagEditVisible.value = true;
  }
};
const openOpEdit = (row) => {
  opEditRow.value = row;
  opEditVisible.value = true;
};
const openDiagEdit = (row) => {
  diagEditRow.value = row;
  diagEditVisible.value = true;
};

const removeOp = async (row) => {
  try {
    await ElMessageBox.confirm(
        `删除后「${row.opName}」不再出现在手术申请下拉里（已开出的手术申请单存的是名称快照，不受影响）。确认删除？`,
        '删除术式码',
        {type: 'warning'},
    );
  } catch {
    return;
  }
  try {
    await deleteIcd9cm3ById(row.id);
    ElMessage.success('已删除');
    loadList();
  } catch (e) {
    console.error(e);
  }
};
const removeDiag = async (row) => {
  try {
    await ElMessageBox.confirm(
        `停用或删除后「${row.icdName}」不再出现在诊断下拉里（历史诊断存的是名称快照，不受影响）。确认删除？`,
        '删除诊断码',
        {type: 'warning'},
    );
  } catch {
    return;
  }
  try {
    await deleteIcd10ById(row.id);
    ElMessage.success('已删除');
    loadList();
  } catch (e) {
    console.error(e);
  }
};

onMounted(loadList);
</script>
