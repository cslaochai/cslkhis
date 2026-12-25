<template>
  <div class="space-y-6">
    <!-- 头部：住院处与病区护士站分视角；嵌入护士站时不再重复页头 -->
    <div v-if="!embedded" class="flex items-start justify-between gap-4">
      <div>
        <h2 class="text-lg font-semibold text-slate-800">{{ isWardMode ? '在院患者' : '入院办理' }}</h2>
      </div>
      <el-button v-if="canAdmission" v-perm="'ipd:inpatient:add'" :icon="Plus" type="primary" @click="openAdmit">
        入院登记
      </el-button>
    </div>

    <!-- 统计卡片：住院处看全院，科主任/护士看科室，主管医师看本人医疗组 -->
    <div class="grid grid-cols-2 gap-4" :class="statsGridClass">
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <div class="flex items-center gap-3">
          <div class="rounded-lg bg-blue-50 p-2.5">
            <el-icon class="h-5 w-5 text-blue-600">
              <Suitcase/>
            </el-icon>
          </div>
          <div>
            <p class="text-xl font-bold text-blue-600">{{ stats.inHospitalCount }}</p>
            <p class="text-xs text-slate-500">{{ patientScopeLabel }}在院</p>
          </div>
        </div>
      </div>
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <div class="flex items-center gap-3">
          <div class="rounded-lg bg-purple-50 p-2.5">
            <el-icon class="h-5 w-5 text-purple-600">
              <CircleCheck/>
            </el-icon>
          </div>
          <div>
            <p class="text-xl font-bold text-purple-600">{{ stats.todayAdmitted }}</p>
            <p class="text-xs text-slate-500">今日入院</p>
          </div>
        </div>
      </div>
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <div class="flex items-center gap-3">
          <div class="rounded-lg bg-amber-50 p-2.5">
            <el-icon class="h-5 w-5 text-amber-600">
              <Clock/>
            </el-icon>
          </div>
          <div>
            <p class="text-xl font-bold text-amber-600">{{ stats.todayDischarged }}</p>
            <p class="text-xs text-slate-500">今日出院</p>
          </div>
        </div>
      </div>
      <div v-if="!isPersonalDoctor" class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <div class="flex items-center gap-3">
          <div class="rounded-lg bg-emerald-50 p-2.5">
            <el-icon class="h-5 w-5 text-emerald-600">
              <User/>
            </el-icon>
          </div>
          <div>
            <p class="text-xl font-bold text-emerald-600">{{ stats.bedUsageRate }}%</p>
            <p class="text-xs text-slate-500">
              {{ bedScopeLabel }}（{{ stats.occupiedBeds }}/{{ stats.totalBeds }}，空闲 {{ stats.freeBeds }}）
            </p>
          </div>
        </div>
      </div>
      <div v-if="canAdmission" class="rounded-lg border border-amber-200 bg-amber-50/40 p-4 shadow-sm">
        <div class="flex items-center gap-3">
          <div class="rounded-lg bg-amber-100 p-2.5">
            <el-icon class="h-5 w-5 text-amber-700">
              <Tickets/>
            </el-icon>
          </div>
          <div>
            <p class="text-xl font-bold text-amber-700">{{ stats.pendingAdmissionOrderCount }}</p>
            <p class="text-xs text-slate-500">待收治住院证（门诊已开证、未排床）</p>
          </div>
        </div>
      </div>
    </div>

    <!-- ================= 待收治（住院证）：门诊 → 住院这条桥的落点（住院处视角） ================= -->
    <div v-if="canAdmission" class="rounded-lg border border-amber-200 bg-white shadow-sm">
      <div class="flex flex-wrap items-center justify-between gap-3 border-b border-amber-100 bg-amber-50/50 px-4 py-3">
        <div class="flex items-center gap-2">
          <el-icon class="text-amber-700">
            <Tickets/>
          </el-icon>
          <span class="font-semibold text-slate-800">待收治（住院证）</span>
          <el-tag v-if="pendingTotal > 0" effect="dark" size="small" type="warning">{{ pendingTotal }}</el-tag>
        </div>
        <div class="flex items-center gap-2">
          <el-select v-model="pendingOnly" class="!w-40" size="small" @change="searchPending">
            <el-option :value="1" label="只看可用（未过期）"/>
            <el-option :value="0" label="全部住院证"/>
          </el-select>
          <el-input
              v-model="pendingQuery.keyword"
              :prefix-icon="Search"
              class="!w-60"
              clearable
              placeholder="患者姓名 / 住院证号 / 挂号号"
              size="small"
              @clear="searchPending"
              @keyup.enter="searchPending"
          />
          <el-button :icon="Search" size="small" @click="searchPending">查询</el-button>
        </div>
      </div>

      <template v-if="pendingTotal > 0">
        <el-table v-loading="pendingLoading" :data="pendingRows" empty-text="暂无待收治住院证" style="width: 100%">
        <el-table-column label="住院证号" prop="orderNo" width="140"/>
        <el-table-column label="患者" min-width="150">
          <template #default="{ row }">
            <div class="font-medium text-slate-800">{{ row.patientName }}</div>
            <div class="text-xs text-slate-500">{{ row.genderText }} · {{ row.age ?? '' }}岁 · {{
                row.phone || '无电话'
              }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="来源门诊" min-width="170">
          <template #default="{ row }">
            <div class="text-slate-700">{{ row.sourceDeptName || '' }} · {{ row.sourceDoctorName || '' }}</div>
            <div class="text-xs text-slate-500">挂号号 {{ row.registNo || '' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="拟收治科室" width="130">
          <template #default="{ row }">{{ row.applyDeptName || '' }}</template>
        </el-table-column>
        <el-table-column label="拟诊" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <div>{{ row.diagnosisName || '' }}</div>
            <div v-if="row.diagnosisCode" class="text-xs text-slate-400">{{ row.diagnosisCode }}</div>
          </template>
        </el-table-column>
        <el-table-column label="有效期至" width="150">
          <template #default="{ row }">
            <span :class="row.expired ? 'text-rose-500' : 'text-slate-600'">{{ row.validUntil || '' }}</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="orderStatusMap[row.orderStatus]?.type || 'info'" size="small">
              {{ row.orderStatusText || orderStatusMap[row.orderStatus]?.label || `未知(${row.orderStatus})` }}
            </el-tag>
            <!-- 过期是算出来的展示态，必须和"待收治"同时可见 -->
            <el-tag v-if="row.expired" class="ml-1" effect="plain" size="small" type="danger">已过期</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="收治结果" min-width="170">
          <template #default="{ row }">
            <template v-if="row.admissionId">
              <div class="text-slate-700">{{ row.admissionNo || '' }}</div>
              <div class="text-xs text-slate-500">
                收治科室 {{ row.admitDeptName || '' }}
                <el-tag v-if="row.deptAdjusted" class="ml-1" effect="plain" size="small" type="warning">调科</el-tag>
              </div>
            </template>
            <span v-else class="text-slate-400">—</span>
          </template>
        </el-table-column>
        <el-table-column align="center" fixed="right" label="操作" width="170">
          <template #default="{ row }">
            <el-button link
                v-if="row.orderStatus === 1 && !row.expired"
                v-perm="'ipd:inpatient:add'"
                :icon="Check"
                type="primary"
                @click="openAdmitFromOrder(row)"
            >收治入院
            </el-button>
            <el-button
                v-if="row.orderStatus === 1"
                v-perm="'ipd:inpatient:edit'"
                :icon="CircleClose"
                link
                type="danger"
                @click="cancelOrder(row)"
            >作废
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="flex justify-end px-4 py-3">
        <el-pagination
            v-model:current-page="pendingQuery.pageNum"
            :page-size="pendingQuery.pageSize"
            :total="pendingTotal"
            layout="total, prev, pager, next"
            size="small"
            @current-change="loadPending"
        />
      </div>
      </template>
      <div v-else class="px-4 py-6 text-center text-xs text-slate-400">暂无待收治住院证</div>
    </div>

    <!-- 查询条件 -->
    <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <div class="flex flex-wrap items-center gap-3">
        <el-input
            v-model="query.patientName"
            :prefix-icon="Search"
            class="!w-56"
            clearable
            placeholder="患者姓名 / 住院号"
            @clear="search"
            @keyup.enter="search"
        />
        <el-select v-model="query.wardId" class="!w-48" clearable placeholder="全部病区" @change="search">
          <el-option v-for="w in wards" :key="w.wardId" :label="w.wardName" :value="w.wardId">
            <span>{{ w.wardName }}</span>
            <span class="float-right text-xs text-slate-400">{{ w.occupiedBeds }}/{{ w.totalBeds }}</span>
          </el-option>
        </el-select>
        <el-radio-group v-model="query.admitStatus" @change="onStatusChange">
          <el-radio-button :value="1">在院</el-radio-button>
          <el-radio-button :value="0">已出院</el-radio-button>
          <!-- 'ALL' 而不是 null：EP 把 nil 的 value 当作「没传 value」，会退回废弃的 label 兜底并告警 -->
          <el-radio-button value="ALL">全部</el-radio-button>
        </el-radio-group>
        <el-button :icon="Search" type="primary" @click="search">查询</el-button>
        <el-button :icon="RefreshLeft" @click="resetQuery">重置</el-button>
      </div>
    </div>

    <!-- 列表 -->
    <div class="rounded-lg border border-slate-200 bg-white shadow-sm">
      <el-table v-loading="loading" :data="rows" style="width: 100%" data-fill-table :height="tableMaxHeight">
        <el-table-column label="住院号" prop="admissionNo" width="168" class-name="col-admission-no"/>
        <el-table-column label="患者" min-width="140">
          <template #default="{ row }">
            <div class="font-medium text-slate-800">{{ row.patientName || '' }}</div>
            <div class="text-xs text-slate-400">{{ genderText(row.gender) }} · {{ row.age ?? '' }}岁</div>
          </template>
        </el-table-column>
        <el-table-column label="科室 / 病区" min-width="160">
          <template #default="{ row }">
            <div>{{ row.deptName || '' }}</div>
            <div class="text-xs text-slate-400">{{ row.wardName || '' }} · {{ row.bedNo || '未分床' }}</div>
          </template>
        </el-table-column>
        <el-table-column align="center" label="入院途径" width="90">
          <template #default="{ row }">{{ textOf(admitWayMap, row.admitWay) }}</template>
        </el-table-column>
        <el-table-column label="门诊来源" show-overflow-tooltip width="160">
          <template #default="{ row }">
            <div class="text-slate-700">{{ row.registNo || '' }}</div>
            <div class="text-xs text-slate-400">{{ row.admissionOrderNo || '直接入院' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="入院日期" width="110">
          <template #default="{ row }">{{ dayText(row.admitTime) }}</template>
        </el-table-column>
        <el-table-column align="center" label="住院天数" width="90">
          <template #default="{ row }">{{ row.inpatientDays ?? 0 }} 天</template>
        </el-table-column>
        <el-table-column label="主要诊断" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.mainDiagnosisName || row.diagnosis || '' }}</template>
        </el-table-column>
        <el-table-column label="主管医师" width="100">
          <template #default="{ row }">{{ row.doctorName || '' }}</template>
        </el-table-column>
        <el-table-column v-if="canWardOperate" align="center" label="病案首页" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.summaryStatus" :type="summaryStatusMap[row.summaryStatus]?.type || 'info'" effect="plain"
                    size="small">
              {{ summaryStatusMap[row.summaryStatus]?.label || `未知(${row.summaryStatus})` }}
            </el-tag>
            <span v-else class="text-xs text-slate-400">未生成</span>
          </template>
        </el-table-column>
        <el-table-column v-if="canWardOperate" align="right" label="总费用" width="110">
          <template #default="{ row }">{{ money(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column label="操作" :width="opColumnWidth">
          <template #default="{ row }">
            <OpCell :actions="opActions(row)"/>
          </template>
        </el-table-column>
      </el-table>

      <div class="flex items-center justify-between border-t border-slate-100 px-4 py-3">
        <span class="text-xs text-slate-400">共 {{ total }} 条</span>
        <el-pagination
            v-model:current-page="query.pageNum"
            v-model:page-size="query.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="total"
            layout="sizes, prev, pager, next"
            @current-change="loadList"
            @size-change="() => { query.pageNum = 1; loadList() }"
        />
      </div>
    </div>

    <!-- ================= 详情 ================= -->
    <InpatientDetail v-model="detailVisible" :id="detailId"/>

    <!-- ================= 费用日清单 ================= -->
    <InpatientDailyBill v-model="dailyBillVisible" :row="feeRow"/>

    <!-- ================= 入院登记 ================= -->
    <InpatientAdmitEdit v-model="admitVisible" :admit-from-order="admitFromOrder"
                        :wards="wards" :employees="employees" @saved="onAdmitSaved"/>

    <!-- ================= 换床 ================= -->
    <InpatientBedTransferEdit v-model="transferVisible" :row="transferRow" @saved="onTransferSaved"/>

    <!-- ================= ICU 入科登记（转入 ICU 病区、尚未分床的在院患者） ================= -->
    <IcuAdmitEdit v-model="icuAdmitVisible" :admission="icuAdmitRow" @saved="onIcuAdmitSaved"/>

    <!-- ================= 出院办理 ================= -->
    <InpatientDischargeEdit v-model="dischargeVisible" :row="dischargeRow"
                            :employees="employees" @saved="onDischargeSaved"/>

    <!-- ================= 住院腕带打印 ================= -->
    <InpatientWristband v-model="wristbandVisible" :admission-id="wristbandAdmissionId"
                        :can-print="canPrintWristband"/>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref} from 'vue';
import {patientGenderText} from '@/lib/patientGender';
import {Check, CircleCheck, CircleClose, Clock, Document, Plus, Printer, RefreshLeft, Search, Suitcase, Tickets, User, View, Warning} from '@element-plus/icons-vue'
import {ElMessage, ElMessageBox} from 'element-plus';
import {
  getMyDeptInpatientListPage,
  getInpatientStats,
  getInpatientWardList,
} from '@/api/inpatient';
import {cancelAdmissionOrder, getAdmissionOrderListPage,} from '@/api/admissionOrder';
import InpatientDetail from './InpatientDetail.vue';
import InpatientAdmitEdit from './InpatientAdmitEdit.vue';
import InpatientBedTransferEdit from './InpatientBedTransferEdit.vue';
import InpatientDischargeEdit from './InpatientDischargeEdit.vue';
import InpatientWristband from '@/components/his/InpatientWristband.vue';
import InpatientDailyBill from './InpatientDailyBill.vue';
import IcuAdmitEdit from '@/views/icu/IcuAdmitEdit.vue';
import {getIcuBedBoard} from '@/api/icu';
import {hasPerm} from '@/lib/perm';
import {isSystemAdminRole} from '@/lib/role-workspace';
import {
  BED_OPS_ROLES,
  CHIEF_DOCTOR_ROLE,
  DISCHARGE_ROLES,
  hasAnyRole
} from '@/lib/inpatientOps';
import {STAFF_TYPE_DOCTOR} from '@/lib/staffLabel';
import {getEmployeeList} from '@/api/system';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {admitWayMap, money, orderStatusMap, summaryStatusMap, textOf} from '@/lib/inpatient';
import OpCell from '@/components/his/OpCell.vue';

import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});
// 性别文案统一走 lib/patientGender：0 是历史脏码值，渲染成「未知(0)」而不是"女"
const genderText = (g) => patientGenderText(g);
// 入院只按日展示：后端 DATETIME/ISO 都截前 10 位，不显示时分秒
const dayText = (v) => (v ? String(v).replace('T', ' ').slice(0, 10) : '');
// 住院处/病区护士站口径：
// - auto：护士/护士长进来是病区视角，管理员进来是入院办理视角
// - admission：只做住院证收治/入院登记，不碰临床出院
// - ward：只做本病区在院患者/腕带/换床/出院
const props = defineProps({
  mode: {type: String, default: 'auto'},
  embedded: {type: Boolean, default: false},
});
const currentRole = localStorage.getItem('currentRole') || '';
// 本人员工ID（/auth/info 带回、Header 落 localStorage）：出院要判「是不是这个患者的主管医师」
const myEmployeeId = localStorage.getItem('employeeId') || '';
const isSystemAdmin = isSystemAdminRole(currentRole);
const isBedOpsRole = hasAnyRole(currentRole, BED_OPS_ROLES);
const isWardMode = computed(() =>
  props.mode === 'ward' || (props.mode === 'auto' && isBedOpsRole)
);
const canAdmission = computed(() =>
  !isWardMode.value && (currentRole === '10012' || hasPerm('ipd:inpatient:add'))
);
const isChiefDoctor = computed(() => currentRole === CHIEF_DOCTOR_ROLE);
const isPersonalDoctor = computed(() => !isSystemAdmin
  && !isBedOpsRole
  && !isChiefDoctor.value
  && hasAnyRole(currentRole, DISCHARGE_ROLES));
const patientScopeLabel = computed(() => {
  if (canAdmission.value) return '全院';
  if (isPersonalDoctor.value) return '我的';
  if (isChiefDoctor.value || isBedOpsRole) return '本科室';
  return '授权范围';
});
const bedScopeLabel = computed(() => canAdmission.value ? '全院床位使用率' : '科室床位使用率');
const statsGridClass = computed(() => {
  if (canAdmission.value) return 'lg:grid-cols-5';
  if (isPersonalDoctor.value) return 'lg:grid-cols-3';
  return 'lg:grid-cols-4';
});
// 病区视角：只决定「病案首页/总费用」这些列的显隐（页面职责），不代表可以操作
const canWardOperate = computed(() => isWardMode.value);
// ------------------------------------------------------------------
// 操作按钮：岗位 + 权限码双闸（与后端 InpatientOpsRoleConst 同口径）
//
// 管理员持有全量业务码，但它的工作对象是配置不是患者：在院患者的换床、出院
// 一律不给，只留详情 / 费用日清单 / 腕带查看（只读）。
// ------------------------------------------------------------------
// 换床：护理单元床位作业
const canTransfer = computed(() => !isSystemAdmin && canWardOperate.value
  && isBedOpsRole && hasPerm('ipd:inpatient:edit'));
// 出院：医师开单动作（医生 / 急诊医生 / 科主任），护士与管理员都不出现
const canDischarge = computed(() => !isSystemAdmin
  && hasAnyRole(currentRole, DISCHARGE_ROLES) && hasPerm('ipd:inpatient:edit'));
// 腕带出纸：入出院处办入院、护理单元补打都要用，只认写权限码；内容查看不受此限
const canPrintWristband = computed(() => hasPerm('ipd:inpatient:edit'));
// 操作列宽度按实际渲染的按钮算：详情 + 日清单 + 腕带为底，换床/出院各占一格
const opColumnWidth = computed(() => {
  let width = 236;
  if (canTransfer.value) width += 66;
  if (canDischarge.value) width += 66;
  if (hasPerm('ipd:icu:add')) width += 66;
  return width;
});
// ------------------------------------------------------------------
// ICU 入科登记：转入 ICU 病区、尚未分床的在院患者，就地登记入科
// 「哪些病区算 ICU」按病区实际配置的 ICU 床位判断，不看科室名称
// ------------------------------------------------------------------
const icuWardIds = ref(new Set());
const icuAdmitVisible = ref(false);
const icuAdmitRow = ref(null);
const loadIcuWards = async () => {
  // 床位看板接口要 ipd:icu:list：没这个码的住院处账号不必打这一枪
  if (!hasPerm('ipd:icu:list')) return;
  try {
    const res = await getIcuBedBoard();
    icuWardIds.value = new Set((res?.data || []).map((b) => String(b.wardId)).filter((v) => v && v !== 'null'));
  } catch (e) {
    console.error('ICU 病区加载失败', e);
  }
};
const canIcuAdmit = (row) =>
    row.admitStatus === 1 && !row.bedId && icuWardIds.value.has(String(row.wardId));
const openIcuAdmit = (row) => {
  icuAdmitRow.value = {
    admissionId: row.id,
    patientId: row.patientId,
    patientNo: row.patientNo,
    patientName: row.patientName,
    deptId: row.deptId,
    deptName: row.deptName,
  };
  icuAdmitVisible.value = true;
};
const onIcuAdmitSaved = () => {
  ElMessage.success('入科登记成功');
  loadList();
};
// ------------------------------------------------------------------
// 列表
// ------------------------------------------------------------------
const loading = ref(false);
const rows = ref([]);
const query = reactive({
  patientName: '',
  wardId: null,
  admitStatus: 1,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const total = ref(0);
const stats = reactive({
  inHospitalCount: 0, todayAdmitted: 0, todayDischarged: 0,
  totalBeds: 0, freeBeds: 0, occupiedBeds: 0, bedUsageRate: 0,
});
const wards = ref([]);
const employees = ref([]);
const loadList = async () => {
  loading.value = true;
  try {
    const res = await getMyDeptInpatientListPage({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      patientName: query.patientName || undefined,
      wardId: query.wardId || undefined,
      admitStatus: query.admitStatus === 'ALL' ? undefined : query.admitStatus,
    });
    rows.value = res.data?.records || [];
    total.value = Number(res.data?.total || 0);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    loading.value = false;
  }
};
const loadStats = async () => {
  try {
    const res = await getInpatientStats();
    Object.assign(stats, res.data || {});
  } catch { /* 统计失败不阻塞列表 */
  }
};
const loadWards = async () => {
  try {
    const res = await getInpatientWardList();
    wards.value = res.data || [];
  } catch { /* 忽略 */
  }
};
const loadEmployees = async () => {
  try {
    const res = await getEmployeeList({staffType: STAFF_TYPE_DOCTOR, status: 1});
    employees.value = (res.data || []).map((e) => ({
      id: String(e.id),
      empName: e.empName,
      deptName: e.deptName || ''
    }));
  } catch { /* 忽略 */
  }
};
const search = () => {
  query.pageNum = 1;
  loadList();
};
const resetQuery = () => {
  query.patientName = '';
  query.wardId = null;
  query.admitStatus = 1;
  query.pageNum = 1;
  loadList();
};
const onStatusChange = () => {
  query.pageNum = 1;
  loadList();
};
// ------------------------------------------------------------------
// 费用（日清单只读）
// ------------------------------------------------------------------
const dailyBillVisible = ref(false);
const feeRow = ref(null);
const openDailyBill = (row) => {
  feeRow.value = row;
  dailyBillVisible.value = true;
};
// ------------------------------------------------------------------
// 详情
// ------------------------------------------------------------------
const detailVisible = ref(false);
const detailId = ref(null);
const openDetail = (row) => {
  detailId.value = row.admissionId;
  detailVisible.value = true;
};
// ------------------------------------------------------------------
// 待收治（住院证）—— 门诊 → 住院这条桥的落点
//
// 这里是三甲真实链路上最容易断的一环：门诊医生开完住院证，患者拿着证到入院处，
// 入院处按证排床收治。这个页签就是"入院处的那张待办清单"。
//
// 两个口径不可混：
// 1. 「待收治」是库里的状态；「已过期」是后端按 valid_until 实时算的展示态。
//    一条证可以同时是"待收治 + 已过期"，此时它不能再被收治（后端会拒），
//    所以界面必须把两件事都摆出来，不能让入院处以为还能用。
// 2. 收治时入院处可以**调科**（真实医院允许），但调了就不能装作是按原计划收的，
//    列表里会用「调科」标记把差异显出来（后端 deptAdjusted）。
// ------------------------------------------------------------------
const pendingLoading = ref(false);
const pendingRows = ref([]);
const pendingTotal = ref(0);
const pendingOnly = ref(1);
const pendingQuery = reactive({keyword: '', pageNum: 1, pageSize: 5});
const loadPending = async () => {
  pendingLoading.value = true;
  try {
    const res = await getAdmissionOrderListPage({
      pageNum: pendingQuery.pageNum,
      pageSize: pendingQuery.pageSize,
      keyword: pendingQuery.keyword || undefined,
      onlyPending: pendingOnly.value,
    });
    pendingRows.value = res.data?.records || [];
    pendingTotal.value = Number(res.data?.total || 0);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    pendingLoading.value = false;
  }
};
const searchPending = () => {
  pendingQuery.pageNum = 1;
  loadPending();
};
const cancelOrder = async (row) => {
  try {
    const {value} = await ElMessageBox.prompt(`作废住院证 ${row.orderNo}（${row.patientName}）。作废必须写原因，这条记录会留痕。`, '作废住院证', {
      inputPlaceholder: '如：患者放弃住院 / 电话联系不上 / 门诊诊断已修正',
      inputValidator: (v) => (!!v && v.trim().length > 0) || '作废原因不能为空'
    });
    await cancelAdmissionOrder({id: row.id, cancelReason: value});
    ElMessage.success('住院证已作废');
    await Promise.all([loadPending(), loadStats()]);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
// ------------------------------------------------------------------
// 入院登记
// ------------------------------------------------------------------
const admitVisible = ref(false);
/** 非空表示本次入院是「按住院证收治」，表单会锁掉患者与入院途径（由证决定） */
const admitFromOrder = ref(null);
const openAdmit = () => {
  admitFromOrder.value = null;
  admitVisible.value = true;
};
const openAdmitFromOrder = (row) => {
  admitFromOrder.value = row;
  admitVisible.value = true;
};
const onAdmitSaved = async () => {
  await Promise.all([loadList(), loadStats(), loadWards(), loadPending()]);
};
// ------------------------------------------------------------------
// 换床
// ------------------------------------------------------------------
const transferVisible = ref(false);
const transferRow = ref(null);
const openTransfer = (row) => {
  transferRow.value = row;
  transferVisible.value = true;
};
const onTransferSaved = async () => {
  await Promise.all([loadList(), loadWards()]);
};
// ------------------------------------------------------------------
// 出院办理
// ------------------------------------------------------------------
const dischargeVisible = ref(false);
const dischargeRow = ref(null);
const openDischarge = (row) => {
  dischargeRow.value = row;
  dischargeVisible.value = true;
};
const onDischargeSaved = async () => {
  await Promise.all([loadList(), loadStats(), loadWards()]);
};
// 归属判定：科主任可代本科室任何患者开出院；其余医师只能是这个患者的主管医师。
// 老数据没有登记入院医生（doctorId 为空）时判不了归属，放行给后端兜（后端同一口径）。
const isAttendingDoctor = (row) => {
  // 后端 listMyDeptPage 已按主管/主诊组长/协作/科主任计算 writable；前端只做按钮显隐，最终以后端写闸为准。
  if (row?.writable === true) return true;
  if (row?.writable === false) return false;
  if (currentRole === CHIEF_DOCTOR_ROLE) return true;
  if (!row?.doctorId) return true;
  return String(row.doctorId) === myEmployeeId;
};
const dischargeBlockReason = (row) => {
  if (row.admitStatus !== 1) return '已出院';
  if (!isAttendingDoctor(row)) {
    return `仅该患者的主管医师（${row.doctorName || '—'}）或科主任可办理出院`;
  }
  return '';
};
// 病案首页不在这里写：首页（含诊断、手术操作）由主管医生在住院医生站录，科主任审核，
// 病区护士站只办入出院。护士站能看的是「住院详情 → 病案首页」只读页与列表上的首页状态标签。

// 住院腕带：入科后佩戴的身份腕带，只在住院侧出（门诊/急诊分诊不打）
const wristbandVisible = ref(false);
const wristbandAdmissionId = ref(null);
const openWristband = (row) => {
  wristbandAdmissionId.value = row.admissionId;
  wristbandVisible.value = true;
};
const confirmDischargeFromList = (row) => {
  const blocked = dischargeBlockReason(row);
  if (blocked) {
    ElMessage.warning(blocked);
    return;
  }
  ElMessageBox.confirm(`确认为「${row.patientName}」办理出院？出院会释放床位并把住院天数、离院方式回写到病案首页。`, '出院确认', {
    type: 'warning',
    confirmButtonText: '去填出院信息',
    cancelButtonText: '取消'
  }).then(() => openDischarge(row)).catch(() => {
  });
};
onMounted(async () => {
  await Promise.all([loadWards(), loadEmployees(), loadIcuWards()]);
  await Promise.all([loadList(), loadStats(), loadPending()]);
});

// 操作列动作：按行给（同一页面不同状态/角色可用的动作数不同），内联/更多由 OpCell 按 3 个收口
const opActions = (row) => [
  {label: '详情', icon: View, type: 'primary', on: () => openDetail(row)},
  {label: '日清单', icon: Document, type: 'primary', on: () => openDailyBill(row)},
  {label: '腕带', icon: Printer, type: 'primary', disabled: row.admitStatus !== 1, on: () => openWristband(row)},
  {label: '换床', icon: Warning, show: (canTransfer) && hasPerm('ipd:inpatient:edit'), disabled: row.admitStatus !== 1, on: () => openTransfer(row)},
  {label: '入科', icon: Suitcase, show: hasPerm('ipd:icu:add') && canIcuAdmit(row), on: () => openIcuAdmit(row)},
  {label: '出院', icon: Check, show: (canDischarge) && hasPerm('ipd:inpatient:edit'), disabled: !!dischargeBlockReason(row), title: dischargeBlockReason(row), on: () => confirmDischargeFromList(row)},
];
</script>

<style scoped>
:deep(.col-admission-no .cell) {
  white-space: nowrap;
  word-break: keep-all;
}
</style>
