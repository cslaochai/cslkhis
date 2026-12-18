<template>
  <div>
    <el-row :gutter="12" class="stat-row">
      <el-col v-for="kv in [
        ['待接单', board?.pendingSign], ['待皮试', board?.pendingTest], ['待输注', board?.waiting],
        ['输液中', board?.infusing], ['已完成', board?.finished], ['已取消', board?.cancelled]]"
              :key="kv[0]" :span="4">
        <el-card data-testid="ir-stat-card" shadow="never">
          <div class="stat-label">{{ kv[0] }}</div>
          <div :data-testid="'ir-stat-' + kv[0]" class="stat-value">{{ kv[1] ?? '' }}</div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 待接单：医生开立并已缴费的静滴处方，护士按处方签到，不再自己录单 -->
    <el-card class="block" shadow="never">
      <template #header>
        <div class="card-head">
          <span>待接单（已缴费静滴处方）</span>
          <div class="head-ops">
            <el-input v-model="pendingKeyword" clearable data-testid="ir-pending-keyword"
                      placeholder="患者姓名 / 处方号 / 患者号" size="small" style="width:220px"
                      @keyup.enter="loadPending"/>
            <el-button data-testid="ir-pending-search" size="small" @click="loadPending">查询</el-button>
            <el-button data-testid="ir-pending-refresh" size="small" @click="reload">刷新</el-button>
          </div>
        </div>
      </template>
      <el-table v-loading="pendingLoading" :data="pending" data-testid="ir-pending-table" empty-text="没有待接单的输液处方"
                max-height="260" size="small" stripe>
        <el-table-column label="处方号" prop="prescriptionNo" width="170"/>
        <el-table-column label="组" width="60">
          <template #default="{ row }">第 {{ (row.comboGroup ?? 0) + 1 }} 组</template>
        </el-table-column>
        <el-table-column label="患者" prop="patientName" width="100"/>
        <el-table-column label="药品" min-width="220" prop="drugSummary" show-overflow-tooltip/>
        <el-table-column label="皮试" width="80">
          <template #default="{ row }">
            <el-tag v-if="row.needSkinTest === 1" type="warning">需皮试</el-tag>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="科室" prop="deptName" width="120"/>
        <el-table-column label="开单医师" prop="doctorName" width="100"/>
        <el-table-column label="缴费时间" prop="payTime" width="160"/>
        <el-table-column fixed="right" label="操作" width="100">
          <template #default="{ row }">
            <el-button v-perm="'medtech:infusion:edit'" :data-testid="'ir-sign-' + row.prescriptionNo" link
                       type="primary" @click="openSignIn(row)">签到
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card class="block" shadow="never">
      <template #header>
        <div class="card-head">
          <span>座位图（点空闲座位给无座患者补座）</span>
          <div class="head-ops">
            <el-button v-perm="'medtech:infusion:edit'" data-testid="ir-admit-open" size="small"
                       @click="openManualAdmit">手工补录（无处方）
            </el-button>
            <el-button v-perm="'medtech:infusion:add'" data-testid="ir-seat-add" size="small" @click="openSeatDlg()">
              新增座位
            </el-button>
          </div>
        </div>
      </template>
      <div class="seat-grid">
        <el-tooltip v-for="s in seats" :key="s.id" :content="seatTip(s)" placement="top">
          <div :class="seatClass(s)" :data-testid="'ir-seat-' + s.seatNo" class="seat" @click="openSeatClick(s)">
            <div class="seat-no">{{ s.seatNo }}</div>
            <div class="seat-area">{{ s.area }}</div>
            <div class="seat-status">{{ seatTip(s) }}</div>
          </div>
        </el-tooltip>
        <el-empty v-if="!seats.length" description="暂无座位，请先新增座位"/>
      </div>
    </el-card>

    <!-- 输液台账查询（两卡式：查询卡 + 表格卡，口径参照 views/system/user/UserView.vue） -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable data-testid="ir-status-filter" placeholder="全部状态"
                     style="width:140px">
            <el-option v-for="(t, k) in STATUS_TEXT" :key="k" :label="t" :value="k"/>
          </el-select>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" clearable data-testid="ir-keyword" placeholder="患者姓名 / 单号"
                    style="width:200px"/>
        </el-form-item>
        <el-form-item>
          <el-button data-testid="ir-search" @click="loadPage">查询</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="pageData.records" :height="tableMaxHeight" data-testid="ir-table" stripe>
        <el-table-column label="单号" prop="infusionNo" width="160"/>
        <el-table-column label="处方号" width="160">
          <template #default="{ row }">
            <span v-if="row.prescriptionNo">{{ row.prescriptionNo }}（第 {{ (row.comboGroup ?? 0) + 1 }} 组）</span>
            <el-tag v-else size="small" type="info">手工补录</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="患者" prop="patientName" width="100"/>
        <el-table-column label="药品" min-width="160" prop="drugDetail" show-overflow-tooltip>
          <template #default="{ row }">{{ row.drugDetail || row.drugSummary }}</template>
        </el-table-column>
        <el-table-column label="座位" width="90">
          <template #default="{ row }">{{ row.seatNo || '未分配' }}</template>
        </el-table-column>
        <el-table-column label="皮试" width="140">
          <template #default="{ row }">
            <span v-if="row.skinTestId">{{
                row.skinTestDrug
              }}（{{ row.skinTestResult === 1 ? '阴性' : row.skinTestResult === 2 ? '阳性' : '待判读' }}）</span>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="STATUS_TAG[row.status]" data-testid="ir-row-status">{{ STATUS_TEXT[row.status] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="输液费" width="110">
          <template #default="{ row }">
            <el-tag v-if="row.chargeStatus === 1" type="success">{{ row.chargeAmount }} 元</el-tag>
            <el-tooltip v-else-if="row.chargeStatus === 2" :content="row.chargeFailReason || '计费失败'">
              <el-tag type="danger">计费失败</el-tag>
            </el-tooltip>
            <el-tag v-else-if="row.chargeStatus === 3" size="small" type="info">无需计费</el-tag>
            <span v-else>待记账</span>
          </template>
        </el-table-column>
        <el-table-column label="签到/开始" width="160">
          <template #default="{ row }">{{ row.signTime || row.startTime || '—' }}</template>
        </el-table-column>
        <el-table-column label="责任护士" prop="nurseName" width="100"/>
        <el-table-column fixed="right" label="操作" min-width="240">
          <template #default="{ row }">
            <el-button v-for="op in ops(row)" :key="op.key" v-perm="op.perm" :data-testid="'ir-op-' + op.key"
                       :icon="op.icon" :type="op.type" link @click.stop="op.handler">{{ op.label }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                       :page-sizes="PAGE_SIZES" :total="pageData.total" data-testid="ir-pagination"
                       layout="total, sizes, prev, pager, next" @change="loadPage"/>
      </div>
    </el-card>

    <!-- 座位维护 -->
    <InfusionSeatEdit v-model="seatDlg" :seat="seatRow" @saved="loadBoard"/>

    <!-- 手工补录（无处方场景） -->
    <InfusionAdmitEdit v-model="admitDlg" :seat="admitSeat" :seats="seats" @saved="reload"/>

    <!-- 签到接单 -->
    <InfusionSignIn v-model="signDlg" :bottle="signRow" :seats="seats" @saved="reload"/>

    <!-- 打皮试 -->
    <InfusionSkinTestEdit v-model="opDlg" :row="opRow" @saved="reload"/>

    <!-- 护理操作（判读/开始/巡视/结束/取消） -->
    <InfusionOpsEdit v-model="opsDlg" :mode="opsMode" :row="opRow" @saved="reload"/>

    <!-- 分配座位：已签到但没座位 -->
    <el-dialog v-model="assignDlg" title="分配座位" width="420px">
      <el-form label-width="90px">
        <el-form-item label="患者">
          <el-select v-model="assignRowId" data-testid="ir-assign-patient" filterable placeholder="选已签到未占座的患者"
                     style="width:240px">
            <el-option v-for="r in seatlessRows" :key="r.id" :label="`${r.patientName}（${r.infusionNo}）`"
                       :value="r.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="座位">
          <el-select v-model="assignSeatId" data-testid="ir-assign-seat" filterable placeholder="选空闲座位"
                     style="width:220px">
            <el-option v-for="s in freeSeats" :key="s.id" :label="`${s.seatNo}（${s.area}）`" :value="s.id"/>
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button v-perm="'medtech:infusion:edit'" data-testid="ir-assign-save" type="primary" @click="saveAssignSeat">
          确定
        </el-button>
        <el-button @click="assignDlg = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 巡视单 -->
    <el-dialog v-model="roundsDlg" title="巡视记录" width="640px">
      <el-table :data="rounds" data-testid="ir-rounds-table">
        <el-table-column label="时间" prop="roundTime" width="160"/>
        <el-table-column label="滴速" prop="dripRate" width="80"/>
        <el-table-column label="余量(ml)" prop="remainingVolume" width="100"/>
        <el-table-column label="护士" prop="nurseName" width="100"/>
        <el-table-column label="备注" min-width="160" prop="remark" show-overflow-tooltip/>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from 'vue';
import {ElMessage} from 'element-plus';
import InfusionAdmitEdit from './InfusionAdmitEdit.vue';
import InfusionOpsEdit from './InfusionOpsEdit.vue';
import InfusionSeatEdit from './InfusionSeatEdit.vue';
import InfusionSignIn from './InfusionSignIn.vue';
import InfusionSkinTestEdit from './InfusionSkinTestEdit.vue';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import {
  assignInfusionSeat,
  getInfusionBoard,
  listInfusionPage,
  listInfusionRounds,
  listPendingInfusion,
} from '@/api/infusionRoom';
import {
  CircleCheck, CircleClose, Document, DocumentChecked, FirstAidKit, OfficeBuilding, Timer, VideoPlay,
} from '@element-plus/icons-vue'

const STATUS_TEXT = {
  1: '待皮试', 2: '待输注', 3: '输液中', 4: '已完成', 5: '已取消',
};
const STATUS_TAG = {
  1: 'warning', 2: 'primary', 3: 'danger', 4: 'success', 5: 'info',
};
const SEAT_STATUS_TEXT = {1: '空闲', 2: '占用', 3: '停用'};
const board = ref(null);
const seats = ref([]);
const pending = ref([]);
const pendingKeyword = ref('');
const pendingLoading = ref(false);
const pageData = ref({records: [], total: 0});
const query = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, status: null, keyword: ''});
const loading = ref(false);
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const freeSeats = computed(() => (seats.value || []).filter((s) => s.seatStatus === 1));
const loadBoard = async () => {
  const res = await getInfusionBoard();
  board.value = res?.data || null;
  seats.value = board.value?.seats || [];
};
const loadPending = async () => {
  pendingLoading.value = true;
  try {
    const res = await listPendingInfusion({keyword: pendingKeyword.value});
    pending.value = res?.data || [];
  } finally {
    pendingLoading.value = false;
  }
};
const loadPage = async () => {
  loading.value = true;
  try {
    const res = await listInfusionPage(query.value);
    pageData.value = res?.data || {records: [], total: 0};
  } finally {
    loading.value = false;
  }
};
const reload = async () => {
  await Promise.all([loadBoard(), loadPending(), loadPage(), loadSeatless()]);
};
onMounted(reload);
// ---------------- 座位维护 ----------------
const seatDlg = ref(false);
const seatRow = ref(null);
const openSeatDlg = (seat) => {
  seatRow.value = seat || null;
  seatDlg.value = true;
};
// ---------------- 签到接单 ----------------
const signDlg = ref(false);
const signRow = ref(null);
const openSignIn = (row) => {
  signRow.value = row;
  signDlg.value = true;
};
// ---------------- 入座（手工补录，无处方场景） ----------------
const admitDlg = ref(false);
const admitSeat = ref(null);
const openManualAdmit = () => {
  admitSeat.value = null;
  admitDlg.value = true;
};
// ---------------- 分配座位 ----------------
const assignDlg = ref(false);
const assignRowId = ref(null);
const assignSeatId = ref(null);
// 已签到但没座位的单（分配座位选患者用；一次取够，不做分页）
const seatlessRows = ref([]);
const loadSeatless = async () => {
  const res = await listInfusionPage({pageNum: 1, pageSize: 100, seatlessOnly: 1});
  seatlessRows.value = (res?.data?.records || []).filter((r) => r.status === 1 || r.status === 2);
};
const openSeatClick = (seat) => {
  if (seat.seatStatus !== 1) {
    ElMessage.warning('座位不是空闲状态');
    return;
  }
  if (!seatlessRows.value.length) {
    ElMessage.info('当前没有已签到但没座位的患者；自带药请用「手工补录」');
    return;
  }
  assignRowId.value = seatlessRows.value[0].id;
  assignSeatId.value = seat.id;
  assignDlg.value = true;
};
const saveAssignSeat = async () => {
  if (!assignRowId.value || !assignSeatId.value) {
    ElMessage.warning('请选择患者与座位');
    return;
  }
  const res = await assignInfusionSeat({infusionId: assignRowId.value, seatId: assignSeatId.value});
  if (res?.code === 200) {
    ElMessage.success('座位已分配');
    assignDlg.value = false;
    reload();
  }
};
// ---------------- 护理操作（判读/开始/巡视/结束/取消） ----------------
const opsDlg = ref(false);
const opsMode = ref('start');
const opDlg = ref(false);
const opRow = ref(null);
const openOps = (row, mode) => {
  opRow.value = row;
  opsMode.value = mode;
  opsDlg.value = true;
};
const openSkinTest = (row) => {
  opRow.value = row;
  opDlg.value = true;
};
const openJudge = (row) => openOps(row, 'judge');
const openStart = (row) => openOps(row, 'start');
const openRound = (row) => openOps(row, 'round');
const openFinish = (row) => openOps(row, 'finish');
const openCancel = (row) => openOps(row, 'cancel');
const roundsDlg = ref(false);
const rounds = ref([]);
const openRounds = async (row) => {
  const res = await listInfusionRounds(row.id);
  rounds.value = res?.data || [];
  roundsDlg.value = true;
};
const seatClass = (s) => ({
  'seat-free': s.seatStatus === 1,
  'seat-busy': s.seatStatus === 2,
  'seat-disabled': s.seatStatus === 3,
});
const seatTip = (s) => s.seatStatus === 2
    ? `${s.patientName || ''} · ${STATUS_TEXT[s.infusionStatus] || ''}`
    : SEAT_STATUS_TEXT[s.seatStatus];
const ops = (row) => {
  const list = [];
  if ((row.status === 1 || row.status === 2) && !row.seatNo)
    list.push({
      key: 'seat',
      label: '分配座位',
      icon: OfficeBuilding,
      perm: 'medtech:infusion:edit',
      type: 'primary',
      handler: () => {
        assignRowId.value = row.id;
        assignSeatId.value = null;
        assignDlg.value = true;
      }
    });
  if (row.status === 1 && !row.skinTestId)
    list.push({
      key: 'st',
      label: '打皮试',
      icon: FirstAidKit,
      perm: 'medtech:infusion:edit',
      type: 'warning',
      handler: () => openSkinTest(row)
    });
  if (row.status === 1 && row.skinTestId)
    list.push({
      key: 'judge',
      label: '判读',
      icon: DocumentChecked,
      perm: 'medtech:infusion:edit',
      type: 'warning',
      handler: () => openJudge(row)
    });
  if (row.status === 2)
    list.push({
      key: 'start',
      label: '开始',
      icon: VideoPlay,
      perm: 'medtech:infusion:edit',
      type: 'success',
      handler: () => openStart(row)
    });
  if (row.status === 3) {
    list.push({
      key: 'round',
      label: '巡视',
      icon: Timer,
      perm: 'medtech:infusion:edit',
      type: 'primary',
      handler: () => openRound(row)
    });
    list.push({
      key: 'fin',
      label: '结束',
      icon: CircleCheck,
      perm: 'medtech:infusion:edit',
      type: 'success',
      handler: () => openFinish(row)
    });
  }
  if (row.status !== 4 && row.status !== 5)
    list.push({
      key: 'cancel',
      label: '取消',
      icon: CircleClose,
      perm: 'medtech:infusion:edit',
      type: 'danger',
      handler: () => openCancel(row)
    });
  if (row.status === 3 || row.status === 4)
    list.push({
      key: 'rounds',
      label: '巡视单',
      icon: Document,
      perm: 'medtech:infusion:list',
      type: 'info',
      handler: () => openRounds(row)
    });
  return list;
};
</script>

<style scoped>
.stat-row {
  margin-bottom: 12px;
}

.stat-label {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.stat-value {
  font-size: 24px;
  font-weight: 600;
  margin-top: 4px;
}

.block {
  margin-bottom: 12px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.seat-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.seat {
  width: 118px;
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
  padding: 8px 10px;
  cursor: pointer;
  transition: box-shadow .15s;
}

.seat:hover {
  box-shadow: var(--el-box-shadow-light);
}

.seat-no {
  font-weight: 600;
}

.seat-area {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.seat-status {
  font-size: 12px;
  margin-top: 2px;
}

.seat-free {
  background: #f0f9eb;
  border-color: #b3e19d;
}

.seat-busy {
  background: #fef0f0;
  border-color: #fbc4c4;
  cursor: not-allowed;
}

.seat-disabled {
  background: #f4f4f5;
  border-color: #d3d4d6;
  color: var(--el-text-color-disabled);
  cursor: not-allowed;
}
</style>
