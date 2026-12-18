<template>
  <div class="p-5">
    <el-tabs v-model="activeTab" data-testid="hd-tabs" @tab-change="onTabChange">
      <!-- ============ 日看板 ============ -->
      <el-tab-pane label="机位日看板" name="board">
        <div v-loading="boardLoading" class="bg-white rounded-lg border border-slate-200 p-4 space-y-3">
          <div class="flex items-center gap-3 flex-wrap">
            <h3 class="font-semibold text-slate-800">透析机位排班看板</h3>
            <el-date-picker v-model="boardDate" :clearable="false" class="w-40" data-testid="hd-board-date"
                            placeholder="日期" type="date" value-format="YYYY-MM-DD" @change="loadBoard"/>
            <el-button :icon="Refresh" @click="loadBoard">刷新</el-button>
            <span class="text-sm text-slate-500">
              当日已排 {{ board.sessionCount }} 例，完成 {{ board.doneCount }} 例；点空格子排班，点已占格子看治疗单
            </span>
          </div>

          <div v-for="group in slotTables" :key="group.slot" class="space-y-2">
            <div class="text-sm font-medium text-slate-600">{{ dictText('slot', group.slot) }}</div>
            <el-table :data="group.rows" :data-testid="`hd-board-slot${group.slot}`" border size="small">
              <el-table-column label="机位" prop="machineNo" width="90"/>
              <el-table-column label="分区" prop="roomName" width="130">
                <template #default="{ row }">{{ row.roomName || '' }}</template>
              </el-table-column>
              <el-table-column label="机位状态" width="100">
                <template #default="{ row }">
                  <el-tag :type="machineStatusTag(row.machineStatus)" size="small">
                    {{ dictText('machineStatus', row.machineStatus) }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="患者" min-width="150">
                <template #default="{ row }">
                  <span v-if="row.sessionId">{{ row.patientName }}（{{ row.patientNo }}）</span>
                  <span v-else class="text-slate-400">空闲</span>
                </template>
              </el-table-column>
              <el-table-column label="治疗单" width="150">
                <template #default="{ row }">
                  <el-tag v-if="row.sessionId" :type="sessionStatusTag(row.sessionStatus)" size="small">
                    {{ row.sessionNo }} · {{ dictText('sessionStatus', row.sessionStatus) }}
                  </el-tag>
                  <span v-else class="text-slate-400">—</span>
                </template>
              </el-table-column>
              <el-table-column align="right" label="透前/透后 (kg)" width="140">
                <template #default="{ row }">{{ row.beforeWeight ?? '' }} / {{ row.afterWeight ?? '' }}</template>
              </el-table-column>
              <el-table-column align="right" label="超滤 (ml)" width="110">
                <template #default="{ row }">{{ row.ultraMl ?? '' }}</template>
              </el-table-column>
              <el-table-column fixed="right" label="操作" width="110">
                <template #default="{ row }">
                  <el-button :icon="row.sessionId ? View : Calendar" :data-testid="`hd-board-btn-${group.slot}-${row.machineNo}`" link
                             type="primary"
                             @click="onCellClick({ ...row, slot: group.slot })">
                    {{ row.sessionId ? '查看' : '排班' }}
                  </el-button>
                </template>
              </el-table-column>
              <template #empty>
                <div class="py-4 text-sm text-slate-400">还没有机位，请先到「血液净化机位管理」菜单维护</div>
              </template>
            </el-table>
          </div>
        </div>
      </el-tab-pane>

      <!-- ============ 透析档案 ============ -->
      <el-tab-pane label="透析档案" name="archive">
        <div class="bg-white rounded-lg border border-slate-200 p-4 space-y-3">
          <div class="flex items-center gap-3 flex-wrap">
            <h3 class="font-semibold text-slate-800 mr-2">透析患者档案（一人一档）</h3>
            <el-input v-model="arQuery.dialysisNo" class="w-40" clearable data-testid="hd-ar-no" placeholder="透析号"/>
            <el-input v-model="arQuery.patientName" class="w-40" clearable data-testid="hd-ar-name"
                      placeholder="患者姓名"/>
            <el-select v-model="arQuery.accessType" :fit-input-width="false" class="w-40" clearable
                       placeholder="血管通路">
              <el-option v-for="d in dicts.access" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
            <el-select v-model="arQuery.status" :fit-input-width="false" class="w-32" clearable placeholder="档案状态">
              <el-option v-for="d in dicts.archiveStatus" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
            <el-button :icon="Search" @click="() => { arQuery.pageNum = 1; loadArchive() }">查询</el-button>
            <el-button :icon="Refresh" @click="resetArchiveQuery">重置</el-button>
            <el-button v-perm="'medtech:dialysis:add'" :icon="Plus" data-testid="hd-ar-add-btn" type="primary"
                       @click="openArchiveEdit()">新建档案
            </el-button>
          </div>

          <el-table v-loading="arLoading" :data="arRows" border data-testid="hd-archive-table" data-fill-table :height="tableMaxHeight">
            <el-table-column label="透析号" prop="dialysisNo" width="140"/>
            <el-table-column label="患者" prop="patientName" width="100"/>
            <el-table-column label="患者编号" prop="patientNo" width="130"/>
            <el-table-column label="联系电话" width="120">
              <template #default="{ row }">{{ row.phoneMasked || '' }}</template>
            </el-table-column>
            <el-table-column label="首透日期" prop="firstDialysisDate" width="110"/>
            <el-table-column label="血管通路" width="120">
              <template #default="{ row }">{{ dictText('access', row.accessType) }}</template>
            </el-table-column>
            <el-table-column label="通路部位" min-width="140" prop="accessSite">
              <template #default="{ row }">{{ row.accessSite || '' }}</template>
            </el-table-column>
            <el-table-column label="频次" width="110">
              <template #default="{ row }">{{ dictText('freq', row.dialysisFreq) }}</template>
            </el-table-column>
            <el-table-column label="有效处方" min-width="180">
              <template #default="{ row }">
                <span v-if="row.activePrescriptionId">
                  干体重 {{ row.dryWeight }}kg · {{ row.durationMin }}min · {{ dictText('dialyzer', row.dialyzer) }}
                </span>
                <el-tag v-else size="small" type="warning">未开处方</el-tag>
              </template>
            </el-table-column>
            <el-table-column align="right" label="例次(完成/总)" width="120">
              <template #default="{ row }">{{ row.sessionDone || 0 }}/{{ row.sessionTotal || 0 }}</template>
            </el-table-column>
            <el-table-column label="最近透析" prop="lastSessionDate" width="110">
              <template #default="{ row }">{{ row.lastSessionDate || '' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="archiveStatusTag(row.status)" size="small">{{
                    dictText('archiveStatus', row.status)
                  }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="220">
              <template #default="{ row }">
                <el-button :icon="Edit" v-perm="'medtech:dialysis:add'" data-testid="hd-ar-edit-btn" link
                           type="primary" @click="openArchiveEdit(row)">编辑
                </el-button>
                <el-button :icon="Document" data-testid="hd-ar-pre-btn" link type="primary"
                           @click="openPrescription(row)">处方
                </el-button>
                <el-button :icon="Odometer" v-if="canChangeArchive(row.status)" v-perm="'medtech:dialysis:add'" data-testid="hd-ar-status-btn" link
                           type="warning" @click="openStatusChange(row)">状态
                </el-button>
              </template>
            </el-table-column>
            <template #empty>
              <div class="py-6 text-sm text-slate-400">还没有透析档案，点「新建档案」从患者主档选人生成</div>
            </template>
          </el-table>

          <el-pagination v-model:current-page="arQuery.pageNum" v-model:page-size="arQuery.pageSize"
                         :page-sizes="PAGE_SIZES" :total="arTotal" layout="total, sizes, prev, pager, next"
                         @current-change="loadArchive" @size-change="() => { arQuery.pageNum = 1; loadArchive() }"/>
        </div>
      </el-tab-pane>

      <!-- ============ 透析单台账 ============ -->
      <el-tab-pane label="透析单台账" name="session">
        <div class="bg-white rounded-lg border border-slate-200 p-4 space-y-3">
          <div class="flex items-center gap-3 flex-wrap">
            <h3 class="font-semibold text-slate-800 mr-2">透析单（排班→上机→下机）</h3>
            <el-input v-model="seQuery.sessionNo" class="w-40" clearable data-testid="hd-se-no" placeholder="透析单号"/>
            <el-input v-model="seQuery.patientName" class="w-40" clearable data-testid="hd-se-name"
                      placeholder="患者姓名"/>
            <el-date-picker v-model="seQuery.startDate" class="w-36" placeholder="开始日期" type="date"
                            value-format="YYYY-MM-DD"/>
            <el-date-picker v-model="seQuery.endDate" class="w-36" placeholder="结束日期" type="date"
                            value-format="YYYY-MM-DD"/>
            <el-select v-model="seQuery.timeSlot" :fit-input-width="false" class="w-28" clearable placeholder="时段">
              <el-option v-for="d in dicts.slot" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
            </el-select>
            <el-select v-model="seQuery.status" :fit-input-width="false" class="w-28" clearable placeholder="状态">
              <el-option v-for="d in dicts.sessionStatus" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
            <el-button :icon="Search" @click="() => { seQuery.pageNum = 1; loadSession() }">查询</el-button>
            <el-button :icon="Refresh" @click="resetSessionQuery">重置</el-button>
          </div>

          <el-table v-loading="seLoading" :data="seRows" border data-testid="hd-session-table" data-fill-table :height="tableMaxHeight">
            <el-table-column label="透析单号" prop="sessionNo" width="150"/>
            <el-table-column label="日期" prop="dialysisDate" width="110"/>
            <el-table-column label="时段" width="80">
              <template #default="{ row }">{{ dictText('slot', row.timeSlot) }}</template>
            </el-table-column>
            <el-table-column label="机位" prop="machineNo" width="90"/>
            <el-table-column label="患者" prop="patientName" width="100"/>
            <el-table-column label="处方快照" width="160">
              <template #default="{ row }">{{ row.dryWeight }}kg / {{ row.durationMin }}min / {{
                  row.bloodFlow
                }}ml·min
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="sessionStatusTag(row.status)" size="small">{{
                    dictText('sessionStatus', row.status)
                  }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column align="right" label="透前/透后" width="120">
              <template #default="{ row }">{{ row.beforeWeight ?? '' }} / {{ row.afterWeight ?? '' }}</template>
            </el-table-column>
            <el-table-column align="right" label="超滤(ml)" prop="ultraMl" width="100">
              <template #default="{ row }">{{ row.ultraMl ?? '' }}</template>
            </el-table-column>
            <el-table-column align="right" label="实际时长" prop="actualDurationMin" width="90">
              <template #default="{ row }">{{ row.actualDurationMin ?? '' }}</template>
            </el-table-column>
            <el-table-column label="不良反应" width="120">
              <template #default="{ row }">
                <el-tag v-if="row.adverseType" size="small" type="danger">{{
                    dictText('adverse', row.adverseType)
                  }}
                </el-tag>
                <span v-else class="text-slate-400">—</span>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="290">
              <template #default="{ row }">
                <el-button :icon="View" data-testid="hd-se-view-btn" link type="primary"
                           @click="openSessionView(row.id)">详情
                </el-button>
                <el-button :icon="VideoPlay" v-if="canStart(row.status)" v-perm="'medtech:dialysis:edit'" data-testid="hd-se-start-btn" link
                           type="success" @click="openAction('start', row)">上机
                </el-button>
                <el-button :icon="VideoPause" v-if="canFinish(row.status)" v-perm="'medtech:dialysis:edit'" data-testid="hd-se-finish-btn" link
                           type="success" @click="openAction('finish', row)">下机
                </el-button>
                <el-dropdown
                    v-if="(canRecordAdverse(row.status)) && hasPerm('medtech:dialysis:edit')
                          || (canReschedule(row.status)) && hasPerm('medtech:dialysis:edit')
                          || (canCancel(row.status)) && hasPerm('medtech:dialysis:edit')"
                    trigger="click">
                  <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                    更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
                  </el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                    <el-dropdown-item
                        :icon="Warning"
                        v-if="(canRecordAdverse(row.status)) && hasPerm('medtech:dialysis:edit')"
                        data-testid="hd-se-adverse-btn"
                        @click="openAction('adverse', row)"
                        divided
                    >反应</el-dropdown-item>
                    <el-dropdown-item
                        :icon="Calendar"
                        v-if="(canReschedule(row.status)) && hasPerm('medtech:dialysis:edit')"
                        data-testid="hd-se-resch-btn"
                        @click="openAction('reschedule', row)"
                    >改期</el-dropdown-item>
                    <el-dropdown-item
                        :icon="CircleClose"
                        v-if="(canCancel(row.status)) && hasPerm('medtech:dialysis:edit')"
                        data-testid="hd-se-cancel-btn"
                        @click="openAction('cancel', row)"
                    ><span style="color: var(--el-color-danger)">取消</span></el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </template>
            </el-table-column>
            <template #empty>
              <div class="py-6 text-sm text-slate-400">还没有透析单，请到「机位日看板」点空格子排班</div>
            </template>
          </el-table>

          <el-pagination v-model:current-page="seQuery.pageNum" v-model:page-size="seQuery.pageSize"
                         :page-sizes="PAGE_SIZES" :total="seTotal" layout="total, sizes, prev, pager, next"
                         @current-change="loadSession" @size-change="() => { seQuery.pageNum = 1; loadSession() }"/>
        </div>
      </el-tab-pane>

      <!-- 机位管理页签已拆为独立菜单 2931（sql/186） -->

      <!-- ============ 工作量统计 ============ -->
      <el-tab-pane label="工作量统计" name="stats">
        <div v-loading="stLoading" class="bg-white rounded-lg border border-slate-200 p-4 space-y-3">
          <div class="flex items-center gap-3 flex-wrap">
            <h3 class="font-semibold text-slate-800">透析工作量与不良反应</h3>
            <el-date-picker v-model="stRange" class="w-64" data-testid="hd-stats-range" end-placeholder="结束日期"
                            range-separator="至" start-placeholder="开始日期" type="daterange"
                            value-format="YYYY-MM-DD"/>
            <el-button :icon="Search" @click="loadStats">统计</el-button>
          </div>

          <div v-if="stats" class="grid grid-cols-2 md:grid-cols-4 gap-3" data-testid="hd-stats-cards">
            <div class="border border-slate-200 rounded p-3">
              <div class="text-xs text-slate-500">在透患者</div>
              <div class="text-2xl font-semibold text-slate-800">{{ stats.inDialysisPatients ?? 0 }}</div>
            </div>
            <div class="border border-slate-200 rounded p-3">
              <div class="text-xs text-slate-500">区间例次（完成/取消）</div>
              <div class="text-2xl font-semibold text-slate-800">
                {{ stats.sessionTotal ?? 0 }}
                <span class="text-sm text-slate-500">（{{ stats.doneCount ?? 0 }}/{{ stats.cancelledCount ?? 0 }}）</span>
              </div>
            </div>
            <div class="border border-slate-200 rounded p-3">
              <div class="text-xs text-slate-500">人均例次</div>
              <div class="text-2xl font-semibold text-slate-800">{{ stats.sessionsPerPatient ?? '' }}</div>
            </div>
            <div class="border border-slate-200 rounded p-3">
              <div class="text-xs text-slate-500">平均超滤 (ml) / 平均时长 (min)</div>
              <div class="text-2xl font-semibold text-slate-800">
                {{ stats.avgUltraMl ?? '' }} / {{ stats.avgActualDurationMin ?? '' }}
              </div>
            </div>
          </div>

          <div v-if="stats" class="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div>
              <div class="text-sm font-medium text-slate-600 mb-2">不良反应分布</div>
              <el-table :data="stats.adverseTypes || []" border data-testid="hd-stats-adverse" max-height="240"
                        size="small">
                <el-table-column label="类型" min-width="160">
                  <template #default="{ row }">{{ dictText('adverse', row.type) }}</template>
                </el-table-column>
                <el-table-column align="right" label="例次" prop="count" width="100"/>
                <template #empty>
                  <div class="py-4 text-sm text-slate-400">区间内没有不良反应登记</div>
                </template>
              </el-table>
            </div>
            <div>
              <div class="text-sm font-medium text-slate-600 mb-2">机位负荷</div>
              <el-table :data="stats.machineLoads || []" border data-testid="hd-stats-machine" max-height="240"
                        size="small">
                <el-table-column label="机位" min-width="140" prop="machineNo"/>
                <el-table-column align="right" label="例次" prop="count" width="100"/>
                <template #empty>
                  <div class="py-4 text-sm text-slate-400">区间内没有排班</div>
                </template>
              </el-table>
            </div>
          </div>
          <div v-if="stats && (stats.onMachineCount || stats.scheduledCount)" class="text-sm text-slate-500">
            区间内透析中 {{ stats.onMachineCount }} 例、待上机 {{ stats.scheduledCount }} 例
          </div>
          <el-empty v-if="!stats" description="选择区间后点「统计」"/>
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- ============ 排班弹框 ============ -->
    <DialysisScheduleAdd v-model="scheduleDialog" :dicts="dicts" :machine-options="machineOptions" :seed="scheduleSeed"
                         @saved="onScheduleSaved"/>

    <!-- ============ 档案弹框 ============ -->
    <DialysisArchiveEdit v-model="archiveDialog" :row="archiveEditRow" :dicts="dicts" @saved="loadArchive"/>

    <!-- ============ 档案状态弹框 ============ -->
    <DialysisArchiveStatusEdit v-model="statusDialog" :row="statusRow" :dicts="dicts" @saved="loadArchive"/>

    <!-- ============ 处方弹框 ============ -->
    <DialysisPrescriptionEdit v-model="preDialog" :archive="preArchive" :dicts="dicts" @saved="loadArchive"/>

    <!-- ============ 动作弹框（上机/下机/反应/取消/改期）============ -->
    <DialysisSessionActionEdit v-model="actionVisible" :kind="actionKind" :row="actionRow"
                               :dicts="dicts" :machine-options="machineOptions" @saved="onActionSaved"/>

    <!-- 机位弹框已随 2931 拆分移除（sql/186） -->

    <!-- ============ 透析单详情（只读）============ -->
    <DialysisSessionDetail v-model="sessionViewDialog" :id="sessionViewId" :dicts="dicts"/>
  </div>
</template>

<script setup>
/**
 * 血液净化（透析）中心工作台（sql/108，菜单 413）
 *
 * 四个页签（机位管理已拆为独立菜单 2931「血液净化机位管理」，sql/186）：
 *  1) 日看板：日期 × 三时段 × 全机位，空格子点一下即排班，已占格子看治疗单。
 *  2) 透析档案：一人一档（患者快照服务端重查），在透/暂停/退出，暂停与退出必须写原因。
 *  3) 透析单台账：上机（透前体重+通路评估）→ 下机（透后体重，超滤量与实际时长服务端回算）
 *     → 不良反应补登 → 改期/取消。
 *  4) 工作量统计：例次/人均/超滤均值/不良反应分布/机位负荷。
 * 规则（服务端收口，前端只做显隐）：本域不出收费单、不扣耗材；
 * 状态文案全部走字典 his_dialysis_*，tag 色与动作显隐单点 lib/dialysis.js。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage} from 'element-plus';
import {Plus, Refresh, Search, CircleClose, Calendar, Warning, VideoPause, VideoPlay, View, Odometer, Document, Edit, MoreFilled, ArrowDown} from '@element-plus/icons-vue'
import {
  getDialysisBoard,
  getDialysisStats,
  listDialysisArchivePage,
  listDialysisMachineSelect,
  listDialysisSessionPage,
} from '@/api/dialysis';
import {getDictDataMapList} from '@/api/system';
import DialysisArchiveEdit from './DialysisArchiveEdit.vue';
import DialysisArchiveStatusEdit from './DialysisArchiveStatusEdit.vue';
import DialysisPrescriptionEdit from './DialysisPrescriptionEdit.vue';
import DialysisScheduleAdd from './DialysisScheduleAdd.vue';
import DialysisSessionActionEdit from './DialysisSessionActionEdit.vue';
import DialysisSessionDetail from './DialysisSessionDetail.vue';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText, localDateStr} from '@/lib/utils';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {
  archiveStatusTag,
  canCancel,
  canChangeArchive,
  canFinish,
  canRecordAdverse,
  canReschedule,
  canScheduleCell,
  canStart,
  machineStatusTag,
  sessionStatusTag,
} from '@/lib/dialysis';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import {hasPerm} from '@/lib/perm';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const activeTab = ref('board');
// ---------------- 字典 ----------------
const dicts = reactive({
  archiveStatus: [], access: [], freq: [], dialyzer: [], anticoag: [],
  slot: [], sessionStatus: [], adverse: [], machineStatus: [],
});
const dictText = (key, value) => dictLabelText(dicts[key], value);
const loadDicts = async () => {
  const types = [
    DICT_TYPE.DIALYSIS_STATUS, DICT_TYPE.DIALYSIS_ACCESS, DICT_TYPE.DIALYSIS_FREQ,
    DICT_TYPE.DIALYSIS_DIALYZER, DICT_TYPE.DIALYSIS_ANTICOAG, DICT_TYPE.DIALYSIS_SLOT,
    DICT_TYPE.DIALYSIS_SESSION_STATUS, DICT_TYPE.DIALYSIS_ADVERSE, DICT_TYPE.DIALYSIS_MACHINE_STATUS,
  ];
  try {
    // selectGroup 单次最多 5 个类型（超了抛「数据字典每次最多只能查询5个」），分页取再合并
    const map = {};
    for (let i = 0; i < types.length; i += 5) {
      const res = await getDictDataMapList(types.slice(i, i + 5).join(','));
      Object.assign(map, res?.data || {});
    }
    dicts.archiveStatus = map[DICT_TYPE.DIALYSIS_STATUS] || [];
    dicts.access = map[DICT_TYPE.DIALYSIS_ACCESS] || [];
    dicts.freq = map[DICT_TYPE.DIALYSIS_FREQ] || [];
    dicts.dialyzer = map[DICT_TYPE.DIALYSIS_DIALYZER] || [];
    dicts.anticoag = map[DICT_TYPE.DIALYSIS_ANTICOAG] || [];
    dicts.slot = map[DICT_TYPE.DIALYSIS_SLOT] || [];
    dicts.sessionStatus = map[DICT_TYPE.DIALYSIS_SESSION_STATUS] || [];
    dicts.adverse = map[DICT_TYPE.DIALYSIS_ADVERSE] || [];
    dicts.machineStatus = map[DICT_TYPE.DIALYSIS_MACHINE_STATUS] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};
// ---------------- 页签一：日看板 ----------------
const boardDate = ref(localDateStr());
const boardLoading = ref(false);
const board = reactive({
  slot1: [], slot2: [], slot3: [], sessionCount: 0, doneCount: 0,
});
const loadBoard = async () => {
  boardLoading.value = true;
  try {
    const res = await getDialysisBoard(boardDate.value);
    if (res.code === 200) {
      board.slot1 = res.data?.slot1 || [];
      board.slot2 = res.data?.slot2 || [];
      board.slot3 = res.data?.slot3 || [];
      board.sessionCount = res.data?.sessionCount || 0;
      board.doneCount = res.data?.doneCount || 0;
    } 
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    boardLoading.value = false;
  }
};
const slotTables = computed(() => [
  {slot: 1, rows: board.slot1},
  {slot: 2, rows: board.slot2},
  {slot: 3, rows: board.slot3},
]);
const onCellClick = async (cell) => {
  if (cell.sessionId) {
    openSessionView(cell.sessionId);
    return;
  }
  if (!canScheduleCell(cell)) {
    ElMessage.warning('该机位当前为维修/停用，不能排班');
    return;
  }
  scheduleSeed.value = {dialysisDate: boardDate.value, timeSlot: cell.slot, machineId: cell.machineId};
  scheduleDialog.value = true;
};
// ---------------- 排班弹框（子组件 DialysisScheduleAdd）----------------
const scheduleDialog = ref(false);
const scheduleSeed = ref({});
const machineOptions = ref([]);
const loadMachineOptions = async () => {
  try {
    const res = await listDialysisMachineSelect();
    machineOptions.value = res?.data || [];
  } catch (e) {
    console.error(e);
  }
};
const onScheduleSaved = async () => {
  await loadBoard();
  await loadSession();
};
// ---------------- 页签二：透析档案 ----------------
const arLoading = ref(false);
const arRows = ref([]);
const arTotal = ref(0);
const arQuery = reactive({
  dialysisNo: '',
  patientName: '',
  accessType: null,
  status: null,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE
});
const loadArchive = async () => {
  arLoading.value = true;
  try {
    const res = await listDialysisArchivePage({
      dialysisNo: arQuery.dialysisNo.trim() || undefined,
      patientName: arQuery.patientName.trim() || undefined,
      accessType: arQuery.accessType ?? undefined,
      status: arQuery.status ?? undefined,
      pageNum: arQuery.pageNum,
      pageSize: arQuery.pageSize,
    });
    if (res.code === 200) {
      arRows.value = res.data?.records || [];
      arTotal.value = Number(res.data?.total || 0);
    } 
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    arLoading.value = false;
  }
};
const resetArchiveQuery = () => {
  arQuery.dialysisNo = '';
  arQuery.patientName = '';
  arQuery.accessType = null;
  arQuery.status = null;
  arQuery.pageNum = 1;
  loadArchive();
};
// 档案弹框（子组件 DialysisArchiveEdit：row 为空走新建、有值走修改）
const archiveDialog = ref(false);
const archiveEditRow = ref(null);
const openArchiveEdit = (row) => {
  archiveEditRow.value = row || null;
  archiveDialog.value = true;
};
// 档案状态变更（子组件 DialysisArchiveStatusEdit，暂停/退出原因必填）
const statusDialog = ref(false);
const statusRow = ref(null);
const openStatusChange = (row) => {
  statusRow.value = row;
  statusDialog.value = true;
};
// ---------------- 处方（子组件 DialysisPrescriptionEdit，列表+新开/修改同在本弹框内）----------------
const preDialog = ref(false);
const preArchive = ref(null);
const openPrescription = (row) => {
  preArchive.value = row;
  preDialog.value = true;
};
// ---------------- 页签三：透析单台账 ----------------
const seLoading = ref(false);
const seRows = ref([]);
const seTotal = ref(0);
const seQuery = reactive({
  sessionNo: '', patientName: '', startDate: '', endDate: '',
  timeSlot: null, status: null, pageNum: 1, pageSize: DEFAULT_PAGE_SIZE,
});
const loadSession = async () => {
  seLoading.value = true;
  try {
    const res = await listDialysisSessionPage({
      sessionNo: seQuery.sessionNo.trim() || undefined,
      patientName: seQuery.patientName.trim() || undefined,
      startDate: seQuery.startDate || undefined,
      endDate: seQuery.endDate || undefined,
      timeSlot: seQuery.timeSlot ?? undefined,
      status: seQuery.status ?? undefined,
      pageNum: seQuery.pageNum,
      pageSize: seQuery.pageSize,
    });
    if (res.code === 200) {
      seRows.value = res.data?.records || [];
      seTotal.value = Number(res.data?.total || 0);
    } 
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    seLoading.value = false;
  }
};
const resetSessionQuery = () => {
  Object.assign(seQuery, {
    sessionNo: '', patientName: '', startDate: '', endDate: '',
    timeSlot: null, status: null, pageNum: 1,
  });
  loadSession();
};
// 透析单详情（子组件 DialysisSessionDetail，只读、自己按 id 取数）
const sessionViewDialog = ref(false);
const sessionViewId = ref(null);
const openSessionView = (id) => {
  sessionViewId.value = id;
  sessionViewDialog.value = true;
};
// 上机 / 下机 / 不良反应 / 取消 / 改期（子组件 DialysisSessionActionEdit）
const actionVisible = ref(false);
const actionKind = ref('');
const actionRow = ref(null);
const openAction = (kind, row) => {
  actionKind.value = kind;
  actionRow.value = row;
  actionVisible.value = true;
};
const onActionSaved = async () => {
  await loadSession();
  await loadBoard();
};
// 机位管理页签已拆为独立菜单 2931（sql/186）；loadMachineOptions 保留，machineOptions 以 prop 传给排班/改期弹框。
// ---------------- 页签四：工作量统计 ----------------
const stLoading = ref(false);
const stRange = ref([localDateStr(), localDateStr()]);
const stats = ref(null);
const loadStats = async () => {
  if (!stRange.value || !stRange.value[0] || !stRange.value[1]) {
    ElMessage.warning('请选择统计区间');
    return;
  }
  stLoading.value = true;
  try {
    const res = await getDialysisStats({startDate: stRange.value[0], endDate: stRange.value[1]});
    if (res.code === 200) {
      stats.value = res.data;
    } 
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    stLoading.value = false;
  }
};
const onTabChange = (name) => {
  if (name === 'board')
    loadBoard();
  if (name === 'archive')
    loadArchive();
  if (name === 'session')
    loadSession();
  if (name === 'stats')
    loadStats();
};
onMounted(() => {
  loadDicts();
  loadMachineOptions();
  loadBoard();
});
</script>

<style scoped>
:deep(.el-table .cell) {
  font-size: 13px;
  color: #1e293b;
}
</style>
