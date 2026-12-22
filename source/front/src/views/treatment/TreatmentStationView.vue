<template>
  <div class="p-5 space-y-4">
    <!-- 统计：全部来自 /emr/treatment/stats，页面不自造数字 -->
    <div class="grid grid-cols-8 gap-3">
      <div class="bg-white rounded-lg border border-gray-100 p-3 shadow-sm">
        <div class="text-xs text-gray-500">在办疗程</div>
        <div class="text-xl font-semibold text-[#1269B5] mt-1" data-testid="stat-running">{{
            stats.runningApplies
          }}
        </div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-3 shadow-sm">
        <div class="text-xs text-gray-500">今日计划次数</div>
        <div class="text-xl font-semibold text-[#1269B5] mt-1" data-testid="stat-plan">{{ stats.todayPlan }}</div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-3 shadow-sm">
        <div class="text-xs text-gray-500">今日已打卡</div>
        <div class="text-xl font-semibold text-[#0E9488] mt-1" data-testid="stat-done">{{ stats.todayDone }}</div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-3 shadow-sm">
        <div class="text-xs text-gray-500">今日待打卡</div>
        <div class="text-xl font-semibold text-[#B45309] mt-1" data-testid="stat-pending">{{ stats.todayPending }}</div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-3 shadow-sm">
        <div class="text-xs text-gray-500">逾期未打卡</div>
        <div :class="Number(stats.overduePending) ? 'text-red-600' : 'text-gray-400'" class="text-xl font-semibold mt-1"
             data-testid="stat-overdue">{{ stats.overduePending }}
        </div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-3 shadow-sm">
        <div class="text-xs text-gray-500">已做未记账</div>
        <div :class="Number(stats.unbilled) ? 'text-red-600' : 'text-gray-400'" class="text-xl font-semibold mt-1"
             data-testid="stat-unbilled">{{ stats.unbilled }}
        </div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-3 shadow-sm">
        <div class="text-xs text-gray-500">计费失败</div>
        <div class="text-xl font-semibold text-red-600 mt-1" data-testid="stat-chargefail">{{ stats.chargeFail }}</div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-3 shadow-sm">
        <div class="text-xs text-gray-500">今日治疗费</div>
        <div class="text-xl font-semibold text-[#0E9488] mt-1" data-testid="stat-amount">{{
            money(stats.todayAmount)
          }}
        </div>
      </div>
    </div>

    <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm">
      <el-tabs v-model="activeTab">
        <!-- ============ A 今日治疗台 ============ -->
        <el-tab-pane label="今日治疗台" name="board">
          <div class="flex flex-wrap items-center gap-2 mb-3">
            <el-button v-for="c in execCounts" :key="`b-${c.status}`" :type="boardQuery.execStatus === c.status ? 'primary' : ''" data-testid="board-chip"
                       size="small" @click="setBoardExec(c.status)">
              {{ c.label }} {{ c.count }}
            </el-button>
            <el-button :type="boardQuery.overdueOnly ? 'danger' : ''" data-testid="board-overdue" size="small"
                       @click="toggleOverdue">只看逾期
            </el-button>
            <div class="flex-1"/>
            <span class="text-xs text-gray-500">排期日期（只影响看哪天，不改变任何一次执行的归属）</span>
            <!-- el-date-picker 会把 data-* 属性吞掉（EP 的 Picker 只转发自己认识的那几个），
                 所以验收锚点挂在外层 display:contents 的 span 上：不产生盒子，布局一点不变 -->
            <span data-testid="board-date" style="display: contents">
              <el-date-picker v-model="boardQuery.planDate" :disabled="boardQuery.overdueOnly" style="width: 140px" type="date"
                              value-format="YYYY-MM-DD" @change="boardQuery.pageNum = 1; loadBoard()"/>
            </span>
            <el-button :icon="Refresh" size="small" @click="loadBoard(); loadStats()">刷新</el-button>
          </div>
          <el-table v-loading="boardLoading" :data="boardRows" data-testid="board-table" size="small" data-fill-table :height="tableMaxHeight">
            <el-table-column label="患者" min-width="120">
              <template #default="{ row }">{{ row.patientName }}<span class="text-gray-400 text-xs"> / {{
                  row.patientNo
                }}</span></template>
            </el-table-column>
            <el-table-column label="疗程单号" prop="applyNo" width="180"/>
            <el-table-column label="治疗项目" min-width="140" prop="itemName" show-overflow-tooltip/>
            <el-table-column label="部位 / 诊断" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">
                <span data-testid="board-body-part">{{ row.bodyPart || '未填部位' }}</span>
                <span v-if="row.diagnosis" class="text-gray-400 text-xs"> / {{ row.diagnosis }}</span>
              </template>
            </el-table-column>
            <el-table-column align="center" label="次数" width="60">
              <template #default="{ row }"><span data-testid="board-seq">第{{ row.execSeq }}次</span></template>
            </el-table-column>
            <el-table-column label="排期" prop="planDate" width="110">
              <template #default="{ row }">
                <span :class="row.overdue ? 'text-red-600 font-medium' : ''">{{ row.planDate || '未排期' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="执行" width="90">
              <template #default="{ row }">
                <el-tag :type="execTag(row.execStatus)" data-testid="board-exec-status" size="small">
                  {{ row.execStatusText }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="计费" width="100">
              <template #default="{ row }">
                <el-tooltip v-if="row.chargeFailReason" :content="row.chargeFailReason" placement="top">
                  <el-tag :type="chargeTag(row.chargeStatus)" data-testid="board-charge-status" size="small">
                    {{ row.chargeStatusText }}
                  </el-tag>
                </el-tooltip>
                <el-tag v-else :type="chargeTag(row.chargeStatus)" data-testid="board-charge-status"
                        size="small">{{ row.chargeStatusText }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column align="right" label="金额" width="80">
              <template #default="{ row }">{{ money(row.chargeAmount ?? row.price) }}</template>
            </el-table-column>
            <el-table-column label="执行护士/时间" width="170">
              <template #default="{ row }">{{ row.executorName || '' }}<span
                  class="text-gray-400 text-xs"> {{ fmtTime(row.executeTime) }}</span></template>
            </el-table-column>
            <!-- 操作列只放按钮：不能打卡的原因（「处置单 xxx 尚未缴费，请先到收费窗口…」）是整句，
                 塞进 210px 的单元格只会被裁成半截，改为挂在「打卡」按钮的 tooltip 上（后端原话，页面不自造文案） -->
            <el-table-column fixed="right" label="操作" width="210">
              <template #default="{ row }">
                <el-tooltip :content="row.canExecute ? '打卡执行（费用在开单时已记账，这里只核销）' : (row.cannotExecuteReason || '')"
                            placement="top">
                  <span>
                    <el-button :icon="VideoPlay" v-perm="'opd:treatmentStation:edit'" :disabled="!row.canExecute" data-testid="btn-execute" link type="primary"
                               @click="openExecute(row)">打卡</el-button>
                  </span>
                </el-tooltip>
                <el-button :icon="Calendar" v-if="Number(row.execStatus) === EXEC.PENDING" v-perm="'opd:treatmentStation:edit'" data-testid="btn-reschedule"
                           link
                           type="warning" @click="openReschedule(row)">改期
                </el-button>
                <el-button :icon="EditPen" v-if="row.canRetryCharge" v-perm="'opd:treatmentStation:edit'" data-testid="btn-retry" link type="danger"
                           @click="doRetryCharge(row)">补记
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="mt-3 flex justify-end">
            <el-pagination v-model:current-page="boardQuery.pageNum" v-model:page-size="boardQuery.pageSize" :total="boardTotal"
                           background layout="total, prev, pager, next"
                           @current-change="loadBoard"/>
          </div>
        </el-tab-pane>

        <!-- ============ B 登记处置单（护士代录） ============ -->
        <el-tab-pane label="登记处置单" name="open">
          <div class="flex flex-wrap items-center gap-3 mb-3">
            <el-button v-perm="'opd:treatmentStation:add'" :icon="Plus" data-testid="btn-open-register"
                       type="primary" @click="registerVisible = true">登记处置单</el-button>
            <span class="text-xs text-gray-500">医生在门诊医生站开好的单会自动进上面那张治疗台，这里不需要重复登记；只有医生没开单、科室口头嘱托时才由治疗室代录，登记后同样要患者先缴费、才能打卡</span>
          </div>

          <div class="flex flex-wrap items-center gap-2 mb-3">
            <el-input v-model="applyQuery.keyword" clearable data-testid="apply-keyword" placeholder="疗程单号/患者/项目"
                      style="width: 220px" @keyup.enter="applyQuery.pageNum = 1; loadApplies()"/>
            <el-select v-model="applyQuery.applyStatus" :fit-input-width="false" clearable placeholder="疗程状态"
                       style="width: 140px">
              <el-option v-for="d in applyStatusDict" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
            <el-button :icon="Search" type="primary" @click="applyQuery.pageNum = 1; loadApplies()">查询</el-button>
          </div>
          <el-table v-loading="applyLoading" :data="applyRows" data-testid="apply-table" size="small" data-fill-table :height="tableMaxHeight">
            <el-table-column label="疗程单号" prop="applyNo" width="180"/>
            <el-table-column label="患者" min-width="120">
              <template #default="{ row }">{{ row.patientName }}<span class="text-gray-400 text-xs"> / {{
                  row.patientNo
                }}</span></template>
            </el-table-column>
            <el-table-column label="项目" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">
                <span data-testid="apply-item">{{ row.itemName }}</span>
                <span class="text-gray-400 text-xs"> {{ row.itemTypeText }}</span>
              </template>
            </el-table-column>
            <el-table-column label="部位 / 诊断" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ row.bodyPart || '未填部位' }}<span
                  class="text-gray-400 text-xs" v-if="row.diagnosis"> / {{ row.diagnosis }}</span></template>
            </el-table-column>
            <el-table-column align="center" label="进度" width="90">
              <template #default="{ row }"><span data-testid="apply-progress">{{ row.progressText }}</span></template>
            </el-table-column>
            <el-table-column label="排期" width="170">
              <template #default="{ row }">{{ row.startDate }} 起 每 {{ row.intervalDays }} 天</template>
            </el-table-column>
            <el-table-column label="开单科室/医生" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ row.deptName || '未指定' }} {{ row.doctorName || '' }}</template>
            </el-table-column>
            <el-table-column align="right" label="单价/计划总额" width="130">
              <template #default="{ row }">{{ money(row.price) }} / <span
                  data-testid="apply-amount">{{ money(row.planAmount) }}</span></template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="Number(row.applyStatus) === 2 ? 'info' : Number(row.applyStatus) === 1 ? 'success' : 'warning'"
                        data-testid="apply-status"
                        size="small">{{ row.applyStatusText }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="缴费" width="90">
              <template #default="{ row }">
                <el-tag :type="Number(row.payStatus) === 1 ? 'success' : 'danger'" data-testid="apply-pay-status"
                        effect="plain" size="small">{{ row.payStatusText }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="来源" width="100">
              <template #default="{ row }">
                <el-tag :type="Number(row.source) === 1 ? 'primary' : 'info'" data-testid="apply-source"
                        size="small">{{ row.sourceText }}
                </el-tag>
              </template>
            </el-table-column>
            <!-- 操作列最多 3 个动作：在办单给「详情/重排/取消」，已取消的废单给「详情/删除」。
                 两套动作互斥，所以永远到不了第 4 个、「更多」不会出现，210px 也不裁字 -->
            <el-table-column fixed="right" label="操作" width="210">
              <template #default="{ row }">
                <OpCell :actions="opActions(row)"/>
              </template>
            </el-table-column>
          </el-table>
          <div class="mt-3 flex justify-end">
            <el-pagination v-model:current-page="applyQuery.pageNum" v-model:page-size="applyQuery.pageSize" :total="applyTotal"
                           background layout="total, prev, pager, next"
                           @current-change="loadApplies"/>
          </div>
        </el-tab-pane>

        <!-- ============ C 执行与计费 ============ -->
        <el-tab-pane label="执行与计费" name="ledger">
          <div class="flex flex-wrap items-center gap-2 mb-3">
            <el-button v-for="c in [0, 1, 2, 3]" :key="`c-${c}`" :type="ledQuery.chargeStatus === c ? 'primary' : ''"
                       size="small"
                       @click="ledQuery.chargeStatus = ledQuery.chargeStatus === c ? null : c; ledQuery.unbilledOnly = false; ledQuery.pageNum = 1; loadLedger()">
              {{ dictLabelText(chargeDict, c) }} {{ ledCountOf(`charge-${c}`) }}
            </el-button>
            <el-button data-testid="led-unbilled" plain size="small" type="danger" @click="showUnbilled">只看已做未记账
              {{ stats.unbilled }}
            </el-button>
          </div>
          <div class="flex flex-wrap items-center gap-2 mb-3">
            <el-input v-model="ledQuery.keyword" clearable data-testid="led-keyword" placeholder="疗程单号/患者/项目"
                      style="width: 220px" @keyup.enter="ledQuery.pageNum = 1; loadLedger()"/>
            <el-select v-model="ledQuery.execStatus" :fit-input-width="false" clearable placeholder="执行状态"
                       style="width: 130px">
              <el-option v-for="d in execDict" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
            </el-select>
            <el-date-picker v-model="ledQuery.startDate" placeholder="排期起" style="width: 140px" type="date"
                            value-format="YYYY-MM-DD"/>
            <el-date-picker v-model="ledQuery.endDate" placeholder="排期止" style="width: 140px" type="date"
                            value-format="YYYY-MM-DD"/>
            <el-button :icon="Search" type="primary" @click="ledQuery.pageNum = 1; loadLedger()">查询</el-button>
            <el-button :icon="Refresh" @click="resetLedger">重置</el-button>
          </div>
          <el-table v-loading="ledLoading" :data="ledRows" data-testid="led-table" size="small" data-fill-table :height="tableMaxHeight">
            <el-table-column label="流水号" prop="recordNo" width="200"/>
            <el-table-column label="患者" min-width="110">
              <template #default="{ row }">{{ row.patientName }}<span class="text-gray-400 text-xs"> / {{
                  row.patientNo
                }}</span></template>
            </el-table-column>
            <el-table-column label="项目" min-width="140" prop="itemName" show-overflow-tooltip/>
            <el-table-column align="center" label="次数" width="70">
              <template #default="{ row }">第{{ row.execSeq }}次</template>
            </el-table-column>
            <el-table-column label="排期" prop="planDate" width="105"/>
            <el-table-column label="执行" width="90">
              <template #default="{ row }">
                <el-tag :type="execTag(row.execStatus)" size="small">{{ row.execStatusText }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="计费" width="100">
              <template #default="{ row }">
                <el-tooltip :content="row.chargeFailReason" :disabled="!row.chargeFailReason" placement="top">
                  <el-tag :type="chargeTag(row.chargeStatus)" data-testid="led-charge-status" size="small">
                    {{ row.chargeStatusText }}
                  </el-tag>
                </el-tooltip>
              </template>
            </el-table-column>
            <el-table-column align="right" label="金额/收费单" width="180">
              <template #default="{ row }">
                <span data-testid="led-amount">{{ money(row.chargeAmount) }}</span>
                <span class="text-gray-400 text-xs"> {{ row.chargeNo || '' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="执行护士/时间" width="170">
              <template #default="{ row }">{{ row.executorName || '' }}<span
                  class="text-gray-400 text-xs"> {{ fmtTime(row.executeTime) }}</span></template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="150">
              <template #default="{ row }">
                <el-button :icon="VideoPlay" v-if="row.canExecute" v-perm="'opd:treatmentStation:edit'" link type="primary"
                           @click="openExecute(row)">打卡
                </el-button>
                <el-button :icon="EditPen" v-if="row.canRetryCharge" v-perm="'opd:treatmentStation:edit'" link
                           type="danger" @click="doRetryCharge(row)">补记
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="mt-3 flex justify-end">
            <el-pagination v-model:current-page="ledQuery.pageNum" v-model:page-size="ledQuery.pageSize" :total="ledTotal"
                           background layout="total, prev, pager, next"
                           @current-change="loadLedger"/>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 登记处置单（护士代录，表单与提交都在子组件） -->
    <TreatmentRegisterEdit v-model="registerVisible" @saved="refreshAll"/>

    <!-- 打卡确认 -->
    <TreatmentStationExecEdit v-model="execVisible" :target="execTarget" @saved="refreshAll"/>

    <!-- 单条改期 -->
    <TreatmentStationRescheduleEdit v-model="reschVisible" :target="reschTarget" @saved="refreshAll"/>

    <!-- 疗程重排（未打任何一次卡时） -->
    <TreatmentStationApplyRescheduleEdit v-model="applyReschVisible" :target="applyReschTarget" @saved="refreshAll"/>

    <!-- 疗程详情 -->
    <TreatmentStationDetail v-model="detailVisible" :id="detailId"/>
  </div>
</template>

<script setup>
/**
 * 门诊治疗室（G19，菜单 206 / 路由 /treatment-station）
 *
 * 收口口径：本页只做门诊治疗室项目（换药·拆线·导管/造口维护·雾化·导尿等），
 * 项目下拉与后端开单校验都按 stationKind=7 收口；注射、输液、采血分别走注射室、门诊输液站、采血室。
 *
 * 三个 tab：
 *  A 今日治疗台 —— 按排期日看"今天该做哪几次"，逐次打卡核销；未缴费的单打卡会被后端拦住并给出原因；
 *  B 登记处置单 —— 护士代录入口（弹框，TreatmentRegisterEdit.vue）：选患者→就诊→治疗室项目→次数/开始日，
 *                   开单即生成待缴费账单；医生开的单在门诊医生站，这里不需要重复登记。
 *  C 执行与计费 —— 全量按次流水 + 计费状态分布，逾期/漏记账在这张表里被捞出来补。
 *
 * ⚠ 页面不判"能不能打卡"、不算进度：canExecute / overdue / progressText / canRetryCharge
 *   全在后端（TreatmentService.blockReason 单点），前端只渲染 + 把原因原话透传给用户。
 * ⚠ 日期筛选只管"看"：打卡写的是被点那一行的 recordId，切换日期不会把执行挪到另一天。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Refresh, Search, EditPen, VideoPlay, Delete, CircleClose, RefreshRight, View, Calendar, Plus} from '@element-plus/icons-vue'
import TreatmentRegisterEdit from './TreatmentRegisterEdit.vue';
import TreatmentStationExecEdit from './TreatmentStationExecEdit.vue';
import TreatmentStationRescheduleEdit from './TreatmentStationRescheduleEdit.vue';
import TreatmentStationApplyRescheduleEdit from './TreatmentStationApplyRescheduleEdit.vue';
import TreatmentStationDetail from './TreatmentStationDetail.vue';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {EXEC, STATION_KIND_TREATMENT, chargeTag, execTag, fmtTime, money, today} from '@/lib/treatment';
import {
  deleteTreatmentApply,
  getTreatmentApplyListPage,
  getTreatmentExecListPage,
  getTreatmentExecStatusCount,
  getTreatmentStats,
  treatmentApplyCancel,
  treatmentExecRetryCharge,
} from '@/api/treatment';
import {DEFAULT_PAGE_SIZE} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import OpCell from '@/components/his/OpCell.vue';

import {hasPerm} from '@/lib/perm';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const activeTab = ref('board');
// ---------------- 字典（只给筛选下拉；列表文案取后端 *Text） ----------------
const execDict = ref([]);
const chargeDict = ref([]);
const itemTypeDict = ref([]);
const applyStatusDict = ref([]);
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(`${DICT_TYPE.TREATMENT_EXEC_STATUS},${DICT_TYPE.TREATMENT_CHARGE_STATUS},`
        + `${DICT_TYPE.TREATMENT_ITEM_TYPE},${DICT_TYPE.TREATMENT_APPLY_STATUS}`);
    execDict.value = res?.data?.[DICT_TYPE.TREATMENT_EXEC_STATUS] || [];
    chargeDict.value = res?.data?.[DICT_TYPE.TREATMENT_CHARGE_STATUS] || [];
    itemTypeDict.value = res?.data?.[DICT_TYPE.TREATMENT_ITEM_TYPE] || [];
    applyStatusDict.value = res?.data?.[DICT_TYPE.TREATMENT_APPLY_STATUS] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};
// ---------------- 统计 ----------------
const stats = reactive({
  runningApplies: 0, todayPlan: 0, todayDone: 0, todayPending: 0,
  overduePending: 0, unbilled: 0, chargeFail: 0, todayAmount: 0,
});
const loadStats = async () => {
  try {
    // stationKind=7：统计只算治疗室项目量，且治疗室是全院公共执行区，不按登录护士的科室切
    const res = await getTreatmentStats({stationKind: STATION_KIND_TREATMENT});
    if (res.code === 200 && res.data)
      Object.assign(stats, res.data);
  } catch (e) {
    console.error(e);
  }
};
// ================= A 今日治疗台 =================
const boardQuery = reactive({
  planDate: today, execStatus: null, overdueOnly: false, pageNum: 1, pageSize: DEFAULT_PAGE_SIZE,
});
const boardLoading = ref(false);
const boardRows = ref([]);
const boardTotal = ref(0);
const boardCounts = ref([]);
const loadBoard = async () => {
  boardLoading.value = true;
  try {
    const payload = {
      planDate: boardQuery.overdueOnly ? undefined : (boardQuery.planDate || undefined),
      execStatus: boardQuery.execStatus ?? undefined,
      overdueOnly: boardQuery.overdueOnly || undefined,
      // 只出治疗室项目的流水：输液/注射/采血不在这个治疗台，且按项目归口收，不按科室切
      stationKind: STATION_KIND_TREATMENT,
      pageNum: boardQuery.pageNum, pageSize: boardQuery.pageSize,
    };
    const [pageRes, countRes] = await Promise.all([
      getTreatmentExecListPage(payload), getTreatmentExecStatusCount(payload),
    ]);
    if (pageRes.code === 200) {
      boardRows.value = pageRes.data?.records || [];
      boardTotal.value = Number(pageRes.data?.total || 0);
    } 
    if (countRes.code === 200)
      boardCounts.value = countRes.data || [];
  } catch (e) {
    console.error(e);
    
  } finally {
    boardLoading.value = false;
  }
};
const setBoardExec = (s) => {
  boardQuery.execStatus = s;
  boardQuery.pageNum = 1;
  loadBoard();
};
const toggleOverdue = () => {
  boardQuery.overdueOnly = !boardQuery.overdueOnly;
  boardQuery.pageNum = 1;
  loadBoard();
};
const countOf = (key) => {
  const hit = boardCounts.value.find((c) => c.key === key);
  return hit ? Number(hit.count) : 0;
};
const execCounts = computed(() => [0, 1, 2].map((s) => ({
  status: s, label: dictLabelText(execDict.value, s), count: countOf(`exec-${s}`),
})));
// ---------------- 打卡 ----------------
const execVisible = ref(false);
const execTarget = ref(null);
const openExecute = (row) => {
  if (!row.canExecute) {
    ElMessage.warning(row.cannotExecuteReason || '这一行现在不能打卡');
    return;
  }
  execTarget.value = row;
  execVisible.value = true;
};
// ---------------- 改期（单条待执行次） ----------------
const reschVisible = ref(false);
const reschTarget = ref(null);
const openReschedule = (row) => {
  reschTarget.value = row;
  reschVisible.value = true;
};
const doRetryCharge = async (row) => {
  try {
    await ElMessageBox.confirm(`确认补记第 ${row.execSeq} 次的治疗费（${money(row.price)}）？只有「已执行但没记上账」的行会补，不会重复记账。`, '计费补记', {type: 'warning'});
  } catch {
    return;
  }
  const res = await treatmentExecRetryCharge({recordId: row.recordId});
  if (res.code === 200) {
    ElMessage.success(res.message || '已补记');
    await refreshAll();
  } 
};
// ================= B 登记处置单（护士代录） =================
// 表单、项目下拉、就诊选择与提交全在 TreatmentRegisterEdit.vue（弹框），这里只控显隐并在保存后刷新
const registerVisible = ref(false);
// ---------------- 疗程台账 ----------------
const applyQuery = reactive({
  keyword: '', applyStatus: null, pageNum: 1, pageSize: DEFAULT_PAGE_SIZE,
});
const applyLoading = ref(false);
const applyRows = ref([]);
const applyTotal = ref(0);
const loadApplies = async () => {
  applyLoading.value = true;
  try {
    const res = await getTreatmentApplyListPage({
      keyword: applyQuery.keyword.trim() || undefined,
      applyStatus: applyQuery.applyStatus ?? undefined,
      // 只列治疗室项目开出的疗程，且全院可见（治疗室是公共执行区，各科门诊患者都来做）
      stationKind: STATION_KIND_TREATMENT,
      pageNum: applyQuery.pageNum, pageSize: applyQuery.pageSize,
    });
    if (res.code === 200) {
      applyRows.value = res.data?.records || [];
      applyTotal.value = Number(res.data?.total || 0);
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    applyLoading.value = false;
  }
};
// 重排疗程（一次卡都没打过时才允许整体改次数/间隔/开始日）
const applyReschVisible = ref(false);
const applyReschTarget = ref(null);
const openApplyReschedule = (row) => {
  applyReschTarget.value = row;
  applyReschVisible.value = true;
};
const doApplyCancel = async (row) => {
  let reason = '';
  try {
    const r = await ElMessageBox.prompt(`取消疗程 ${row.applyNo}（${row.itemName}，已做 ${row.doneTimes}/${row.totalTimes} 次）。未执行的次数一并取消；已计费的治疗费不退，需要退费请到收费窗口冲红。`, '取消疗程', {
      inputPlaceholder: '取消原因（必填）',
      inputValidator: (v) => (v && v.trim() ? true : '取消原因必填')
    });
    reason = r?.value || '';
  } catch {
    return;
  }
  const res = await treatmentApplyCancel({applyId: row.applyId, reason: reason.trim()});
  if (res.code === 200) {
    ElMessage.success(res.message || '已取消');
    await refreshAll();
  } 
};
const doApplyDelete = async (row) => {
  try {
    await ElMessageBox.confirm(`删除疗程 ${row.applyNo}？只有一次都没执行过的疗程能删，排期流水会一并清掉。`, '删除', {type: 'warning'});
  } catch {
    return;
  }
  const res = await deleteTreatmentApply(row.applyId);
  if (res.code === 200) {
    ElMessage.success(res.message || '已删除');
    await refreshAll();
  } 
};
// ---------------- 疗程详情 ----------------
const detailVisible = ref(false);
const detailId = ref('');
const openDetail = (row) => {
  detailId.value = row.applyId;
  detailVisible.value = true;
};
// ================= C 执行与计费台账 =================
const ledQuery = reactive({
  keyword: '', execStatus: null, chargeStatus: null,
  unbilledOnly: false, startDate: '', endDate: '', pageNum: 1, pageSize: DEFAULT_PAGE_SIZE,
});
const ledLoading = ref(false);
const ledRows = ref([]);
const ledTotal = ref(0);
const ledCounts = ref([]);
const loadLedger = async () => {
  ledLoading.value = true;
  try {
    const payload = {
      keyword: ledQuery.keyword.trim() || undefined,
      execStatus: ledQuery.execStatus ?? undefined,
      chargeStatus: ledQuery.chargeStatus ?? undefined,
      unbilledOnly: ledQuery.unbilledOnly || undefined,
      startDate: ledQuery.startDate || undefined,
      endDate: ledQuery.endDate || undefined,
      // 台账与治疗台同一收口口径：只治疗室项目、全院可见
      stationKind: STATION_KIND_TREATMENT,
      pageNum: ledQuery.pageNum, pageSize: ledQuery.pageSize,
    };
    const [pageRes, countRes] = await Promise.all([
      getTreatmentExecListPage(payload), getTreatmentExecStatusCount(payload),
    ]);
    if (pageRes.code === 200) {
      ledRows.value = pageRes.data?.records || [];
      ledTotal.value = Number(pageRes.data?.total || 0);
    } 
    if (countRes.code === 200)
      ledCounts.value = countRes.data || [];
  } catch (e) {
    console.error(e);
    
  } finally {
    ledLoading.value = false;
  }
};
const ledCountOf = (key) => {
  const hit = ledCounts.value.find((c) => c.key === key);
  return hit ? Number(hit.count) : 0;
};
const resetLedger = () => {
  Object.assign(ledQuery, {
    keyword: '', execStatus: null, chargeStatus: null, unbilledOnly: false, startDate: '', endDate: '', pageNum: 1,
  });
  loadLedger();
};
const showUnbilled = () => {
  ledQuery.unbilledOnly = true;
  ledQuery.execStatus = null;
  ledQuery.chargeStatus = null;
  ledQuery.pageNum = 1;
  loadLedger();
};
/**
 * 任何一个写动作之后统一刷三张表 + 统计。
 *
 * 只刷当前那张是错的：开单一次生成全部排期流水，今日治疗台却停在旧数据上，
 * 用户开完单在治疗台上找不到今天那一次；取消/删除同理。
 */
const refreshAll = () => Promise.all([loadBoard(), loadApplies(), loadLedger(), loadStats()]);
onMounted(() => {
  loadDicts();
  loadStats();
  loadBoard();
  loadApplies();
  loadLedger();
});

/**
 * 操作列动作：按行给，同一行最多 3 个 —— 在办单「详情/重排/取消」，已取消的废单「详情/删除」。
 *
 * 为什么删除不再跟取消并列：两者原来同时出现就是第 4 个动作，OpCell 会把第 4 个收进「更多」，
 * 210px 的操作列放不下「详情 重排 取消 更多」，被裁成只剩图标（「取消」「更多」的字都看不见）。
 * 口径上也该分开：在办的单是医嘱，护理只能「取消」留痕（原因必填、账一并红冲）；
 * 物理删除只留给已取消的废单做清理，这样列表不会堆一屏作废单。
 */
const opActions = (row) => {
  const cancelled = Number(row.applyStatus) === 2;
  const unpaid = Number(row.payStatus) !== 1;
  const noneDone = !Number(row.doneTimes);
  const canWrite = hasPerm('opd:treatmentStation:edit');
  const canVoid = hasPerm('opd:treatmentStation:delete');
  return [
    {key: 'detail', label: '详情', icon: View, type: 'primary', testid: 'btn-apply-detail', on: () => openDetail(row)},
    {key: 'reschedule', label: '重排', icon: RefreshRight, type: 'warning', testid: 'btn-apply-reschedule', show: noneDone && !cancelled && unpaid && canWrite, on: () => openApplyReschedule(row)},
    {key: 'cancel', label: '取消', icon: CircleClose, type: 'danger', testid: 'btn-apply-cancel', show: !cancelled && unpaid && canVoid, on: () => doApplyCancel(row)},
    {key: 'delete', label: '删除', icon: Delete, testid: 'btn-apply-delete', show: cancelled && noneDone && unpaid && canVoid, on: () => doApplyDelete(row)},
  ];
};
</script>

<style scoped>
.el-tag {
  font-weight: 400;
}
</style>
