<template>
  <div>
    <div class="mb-3">
      <h1 class="text-xl font-bold text-slate-900">DRG 权重与费率</h1>
    </div>

    <el-card class="mb-3" shadow="never">
      <div class="flex flex-wrap items-center gap-4">
        <span class="text-sm font-medium text-slate-700">DRG 结算费率</span>
        <el-input-number
            v-model="rateInput"
            :min="0.01"
            :precision="4"
            :step="100"
            controls-position="right"
            data-testid="drg-rate-input"
            style="width: 200px"
        />
        <span class="text-sm text-slate-500">元/权重</span>
        <el-button
            v-perm="'report:drgWeight:edit'"
            :icon="Check"
            :loading="savingRate"
            data-testid="drg-rate-save"
            type="primary"
            @click="saveRate"
        >
          保存费率
        </el-button>
        <el-tag v-if="rateConfigured" size="small" type="success">当前生效：{{ currentRate }} 元/权重</el-tag>
        <el-tag v-else size="small" type="danger">费率未配置，结算金额不计算</el-tag>
        <span class="text-sm text-slate-400">改费率会重算全部病组（2.0 + 3.0 版本）的支付标准快照</span>
      </div>
    </el-card>

    <!-- 覆盖度：逐行看「—」看不出缺口规模，这里直接给「N 组里 M 组有权重、还缺 K 组」 -->
    <div class="grid grid-cols-3 gap-3 mb-3">
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm" data-testid="drg-coverage-total">
        <p class="text-xs text-gray-500">权重覆盖（{{ coverage.version || '未配置版本' }}）</p>
        <p class="text-2xl font-semibold mt-1 text-blue-600">
          {{ coverage.weightedGroups ?? 0 }}<span class="text-sm text-gray-400"> / {{ coverage.totalGroups ?? 0 }} 组</span>
        </p>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm" data-testid="drg-coverage-missing">
        <p class="text-xs text-gray-500">缺权重病组</p>
        <p class="text-2xl font-semibold mt-1"
           :class="Number(coverage.missingWeight) > 0 ? 'text-amber-600' : 'text-emerald-600'">
          {{ coverage.missingWeight ?? 0 }}
        </p>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm" data-testid="drg-coverage-rate">
        <p class="text-xs text-gray-500">费率口径</p>
        <p class="text-sm mt-2 text-slate-700">
          <span v-if="coverage.rateConfigured">{{ coverage.rate }} 元/权重</span>
          <span v-else class="text-red-600">费率未配置，该版本支付标准全部为空</span>
        </p>
      </div>
    </div>

    <el-card class="query-card mb-3" shadow="never">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="方案版本">
          <el-select v-model="query.version" :fit-input-width="false" style="width: 150px" @change="handleVersionChange">
            <el-option label="chs-drg-2.0" value="chs-drg-2.0"/>
            <el-option label="3.0" value="3.0"/>
          </el-select>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input
              v-model="query.keyword"
              clearable
              data-testid="drg-weight-keyword"
              placeholder="DRG 编码 / 组名称 / ADRG / MDC"
              style="width: 230px"
              @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="行类型">
          <el-select v-model="query.rowKind" :fit-input-width="false" clearable placeholder="全部" style="width: 150px">
            <el-option :value="0" label="正常入组"/>
            <el-option :value="1" label="QY 歧义组"/>
            <el-option :value="2" label="未入组占位"/>
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button :icon="Search" type="primary" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-testid="drg-weight-table" stripe>
        <el-table-column label="DRG 编码" prop="drgCode" width="110"/>
        <el-table-column label="DRG 组名称" min-width="200" prop="drgName" show-overflow-tooltip/>
        <el-table-column align="center" label="MDC" prop="mdcCode" width="80"/>
        <el-table-column align="center" label="ADRG" prop="adrgCode" width="90"/>
        <el-table-column align="center" label="行类型" width="110">
          <template #default="{ row }">
            <el-tag v-if="Number(row.rowKind) === 0" size="small" type="success">正常入组</el-tag>
            <el-tag v-else-if="Number(row.rowKind) === 1" size="small" type="warning">QY 歧义组</el-tag>
            <el-tag v-else size="small" type="info">未入组占位</el-tag>
          </template>
        </el-table-column>
        <el-table-column align="right" label="权重 (RW)" width="130">
          <template #default="{ row }">
            <span class="font-medium text-slate-800">{{ row.weight ?? '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column align="right" label="支付标准 (元)" width="150">
          <template #default="{ row }">{{ row.payStandard ?? '—' }}</template>
        </el-table-column>
        <el-table-column align="center" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="Number(row.status) === 1 ? 'success' : 'info'" size="small">
              {{ Number(row.status) === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新" width="150">
          <template #default="{ row }">
            <p class="text-[14px] text-slate-600">{{ row.updateBy || '—' }}</p>
            <p class="text-[13px] text-slate-400">{{ row.updateTime || '' }}</p>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="110">
          <template #default="{ row }">
            <el-button
                v-perm="'report:drgWeight:edit'"
                :disabled="Number(row.rowKind) !== 0 || Number(row.status) !== 1"
                :icon="Edit"
                link
                type="primary"
                @click="openEdit(row)"
            >
              维护权重
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="list-footer flex items-center justify-end">
        <el-pagination
            v-model:current-page="query.pageNum"
            v-model:page-size="query.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="total"
            layout="total, prev, pager, next, sizes"
            @current-change="loadList"
            @size-change="handleSearch"
        />
      </div>
    </el-card>

    <DrgWeightEdit v-model="editVisible" :rate="currentRate" :row="editRow" @saved="loadList"/>
  </div>
</template>

<script setup>
/**
 * DRG 权重与费率维护（biz_drg_group.weight / pay_standard + sys_config drg.rate）。
 * 维护归口：医保结算员（16）维护；系统管理员（1）只读；审计统计员（17）不授本页。
 * 写接口后端另有医保经办岗闸（MedpayRoles.SETTLE_ROLE_EXPR），单靠权限码勾选不算数。
 */
import {onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Check, Edit, Refresh, Search} from '@element-plus/icons-vue';
import {drgWeightCoverage, drgWeightListPage, drgWeightRate, saveDrgRate} from '@/api/drg';
import {getDrgDefaultVersion} from '@/api/system';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import DrgWeightEdit from './DrgWeightEdit.vue';

const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const query = reactive({
  version: 'chs-drg-2.0',
  keyword: '',
  rowKind: null,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const {tableMaxHeight} = useTableMaxHeight();

const currentRate = ref('');
const rateConfigured = ref(false);
const rateInput = ref(0.01);
const savingRate = ref(false);

const loadRate = async () => {
  try {
    const res = await drgWeightRate();
    currentRate.value = res.data?.rate || '';
    rateConfigured.value = !!res.data?.configured;
    const n = Number(currentRate.value);
    if (Number.isFinite(n) && n > 0) {
      rateInput.value = n;
    }
  } catch (e) {
    console.error(e);
  }
};

const loadList = async () => {
  loading.value = true;
  try {
    const res = await drgWeightListPage({
      version: query.version || undefined,
      keyword: query.keyword?.trim() || undefined,
      rowKind: query.rowKind ?? undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    });
    rows.value = res.data?.records || [];
    total.value = Number(res.data?.total || 0);
  } catch (e) {
    console.error(e);
  } finally {
    loading.value = false;
  }
};
const handleSearch = () => {
  query.pageNum = 1;
  loadList();
};

// 权重覆盖度（当前生效版本）：逐行看「—」看不出缺口规模，先给规模
const coverage = ref({});
const loadCoverage = async () => {
  try {
    const res = await drgWeightCoverage(query.version || undefined);
    coverage.value = res.data || {};
  } catch (e) {
    console.error(e);
  }
};

// 版本切换：覆盖度与列表都按新版本重取（覆盖度是版本的属性，不能沿用旧版的数）
const handleVersionChange = () => {
  loadCoverage();
  handleSearch();
};

const resetQuery = () => {
  query.keyword = '';
  query.rowKind = null;
  query.pageNum = 1;
  loadList();
};

const saveRate = async () => {
  if (!(Number(rateInput.value) > 0)) {
    ElMessage.warning('请填写大于 0 的费率');
    return;
  }
  try {
    await ElMessageBox.confirm(
        `将 DRG 费率改为 ${Number(rateInput.value)} 元/权重？保存后会按新费率重算全部病组的支付标准（权重 × 费率）。`,
        '费率变更确认', {type: 'warning', confirmButtonText: '保存', cancelButtonText: '取消'}
    );
  } catch {
    return;
  }
  savingRate.value = true;
  try {
    await saveDrgRate({rate: Number(rateInput.value)});
    ElMessage.success('费率已保存，支付标准已重算');
    await loadRate();
    await loadCoverage();
    await loadList();
  } catch (e) {
    console.error(e);
  } finally {
    savingRate.value = false;
  }
};

const editVisible = ref(false);
const editRow = ref(null);
const openEdit = (row) => {
  editRow.value = row;
  editVisible.value = true;
};

onMounted(async () => {
  try {
    const res = await getDrgDefaultVersion();
    if (res.data?.dbVersion) {
      query.version = res.data.dbVersion;
    }
  } catch (e) {
    console.error(e);
  }
  await loadRate();
  await loadCoverage();
  await loadList();
});
</script>