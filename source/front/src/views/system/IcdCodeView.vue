<template>
  <div class="p-4">
    <!-- 查询卡 -->
    <el-card class="mb-3" shadow="never">      <!-- 码表页签的查询条件 -->
      <div v-if="!isMapTab" class="flex flex-wrap items-center gap-3">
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

      <!-- 医保对照页签的查询条件 -->
      <div v-else class="flex flex-wrap items-center gap-3">
        <el-radio-group v-model="mapView" size="small" data-testid="icdmap-view" @change="onMapViewChange">
          <el-radio-button value="pending">待维护</el-radio-button>
          <el-radio-button value="ledger">全部码表</el-radio-button>
          <el-radio-button value="done">已维护</el-radio-button>
        </el-radio-group>
        <div v-if="mapView === 'ledger'" class="flex items-center gap-2">
          <el-checkbox v-model="mapQuery.onlyUnmapped" data-testid="icdmap-only-unmapped" size="small"
                       @change="onSearch">只看未对照
          </el-checkbox>
        </div>
        <span v-if="coverageText" class="text-xs text-slate-500" data-testid="icdmap-coverage">{{ coverageText }}</span>
        <div class="flex items-center gap-2">
          <span class="text-xs text-slate-500">码类别</span>
          <el-select v-model="mapQuery.srcKind" class="!w-40" clearable data-testid="icdmap-kind" placeholder="全部"
                     size="small" @change="onMapKindChange">
            <el-option :value="1" label="诊断 ICD-10"/>
            <el-option :value="2" label="手术操作 ICD-9-CM-3"/>
          </el-select>
        </div>
        <div v-if="mapView === 'done'" class="flex items-center gap-2">
          <span class="text-xs text-slate-500">核对状态</span>
          <el-select v-model="mapQuery.verified" class="!w-32" clearable placeholder="全部" size="small">
            <el-option :value="1" label="已核对"/>
            <el-option :value="0" label="候选待核"/>
          </el-select>
        </div>
        <div class="flex items-center gap-2">
          <span class="text-xs text-slate-500">关键字</span>
          <el-input
              v-model="mapQuery.keyword"
              :prefix-icon="Search"
              class="!w-64"
              clearable
              data-testid="icdmap-search"
              placeholder="临床码 / 名称 / 医保码"
              size="small"
              @keyup.enter="onSearch"
          />
        </div>
        <div class="ml-auto flex items-center gap-2">
          <el-button :icon="Search" data-testid="icdmap-query" size="small" type="primary" @click="onSearch">查询
          </el-button>
          <el-button :icon="Refresh" size="small" @click="onReset">重置</el-button>
          <el-button
              v-perm="'system:icd:add'"
              :icon="Upload"
              data-testid="icdmap-import"
              plain
              size="small"
              @click="mapImportVisible = true"
          >
            批量导入
          </el-button>
          <el-button
              v-perm="'system:icd:add'"
              :icon="Plus"
              data-testid="icdmap-add"
              plain
              size="small"
              type="primary"
              @click="openMapCreate"
          >
            新增对照
          </el-button>
        </div>
      </div>
    </el-card>

    <!-- 表格卡 -->
    <el-card shadow="never">
      <el-tabs v-model="activeTab" data-testid="icd-tabs" @tab-change="onTabChange">
        <el-tab-pane label="手术操作 ICD-9-CM-3" name="op"/>
        <el-tab-pane label="诊断 ICD-10" name="diag"/>
        <el-tab-pane label="医保对照" name="map"/>
      </el-tabs>

      <el-table
          v-if="isOpTab"
          v-loading="loading"
          :data="opRows"
          :height="tableMaxHeight"
          border
          data-fill-table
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
        <el-table-column fixed="right" label="操作" width="140">
          <template #default="{ row }">
            <el-button :disabled="!canWrite" :icon="Edit" data-testid="icd-op-edit" link type="primary"
                       @click="openOpEdit(row)">编辑
            </el-button>
            <el-button :disabled="!canDelete" :icon="Delete" data-testid="icd-op-delete" link type="danger"
                       @click="removeOp(row)">删除
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="py-6 text-sm text-slate-400">没有匹配的术式码</div>
        </template>
      </el-table>

      <el-table
          v-else-if="isDiagTab"
          v-loading="loading"
          :data="diagRows"
          :height="tableMaxHeight"
          border
          data-fill-table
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
        <el-table-column fixed="right" label="操作" width="140">
          <template #default="{ row }">
            <el-button :disabled="!canWrite" :icon="Edit" data-testid="icd-diag-edit" link type="primary"
                       @click="openDiagEdit(row)">编辑
            </el-button>
            <el-button :disabled="!canDelete" :icon="Delete" data-testid="icd-diag-delete" link type="danger"
                       @click="removeDiag(row)">删除
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="py-6 text-sm text-slate-400">没有匹配的诊断码</div>
        </template>
      </el-table>

      <!-- 待维护：首页真实用过、但还没维护对照的码，按频次倒排 -->
      <el-table
          v-else-if="mapView === 'pending'"
          v-loading="loading"
          :data="pendingRows"
          :height="tableMaxHeight"
          border
          data-fill-table
          data-testid="icdmap-pending-table"
          row-key="srcCode"
          size="small"
          style="width: 100%"
      >
        <el-table-column align="center" label="码类别" prop="srcKindText" width="130"/>
        <el-table-column label="临床码" prop="srcCode" width="170"/>
        <el-table-column label="名称" min-width="300" prop="srcName" show-overflow-tooltip/>
        <el-table-column fixed="right" label="操作" width="130">
          <template #default="{ row }">
            <el-button :disabled="!canMapWrite" data-testid="icdmap-fill" link type="primary"
                       @click="openMapFromPending(row)">录入对照
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="py-6 text-sm text-slate-400">首页用过的码都已有对照</div>
        </template>
      </el-table>

      <!-- 全部码表：以码表为主体逐条列出，未维护的行没有医保码，缺口看得见 -->
      <el-table
          v-else-if="mapView === 'ledger'"
          v-loading="loading"
          :data="ledgerRows"
          :height="tableMaxHeight"
          border
          data-fill-table
          data-testid="icdmap-ledger-table"
          row-key="srcCode"
          size="small"
          style="width: 100%"
      >
        <el-table-column label="编码" prop="srcCode" width="170"/>
        <el-table-column label="名称" min-width="300" prop="srcName" show-overflow-tooltip/>
        <el-table-column label="医保码" width="160">
          <template #default="{ row }">
            <span v-if="row.ybCode">{{ row.ybCode }}</span>
            <span v-else class="text-xs text-slate-400">未对照</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="对照关系" width="110">
          <template #default="{ row }">
            <el-tag v-if="row.relation"
                    :type="row.relation === 1 ? 'success' : (row.relation === 3 ? 'danger' : 'warning')"
                    effect="plain" size="small">
              {{ row.relationText }}
            </el-tag>
            <span v-else class="text-xs text-slate-400">—</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="核对状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.mappingId ? (row.verified === 1 ? 'success' : 'info') : 'info'" size="small">
              {{ row.verifiedText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="130">
          <template #default="{ row }">
            <el-button v-if="row.mappingId" data-testid="icdmap-ledger-detail" link type="primary"
                       @click="openMapDetail(row)">详情
            </el-button>
            <el-button v-else :disabled="!canMapWrite" data-testid="icdmap-ledger-fill" link type="primary"
                       @click="openMapFromPending(row)">录入对照
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="py-6 text-sm text-slate-400">没有匹配的编码</div>
        </template>
      </el-table>

      <el-table
          v-else
          v-loading="loading"
          :data="mapRows"
          :height="tableMaxHeight"
          border
          data-fill-table
          data-testid="icdmap-table"
          row-key="id"
          size="small"
          style="width: 100%"
      >
        <el-table-column align="center" label="码类别" prop="srcKindText" width="130"/>
        <el-table-column label="临床码" prop="srcCode" width="150"/>
        <el-table-column label="临床码名称" min-width="200" prop="srcName" show-overflow-tooltip/>
        <el-table-column label="医保码" width="160">
          <template #default="{ row }">
            <span v-if="row.ybCode">{{ row.ybCode }}</span>
            <span v-else class="text-xs text-slate-400">无对应码</span>
          </template>
        </el-table-column>
        <el-table-column label="医保码名称" min-width="200" prop="ybName" show-overflow-tooltip/>
        <el-table-column align="center" label="对照关系" width="110">
          <template #default="{ row }">
            <el-tag :type="row.relation === 1 ? 'success' : (row.relation === 3 ? 'danger' : 'warning')"
                    effect="plain" size="small">
              {{ row.relationText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column align="center" label="核对状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.verified === 1 ? 'success' : 'info'" size="small">{{ row.verifiedText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="核对人" prop="verifier" width="110"/>
        <el-table-column label="核对时间" prop="verifyTime" width="160"/>
        <el-table-column label="备注" min-width="140" prop="remark" show-overflow-tooltip/>
        <el-table-column fixed="right" label="操作" width="200">
          <template #default="{ row }">
            <el-button data-testid="icdmap-detail" link type="primary" @click="openMapDetail(row)">详情
            </el-button>
            <el-button :disabled="!canMapWrite" :icon="Edit" data-testid="icdmap-edit" link type="primary"
                       @click="openMapEdit(row)">编辑
            </el-button>
            <el-button :disabled="!canMapDelete" :icon="Delete" data-testid="icdmap-delete" link type="danger"
                       @click="removeMap(row)">删除
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="py-6 text-sm text-slate-400">还没有维护医保对照</div>
        </template>
      </el-table>

      <div class="mt-3 flex items-center justify-between">
        <span class="text-xs text-slate-400">{{ tabHint }}</span>
        <el-pagination
            v-model:current-page="pageState.pageNum"
            v-model:page-size="pageState.pageSize"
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
    <IcdMappingEdit v-model="mapEditVisible" :row="mapEditRow" @saved="onMapSaved"/>
    <IcdMappingImport v-model="mapImportVisible" :src-kind="mapQuery.srcKind || 1" @saved="onMapSaved"/>
    <IcdMappingDetail v-model="mapDetailVisible" :row="mapDetailRow"/>
  </div>
</template>

<script setup>
/**
 * 编码字典（ICD-9-CM-3 手术操作 / ICD-10 诊断 / 医保对照）
 *
 * 两张码表是院内所有「选编码」的取数源：
 * 1. 手术操作：手术申请单的「拟施手术」下拉（/system/icd9cm3/selectList），码表没收录的术式
 *    医生仍能手输，但手输行没有编码锚点，病案首页与医保上传只能按名称比对。
 * 2. 诊断：门诊/急诊医生站、住院病历、入院登记的结构化诊断下拉（/system/icd10/selectList）。
 *
 * 第三个页签「医保对照」回答的是另一件事：医生选的是院内临床码，医保 4101 报文只认医保版贯标码，
 * 两者之间的换算关系只由这张对照表提供。码表本身混装了两套口径（code_std 不可信），
 * 所以「这条码上传时换成哪条」必须人工核对后落表，程序不做任何字符串推导。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Plus, Refresh, Search, Delete, Edit, Upload} from '@element-plus/icons-vue';
import {
  deleteIcd10ById,
  deleteIcd9cm3ById,
  deleteIcdMappingById,
  getIcd10Page,
  getIcd9cm3Page,
  getIcdCoverage,
  getIcdLedgerPage,
  getIcdMappingPage,
  getIcdMappingPendingPage,
} from '@/api/system';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {hasPerm} from '@/lib/perm';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import Icd9cm3Edit from './Icd9cm3Edit.vue';
import Icd10Edit from './Icd10Edit.vue';
import IcdMappingEdit from './IcdMappingEdit.vue';
import IcdMappingImport from './IcdMappingImport.vue';
import IcdMappingDetail from './IcdMappingDetail.vue';

const activeTab = ref('op');
const isOpTab = computed(() => activeTab.value === 'op');
const isDiagTab = computed(() => activeTab.value === 'diag');
const isMapTab = computed(() => activeTab.value === 'map');
/** 操作列常显：只读角色也要看见「这一列是干嘛的」，按钮按权限置灰而不是整列消失 */
const canWrite = computed(() => hasPerm('system:icd:add'));
const canDelete = computed(() => hasPerm('system:icd:delete'));
/** 医保对照的录入/编辑与删除走同一套按钮码 */
const canMapWrite = computed(() => hasPerm('system:icd:add'));
const canMapDelete = computed(() => hasPerm('system:icd:delete'));
const tabHint = computed(() => {
  if (isOpTab.value) {
    return '手术申请单的「拟施手术」下拉取本表；停用的术式不再出现在下拉里，历史单据不受影响';
  }
  if (isDiagTab.value) {
    return '门诊/急诊/住院诊断下拉取本表；停用的诊断不再出现在下拉里，历史诊断不受影响';
  }
  return '报盘时按本表换码：一对一且已核对才自动换；一对多需编码员逐条选定；无对应码整单拦截，不回退临床码';
});

/** 三个页签各带表格，同一时刻只显示一个：按表格自身位置量下方占位，分页才不会被挤出视口 */
const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const loading = ref(false);
const total = ref(0);
const opRows = ref([]);
const diagRows = ref([]);
const mapRows = ref([]);
const pendingRows = ref([]);
const ledgerRows = ref([]);
/** 两张码表的对照覆盖率：待维护清单只有一百多条，不能让人误以为对照已经做完 */
const coverage = ref([]);
const coverageText = computed(() => {
  if (!isMapTab.value) return '';
  const kind = mapQuery.srcKind ?? 1;
  const c = coverage.value.find((x) => x.srcKind === kind);
  if (!c) return '';
  const name = kind === 2 ? '手术操作码' : '诊断码';
  // 三个数必须能对上：可报盘（已核对）+ 候选待核 + 官方表里没有的 = 总数
  const pending = c.pending || 0;
  const extra = pending > 0 ? `，候选待核 ${pending} 条` : '';
  return `${name}表 ${c.total} 条，可报盘 ${c.mapped} 条${extra}，未维护 ${c.unmapped} 条`;
});
/** 医保对照的两个视图：待维护（默认，打开就有东西可做）/ 已维护 */
const mapView = ref('pending');
const query = reactive({
  keyword: '',
  codeStd: null,
  status: null,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const mapQuery = reactive({
  srcKind: null,
  verified: null,
  onlyUnmapped: false,
  keyword: '',
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
/** 分页控件绑定当前页签自己的 query：两个页签总量与页码互不影响 */
const pageState = computed(() => (isMapTab.value ? mapQuery : query));

const loadList = async () => {
  loading.value = true;
  try {
    if (isMapTab.value) {
      const base = {
        srcKind: mapQuery.srcKind ?? undefined,
        keyword: mapQuery.keyword.trim() || undefined,
        pageNum: mapQuery.pageNum,
        pageSize: mapQuery.pageSize,
      };
      if (mapView.value === 'pending') {
        const res = await getIcdMappingPendingPage(base);
        pendingRows.value = res?.data?.records || [];
        total.value = Number(res?.data?.total || 0);
        return;
      }
      if (mapView.value === 'ledger') {
        // 台账以码表为主体，必须落到一张表：没选类别时按诊断看
        const res = await getIcdLedgerPage({
          ...base,
          srcKind: mapQuery.srcKind ?? 1,
          onlyUnmapped: mapQuery.onlyUnmapped || undefined,
        });
        ledgerRows.value = res?.data?.records || [];
        total.value = Number(res?.data?.total || 0);
        return;
      }
      const res = await getIcdMappingPage({...base, verified: mapQuery.verified ?? undefined});
      mapRows.value = res?.data?.records || [];
      total.value = Number(res?.data?.total || 0);
      return;
    }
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
  if (isMapTab.value) {
    mapQuery.pageNum = 1;
  } else {
    query.pageNum = 1;
  }
  loadList();
};
const onReset = () => {
  if (isMapTab.value) {
    mapQuery.srcKind = null;
    mapQuery.verified = null;
    mapQuery.onlyUnmapped = false;
    mapQuery.keyword = '';
    mapQuery.pageNum = 1;
  } else {
    query.keyword = '';
    query.codeStd = null;
    query.status = null;
    query.pageNum = 1;
  }
  loadList();
};
/** 覆盖率只在切到对照页签时拉一次，码表或对照变动后由 loadCoverage 刷新 */
const loadCoverage = async () => {
  try {
    const res = await getIcdCoverage();
    coverage.value = res?.data || [];
  } catch (e) {
    console.error(e);
  }
};
// Tab 切换要重置页码：三种列表总量不同，沿用上一页页码会落到空页
const onTabChange = () => {
  query.pageNum = 1;
  mapQuery.pageNum = 1;
  total.value = 0;
  if (isMapTab.value) {
    loadCoverage();
  }
  loadList();
};

/** 切视图：台账必须落到一张码表，没选类别时默认诊断；切换后页码归 1，覆盖率一起刷 */
const onMapViewChange = () => {
  if (mapView.value === 'ledger' && !mapQuery.srcKind) {
    mapQuery.srcKind = 1;
  }
  loadCoverage();
  onSearch();
};

/** 切码类别：台账和覆盖率都只认一张码表，不重查会留着上一张表的行 */
const onMapKindChange = () => {
  loadCoverage();
  onSearch();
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

// ---------------- 医保对照 ----------------
const mapEditVisible = ref(false);
const mapEditRow = ref(null);
const mapDetailVisible = ref(false);
const mapDetailRow = ref(null);
const mapImportVisible = ref(false);
const openMapCreate = () => {
  mapEditRow.value = null;
  mapEditVisible.value = true;
};
const openMapDetail = (row) => {
  // 台账行的 id 是 mappingId（未维护时为空），详情组件按对照行口径取字段
  mapDetailRow.value = {
    ...row,
    id: row.mappingId ?? row.id,
    srcKindText: row.srcKindText || (row.srcKind === 2 ? '手术操作' : '诊断'),
  };
  mapDetailVisible.value = true;
};
const openMapEdit = (row) => {
  mapEditRow.value = row;
  mapEditVisible.value = true;
};
/** 从待维护行直接录入：码已带过来，编码员只需选医保码 */
const openMapFromPending = (row) => {
  mapEditRow.value = {srcKind: row.srcKind, srcCode: row.srcCode, srcName: row.srcName};
  mapEditVisible.value = true;
};
/** 对照保存后列表与覆盖率一起刷：新增一条对照就少一条未维护 */
const onMapSaved = () => {
  loadList();
  loadCoverage();
};
const removeMap = async (row) => {  try {
    await ElMessageBox.confirm(
        `删除后「${row.srcCode} ${row.srcName || ''}」将回到「未维护对照」，报盘时会被拦下。确认删除？`,
        '删除医保对照',
        {type: 'warning'},
    );
  } catch {
    return;
  }
  try {
    await deleteIcdMappingById(row.id);
    ElMessage.success('已删除');
    loadList();
  } catch (e) {
    console.error(e);
  }
};

onMounted(() => {
  loadList();
  loadCoverage();
});
</script>
