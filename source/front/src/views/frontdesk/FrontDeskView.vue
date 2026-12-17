<template>
  <div class="space-y-4 p-4">
    <!-- 概览 -->
    <div class="grid grid-cols-2 gap-3 lg:grid-cols-4">
      <div class="rounded-lg border border-slate-200 bg-white px-4 py-3">
        <div class="text-xs text-slate-500">借出中</div>
        <div class="mt-1 text-2xl font-semibold text-slate-800">{{ overview.outCount || 0 }}</div>
      </div>
      <div class="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3">
        <div class="text-xs text-rose-600">超期未还</div>
        <div class="mt-1 text-2xl font-semibold text-rose-700">{{ overview.overdueCount || 0 }}</div>
      </div>
      <div class="rounded-lg border border-slate-200 bg-white px-4 py-3">
        <div class="text-xs text-slate-500">今日借出</div>
        <div class="mt-1 text-2xl font-semibold text-slate-800">{{ overview.todayBorrowCount || 0 }}</div>
      </div>
      <div class="rounded-lg border border-amber-200 bg-amber-50 px-4 py-3">
        <div class="text-xs text-amber-700">待办事项（失物 {{ overview.pendingLostCount || 0 }}）</div>
        <div class="mt-1 text-2xl font-semibold text-amber-800">{{ overview.pendingServiceCount || 0 }}</div>
      </div>
    </div>

    <!-- 今日出诊公告（只读，停诊/换诊事实来源门诊排班） -->
    <el-card shadow="never">
      <template #header>
        <div class="flex items-center justify-between">
          <span class="text-sm font-medium text-slate-700">今日出诊公告</span>
          <span class="text-xs text-slate-400">只读 · 来源门诊排班</span>
        </div>
      </template>
      <div v-if="stopNotices.length" class="space-y-2">
        <div v-for="(n, i) in stopNotices" :key="i"
             class="flex flex-wrap items-center gap-x-4 gap-y-1 rounded border px-3 py-2 text-sm"
             :class="n.noticeType === 1 ? 'border-rose-100 bg-rose-50' : 'border-amber-100 bg-amber-50'">
          <el-tag size="small" effect="plain" :type="n.noticeType === 1 ? 'danger' : 'warning'">
            {{ n.noticeTypeText }}
          </el-tag>
          <span class="font-medium" :class="n.noticeType === 1 ? 'text-rose-700' : 'text-amber-700'">{{ n.deptName }}</span>
          <template v-if="n.noticeType === 1">
            <span class="text-slate-700">{{ n.doctorName }}</span>
            <span class="text-slate-500">{{ n.startTime }}-{{ n.endTime }}</span>
            <span v-if="n.roomName" class="text-slate-500">{{ n.roomName }}</span>
          </template>
          <template v-else>
            <span class="text-slate-500">原：{{ changeFromText(n) }}</span>
            <span class="text-slate-400">→</span>
            <span class="text-slate-800">现：{{ changeToText(n) }}</span>
          </template>
          <span v-if="n.remark" class="text-slate-500">备注：{{ n.remark }}</span>
        </div>
      </div>
      <div v-else class="text-sm text-slate-400">今日无停诊或换诊公告</div>
    </el-card>

    <!-- 候诊查询（只读，与诊区候诊屏同一份数据） -->
    <el-card shadow="never">
      <template #header>
        <div class="flex items-center justify-between">
          <span class="text-sm font-medium text-slate-700">候诊查询</span>
          <span class="text-xs text-slate-400">只读 · 回答「我这个号到哪了」</span>
        </div>
      </template>
      <div class="mb-3 flex flex-wrap items-center gap-2">
        <el-select v-model="waitQuery.deptId" clearable class="!w-56" filterable placeholder="科室">
          <el-option v-for="d in depts" :key="d.id" :label="d.deptName" :value="String(d.id)"/>
        </el-select>
        <el-input v-model="waitQuery.keyword" clearable class="!w-64"
                  placeholder="患者姓名/患者号/就诊号/排队号" @keyup.enter="searchWait"/>
        <el-button :icon="Search" type="primary" @click="searchWait">查询</el-button>
        <span class="text-xs text-slate-400">患者报了名字就只输名字；查不到再选上科室查</span>
      </div>
      <el-table v-loading="waitLoading" :data="waitRows" border size="small" stripe>
        <el-table-column label="排队号" min-width="110" prop="queueNo"/>
        <el-table-column label="患者" min-width="160">
          <template #default="{ row }">
            <span class="font-medium text-slate-700">{{ row.patientName }}</span>
            <span class="ml-1 text-xs text-slate-400">
              {{ genderText(row.gender) }}{{ row.age ? ' · ' + row.age + '岁' : '' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="科室" min-width="130" prop="deptName"/>
        <el-table-column label="医生 / 诊室" min-width="170">
          <template #default="{ row }">
            {{ [row.doctorName, row.roomName].filter(Boolean).join(' · ') || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="状态" min-width="90">
          <template #default="{ row }">
            <el-tag :type="statusOf(QUEUE_STATUS, row.queueStatus).tagType">
              {{ statusOf(QUEUE_STATUS, row.queueStatus).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="等候" min-width="90">
          <template #default="{ row }">
            <span v-if="row.isOverdue" class="text-amber-600">已过号</span>
            <span v-else-if="row.waitDuration != null" class="text-slate-600">{{ row.waitDuration }} 分</span>
            <span v-else class="text-slate-400">—</span>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="!waitLoading && !waitRows.length" class="mt-2 text-sm text-slate-400">
        {{ waitSearched ? '没有匹配的候诊记录' : '选择科室或输入患者姓名后点查询' }}
      </div>
    </el-card>

    <el-card shadow="never">
      <el-tabs v-model="activeTab">
        <!-- ============ 便民借还 ============ -->
        <el-tab-pane label="便民借还" name="loan">
          <div class="mb-3 flex flex-wrap items-center gap-2">
            <el-select v-model="loanQuery.itemType" clearable class="!w-40" placeholder="物品类别">
              <el-option v-for="t in ITEM_TYPES" :key="t.value" :label="t.label" :value="t.value"/>
            </el-select>
            <el-select v-model="loanQuery.status" clearable class="!w-32" placeholder="状态">
              <el-option label="借出中" :value="1"/>
              <el-option label="已归还" :value="2"/>
            </el-select>
            <el-input v-model="loanQuery.keyword" clearable class="!w-56" placeholder="借用人/手机号/物品"/>
            <el-button :icon="Search" type="primary" @click="searchLoan">查询</el-button>
            <el-button :icon="Refresh" @click="resetLoan">重置</el-button>
            <el-button v-perm="'frontdesk:loan:add'" :icon="Plus" type="primary" @click="loanVisible = true">
              借出登记
            </el-button>
          </div>

          <el-table v-loading="loanLoading" :data="loans" border size="small" stripe data-fill-table :height="tableMaxHeight">
            <el-table-column label="物品" min-width="110">
              <template #default="{ row }">
                {{ row.itemTypeText }}<span v-if="row.itemName"> · {{ row.itemName }}</span>
              </template>
            </el-table-column>
            <el-table-column label="借用人" min-width="100" prop="borrowerName"/>
            <el-table-column label="手机号" min-width="120" prop="borrowerPhoneMasked"/>
            <el-table-column label="押金" min-width="80">
              <template #default="{ row }">{{ row.depositAmount ?? 0 }}</template>
            </el-table-column>
            <el-table-column label="借出时间" min-width="150" prop="borrowTime"/>
            <el-table-column label="应还时间" min-width="150" prop="dueTime"/>
            <el-table-column label="状态" min-width="100">
              <template #default="{ row }">
                <el-tag v-if="row.overdue" type="danger">已超期</el-tag>
                <el-tag v-else :type="row.status === 1 ? 'warning' : 'success'">{{ row.statusText }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="消毒" min-width="120">
              <template #default="{ row }">
                <span v-if="row.disinfectBy">{{ row.disinfectBy }} {{ row.disinfectTime }}</span>
                <span v-else class="text-slate-400">—</span>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="90">
              <template #default="{ row }">
                <el-button :icon="RefreshLeft" v-if="row.status === 1" v-perm="'frontdesk:loan:edit'" link type="primary"
                           @click="doReturn(row)">归还</el-button>
                <span v-else class="text-xs text-slate-400">已归还</span>
              </template>
            </el-table-column>
          </el-table>

          <div class="mt-3 flex justify-end">
            <el-pagination
                v-model:current-page="loanQuery.pageNum"
                v-model:page-size="loanQuery.pageSize"
                :page-sizes="PAGE_SIZES"
                :total="loanTotal"
                background
                layout="total, sizes, prev, pager, next"
                @current-change="loadLoans"
                @size-change="searchLoan"
            />
          </div>
        </el-tab-pane>

        <!-- ============ 服务登记 ============ -->
        <el-tab-pane label="服务登记（失物/盖章/报告/陪诊）" name="service">
          <div class="mb-3 flex flex-wrap items-center gap-2">
            <el-select v-model="serviceQuery.serviceType" clearable class="!w-44" placeholder="服务类型">
              <el-option v-for="t in SERVICE_TYPES" :key="t.value" :label="t.label" :value="t.value"/>
            </el-select>
            <el-select v-model="serviceQuery.status" clearable class="!w-32" placeholder="状态">
              <el-option label="待办" :value="1"/>
              <el-option label="已办结" :value="2"/>
            </el-select>
            <el-input v-model="serviceQuery.keyword" clearable class="!w-56" placeholder="事项/联系人/报告号/快递单"/>
            <el-button :icon="Search" type="primary" @click="searchService">查询</el-button>
            <el-button :icon="Refresh" @click="resetService">重置</el-button>
            <el-button v-perm="'frontdesk:service:add'" :icon="Plus" type="primary" @click="serviceVisible = true">
              新增登记
            </el-button>
          </div>

          <el-table v-loading="serviceLoading" :data="services" border size="small" stripe data-fill-table :height="tableMaxHeight">
            <el-table-column label="类型" min-width="110" prop="serviceTypeText"/>
            <el-table-column label="事项" min-width="200" prop="itemDesc" show-overflow-tooltip/>
            <el-table-column label="证明/报告" min-width="150">
              <template #default="{ row }">
                <span v-if="row.certType">{{ row.certType }} {{ row.copies ? `×${row.copies}` : '' }}</span>
                <span v-else-if="row.reportNo">{{ row.reportNo }}</span>
                <span v-else class="text-slate-400">—</span>
              </template>
            </el-table-column>
            <el-table-column label="联系人" min-width="100" prop="contactName"/>
            <el-table-column label="手机号" min-width="120" prop="contactPhoneMasked"/>
            <el-table-column label="发生时间" min-width="150" prop="occurTime"/>
            <el-table-column label="状态" min-width="90">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'warning' : (row.status === 2 ? 'success' : 'info')">
                  {{ row.statusText }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="办结" min-width="140">
              <template #default="{ row }">
                <span v-if="row.closeBy">{{ row.closeBy }} {{ row.closeTime }}</span>
                <span v-else class="text-slate-400">—</span>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="90">
              <template #default="{ row }">
                <el-button :icon="CircleCheck" v-if="row.status === 1" v-perm="'frontdesk:service:edit'" link type="primary"
                           @click="doClose(row)">办结</el-button>
                <span v-else class="text-xs text-slate-400">已办结</span>
              </template>
            </el-table-column>
          </el-table>

          <div class="mt-3 flex justify-end">
            <el-pagination
                v-model:current-page="serviceQuery.pageNum"
                v-model:page-size="serviceQuery.pageSize"
                :page-sizes="PAGE_SIZES"
                :total="serviceTotal"
                background
                layout="total, sizes, prev, pager, next"
                @current-change="loadServices"
                @size-change="searchService"
            />
          </div>
        </el-tab-pane>
        <!-- ============ 院内导航：科室位置走科室主数据，窗口/输液室这类点位才现场维护 ============ -->
        <el-tab-pane label="院内导航（科室位置速查）" name="location">
          <div class="mb-2 flex flex-wrap items-center gap-2">
            <span class="text-sm font-semibold text-slate-700">科室位置</span>
            <span class="text-xs text-slate-400">来自「系统管理 → 科室管理 → 地理位置」，与就诊引导单同源</span>
          </div>
          <div class="mb-3 flex flex-wrap items-center gap-2">
            <el-input v-model="deptKeyword" clearable class="!w-72"
                      placeholder="科室名 / 楼层 / 房间号，如：心内、3楼、301"/>
            <span class="text-xs text-slate-400">共 {{ filteredDepts.length }} 个科室</span>
            <el-button :icon="Search" type="primary" @click="loadDepts">刷新科室</el-button>
          </div>
          <el-table v-loading="deptLoading" :data="filteredDepts" border max-height="320" size="small" stripe>
            <el-table-column label="科室" min-width="170" prop="deptName"/>
            <el-table-column label="位置" min-width="180">
              <template #default="{ row }">
                <span v-if="row.location">{{ row.location }}</span>
                <span v-else class="text-amber-600">未维护位置</span>
              </template>
            </el-table-column>
            <el-table-column label="电话" min-width="120" prop="contactPhone">
              <template #default="{ row }">{{ row.contactPhone || '—' }}</template>
            </el-table-column>
            <el-table-column label="状态" min-width="80">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'">
                  {{ row.status === 1 ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>

          <div class="mt-5 mb-2 flex flex-wrap items-center gap-2">
            <span class="text-sm font-semibold text-slate-700">补充点位</span>
            <span class="text-xs text-slate-400">窗口 / 输液室 / 护士站这类不是科室的点位，只能现场维护</span>
          </div>
          <div class="mb-3 flex flex-wrap items-center gap-2">
            <el-select v-model="locationQuery.locationType" clearable class="!w-40" placeholder="点位类别">
              <el-option v-for="t in LOCATION_TYPES" :key="t.value" :label="t.label" :value="t.value"/>
            </el-select>
            <el-input v-model="locationQuery.keyword" clearable class="!w-64"
                      placeholder="点位名/别名/楼栋/房间/路线，如：轮椅、输液、收费"/>
            <el-button :icon="Search" type="primary" @click="searchLocation">查询</el-button>
            <el-button :icon="Refresh" @click="resetLocation">重置</el-button>
            <el-button v-perm="'frontdesk:location:edit'" :icon="Plus" type="primary"
                       @click="openLocation(null)">新增点位</el-button>
          </div>

          <el-table v-loading="locationLoading" :data="locations" border size="small" stripe data-fill-table :height="tableMaxHeight">
            <el-table-column label="点位" min-width="180">
              <template #default="{ row }">
                <div class="font-medium text-slate-700">{{ row.locationName }}</div>
                <div v-if="row.locationAlias" class="text-xs text-slate-400">别名：{{ row.locationAlias }}</div>
              </template>
            </el-table-column>
            <el-table-column label="类别" min-width="110" prop="locationTypeText"/>
            <el-table-column label="位置" min-width="150">
              <template #default="{ row }">
                <span v-if="row.building || row.floor || row.roomNo">
                  {{ [row.building, row.floor, row.roomNo].filter(Boolean).join(' · ') }}
                </span>
                <span v-else class="text-slate-400">—</span>
              </template>
            </el-table-column>
            <el-table-column label="路线指引" min-width="220" prop="routeTip" show-overflow-tooltip/>
            <el-table-column label="服务时间" min-width="230">
              <template #default="{ row }">
                <span v-if="row.serviceTimeText">{{ row.serviceTimeText }}</span>
                <span v-else class="text-slate-400">—</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" min-width="80">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.statusText }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="80">
              <template #default="{ row }">
                <el-button :icon="Edit" v-perm="'frontdesk:location:edit'" link type="primary"
                           @click="openLocation(row)">修改</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="mt-3 flex justify-end">
            <el-pagination
                v-model:current-page="locationQuery.pageNum"
                v-model:page-size="locationQuery.pageSize"
                :page-sizes="PAGE_SIZES"
                :total="locationTotal"
                background
                layout="total, sizes, prev, pager, next"
                @current-change="loadLocations"
                @size-change="searchLocation"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <FrontDeskLoanEdit v-model="loanVisible" @saved="reloadAll"/>
    <FrontDeskServiceEdit v-model="serviceVisible" @saved="reloadAll"/>
    <FrontDeskLocationEdit v-model="locationVisible" :row="editingLocation" @saved="reloadAll"/>
  </div>
</template>

<script setup>
import {onMounted, computed, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Plus, Refresh, Search, Edit, CircleCheck, RefreshLeft} from '@element-plus/icons-vue';
import {closeService, getClinicNotice, getFrontDeskOverview, getLoanPage, getLocationPage, getServicePage, returnLoan} from '@/api/frontdesk';
import {getBoardOpdList} from '@/api/board';
import {getDepartmentTree} from '@/api/system';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {localDateStr} from '@/lib/utils';
import {QUEUE_STATUS, statusOf} from '@/lib/statusColor';
import FrontDeskLoanEdit from './FrontDeskLoanEdit.vue';
import FrontDeskServiceEdit from './FrontDeskServiceEdit.vue';
import FrontDeskLocationEdit from './FrontDeskLocationEdit.vue';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const ITEM_TYPES = [
  {value: 1, label: '轮椅'},
  {value: 2, label: '平车'},
  {value: 3, label: '拐杖'},
  {value: 4, label: '雨伞'},
  {value: 5, label: '充电宝'},
  {value: 6, label: '小件寄存'},
  {value: 9, label: '其他'},
];
const SERVICE_TYPES = [
  {value: 1, label: '失物招领'},
  {value: 2, label: '证明盖章'},
  {value: 3, label: '报告补打/邮寄'},
  {value: 4, label: '陪诊/志愿者'},
];
const LOCATION_TYPES = [
  {value: 1, label: '临床科室'},
  {value: 2, label: '检查/检验'},
  {value: 3, label: '收费/服务窗口'},
  {value: 4, label: '药房'},
  {value: 5, label: '病区'},
  {value: 6, label: '其他'},
];

const activeTab = ref('loan');
const overview = ref({});
const stopNotices = ref([]);
const loanVisible = ref(false);
const serviceVisible = ref(false);
const locationVisible = ref(false);
const editingLocation = ref(null);

const loans = ref([]);
const loanLoading = ref(false);
const loanTotal = ref(0);
const loanQuery = reactive({
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
  itemType: null,
  status: null,
  keyword: '',
});

const services = ref([]);
const serviceLoading = ref(false);
const serviceTotal = ref(0);
const serviceQuery = reactive({
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
  serviceType: null,
  status: null,
  keyword: '',
});

const locations = ref([]);
const locationLoading = ref(false);
const locationTotal = ref(0);
const locationQuery = reactive({
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
  locationType: null,
  keyword: '',
});

/**
 * 候诊查询：只读，取数与诊区候诊屏同一个 /board/opd/list（墙屏端点只要求登录，
 * 不需要叫号/分诊按钮权限 —— 导诊不该有那些写接口）。
 * 不选科室时不传 deptId，后端按当前登录人的数据范围收窄。
 */
const waitQuery = reactive({deptId: null, keyword: ''});
const waitRows = ref([]);
const waitLoading = ref(false);
const waitSearched = ref(false);
const genderText = (g) => (g === 1 ? '男' : g === 2 ? '女' : '');

/**
 * 科室位置：直接读科室主数据（/system/department/tree），不做本地副本。
 * 同一家医院的科室位置只有一份 —— 医生结诊打印的「就诊引导单」读的也是它，
 * 导诊台再维护一份就会和引导单上的地址打架。
 */
const depts = ref([]);
const deptKeyword = ref('');
const deptLoading = ref(false);
/** 只留临床/医技/药剂三类：管理片区、行政后勤不是患者要去的科室 */
const CLINIC_NODE_TYPES = ['2', '3', '4'];
const flattenDepts = (nodes, out = []) => {
  for (const n of nodes || []) {
    if (n.deptName && (!n.nodeType || CLINIC_NODE_TYPES.includes(String(n.nodeType)))) out.push(n);
    if (n.children?.length) flattenDepts(n.children, out);
  }
  return out;
};
/** 汉字按顺序包含即可命中：「心内」能搜到「心血管内科」，这是导诊台最常用的简写 */
const subsequence = (text, kw) => {
  if (!text || !kw) return false;
  let i = 0;
  for (const ch of text) {
    if (ch === kw[i]) i += 1;
    if (i === kw.length) return true;
  }
  return false;
};
const filteredDepts = computed(() => {
  const kw = (deptKeyword.value || '').trim();
  if (!kw) return depts.value;
  return depts.value.filter(d =>
      (d.deptName || '').includes(kw)
      || (d.location || '').includes(kw)
      || (d.deptCode || '').includes(kw)
      || subsequence(d.deptName, kw));
});
const loadDepts = async () => {
  deptLoading.value = true;
  try {
    const res = await getDepartmentTree();
    depts.value = flattenDepts(res.data || []);
  } catch { /* 错误已由全局拦截器提示 */ } finally {
    deptLoading.value = false;
  }
};

const loadOverview = async () => {
  try {
    const res = await getFrontDeskOverview();
    overview.value = res.data || {};
  } catch { /* 错误已由全局拦截器提示 */ }
};

/** 换诊的「原」：只展示真正变了的字段，没变的沿用当前值兜底 */
const changeFromText = (n) => [
  n.fromDoctorName || n.doctorName,
  `${n.fromStartTime || n.startTime || ''}-${n.fromEndTime || n.endTime || ''}`,
  n.fromRoomName || n.roomName,
].filter(Boolean).join(' · ');

/** 换诊的「现」 */
const changeToText = (n) => [
  n.toDoctorName || n.doctorName,
  `${n.toStartTime || n.startTime || ''}-${n.toEndTime || n.endTime || ''}`,
  n.toRoomName || n.roomName,
].filter(Boolean).join(' · ');

const loadStopNotices = async () => {
  try {
    const res = await getClinicNotice();
    stopNotices.value = res.data || [];
  } catch { /* 错误已由全局拦截器提示 */ }
};

const loadLoans = async () => {
  loanLoading.value = true;
  try {
    const res = await getLoanPage({...loanQuery});
    loans.value = res.data?.records || [];
    loanTotal.value = res.data?.total || 0;
  } catch { /* 错误已由全局拦截器提示 */ } finally {
    loanLoading.value = false;
  }
};

const loadServices = async () => {
  serviceLoading.value = true;
  try {
    const res = await getServicePage({...serviceQuery});
    services.value = res.data?.records || [];
    serviceTotal.value = res.data?.total || 0;
  } catch { /* 错误已由全局拦截器提示 */ } finally {
    serviceLoading.value = false;
  }
};

const loadLocations = async () => {
  locationLoading.value = true;
  try {
    const res = await getLocationPage({...locationQuery});
    locations.value = res.data?.records || [];
    locationTotal.value = res.data?.total || 0;
  } catch { /* 错误已由全局拦截器提示 */ } finally {
    locationLoading.value = false;
  }
};

const reloadAll = async () => {
  await Promise.all([loadOverview(), loadStopNotices(), loadLoans(), loadServices(), loadLocations(), loadDepts()]);
};

const searchWait = async () => {
  const keyword = (waitQuery.keyword || '').trim();
  if (!waitQuery.deptId && !keyword) {
    ElMessage.warning('先选科室，或输入患者姓名/就诊号');
    return;
  }
  waitLoading.value = true;
  try {
    const res = await getBoardOpdList({
      deptId: waitQuery.deptId || undefined,
      keyword: keyword || undefined,
      date: localDateStr(),
      pageNum: 1,
      // 固定窗口不是分页：导诊只看本诊区最靠前的 50 行，不挂翻页器
      pageSize: 50,
    });
    waitRows.value = res.data?.records || res.data?.list || [];
    waitSearched.value = true;
  } catch { /* 错误已由全局拦截器提示 */ } finally {
    waitLoading.value = false;
  }
};

const searchLoan = () => {
  loanQuery.pageNum = 1;
  loadLoans();
};
const resetLoan = () => {
  Object.assign(loanQuery, {pageNum: 1, itemType: null, status: null, keyword: ''});
  loadLoans();
};
const searchService = () => {
  serviceQuery.pageNum = 1;
  loadServices();
};
const resetService = () => {
  Object.assign(serviceQuery, {pageNum: 1, serviceType: null, status: null, keyword: ''});
  loadServices();
};
const searchLocation = () => {
  locationQuery.pageNum = 1;
  loadLocations();
};
const resetLocation = () => {
  Object.assign(locationQuery, {pageNum: 1, locationType: null, keyword: ''});
  loadLocations();
};
const openLocation = (row) => {
  editingLocation.value = row;
  locationVisible.value = true;
};

const doReturn = async (row) => {
  try {
    await ElMessageBox.confirm(
        `确认归还「${row.itemTypeText}${row.itemName ? ' · ' + row.itemName : ''}」？归还时间与消毒人将记录为当前操作人。`,
        '归还核销', {type: 'warning'});
  } catch {
    return;
  }
  try {
    const res = await returnLoan({id: row.id});
    ElMessage.success(res.message || '归还成功');
    await reloadAll();
  } catch { /* 错误已由全局拦截器提示 */ }
};

const doClose = async (row) => {
  let receiverName = '';
  try {
    const {value} = await ElMessageBox.prompt(
        '领用人/认领人（失物认领、证明领用请填写，其他可留空）',
        '办结登记',
        {inputPlaceholder: '姓名', inputValidator: () => true, type: 'info'});
    receiverName = value || '';
  } catch {
    return;
  }
  try {
    const res = await closeService({id: row.id, receiverName: receiverName || undefined});
    ElMessage.success(res.message || '办结成功');
    await reloadAll();
  } catch { /* 错误已由全局拦截器提示 */ }
};

onMounted(reloadAll);
</script>
