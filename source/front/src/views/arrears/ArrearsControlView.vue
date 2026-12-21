<template>
  <div>
    <el-tabs v-model="activeTab" class="arrears-tabs">
      <!-- 欠费榜单 -->
      <el-tab-pane label="欠费榜单" name="board">
        <div v-loading="policyLoading" class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm mb-3">
          <div class="flex items-center gap-2 mb-3">
            <span class="font-medium text-gray-700">管控策略</span>
            <el-tag v-if="policy.stopEnabled === 1" size="small" type="danger">停费管控已开启</el-tag>
            <el-tag v-else size="small" type="info">停费管控关闭</el-tag>
            <el-tag v-if="policy.greenChannelExempt === 1" size="small" type="success">绿色通道免停费</el-tag>
          </div>
          <el-form inline label-width="90px">
            <el-form-item label="预警线(元)">
              <el-input-number v-model="policy.warnLine" :min="0" :precision="2" class="!w-40"/>
            </el-form-item>
            <el-form-item label="停费线(元)">
              <el-input-number v-model="policy.stopLine" :min="0" :precision="2" class="!w-40"/>
            </el-form-item>
            <el-form-item label="停费开关">
              <el-switch v-model="policy.stopEnabled" :active-value="1" :inactive-value="0"/>
            </el-form-item>
            <el-form-item label="拦截类别">
              <el-input v-model="policy.stopClasses" class="!w-52" placeholder="2检查,3检验,4治疗"/>
            </el-form-item>
            <el-form-item label="绿色通道">
              <el-switch v-model="policy.greenChannelExempt" :active-value="1" :inactive-value="0"/>
            </el-form-item>
            <el-form-item>
              <el-button v-perm="'charge:arrearsControl:add'" :loading="policySaving" type="primary" @click="savePolicy">
                保存策略
              </el-button>
            </el-form-item>
          </el-form>
        </div>

        <el-card class="query-card mb-3" shadow="never">
          <el-form :model="query" inline @submit.prevent>
            <el-form-item label="关键字">
              <el-input v-model="query.keyword" clearable placeholder="患者姓名 / 患者号" style="width: 200px"
                        @keyup.enter="query.pageNum = 1; loadBoard()"/>
            </el-form-item>
            <el-form-item>
              <el-button :icon="Search" type="primary" @click="query.pageNum = 1; loadBoard()">查询</el-button>
              <el-button :icon="Refresh" @click="reset">重置</el-button>
            </el-form-item>
          </el-form>
        </el-card>

        <el-card class="table-card" shadow="never">
          <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-fill-table stripe
                    data-testid="arrears-board-table">
            <el-table-column label="住院号" prop="admissionNo" width="165"/>
            <el-table-column label="患者" prop="patientName" width="190">
              <template #default="{ row }">
                <div class="flex items-center gap-2">
                  <span>{{ row.patientName }}</span>
                  <span class="text-gray-400 text-xs">{{ genderText(row.gender) }}{{ row.age != null ? ' ' + row.age + '岁' : '' }}</span>
                </div>
                <div class="text-gray-400 text-xs">{{ row.patientNo }}</div>
              </template>
            </el-table-column>
            <el-table-column label="病区 / 床位" prop="wardName" width="150">
              <template #default="{ row }">
                <div>{{ row.wardName || '—' }}</div>
                <div class="text-gray-400 text-xs">{{ row.bedNo ? row.bedNo + ' 床' : '' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="科室" prop="deptName" width="120">
              <template #default="{ row }">{{ row.deptName || '—' }}</template>
            </el-table-column>
            <el-table-column label="主治医生" prop="doctorName" width="100">
              <template #default="{ row }">{{ row.doctorName || '—' }}</template>
            </el-table-column>
            <el-table-column label="费别" prop="insuranceType" width="120">
              <template #default="{ row }">{{ row.insuranceType || '—' }}</template>
            </el-table-column>
            <el-table-column label="诊断" min-width="150" prop="diagnosis" show-overflow-tooltip>
              <template #default="{ row }">{{ row.diagnosis || '—' }}</template>
            </el-table-column>
            <el-table-column label="住院时间" prop="admitTime" width="165">
              <template #default="{ row }">
                <div>{{ (row.admitTime || '').slice(0, 16).replace('T', ' ') }}</div>
                <div class="text-gray-400 text-xs">{{ row.inpatientDays != null ? '第 ' + row.inpatientDays + ' 天' : '' }}</div>
              </template>
            </el-table-column>
            <el-table-column align="right" label="已发生费用" prop="chargedAmount" width="120">
              <template #default="{ row }">¥{{ fmt(row.chargedAmount) }}</template>
            </el-table-column>
            <el-table-column align="right" label="欠费金额" prop="arrearsAmount" width="130">
              <template #default="{ row }">
                <span :class="Number(row.arrearsAmount) >= (policy.stopLine || 0) ? 'text-red-600' : 'text-orange-500'"
                      class="font-semibold">
                  ¥{{ fmt(row.arrearsAmount) }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="管控状态" width="130">
              <template #default="{ row }">
                <el-tag v-if="row.greenChannel" size="small" type="success">{{ row.greenChannel }}·不停费</el-tag>
                <el-tag v-else-if="policy.stopEnabled === 1 && Number(row.arrearsAmount) >= (policy.stopLine || Infinity)"
                        size="small" type="danger">停费拦截中
                </el-tag>
                <el-tag v-else-if="policy.warnLine && Number(row.arrearsAmount) >= policy.warnLine"
                        size="small" type="warning">已达预警线
                </el-tag>
                <el-tag v-else size="small" type="info">欠费提示</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="110">
              <template #default="{ row }">
                <OpCell :actions="boardActions(row)"/>
              </template>
            </el-table-column>
          </el-table>
          <div class="list-footer flex items-center justify-end">
            <el-pagination v-model:current-page="query.pageNum" :page-size="query.pageSize" :total="total"
                           layout="total, prev, pager, next" @current-change="loadBoard"/>
          </div>
        </el-card>
      </el-tab-pane>

      <!-- 处置申请台账 -->
      <el-tab-pane label="处置申请" name="disposal">
        <el-card class="query-card mb-3" shadow="never">
          <el-form :model="dq" inline @submit.prevent>
            <el-form-item label="关键字">
              <el-input v-model="dq.keyword" clearable placeholder="患者姓名 / 住院号 / 申请单号" style="width: 240px"
                        @keyup.enter="dq.pageNum = 1; loadDisposals()"/>
            </el-form-item>
            <el-form-item label="状态">
              <el-select v-model="dq.applyStatus" style="width: 140px">
                <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value"/>
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button :icon="Search" type="primary" @click="dq.pageNum = 1; loadDisposals()">查询</el-button>
              <el-button :icon="Refresh" @click="resetDisposal">重置</el-button>
            </el-form-item>
          </el-form>
        </el-card>

        <el-card class="table-card" shadow="never">
          <el-table v-loading="disposalLoading" :data="disposals" :height="tableMaxHeight" data-fill-table stripe
                    data-testid="arrears-disposal-table">
            <el-table-column label="申请单号" prop="disposalNo" width="180"/>
            <el-table-column label="患者" prop="patientName" width="180">
              <template #default="{ row }">{{ row.patientName }}<span class="text-gray-400 ml-1">{{ row.patientNo }}</span>
              </template>
            </el-table-column>
            <el-table-column label="住院号" prop="admissionNo" width="170"/>
            <el-table-column label="科室" prop="deptName" width="120">
              <template #default="{ row }">{{ row.deptName || '—' }}</template>
            </el-table-column>
            <el-table-column label="处置方式" prop="disposalTypeText" width="150">
              <template #default="{ row }">
                <el-tag v-if="row.greenChannel" class="mr-1" size="small" type="success">{{ row.greenChannel }}</el-tag>
                {{ row.disposalTypeText }}
              </template>
            </el-table-column>
            <el-table-column align="right" label="申请金额" prop="applyAmount" width="120">
              <template #default="{ row }">¥{{ fmt(row.applyAmount) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="statusType(row.applyStatus)" size="small">{{ row.applyStatusText }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="申请人 / 时间" width="170">
              <template #default="{ row }">
                <div>{{ row.applyBy || '—' }}</div>
                <div class="text-gray-400 text-xs">{{ (row.applyTime || '').slice(0, 16).replace('T', ' ') }}</div>
              </template>
            </el-table-column>
            <el-table-column label="审批人 / 意见" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ row.auditBy || '—' }} {{ row.auditOpinion || '' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="150">
              <template #default="{ row }">
                <OpCell :actions="disposalActions(row)"/>
              </template>
            </el-table-column>
          </el-table>
          <div class="list-footer flex items-center justify-end">
            <el-pagination v-model:current-page="dq.pageNum" :page-size="dq.pageSize" :total="disposalTotal"
                           layout="total, prev, pager, next" @current-change="loadDisposals"/>
          </div>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <ArrearsDisposalEdit v-model="editVisible" :row="editRow" @saved="onSaved"/>
    <ArrearsDisposalDetail v-model="detailVisible" :id="detailId"/>
  </div>
</template>

<script setup>
import {onMounted, reactive, ref, watch} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Refresh, Search} from '@element-plus/icons-vue';
import OpCell from '@/components/his/OpCell.vue';
import ArrearsDisposalDetail from './ArrearsDisposalDetail.vue';
import ArrearsDisposalEdit from './ArrearsDisposalEdit.vue';
import {
  discardArrearsDisposal,
  getArrearsBoard,
  getArrearsDisposalPage,
  getArrearsPolicy,
  upsertArrearsPolicy,
  writeOffArrearsDisposal,
} from '@/api/inpatientSettlement';
import {DEFAULT_PAGE_SIZE} from '@/lib/pagination';
import {hasPerm} from '@/lib/perm';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const activeTab = ref('board');
// ---------------- 策略 ----------------
const policy = reactive({
  warnLine: null, stopLine: null,
  stopEnabled: 0, stopClasses: '2,3,4', greenChannelExempt: 1,
});
const policyLoading = ref(false);
const policySaving = ref(false);
const loadPolicy = async () => {
  policyLoading.value = true;
  try {
    const res = await getArrearsPolicy();
    if (res.code === 200 && res.data) {
      Object.assign(policy, res.data);
      // 开关只认 1/0，缺省行（null）按关闭/缺省开启归位，别让 el-switch 停在 null
      policy.stopEnabled = policy.stopEnabled === 1 ? 1 : 0;
      policy.greenChannelExempt = policy.greenChannelExempt === 0 ? 0 : 1;
    } else {
      ElMessage.error(res.message || '读取策略失败');
    }
  } catch (e) {
    console.error(e);
  } finally {
    policyLoading.value = false;
  }
};
const savePolicy = async () => {
  if (policy.stopEnabled === 1 && !policy.stopLine) {
    ElMessage.warning('开启停费管控必须设置停费线');
    return;
  }
  policySaving.value = true;
  try {
    const res = await upsertArrearsPolicy({
      warnLine: policy.warnLine, stopLine: policy.stopLine,
      stopEnabled: policy.stopEnabled, stopClasses: policy.stopClasses,
      greenChannelExempt: policy.greenChannelExempt,
    });
    if (res.code === 200) {
      ElMessage.success('策略已保存');
      loadPolicy();
    }
  } catch (e) {
    console.error(e);
  } finally {
    policySaving.value = false;
  }
};
// ---------------- 欠费榜 ----------------
const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const query = reactive({keyword: '', pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
// 多页签共用一个主表格：anchor:auto 取当前可见的 data-fill-table 表格撑满
const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});
const loadBoard = async () => {
  loading.value = true;
  try {
    const res = await getArrearsBoard({
      keyword: query.keyword.trim() || undefined,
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
  Object.assign(query, {keyword: '', pageNum: 1});
  loadBoard();
};
const fmt = (v) => (v == null ? '0.00' : Number(v).toFixed(2));
// 性别码值（1-男 2-女 9-未知），与 sys_patient.gender 注释一致
const genderText = (code) => ({1: '男', 2: '女', 9: '未知'}[code] || '');

// ---------------- 处置申请 ----------------
const disposalLoading = ref(false);
const disposals = ref([]);
const disposalTotal = ref(0);
// 'ALL' 哨兵：el-option 的 value 不许绑 null/undefined，只在发请求前映射回 undefined
const statusOptions = [
  {label: '全部', value: 'ALL'},
  {label: '待审批', value: 1},
  {label: '待核销', value: 2},
  {label: '已核销', value: 3},
  {label: '已驳回', value: 4},
  {label: '已作废', value: 5},
];
const dq = reactive({keyword: '', applyStatus: 'ALL', pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const statusType = (code) => ({1: 'warning', 2: 'primary', 3: 'success', 4: 'danger', 5: 'info'}[code] || 'info');

const loadDisposals = async () => {
  disposalLoading.value = true;
  try {
    const res = await getArrearsDisposalPage({
      keyword: dq.keyword.trim() || undefined,
      applyStatus: dq.applyStatus === 'ALL' ? undefined : dq.applyStatus,
      pageNum: dq.pageNum, pageSize: dq.pageSize,
    });
    if (res.code === 200) {
      disposals.value = res.data?.records || [];
      disposalTotal.value = Number(res.data?.total || 0);
    }
  } catch (e) {
    console.error(e);
  } finally {
    disposalLoading.value = false;
  }
};
const resetDisposal = () => {
  Object.assign(dq, {keyword: '', applyStatus: 'ALL', pageNum: 1});
  loadDisposals();
};

// 榜单行动作：只留「申请处置」，申请人交弹框填写
const boardActions = (row) => [
  {label: '申请处置', type: 'primary', show: hasPerm('charge:arrearsDisposal:add'), on: () => openEdit(row)},
];

// 台账行动作：详情常在最前；待核销给核销（财务科），待审批/待核销给作废（申请人）
const disposalActions = (row) => [
  {label: '详情', on: () => openDetail(row)},
  {
    label: '核销落账', type: 'primary',
    show: row.applyStatus === 2 && hasPerm('charge:arrearsDisposal:writeoff'),
    on: () => writeOff(row),
  },
  {
    label: '作废', type: 'danger',
    show: (row.applyStatus === 1 || row.applyStatus === 2) && hasPerm('charge:arrearsDisposal:add'),
    on: () => discard(row),
  },
];

const editVisible = ref(false);
const editRow = ref({});
const detailVisible = ref(false);
const detailId = ref(null);

const openEdit = (row) => {
  editRow.value = row;
  editVisible.value = true;
};
const openDetail = (row) => {
  detailId.value = row.id;
  detailVisible.value = true;
};
const onSaved = () => {
  // 新申请落库后榜单欠费额还没变（核销才变，坑位在台账里），刷新台账让申请单出现
  loadDisposals();
};

const writeOff = async (row) => {
  try {
    await ElMessageBox.confirm(
        `确认核销「${row.patientName}」的处置申请 ¥${fmt(row.applyAmount)}？核销后这笔金额从欠费口径扣减。`,
        '核销落账', {type: 'warning', confirmButtonText: '确认核销', cancelButtonText: '取消'});
  } catch (e) {
    return;
  }
  try {
    const res = await writeOffArrearsDisposal(row.id);
    if (res.code === 200) {
      ElMessage.success('已核销落账');
      loadDisposals();
      loadBoard();
    } else {
      ElMessage.error(res.message || '核销失败');
    }
  } catch (e) {
    console.error(e);
  }
};

const discard = async (row) => {
  let reason;
  try {
    const result = await ElMessageBox.prompt(
        `作废「${row.patientName}」的处置申请（${row.disposalNo}），并终止在跑的审批？`,
        '作废申请', {
          type: 'warning', confirmButtonText: '确认作废', cancelButtonText: '取消',
          inputPlaceholder: '填写作废原因', inputValidator: (v) => (v && v.trim() ? true : '请填写作废原因'),
        });
    reason = result.value.trim();
  } catch (e) {
    return;
  }
  try {
    const res = await discardArrearsDisposal({id: row.id, reason});
    if (res.code === 200) {
      ElMessage.success('已作废');
      loadDisposals();
    } else {
      ElMessage.error(res.message || '作废失败');
    }
  } catch (e) {
    console.error(e);
  }
};

// 切到处置页签才第一次拉台账（榜单页不该为它多跑一次查询）
watch(activeTab, (tab) => {
  if (tab === 'disposal' && disposals.value.length === 0) {
    loadDisposals();
  }
});

onMounted(() => {
  loadPolicy();
  loadBoard();
});
</script>
