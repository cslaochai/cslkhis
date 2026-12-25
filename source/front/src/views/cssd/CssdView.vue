<template>
  <div>
    <el-tabs v-model="activeTab" class="cssd-tabs">
      <!-- ① 备包任务：排台定版按术式自动带出，供应室在这里配包、发放 -->
      <el-tab-pane label="备包任务" name="demand">
        <el-card class="query-card mb-3" shadow="never">
          <div class="flex flex-wrap items-center gap-3">
            <el-date-picker v-model="demandRange" class="!w-64" end-placeholder="结束日期" range-separator="至"
                            start-placeholder="开始日期" type="daterange" value-format="YYYY-MM-DD"/>
            <el-select v-model="demandStatus" :fit-input-width="false" class="!w-36" clearable placeholder="全部状态">
              <el-option v-for="d in demandStatusOptions" :key="d.value" :label="d.label" :value="d.value"/>
            </el-select>
            <el-input v-model="demandKeyword" clearable class="!w-52" placeholder="手术单号/患者/器械包"
                      @keyup.enter="demandPageNum = 1; loadDemand()"/>
            <el-button :icon="Search" type="primary" @click="demandPageNum = 1; loadDemand()">查询</el-button>
            <el-button :icon="Refresh" @click="resetDemand">重置</el-button>
          </div>
        </el-card>

        <el-card class="table-card" shadow="never">
          <el-table v-loading="demandLoading" :data="demandRows" :height="tableMaxHeight" data-testid="cssd-demand-table"
                    stripe>
            <el-table-column label="手术单号" prop="applyNo" width="145"/>
            <el-table-column label="患者" prop="patientName" width="70"/>
            <el-table-column label="计划术式" min-width="140" prop="plannedOperationName" show-overflow-tooltip/>
            <el-table-column label="手术间" prop="operationRoom" width="110"/>
            <el-table-column label="计划开始" width="100">
              <template #default="{ row }">
                <div>{{ fmtTime(row.plannedStartTime).slice(0, 10) }}</div>
                <div class="text-xs text-slate-400">{{ fmtTime(row.plannedStartTime).slice(11, 16) }}</div>
              </template>
            </el-table-column>
            <el-table-column label="器械包" min-width="130" show-overflow-tooltip>
              <template #default="{ row }">
                <div>{{ row.packName }}</div>
                <div v-if="row.packNo" class="text-xs text-slate-400">{{ row.packNo }}</div>
              </template>
            </el-table-column>
            <el-table-column align="center" label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="demandStatusTag(row.status)" disable-transitions>{{ row.statusText }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="175">
              <template #default="{ row }">
                <el-button v-if="row.status === 0" v-perm="'asset:cssd:edit'" :icon="Box" link type="primary"
                           @click="openPrep(row)">配包
                </el-button>
                <el-button v-if="row.status === 1" v-perm="'asset:cssd:edit'" :icon="Van" link type="primary"
                           @click="issueDemand(row)">发放
                </el-button>
                <el-button v-if="row.packId" :icon="Connection" link type="primary"
                           @click="openDetailByPack(row)">追溯链
                </el-button>
              </template>
            </el-table-column>
            <template #empty>
              <div class="py-6 text-sm text-slate-400">近 7 天没有待备包的手术</div>
            </template>
          </el-table>
          <div class="list-footer flex items-center justify-end">
            <el-pagination v-model:current-page="demandPageNum" :page-size="demandPageSize" :total="demandTotal"
                           layout="total, prev, pager, next" @current-change="loadDemand"/>
          </div>
        </el-card>
      </el-tab-pane>

      <!-- ② 器械包台账：回收登记 / 回收确认 / 逐环节流转 / 追溯链 -->
      <el-tab-pane label="器械包台账" name="pack">
        <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
          <div class="flex items-start justify-between gap-4">
            <el-form :model="query" inline @submit.prevent>
              <el-form-item label="关键字">
                <el-input v-model="query.keyword" clearable placeholder="条码/包名/科室" style="width: 200px"
                          @keyup.enter="query.pageNum = 1; loadList()"/>
              </el-form-item>
              <el-form-item label="状态">
                <el-select v-model="query.status" :fit-input-width="false" clearable placeholder="状态"
                           style="width: 120px">
                  <el-option v-for="d in statusDict" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-button :icon="Search" type="primary" @click="query.pageNum = 1; loadList()">查询</el-button>
                <el-button :icon="Refresh" @click="reset">重置</el-button>
              </el-form-item>
            </el-form>
            <div class="flex shrink-0 items-start gap-3">
              <el-button v-perm="'asset:cssd:apply'" data-testid="cssd-apply-btn" plain
                         @click="applyVisible = true">申请回收
              </el-button>
              <el-button v-perm="'asset:cssd:edit'" data-testid="cssd-receive-btn" plain type="primary"
                         @click="openReceive">器械回收登记
              </el-button>
            </div>
          </div>
        </el-card>

        <el-card class="table-card" shadow="never">
          <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-testid="cssd-table" stripe>
            <el-table-column label="器械包条码" prop="packNo" width="155"/>
            <el-table-column label="器械包名称" min-width="110" prop="packName" show-overflow-tooltip/>
            <el-table-column label="申领科室" prop="deptName" width="90">
              <template #default="{ row }">{{ row.deptName || '' }}</template>
            </el-table-column>
            <el-table-column label="来源" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ row.sourceDesc || row.sourceTypeText || '科室自送' }}</template>
            </el-table-column>
            <el-table-column label="灭菌" width="150">
              <template #default="{ row }">
                <div>{{ methodText(row.sterilizeMethod) }}</div>
                <div v-if="row.sterilizerNo || row.batchNo" class="truncate text-xs text-slate-400">
                  {{ [row.sterilizerNo, row.batchNo].filter(Boolean).join(' / ') }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="最近流转" width="95">
              <template #default="{ row }">
                <div>{{ fmtTime(row.lastNodeTime).slice(0, 10) }}</div>
                <div class="text-xs text-slate-400">{{ fmtTime(row.lastNodeTime).slice(11, 16) }}</div>
              </template>
            </el-table-column>
            <el-table-column align="center" label="状态" prop="status" width="85">
              <template #default="{ row }">
                <el-tag :type="cssdStatusTag(row.status)" disable-transitions>{{ statusText(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="175">
              <template #default="{ row }">
                <!-- 0-待回收 只有「回收确认」，不能直接流转；1..5 才是供应室的逐环节流转 -->
                <el-button :icon="CircleCheck" v-if="row.status === 0" v-perm="'asset:cssd:edit'" link type="warning"
                           @click="confirmReceive(row)">回收确认
                </el-button>
                <el-button :icon="Switch" v-if="row.status >= 1 && row.status <= 5" v-perm="'asset:cssd:edit'" link
                           type="primary" @click="openAdvance(row)">流转
                </el-button>
                <!-- 6-已发放 由申领科室本人签收（后端按包归属科室收口，供应室签不了） -->
                <el-button :icon="CircleCheck" v-if="row.status === 6" v-perm="'asset:cssd:apply'" link type="success"
                           @click="signPack(row)">签收
                </el-button>
                <el-button :icon="Connection" link type="primary" @click="openDetail(row)">追溯链</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div ref="footerRef" class="list-footer flex items-center justify-end">
            <el-pagination v-model:current-page="query.pageNum" :page-size="query.pageSize" :total="total"
                           layout="total, prev, pager, next" @current-change="loadList"/>
          </div>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- 回收登记（供应室建包，无来源单据的直收） -->
    <CssdReceiveAdd v-model="receiveVisible" :method-dict="methodDict" @saved="loadList"/>

    <!-- 申请回收（临床/手术室护士送交，落 0-待回收 等供应室签收；灭菌方式不在申请端选） -->
    <CssdApplyEdit v-model="applyVisible" @saved="loadList"/>

    <!-- 流转（灭菌方式 + 锅次批次在这里填，供应室定） -->
    <CssdAdvanceEdit v-model="advanceVisible" :method-dict="methodDict" :row="advanceRow" @saved="loadList"/>

    <!-- 配包（按台次的备包任务：灭菌方式与批次由供应室定） -->
    <CssdDemandPrep v-model="prepVisible" :method-dict="methodDict" :row="prepRow" @saved="loadDemand"/>

    <!-- 追溯链 -->
    <CssdTraceDetail v-model="detailVisible" :id="detailId" :method-dict="methodDict" :status-dict="statusDict"/>
  </div>
</template>

<script setup>
/**
 * 消毒供应 CSSD（G22，菜单 903）
 *
 * 两个页签：
 * ① 备包任务：排台定版按术式目录挂的默认器械包自动带出（689/690），供应室在此配包、发放；
 * ② 器械包台账：回收登记（建包）→ 清洗 → 打包 → 灭菌（必填锅次/批次）→ 储存（不合格自动退回清洗）→ 发放。
 * 追溯节点只增不改；详情弹窗展示全链路时间线。
 */
import {onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Refresh, Search, Connection, Switch, CircleCheck, Box, Van} from '@element-plus/icons-vue';
import {cssdListPage, cssdReceiveConfirm, cssdSign} from '@/api/cssd';
import {cssdDemandIssue, cssdDemandListPage} from '@/api/cssdDemand';
import CssdReceiveAdd from './CssdReceiveAdd.vue';
import CssdApplyEdit from './CssdApplyEdit.vue';
import CssdAdvanceEdit from './CssdAdvanceEdit.vue';
import CssdDemandPrep from './CssdDemandPrep.vue';
import CssdTraceDetail from './CssdTraceDetail.vue';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {cssdStatusTag, fmtTime} from '@/lib/cssd';
import {DEFAULT_PAGE_SIZE} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
// ---------------- 字典 ----------------
const statusDict = ref([]);
const methodDict = ref([]);
const statusText = (v) => dictLabelText(statusDict.value, v);
const methodText = (v) => dictLabelText(methodDict.value, v);
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(`${DICT_TYPE.CSSD_PACK_STATUS},${DICT_TYPE.CSSD_STERIL_METHOD}`);
    statusDict.value = res?.data?.[DICT_TYPE.CSSD_PACK_STATUS] || [];
    methodDict.value = res?.data?.[DICT_TYPE.CSSD_STERIL_METHOD] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};

// ---------------- ① 备包任务 ----------------
const activeTab = ref('demand');
const demandStatusOptions = [
  {value: 0, label: '待配包'},
  {value: 1, label: '已配包'},
  {value: 2, label: '已发放'},
  {value: 3, label: '已签收'},
  {value: 5, label: '已取消'},
];
const demandStatusTag = (v) => {
  if (v === 0) return 'info';
  if (v === 1 || v === 2) return 'warning';
  if (v === 3) return 'success';
  return 'info';
};
const demandLoading = ref(false);
const demandRows = ref([]);
const demandTotal = ref(0);
const demandStatus = ref(null);
const demandKeyword = ref('');
const demandRange = ref(defaultRange());
const demandPageNum = ref(1);
const demandPageSize = ref(DEFAULT_PAGE_SIZE);

function defaultRange() {
  const end = new Date();
  const start = new Date();
  start.setDate(start.getDate() - 7);
  const fmt = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  return [fmt(start), fmt(end)];
}

const loadDemand = async () => {
  demandLoading.value = true;
  try {
    const res = await cssdDemandListPage({
      status: demandStatus.value ?? undefined,
      keyword: demandKeyword.value.trim() || undefined,
      fromDate: demandRange.value?.[0],
      toDate: demandRange.value?.[1],
      pageNum: demandPageNum.value, pageSize: demandPageSize.value,
    });
    if (res.code === 200) {
      demandRows.value = res.data?.records || [];
      demandTotal.value = Number(res.data?.total || 0);
    }
  } catch (e) {
    console.error('加载备包任务失败', e);
  } finally {
    demandLoading.value = false;
  }
};
const resetDemand = () => {
  demandStatus.value = null;
  demandKeyword.value = '';
  demandRange.value = defaultRange();
  demandPageNum.value = 1;
  loadDemand();
};

const prepVisible = ref(false);
const prepRow = ref(null);
const openPrep = (row) => {
  prepRow.value = row;
  prepVisible.value = true;
};

const issueDemand = async (row) => {
  try {
    await ElMessageBox.confirm(
        `确认把「${row.packName}」发往 ${row.operationRoom || '手术间'}（${row.patientName} ${row.applyNo}）？发出后等手术间签收。`,
        '发放', {type: 'info', confirmButtonText: '确认发放', cancelButtonText: '取消'});
  } catch {
    return;
  }
  try {
    const res = await cssdDemandIssue({id: row.id});
    if (res.code === 200) {
      ElMessage.success('已发放');
      loadDemand();
    }
  } catch (e) {
    console.error('发放失败', e);
  }
};

// ---------------- ② 器械包台账 ----------------
const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const query = reactive({keyword: '', status: null, pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const loadList = async () => {
  loading.value = true;
  try {
    const res = await cssdListPage({
      keyword: query.keyword.trim() || undefined,
      status: query.status ?? undefined,
      pageNum: query.pageNum, pageSize: query.pageSize,
    });
    if (res.code === 200) {
      rows.value = res.data?.records || [];
      total.value = Number(res.data?.total || 0);
    }
  } catch (e) {
    console.error(e);
  } finally {
    loading.value = false;
  }
};
const reset = () => {
  Object.assign(query, {keyword: '', status: null, pageNum: 1});
  loadList();
};
// ---------------- 回收登记 ----------------
const receiveVisible = ref(false);
const applyVisible = ref(false);
const openReceive = () => {
  receiveVisible.value = true;
};
// ---------------- 流转 ----------------
const advanceVisible = ref(false);
const advanceRow = ref(null);
const openAdvance = (row) => {
  advanceRow.value = row;
  advanceVisible.value = true;
};
// ---------------- 回收确认（临床科室申请过来的 0-待回收） ----------------
// 无表单的纯动作，按规范留页面（ElMessageBox 确认），不另拆弹框；
// 交接差异说明走 prompt：缺件/破损/临时加包必须当场说清楚，写进追溯节点
const confirmReceive = async (row) => {
  const source = row.sourceDesc ? `来源：${row.sourceDesc}${row.sourceNo ? '（' + row.sourceNo + '）' : ''}。` : '';
  let diffNote = '';
  try {
    const {value} = await ElMessageBox.prompt(
        `${source}确认回收「${row.packName}」（${row.deptName || '未填科室'} 送交）？确认后进入清洗流程。与申请不一致时请在下方写明原因。`,
        '回收确认', {
          type: 'warning',
          confirmButtonText: '确认回收',
          cancelButtonText: '取消',
          inputType: 'textarea',
          inputPlaceholder: '可不填；缺件、破损、临时加包请写明',
        });
    diffNote = (value || '').trim();
  } catch {
    return; // 用户点了取消
  }
  try {
    const res = await cssdReceiveConfirm({packId: row.id, diffNote: diffNote || undefined});
    if (res.code === 200) {
      ElMessage.success(diffNote ? '已确认回收，差异已记入追溯链' : '已确认回收');
      loadList();
    }
  } catch (e) {
    console.error('确认回收失败', e);
  }
};
// ---------------- 科室签收（6-已发放 → 7-已签收） ----------------
// 谁用包谁签收：后端按包的归属科室收口，供应室或别科代签会被拒；
// 手术室护士不走住院护士站，签收入口必须和申请入口在同一页，否则包到门口没人能签。
const signPack = async (row) => {
  try {
    await ElMessageBox.confirm(
        `确认签收器械包「${row.packName}」（${row.packNo}）？签收后本次循环闭环。`,
        '科室签收', {type: 'info', confirmButtonText: '确认签收', cancelButtonText: '取消'});
  } catch {
    return; // 用户点了取消
  }
  try {
    const res = await cssdSign({packId: row.id});
    if (res.code === 200) {
      ElMessage.success('签收成功');
      loadList();
    }
  } catch (e) {
    console.error('签收失败', e);
  }
};
// ---------------- 详情（追溯链） ----------------
const detailVisible = ref(false);
const detailId = ref(null);
const openDetail = (row) => {
  detailId.value = row.id;
  detailVisible.value = true;
};
const openDetailByPack = (row) => {
  detailId.value = row.packId;
  detailVisible.value = true;
};
onMounted(() => {
  loadDicts();
  loadDemand();
  loadList();
});
</script>
