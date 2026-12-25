<template>
  <div class="p-5">
    <el-tabs v-model="activeTab" data-testid="icu-tabs" @tab-change="onTabChange">
      <!-- ============ 页签一：ICU 中央监护 ============ -->
      <el-tab-pane label="ICU 中央监护" name="board">
        <div class="flex flex-wrap items-center gap-3 mb-3">
          <span class="text-sm text-slate-600">
            开放 {{ beds.length }} 床 · 在科 <b class="text-[#1269B5]">{{ occupiedBeds.length }}</b> · 空床 {{
              freeBeds.length
            }} · 停用 {{ disabledBeds.length }}
          </span>
          <span class="text-sm" :class="alarmCount ? 'text-red-600 font-medium' : 'text-slate-500'">
            生命体征报警 {{ alarmCount }}
          </span>
          <span class="text-sm text-slate-500">监护仪在线 {{ onlineMonitorCount }} / {{ icuMonitorDevices.length }}</span>
          <span class="text-xs text-slate-400">更新 {{ lastRefresh }}</span>
          <el-button :icon="Refresh" data-testid="icu-board-refresh" @click="loadBoard()">刷新</el-button>
          <el-button v-perm="'ipd:icu:add'" :icon="Plus" data-testid="icu-board-admit-btn" type="primary"
                     @click="openAdmit()">入科登记
          </el-button>
        </div>

        <!-- 急诊转住院进 ICU 病区（待分床）的患者：急诊医生转住院时只定病区、床位留空，由 ICU 在这里分床入科 -->
        <div v-if="pendingAdmissions.length" class="mb-3 rounded-lg border border-amber-200 bg-amber-50/70 px-3 py-2"
             data-testid="icu-pending-admissions">
          <div class="text-xs font-medium text-amber-800 mb-1">待入科患者（{{ pendingAdmissions.length }}）· 已办理住院，待分配 ICU 床位</div>
          <div class="flex flex-wrap gap-2">
            <div v-for="a in pendingAdmissions" :key="a.admissionId"
                 class="flex items-center gap-2 rounded-md border border-amber-200 bg-white px-2 py-1 text-xs"
                 :data-testid="`icu-pending-${a.admissionId}`">
              <el-tag v-if="a.admitWay === 2" size="small" type="danger" effect="plain">急诊转入</el-tag>
              <span class="font-medium text-slate-800">{{ a.patientName }}</span>
              <span class="text-slate-500">{{ a.patientNo }} · {{ a.deptName }}</span>
              <span v-if="a.diagnosis" class="text-slate-400 max-w-40 truncate" :title="a.diagnosis">{{ a.diagnosis }}</span>
              <el-button v-perm="'ipd:icu:add'" size="small" type="primary" plain
                         :data-testid="`icu-pending-admit-${a.admissionId}`" @click="openAdmit(null, null, a)">分床入科
              </el-button>
            </div>
          </div>
        </div>

        <div v-loading="bedLoading" class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-3"
             data-testid="icu-board">
          <div v-for="bed in beds" :key="bed.bedId"
               :class="[
                 bed.stayId ? 'bg-white' : (Number(bed.bedStatus) === 0 ? 'bg-slate-100' : 'bg-emerald-50/60'),
                 monitorOf(bed)?.vitalBad ? 'border-red-300' : (bed.stayId ? 'border-slate-300' : 'border-slate-200')
               ]"
               :data-testid="`icu-bed-${bed.bedNo}`"
               class="rounded-lg border overflow-hidden">
            <div class="flex items-center justify-between gap-2 px-3 py-2 border-b"
                 :class="bed.stayId ? (monitorOf(bed)?.vitalBad ? 'bg-red-50 border-red-100' : 'bg-[#F2F7FC] border-slate-100') : (Number(bed.bedStatus) === 0 ? 'bg-slate-200/60 border-slate-200' : 'bg-emerald-50 border-emerald-100')">
              <div class="flex items-center gap-2 min-w-0">
                <span class="text-base font-semibold text-slate-800 shrink-0">{{ bed.bedNo }} 床</span>
                <el-tag v-if="bed.careLevel" :type="careLevelTag(bed.careLevel)" size="small">
                  {{ dictText('careLevel', bed.careLevel) }}
                </el-tag>
                <el-tag v-else-if="Number(bed.bedStatus) === 0" size="small" type="info">停用</el-tag>
                <el-tag v-else-if="!bed.stayId" size="small" type="success">空床</el-tag>
              </div>
              <div class="flex items-center gap-2 shrink-0">
                <el-tag v-if="bed.stayId && monitorOf(bed)?.vitalBad" size="small" effect="dark" type="danger">
                  生命体征报警
                </el-tag>
                <el-tag v-else-if="bed.stayId && monitorOf(bed) && !monitorOf(bed).online" size="small" effect="plain"
                        type="info">监护仪离线
                </el-tag>
                <el-tag v-else-if="bed.stayId && monitorOf(bed)?.online" size="small" effect="plain" type="success">
                  监护中
                </el-tag>
                <span class="text-xs text-slate-500">{{ bed.stayNo }}</span>
              </div>
            </div>

            <div class="p-3">
              <template v-if="bed.stayId">
                <div class="flex items-baseline justify-between mb-1">
                  <div class="text-sm font-medium text-slate-800">
                    {{ bed.patientName }}
                    <span class="ml-1 text-xs font-normal text-slate-500">{{ bed.patientNo }}</span>
                  </div>
                  <span class="text-xs text-slate-500">GCS {{ bed.lastGcsTotal ?? bed.inGcs ?? '—' }}</span>
                </div>
                <div class="text-xs text-slate-500 mb-2">
                  入科 {{ bed.inTime || '—' }} · 滞留 {{ stayHoursText(bed) }}
                </div>

                <!-- 床旁监护仪实时体征 + 心电波形 -->
                <div v-if="monitorOf(bed)" class="rounded-md border border-slate-200 bg-slate-50 px-2 py-2 mb-2">
                  <div class="flex items-center justify-between text-[11px] text-slate-500 mb-1">
                    <span>床旁监护仪 <b class="text-slate-700">{{ monitorOf(bed).deviceNo }}</b></span>
                    <span class="flex items-center gap-1"
                          :class="monitorOf(bed).online ? 'text-green-600' : 'text-slate-400'">
                      <span class="inline-block w-1.5 h-1.5 rounded-full"
                            :class="monitorOf(bed).online ? 'bg-green-500' : 'bg-slate-400'"></span>
                      {{ monitorOf(bed).online ? '在线 · ' + monitorOf(bed).lastSeen : '离线' }}
                    </span>
                  </div>
                  <div class="grid grid-cols-3 gap-2 text-center">
                    <div>
                      <div class="text-[11px] text-slate-400">心率</div>
                      <div :class="monitorOf(bed).hrBad ? 'text-red-600' : 'text-slate-800'"
                           class="text-lg font-bold leading-6 whitespace-nowrap">
                        {{ monitorOf(bed).online ? (monitorOf(bed).hr ?? '—') : '—' }}<span
                        class="ml-0.5 text-[10px] font-normal text-slate-400">bpm</span>
                      </div>
                    </div>
                    <div>
                      <div class="text-[11px] text-slate-400">血氧</div>
                      <div :class="monitorOf(bed).spo2Bad ? 'text-red-600' : 'text-slate-800'"
                           class="text-lg font-bold leading-6 whitespace-nowrap">
                        {{ monitorOf(bed).online ? (monitorOf(bed).spo2 ?? '—') : '—' }}<span
                        class="ml-0.5 text-[10px] font-normal text-slate-400">%</span>
                      </div>
                    </div>
                    <div>
                      <div class="text-[11px] text-slate-400">血压</div>
                      <div :class="monitorOf(bed).bpBad ? 'text-red-600' : 'text-slate-800'"
                           class="text-lg font-bold leading-6 whitespace-nowrap">
                        <template v-if="monitorOf(bed).online">{{ monitorOf(bed).sbp ?? '—' }}/{{ monitorOf(bed).dbp ?? '—' }}</template>
                        <template v-else>—</template>
                      </div>
                    </div>
                    <div>
                      <div class="text-[11px] text-slate-400">呼吸</div>
                      <div :class="monitorOf(bed).rrBad ? 'text-red-600' : 'text-slate-800'"
                           class="text-lg font-bold leading-6 whitespace-nowrap">
                        {{ monitorOf(bed).online ? (monitorOf(bed).rr ?? '—') : '—' }}<span
                        class="ml-0.5 text-[10px] font-normal text-slate-400">次/分</span>
                      </div>
                    </div>
                    <div>
                      <div class="text-[11px] text-slate-400">体温</div>
                      <div :class="monitorOf(bed).tempBad ? 'text-red-600' : 'text-slate-800'"
                           class="text-lg font-bold leading-6 whitespace-nowrap">
                        {{ monitorOf(bed).online ? (monitorOf(bed).temp ?? '—') : '—' }}<span
                        class="ml-0.5 text-[10px] font-normal text-slate-400">℃</span>
                      </div>
                    </div>
                    <div>
                      <div class="text-[11px] text-slate-400">心律</div>
                      <div class="text-[13px] font-medium leading-6 truncate text-slate-700">
                        {{ monitorOf(bed).rhythmLabel || '—' }}
                      </div>
                    </div>
                  </div>
                  <div v-if="monitorOf(bed).online && monitorOf(bed).wave?.ecg?.length" class="mt-2">
                    <MonitorEcgCanvas :data="monitorOf(bed).wave.ecg"/>
                  </div>
                </div>
                <div v-else class="mb-2 rounded-md border border-dashed border-slate-200 px-2 py-2 text-center text-xs text-slate-400">
                  未接入床旁监护仪
                </div>

                <!-- 最近一次护理监护记录 -->
                <div :class="bed.lastMonitorTime ? 'text-slate-600' : 'text-slate-400'"
                     class="grid grid-cols-3 gap-1 text-xs mb-1">
                  <span>T {{ bed.lastTemperature ?? '—' }}</span>
                  <span>P {{ bed.lastPulse ?? '—' }}</span>
                  <span>SpO2 {{ bed.lastSpo2 ?? '—' }}</span>
                  <span>BP {{ bed.lastSbp ?? '—' }}/{{ bed.lastDbp ?? '—' }}</span>
                  <span>GCS {{ bed.lastGcsTotal ?? '—' }}</span>
                  <span>记录 {{ bed.monitorCount ?? 0 }} 条</span>
                </div>
                <div :class="monitorLagDanger(bed) ? 'text-red-600' : 'text-slate-500'" class="text-xs mb-2">
                  最近记录 {{ monitorLagText(bed) }}
                </div>
                <div class="flex items-center gap-1 flex-wrap">
                  <el-button v-perm="'ipd:icu:edit'" data-testid="icu-bed-monitor-btn" link size="small" type="primary"
                             @click="openMonitorCreate(bed.stayId)">登记监护
                  </el-button>
                  <el-button data-testid="icu-bed-trend-btn" link size="small" type="primary"
                             @click="openTrend(bed)">趋势
                  </el-button>
                  <el-button data-testid="icu-bed-detail-btn" link size="small" type="primary"
                             @click="openStayView(bed.stayId)">详情
                  </el-button>
                  <el-button v-perm="'ipd:icu:add'" data-testid="icu-bed-out-btn" link size="small" type="warning"
                             @click="openOut({ id: bed.stayId, stayNo: bed.stayNo, patientName: bed.patientName })">出科
                  </el-button>
                </div>
              </template>
              <template v-else>
                <div class="text-xs text-slate-400 mb-2">
                  {{ Number(bed.bedStatus) === 0 ? '该床已停用，不可入科' : '空闲可用' }}
                </div>
                <el-button v-if="Number(bed.bedStatus) !== 0" v-perm="'ipd:icu:add'" data-testid="icu-bed-free-admit-btn" link size="small"
                           type="primary" @click="openAdmit(bed)">入科
                </el-button>
              </template>
            </div>
          </div>
        </div>
      </el-tab-pane>

      <!-- ============ 页签二：入出科台账 ============ -->
      <el-tab-pane label="入出科台账" name="stays">
        <el-card class="query-card mb-3" shadow="never">
          <div class="flex items-start justify-between gap-4">
            <el-form :model="stayQuery" inline @submit.prevent>
              <el-form-item label="关键字">
                <el-input v-model="stayQuery.keyword" :prefix-icon="Search" class="!w-56" clearable size="small"
                          data-testid="icu-st-keyword" placeholder="入科单号 / 患者姓名"
                          @keyup.enter="searchStay"/>
              </el-form-item>
              <el-form-item class="is-daterange" label="入科日期">
                <el-date-picker v-model="stayQuery.dateRange" end-placeholder="结束日期" range-separator="至"
                                size="small" start-placeholder="开始日期" type="daterange"
                                value-format="YYYY-MM-DD"/>
              </el-form-item>
              <el-form-item label="监护等级">
                <el-select v-model="stayQuery.careLevel" :fit-input-width="false" class="!w-36" clearable
                           placeholder="全部" size="small">
                  <el-option v-for="d in dicts.careLevel" :key="d.dictValue" :label="d.dictLabel"
                             :value="Number(d.dictValue)"/>
                </el-select>
              </el-form-item>
              <el-form-item label="状态">
                <el-select v-model="stayQuery.status" :fit-input-width="false" class="!w-32" clearable placeholder="全部"
                           size="small">
                  <el-option v-for="d in dicts.stayStatus" :key="d.dictValue" :label="d.dictLabel"
                             :value="Number(d.dictValue)"/>
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-button :icon="Search" data-testid="icu-st-search" size="small" type="primary"
                           @click="searchStay">查询
                </el-button>
                <el-button :icon="Refresh" size="small" @click="resetStayQuery">重置</el-button>
              </el-form-item>
            </el-form>
            <div class="flex shrink-0 items-start">
              <el-button v-perm="'ipd:icu:add'" :icon="Plus" data-testid="icu-st-add-btn" plain size="small"
                         type="primary" @click="openAdmit()">入科登记
              </el-button>
            </div>
          </div>
        </el-card>

        <el-table v-loading="stayLoading" :data="stayRows" border data-testid="icu-stay-table" data-fill-table :height="tableMaxHeight">
          <el-table-column label="入科单号" prop="stayNo" width="160"/>
          <el-table-column label="患者" width="140">
            <template #default="{ row }">
              <div>{{ row.patientName }}</div>
              <div class="text-xs text-slate-500">{{ row.patientNo }}</div>
            </template>
          </el-table-column>
          <el-table-column label="来源科室" prop="fromDeptName" show-overflow-tooltip width="100"/>
          <!-- 床号列只显示「病区 床号」末段，完整病区+床位放 tooltip；入科GCS 与转归说明进「详情」弹框 -->
          <el-table-column label="ICU 床位" width="96">
            <template #default="{ row }">
              <div class="truncate" :title="`${row.wardName || ''} ${row.bedNo || ''}`.trim()">{{ row.bedNo || '—' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="监护等级" width="96">
            <template #default="{ row }">
              <el-tag :type="careLevelTag(row.careLevel)" disable-transitions size="small">{{
                  dictText('careLevel', row.careLevel)
                }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="入科时间" width="150">
            <template #default="{ row }">{{ (row.inTime || '').slice(0, 16) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="84">
            <template #default="{ row }">
              <el-tag :type="stayStatusTag(row.status)" disable-transitions size="small">{{
                  dictText('stayStatus', row.status)
                }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="出科时间" width="150">
            <template #default="{ row }">{{ (row.outTime || '').slice(0, 16) || '—' }}</template>
          </el-table-column>
          <el-table-column label="去向" width="92">
            <template #default="{ row }">{{ row.outDest ? dictText('outDest', row.outDest) : '—' }}</template>
          </el-table-column>
          <el-table-column label="滞留 / 记录" width="110">
            <template #default="{ row }">
              <div>{{ row.stayHours ?? 0 }}h</div>
              <div class="text-xs text-slate-500">{{ row.monitorCount ?? 0 }} 条</div>
            </template>
          </el-table-column>
          <el-table-column fixed="right" label="操作" width="170">
            <template #default="{ row }">
              <el-button :icon="View" data-testid="icu-st-view-btn" link type="primary"
                         @click.stop="openStayView(row.id)">详情
              </el-button>
              <el-button :icon="Edit" v-if="canEditStay(row.status)" v-perm="'ipd:icu:add'" data-testid="icu-st-edit-btn" link
                         type="primary"
                         @click.stop="openAdmit(null, row)">修改
              </el-button>
              <el-button :icon="Right" v-if="canOutStay(row.status)" v-perm="'ipd:icu:add'" data-testid="icu-st-out-btn" link
                         type="warning"
                         @click.stop="openOut(row)">出科
              </el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="flex justify-end mt-3">
          <el-pagination v-model:current-page="stayQuery.pageNum" v-model:page-size="stayQuery.pageSize"
                         :page-sizes="PAGE_SIZES" :total="stayTotal"
                         layout="total, sizes, prev, pager, next" @size-change="stayQuery.pageNum = 1; loadStay()"
                         @current-change="loadStay"/>
        </div>
      </el-tab-pane>

      <!-- ============ 页签三：监护记录单 ============ -->
      <el-tab-pane label="监护记录单" name="monitors">
        <div class="flex flex-wrap items-center gap-2 mb-3">
          <el-select v-model="monQuery.stayId" :fit-input-width="false" class="w-64" clearable data-testid="icu-mo-stay"
                     filterable
                     placeholder="选择患者">
            <el-option v-for="s in inStays" :key="s.id" :label="`${s.patientName}（${s.bedNo}）${s.stayNo}`"
                       :value="s.id"/>
          </el-select>
          <el-date-picker v-model="monQuery.startDate" class="w-36" placeholder="开始日期" type="date"
                          value-format="YYYY-MM-DD"/>
          <el-date-picker v-model="monQuery.endDate" class="w-36" placeholder="结束日期" type="date"
                          value-format="YYYY-MM-DD"/>
          <el-button :icon="Search" data-testid="icu-mo-search" type="primary"
                     @click="monQuery.pageNum = 1; loadMonitor()">查询
          </el-button>
          <el-button :icon="Refresh" @click="resetMonitorQuery">重置</el-button>
          <el-button v-perm="'ipd:icu:edit'" :icon="Plus" data-testid="icu-mo-add-btn" type="primary"
                     @click="openMonitorCreate()">登记监护记录
          </el-button>
        </div>

        <el-table v-loading="monLoading" :data="monRows" border data-testid="icu-monitor-table" data-fill-table :height="tableMaxHeight">
          <el-table-column label="记录时刻" prop="recordTime" width="160"/>
          <el-table-column label="患者/床位" width="140">
            <template #default="{ row }">{{ row.patientName }} · {{ row.bedNo }}</template>
          </el-table-column>
          <el-table-column label="T" prop="temperature" width="70"/>
          <el-table-column label="P" prop="pulse" width="60"/>
          <el-table-column label="R" prop="respiratory" width="60"/>
          <el-table-column label="BP" width="95">
            <template #default="{ row }">{{ bpText(row) }}</template>
          </el-table-column>
          <el-table-column label="SpO2" prop="spo2" width="70"/>
          <el-table-column label="GCS" width="120">
            <template #default="{ row }">
              <span v-if="row.gcsTotal != null">{{ row.gcsTotal }}（{{ row.gcsEye }}/{{ row.gcsVerbal }}/{{
                  row.gcsMotor
                }}）</span>
              <span v-else>—</span>
            </template>
          </el-table-column>
          <el-table-column label="瞳孔" prop="pupil" show-overflow-tooltip width="140"/>
          <el-table-column label="呼吸支持" width="150">
            <template #default="{ row }">
              <span v-if="row.ventMode">{{ dictText('ventMode', row.ventMode) }}</span>
              <span v-else class="text-slate-400">—</span>
              <span v-if="row.fio2 != null" class="text-xs text-slate-500 ml-1">FiO2 {{ row.fio2 }}%</span>
            </template>
          </el-table-column>
          <el-table-column label="CVP" prop="cvp" width="70"/>
          <el-table-column label="入/出/平衡" width="150">
            <template #default="{ row }">
              {{ row.intakeMl ?? '' }} / {{ row.outputMl ?? '' }} /
              <span :class="Number(row.fluidBalance) > 0 ? 'text-red-600' : 'text-slate-700'">{{
                  row.fluidBalance ?? ''
                }}</span>
            </template>
          </el-table-column>
          <el-table-column label="尿量" prop="urineMl" width="80"/>
          <el-table-column label="带管" width="150">
            <template #default="{ row }">{{ tubeText(row) }}</template>
          </el-table-column>
          <el-table-column label="病情观察" min-width="180" prop="conditionDesc" show-overflow-tooltip/>
          <el-table-column label="处置" min-width="160" prop="handling" show-overflow-tooltip/>
          <el-table-column label="记录人" prop="recorderName" width="100"/>
          <el-table-column fixed="right" label="操作" width="90">
            <template #default="{ row }">
              <el-button :icon="Edit" v-if="canWriteMonitor(row.stayStatus)" v-perm="'ipd:icu:edit'" data-testid="icu-mo-edit-btn" link type="primary" @click.stop="openMonitorEdit(row)">修改
              </el-button>
              <span v-else class="text-xs text-slate-400">已封账</span>
            </template>
          </el-table-column>
        </el-table>

        <div class="flex justify-end mt-3">
          <el-pagination v-model:current-page="monQuery.pageNum" v-model:page-size="monQuery.pageSize"
                         :page-sizes="PAGE_SIZES" :total="monTotal"
                         layout="total, sizes, prev, pager, next" @size-change="monQuery.pageNum = 1; loadMonitor()"
                         @current-change="loadMonitor"/>
        </div>
      </el-tab-pane>

      <!-- ============ 页签四：科室指标 ============ -->
      <el-tab-pane label="科室指标" name="stats">
        <div class="flex flex-wrap items-center gap-2 mb-3">
          <el-date-picker v-model="stRange" class="w-64" data-testid="icu-stats-range" end-placeholder="结束日期"
                          range-separator="至" start-placeholder="开始日期" type="daterange"
                          value-format="YYYY-MM-DD"/>
          <el-input v-model="stLagHours" class="w-40" data-testid="icu-stats-lag" placeholder="漏记阈值(小时)"/>
          <el-button :icon="Search" data-testid="icu-stats-search" type="primary" @click="loadStats">查询</el-button>
          <span class="text-xs text-slate-500">统计窗口最长 30 天，超出按结束日往前推</span>
        </div>

        <div v-if="stats" v-loading="statsLoading" class="grid grid-cols-2 md:grid-cols-4 gap-3 mb-4"
             data-testid="icu-stats-cards">
          <div v-for="c in statCards" :key="c.key" class="rounded-lg border border-slate-200 bg-white p-3">
            <div class="text-xs text-slate-500 mb-1">{{ c.label }}</div>
            <div :class="c.danger ? 'text-red-600' : 'text-slate-800'" :data-testid="`icu-stat-${c.key}`"
                 class="text-xl font-semibold">{{ c.value }}
            </div>
          </div>
        </div>

        <div v-if="stats" class="grid grid-cols-1 md:grid-cols-3 gap-3">
          <div class="rounded-lg border border-slate-200 bg-white p-3">
            <div class="text-sm font-medium text-slate-700 mb-2">监护等级分布（在科）</div>
            <el-table :data="stats.careLevels || []" border data-testid="icu-stats-carelevel" max-height="240"
                      size="small">
              <el-table-column label="等级" min-width="120">
                <template #default="{ row }">{{ dictText('careLevel', row.type) }}</template>
              </el-table-column>
              <el-table-column label="人数" prop="count" width="90"/>
            </el-table>
          </div>
          <div class="rounded-lg border border-slate-200 bg-white p-3">
            <div class="text-sm font-medium text-slate-700 mb-2">呼吸支持方式分布（在科最近一条）</div>
            <el-table :data="stats.ventModes || []" border data-testid="icu-stats-vent" max-height="240" size="small">
              <el-table-column label="方式" min-width="140">
                <template #default="{ row }">{{ dictText('ventMode', row.type) }}</template>
              </el-table-column>
              <el-table-column label="人数" prop="count" width="90"/>
            </el-table>
          </div>
          <div class="rounded-lg border border-slate-200 bg-white p-3">
            <div class="text-sm font-medium text-slate-700 mb-2">现带管人数（在科）</div>
            <div class="grid grid-cols-2 gap-2" data-testid="icu-stats-tubes">
              <div v-for="t in tubeCards" :key="t.label" class="rounded border border-slate-200 p-2">
                <div class="text-xs text-slate-500">{{ t.label }}</div>
                <div class="text-lg font-semibold text-slate-800">{{ t.value }}</div>
              </div>
            </div>
            <div class="text-xs text-slate-500 mt-2">区间：{{ stats.startDate }} ~ {{ stats.endDate }}</div>
          </div>
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- ============ 入科弹框 ============ -->
    <IcuAdmitEdit v-model="admitDialog" :admission="admitAdmission" :bed="admitBed" :dicts="dicts" :free-beds="freeBeds" :row="admitRow"
                  @saved="refreshStayRelated"/>

    <!-- ============ 出科弹框 ============ -->
    <IcuOutEdit v-model="outDialog" :dicts="dicts" :row="outRow" @saved="refreshStayRelated"/>

    <!-- ============ 入科详情（只读） ============ -->
    <IcuStayDetail v-model="stayDialog" :dicts="dicts" :id="stayViewId"/>

    <!-- ============ 监护记录弹框 ============ -->
    <IcuMonitorEdit v-model="monDialog" :dicts="dicts" :in-stays="inStays" :row="monRow" :stay-id="monStayTarget"
                    @saved="refreshMonitorRelated"/>

    <!-- ============ 监护趋势弹框（只读） ============ -->
    <el-dialog v-model="trendDialog" :title="trendTitle" data-testid="icu-trend-dialog" width="1000px"
               @closed="disposeTrendChart">
      <div class="flex items-center gap-2 mb-2">
        <el-radio-group v-model="trendHours" data-testid="icu-trend-hours" @change="refreshTrend">
          <el-radio-button :value="6">6 小时</el-radio-button>
          <el-radio-button :value="24">24 小时</el-radio-button>
          <el-radio-button :value="72">72 小时</el-radio-button>
          <el-radio-button :value="0">全部</el-radio-button>
        </el-radio-group>
        <span class="text-xs text-slate-400 ml-2">体温走右轴，其余走左轴</span>
      </div>
      <div ref="trendChartRef" class="w-full h-[240px] mb-3" data-testid="icu-trend-chart"></div>
      <el-table :data="trendRows" border data-testid="icu-trend-table" max-height="360">
        <el-table-column label="时刻" prop="recordTime" width="160"/>
        <el-table-column label="T" prop="temperature" width="70"/>
        <el-table-column label="P" prop="pulse" width="60"/>
        <el-table-column label="R" prop="respiratory" width="60"/>
        <el-table-column label="BP" width="95">
          <template #default="{ row }">{{ bpText(row) }}</template>
        </el-table-column>
        <el-table-column label="SpO2" prop="spo2" width="70"/>
        <el-table-column label="GCS" prop="gcsTotal" width="70"/>
        <el-table-column label="呼吸支持" width="150">
          <template #default="{ row }">
            {{ row.ventMode ? dictText('ventMode', row.ventMode) : '' }}
            <span v-if="row.fio2 != null" class="text-xs text-slate-500">{{ row.fio2 }}%</span>
          </template>
        </el-table-column>
        <el-table-column label="平衡" prop="fluidBalance" width="90"/>
        <el-table-column label="处置" min-width="180" prop="handling" show-overflow-tooltip/>
        <el-table-column label="记录人" prop="recorderName" width="100"/>
      </el-table>
      <template #footer>
        <el-button type="primary" @click="trendDialog = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import {computed, nextTick, onMounted, onUnmounted, reactive, ref} from 'vue';
import {ElMessage} from 'element-plus';
import * as echarts from 'echarts';
import {Plus, Refresh, Search, Edit, Right, View} from '@element-plus/icons-vue';
import {
  getIcuBedBoard,
  getIcuMonitorTrend,
  getIcuStats,
  listIcuMonitorPage,
  listIcuPendingAdmissions,
  listIcuStayPage,
} from '@/api/icu';
import {iotDeviceSelectList, iotLatestList, iotWaveformList} from '@/api/iot';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {deviceMatchesBed} from '@/lib/iotBedMatch';
import {isStale, metricValue, numberValue, shortTime} from '@/lib/iotTelemetry';
import {
  bpText,
  canEditStay,
  canOutStay,
  canWriteMonitor,
  careLevelTag,
  STAY_STATUS,
  stayStatusTag,
} from '@/lib/icu';
import MonitorEcgCanvas from '../iot/MonitorEcgCanvas.vue';
import IcuAdmitEdit from './IcuAdmitEdit.vue';
import IcuOutEdit from './IcuOutEdit.vue';
import IcuStayDetail from './IcuStayDetail.vue';
import IcuMonitorEdit from './IcuMonitorEdit.vue';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const activeTab = ref('board');
// ---------------- 字典 ----------------
const dicts = reactive({stayStatus: [], careLevel: [], outDest: [], ventMode: []});
const dictText = (key, value) => dictLabelText(dicts[key], value);
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList([
      DICT_TYPE.ICU_STAY_STATUS, DICT_TYPE.ICU_CARE_LEVEL, DICT_TYPE.ICU_OUT_DEST, DICT_TYPE.ICU_VENT_MODE,
    ].join(','));
    const map = res?.data || {};
    dicts.stayStatus = map[DICT_TYPE.ICU_STAY_STATUS] || [];
    dicts.careLevel = map[DICT_TYPE.ICU_CARE_LEVEL] || [];
    dicts.outDest = map[DICT_TYPE.ICU_OUT_DEST] || [];
    dicts.ventMode = map[DICT_TYPE.ICU_VENT_MODE] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};
// ---------------- 页签一：ICU 中央监护 ----------------
/** 体征阈值与病区患者监护同源（WardMonitorView.LIMITS）：心率 50~120、呼吸 8~26、血氧 ≥93、收缩压 90~160、舒张压 55~100、体温 ≤37.5 */
const LIMITS = {
  hrMin: 50, hrMax: 120,
  rrMin: 8, rrMax: 26,
  spo2Min: 93,
  sbpMin: 90, sbpMax: 160,
  dbpMin: 55, dbpMax: 100,
  tempMax: 37.5,
};
const bedLoading = ref(false);
const beds = ref([]);
const lastRefresh = ref('');
const monitorDevices = ref([]);
const monitorLatest = ref([]);
const monitorWave = ref([]);
const loadBoard = async (silent = false) => {
  if (!silent) bedLoading.value = true;
  try {
    const res = await getIcuBedBoard();
    if (res.code === 200) {
      beds.value = res.data || [];
    } 
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    if (!silent) bedLoading.value = false;
  }
};
/** ICU 病区的床旁监护仪台账（按床位 match 的同一口径过滤出本病区设备） */
const icuMonitorDevices = computed(() => monitorDevices.value.filter(
  (d) => beds.value.some((b) => deviceMatchesBed(d, b))));
const monitorTelemetryByNo = computed(() => {
  const map = new Map();
  for (const d of monitorLatest.value) map.set(d.deviceNo, d);
  return map;
});
const monitorWaveByNo = computed(() => {
  const map = new Map();
  for (const w of monitorWave.value) map.set(w.deviceNo, w);
  return map;
});
/** 每张 ICU 床的实时监护数据（空床不返回：床上没人，波形与生命体征不属于任何人） */
const monitorByBedId = computed(() => {
  const map = new Map();
  for (const bed of beds.value) {
    if (!bed.stayId) continue;
    const dev = icuMonitorDevices.value.find((d) => deviceMatchesBed(d, bed));
    if (!dev) continue;
    const telemetry = monitorTelemetryByNo.value.get(dev.deviceNo) || null;
    const wave = monitorWaveByNo.value.get(dev.deviceNo) || null;
    const online = !!telemetry && !isStale(telemetry);
    const hr = numberValue(metricValue(telemetry, 'heartRate'));
    const spo2 = numberValue(metricValue(telemetry, 'spo2'));
    const sbp = numberValue(metricValue(telemetry, 'sbp'));
    const dbp = numberValue(metricValue(telemetry, 'dbp'));
    const rr = numberValue(metricValue(telemetry, 'respRate'));
    const temp = numberValue(metricValue(telemetry, 'tempC'));
    const rhythmLabel = metricValue(telemetry, 'rhythmLabel');
    const hrBad = online && hr != null && (hr > LIMITS.hrMax || hr < LIMITS.hrMin);
    const spo2Bad = online && spo2 != null && spo2 < LIMITS.spo2Min;
    const bpBad = online && ((sbp != null && (sbp > LIMITS.sbpMax || sbp < LIMITS.sbpMin))
      || (dbp != null && (dbp > LIMITS.dbpMax || dbp < LIMITS.dbpMin)));
    const rrBad = online && rr != null && (rr > LIMITS.rrMax || rr < LIMITS.rrMin);
    const tempBad = online && temp != null && temp > LIMITS.tempMax;
    map.set(String(bed.bedId), {
      deviceNo: dev.deviceNo,
      wave,
      online,
      hr, spo2, sbp, dbp, rr, temp, rhythmLabel,
      hrBad, spo2Bad, bpBad, rrBad, tempBad,
      vitalBad: hrBad || spo2Bad || bpBad || rrBad || tempBad,
      lastSeen: telemetry?.ts ? shortTime(telemetry.ts) : '',
    });
  }
  return map;
});
const monitorOf = (bed) => monitorByBedId.value.get(String(bed?.bedId)) || null;
const loadMonitorLive = async () => {
  try {
    const [devRes, latestRes] = await Promise.all([
      iotDeviceSelectList({deviceType: 'monitor'}),
      iotLatestList({deviceType: 'monitor'}),
    ]);
    monitorDevices.value = devRes?.data || [];
    monitorLatest.value = latestRes?.data || [];
    const nos = icuMonitorDevices.value.map((d) => d.deviceNo).filter(Boolean);
    if (nos.length) {
      const waveRes = await iotWaveformList({deviceNos: nos}).catch(() => null);
      monitorWave.value = waveRes?.data || [];
    } else {
      monitorWave.value = [];
    }
    lastRefresh.value = new Date().toLocaleTimeString('zh-CN', {hour12: false});
  } catch (e) {
    console.error('加载 ICU 监护仪实时数据失败', e);
  }
};
const occupiedBeds = computed(() => beds.value.filter((b) => b.stayId));
const freeBeds = computed(() => beds.value.filter((b) => !b.stayId && Number(b.bedStatus) !== 0));
const disabledBeds = computed(() => beds.value.filter((b) => !b.stayId && Number(b.bedStatus) === 0));
const alarmCount = computed(() => beds.value.filter((b) => b.stayId && monitorOf(b)?.vitalBad).length);
const onlineMonitorCount = computed(() => beds.value.filter((b) => b.stayId && monitorOf(b)?.online).length);
const stayHoursText = (bed) => {
  if (!bed?.inTime) return '—';
  const t = new Date(String(bed.inTime).replace(' ', 'T')).getTime();
  if (!Number.isFinite(t)) return '—';
  const h = Math.floor(Math.max(0, Date.now() - t) / 3600000);
  return h < 1 ? '<1 小时' : `${h} 小时`;
};
/** 距上次监护记录多久（漏记提醒，看板与台账共用） */
const monitorLagText = (row) => {
  if (!row.lastMonitorTime)
    return '尚无记录';
  const diffH = Math.max(0, Math.floor((Date.now() - new Date(String(row.lastMonitorTime).replace(' ', 'T')).getTime()) / 3600000));
  if (diffH < 1)
    return '1 小时内';
  if (diffH < 24)
    return `${diffH} 小时前`;
  return `${Math.floor(diffH / 24)} 天前`;
};
const monitorLagDanger = (row) => {
  if (!row.lastMonitorTime)
    return true;
  const diffH = (Date.now() - new Date(String(row.lastMonitorTime).replace(' ', 'T')).getTime()) / 3600000;
  return diffH >= 8;
};
// ---------------- 页签二：入出科台账 ----------------
const stayLoading = ref(false);
const stayRows = ref([]);
const stayTotal = ref(0);
const stayQuery = reactive({
  keyword: '',
  dateRange: [],
  careLevel: null,
  status: null,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const loadStay = async () => {
  stayLoading.value = true;
  try {
    const res = await listIcuStayPage({
      keyword: stayQuery.keyword.trim() || undefined,
      startDate: stayQuery.dateRange?.[0] || undefined,
      endDate: stayQuery.dateRange?.[1] || undefined,
      careLevel: stayQuery.careLevel ?? undefined,
      status: stayQuery.status ?? undefined,
      pageNum: stayQuery.pageNum,
      pageSize: stayQuery.pageSize,
    });
    if (res.code === 200) {
      stayRows.value = res.data?.records || [];
      stayTotal.value = Number(res.data?.total || 0);
    } 
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    stayLoading.value = false;
  }
};
const searchStay = () => {
  stayQuery.pageNum = 1;
  loadStay();
};
const resetStayQuery = () => {
  stayQuery.keyword = '';
  stayQuery.dateRange = [];
  stayQuery.careLevel = null;
  stayQuery.status = null;
  stayQuery.pageNum = 1;
  loadStay();
};
/** 在科记录（监护单与看板下拉用，一次性拉满一页） */
const inStays = ref([]);
const loadInStays = async () => {
  try {
    const res = await listIcuStayPage({status: STAY_STATUS.IN, pageNum: 1, pageSize: 100});
    inStays.value = res?.data?.records || [];
  } catch (e) {
    console.error(e);
  }
};
// ---------------- 入科 / 修改弹框 ----------------
const admitDialog = ref(false);
const admitRow = ref(null);
const admitBed = ref(null);
const admitAdmission = ref(null);
const openAdmit = (bed, row, admission) => {
  admitBed.value = bed ?? null;
  admitRow.value = row ?? null;
  admitAdmission.value = admission ?? null;
  admitDialog.value = true;
};
// ---------------- 待入科患者（目标病区是 ICU 病区、尚未分床；后端按授权病区出队）----------------
const pendingAdmissions = ref([]);
const loadPendingAdmissions = async () => {
  try {
    const res = await listIcuPendingAdmissions({limit: 100});
    pendingAdmissions.value = res?.data || [];
  } catch (e) {
    console.error(e);
  }
};
/** 入科/出科保存后刷新看板、台账与在科名单（沿用原页面的刷新集合） */
const refreshStayRelated = async () => {
  await Promise.all([loadBoard(), loadStay(), loadInStays(), loadPendingAdmissions()]);
};
// ---------------- 出科弹框 ----------------
const outDialog = ref(false);
const outRow = ref(null);
const openOut = (row) => {
  outRow.value = row;
  outDialog.value = true;
};
// ---------------- 入科详情（只读） ----------------
const stayDialog = ref(false);
const stayViewId = ref(null);
const openStayView = (id) => {
  stayViewId.value = id;
  stayDialog.value = true;
};
// ---------------- 页签三：监护记录单 ----------------
const monLoading = ref(false);
const monRows = ref([]);
const monTotal = ref(0);
const monQuery = reactive({stayId: null, startDate: '', endDate: '', pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const loadMonitor = async () => {
  monLoading.value = true;
  try {
    const res = await listIcuMonitorPage({
      stayId: monQuery.stayId || undefined,
      startDate: monQuery.startDate || undefined,
      endDate: monQuery.endDate || undefined,
      pageNum: monQuery.pageNum,
      pageSize: monQuery.pageSize,
    });
    if (res.code === 200) {
      monRows.value = res.data?.records || [];
      monTotal.value = Number(res.data?.total || 0);
    } 
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    monLoading.value = false;
  }
};
const resetMonitorQuery = () => {
  monQuery.stayId = null;
  monQuery.startDate = '';
  monQuery.endDate = '';
  monQuery.pageNum = 1;
  loadMonitor();
};
const monDialog = ref(false);
const monRow = ref(null);
const monStayTarget = ref(null);
const openMonitorCreate = async (stayId) => {
  await loadInStays();
  monRow.value = null;
  monStayTarget.value = stayId ?? monQuery.stayId ?? inStays.value[0]?.id ?? null;
  monDialog.value = true;
};
const openMonitorEdit = (row) => {
  monRow.value = row;
  monDialog.value = true;
};
/** 监护记录保存后刷新记录单、看板与台账（沿用原页面的刷新集合） */
const refreshMonitorRelated = async () => {
  await Promise.all([loadMonitor(), loadBoard(), loadStay()]);
};
const tubeText = (row) => {
  const items = [
    [row.hasAirway, '气道'],
    [row.hasCvc, 'CVC'],
    [row.hasArterial, '动脉'],
    [row.hasCatheter, '尿管'],
    [row.hasDrain, '引流'],
  ].filter((t) => Number(t[0]) === 1).map((t) => t[1]);
  return items.length ? items.join('/') : '';
};
// ---------------- 趋势弹框 ----------------
const trendDialog = ref(false);
const trendRows = ref([]);
const trendTitle = ref('');
const trendHours = ref(24);
const trendStayId = ref(null);
const trendChartRef = ref(null);
let trendChart = null;
const openTrend = async (stay) => {
  trendTitle.value = `${stay.patientName || ''} ${stay.bedNo || ''} · 监护趋势`;
  trendStayId.value = stay.id ?? stay.stayId ?? null;
  trendHours.value = 24;
  await refreshTrend();
  trendDialog.value = true;
  await nextTick();
  await nextTick();
  renderTrendChart();
};
const refreshTrend = async () => {
  if (!trendStayId.value)
    return ElMessage.warning('请先选择入科记录');
  try {
    const res = await getIcuMonitorTrend(trendStayId.value, trendHours.value || undefined);
    if (res.code === 200) {
      trendRows.value = res.data || [];
      if (trendDialog.value) {
        await nextTick();
        renderTrendChart();
      }
    } 
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
/** 趋势曲线：体温走右轴（35~41℃），脉搏/呼吸/收缩压/血氧走左轴 */
const renderTrendChart = () => {
  if (!trendChartRef.value) return;
  if (!trendChart) trendChart = echarts.init(trendChartRef.value);
  const rows = trendRows.value || [];
  const times = rows.map((r) => String(r.recordTime || '').slice(5, 16));
  const line = (name, data, color, yAxisIndex = 0) => ({
    name, type: 'line', smooth: true, yAxisIndex, connectNulls: true, data,
    lineStyle: {color, width: 2}, itemStyle: {color}, symbol: 'none',
  });
  trendChart.setOption({
    grid: {left: 46, right: 48, top: 32, bottom: 28},
    tooltip: {trigger: 'axis'},
    legend: {top: 0, textStyle: {color: '#475569'}},
    xAxis: {type: 'category', boundaryGap: false, data: times, axisLabel: {color: '#64748b'}},
    yAxis: [
      {type: 'value', name: '次/分 · mmHg · %', scale: true, splitLine: {lineStyle: {color: '#eef2f7'}}},
      {type: 'value', name: '℃', min: 35, max: 41, splitLine: {show: false}},
    ],
    series: [
      line('体温', rows.map((r) => r.temperature), '#d97706', 1),
      line('脉搏', rows.map((r) => r.pulse), '#dc2626'),
      line('呼吸', rows.map((r) => r.respiratory), '#0891b2'),
      line('收缩压', rows.map((r) => r.sbp), '#7c3aed'),
      line('血氧', rows.map((r) => r.spo2), '#1269B5'),
    ],
  }, true);
  trendChart.resize();
};
const disposeTrendChart = () => {
  if (trendChart) {
    trendChart.dispose();
    trendChart = null;
  }
};
// ---------------- 页签四：科室指标 ----------------
const statsLoading = ref(false);
const stats = ref(null);
const stRange = ref([]);
const stLagHours = ref(8);
const loadStats = async () => {
  statsLoading.value = true;
  try {
    const res = await getIcuStats({
      startDate: stRange.value?.[0] || undefined,
      endDate: stRange.value?.[1] || undefined,
      lagHours: stLagHours.value || undefined,
    });
    if (res.code === 200) {
      stats.value = res.data || null;
    } 
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    statsLoading.value = false;
  }
};
const statCards = computed(() => {
  const s = stats.value || {};
  return [
    {key: 'inBed', label: '当前在科 / 开放床位', value: `${s.inCount ?? 0} / ${s.bedTotal ?? 0}`},
    {key: 'useRate', label: '床位使用率', value: s.bedUseRate == null ? '' : `${s.bedUseRate}%`},
    {key: 'inOut', label: '区间入科 / 出科', value: `${s.inCountRange ?? 0} / ${s.outCountRange ?? 0}`},
    {key: 'monitorTotal', label: '区间监护记录', value: s.monitorTotalRange ?? 0},
    {key: 'perStay', label: '人均记录条数', value: s.monitorsPerStay ?? ''},
    {key: 'avgStay', label: '平均滞留小时', value: s.avgStayHours ?? ''},
    {key: 'death', label: '死亡人数', value: s.deathCount ?? 0},
    {
      key: 'lag',
      label: `漏记预警（≥${stLagHours.value}h）`,
      value: s.monitorLagCount ?? 0,
      danger: Number(s.monitorLagCount || 0) > 0
    },
  ];
});
const tubeCards = computed(() => {
  const s = stats.value || {};
  return [
    {label: '人工气道', value: s.airwayCount ?? 0},
    {label: '中心静脉', value: s.cvcCount ?? 0},
    {label: '动脉置管', value: s.arterialCount ?? 0},
    {label: '导尿管', value: s.catheterCount ?? 0},
    {label: '引流管', value: s.drainCount ?? 0},
  ];
});
const onTabChange = (name) => {
  if (name === 'board') {
    loadBoard();
    loadMonitorLive();
    loadPendingAdmissions();
  }
  if (name === 'stays')
    loadStay();
  if (name === 'monitors') {
    loadInStays();
    loadMonitor();
  }
  if (name === 'stats')
    loadStats();
};
// 中央监护轮询：5 秒刷新一次遥测与波形，每 3 轮（15 秒）回读一次床位看板
const POLL_MS = 5000;
let pollTimer = null;
let pollTick = 0;
let pollBusy = false;
const pollLive = async () => {
  if (activeTab.value !== 'board' || document.hidden || pollBusy) return;
  pollBusy = true;
  pollTick++;
  try {
    if (pollTick === 1 || pollTick % 3 === 0) {
      await loadBoard(true);
      loadPendingAdmissions();
    }
    await loadMonitorLive();
  } finally {
    pollBusy = false;
  }
};
onMounted(async () => {
  await loadDicts();
  await Promise.all([loadBoard(), loadMonitorLive(), loadPendingAdmissions()]);
  pollTimer = setInterval(pollLive, POLL_MS);
});
onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer);
  disposeTrendChart();
});
</script>
