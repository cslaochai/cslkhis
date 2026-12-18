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
                <span v-if="!row.canExecute && Number(row.execStatus) === EXEC.PENDING"
                      class="text-xs text-red-500 ml-1" data-testid="board-block-reason">{{
                    row.cannotExecuteReason
                  }}</span>
              </template>
            </el-table-column>
          </el-table>
          <div class="mt-3 flex justify-end">
            <el-pagination v-model:current-page="boardQuery.pageNum" v-model:page-size="boardQuery.pageSize" :total="boardTotal"
                           background layout="total, prev, pager, next"
                           @current-change="loadBoard"/>
          </div>
        </el-tab-pane>

        <!-- ============ B 治疗室登记 ============ -->
        <el-tab-pane label="处置单登记 · 代录" name="open">
          <div class="rounded border border-gray-100 bg-gray-50 p-4 mb-4">
            <div class="grid grid-cols-4 gap-3">
              <div>
                <div class="text-xs text-gray-500 mb-1">患者</div>
                <PatientSelect v-model="openForm.patientId" data-testid="open-patient" size="default"
                               @clear="openForm.registOptions = []; openForm.registId = null"
                               @select="onPatientSelect"/>
              </div>
              <div>
                <div class="text-xs text-gray-500 mb-1">本次就诊（挂号单，决定费用归属科室与接诊医生）</div>
                <el-select v-model="openForm.registId" :disabled="!openForm.patientId" :fit-input-width="false" data-testid="open-regist"
                           filterable placeholder="选择就诊" style="width: 100%">
                  <el-option v-for="r in openForm.registOptions" :key="r.id" :label="`${r.visitDate} ${r.deptName} ${r.doctorName}（${r.registNo}）`"
                             :value="r.id"/>
                </el-select>
              </div>
              <div>
                <div class="text-xs text-gray-500 mb-1">治疗项目（仅治疗室项目，单价取价表快照）</div>
                <el-select v-model="openForm.treatmentItemId" :fit-input-width="false" :loading="openForm.itemLoading" data-testid="open-item"
                           filterable placeholder="选择项目" style="width: 100%">
                  <el-option v-for="i in openForm.itemOptions" :key="i.itemId" :label="`${i.itemName}（${i.itemCode}，${money(i.price)}/次，${i.catalogTypeText || '自费'}）`"
                             :value="i.itemId"/>
                </el-select>
                <div v-if="openSelectedItem && openSelectedItem.catalogType === 0" data-testid="open-self-pay-tip"
                     class="text-xs text-red-500 mt-1">该项目未纳入医保目录，本次费用患者自费</div>
              </div>
              <div>
                <div class="text-xs text-gray-500 mb-1">疗程开始日期</div>
                <span data-testid="open-start" style="display: contents">
                  <el-date-picker v-model="openForm.startDate" style="width: 100%" type="date"
                                  value-format="YYYY-MM-DD"/>
                </span>
              </div>
              <div>
                <div class="text-xs text-gray-500 mb-1">总次数</div>
                <el-input-number v-model="openForm.totalTimes" :max="60" :min="1" controls-position="right"
                                 data-testid="open-times" style="width: 100%"/>
              </div>
              <div>
                <div class="text-xs text-gray-500 mb-1">间隔天数（1=每日一次）</div>
                <el-input-number v-model="openForm.intervalDays" :max="30" :min="1" controls-position="right"
                                 style="width: 100%"/>
              </div>
              <div>
                <div class="text-xs text-gray-500 mb-1">处置部位（护士按部位执行）</div>
                <el-input v-model="openForm.bodyPart" data-testid="open-body-part" maxlength="100"
                          placeholder="如：左小腿外侧、腹壁切口"/>
              </div>
              <div>
                <div class="text-xs text-gray-500 mb-1">临床诊断</div>
                <el-input v-model="openForm.diagnosis" data-testid="open-diagnosis" maxlength="200"
                          placeholder="如：术后切口感染"/>
              </div>
              <div class="col-span-2">
                <div class="text-xs text-gray-500 mb-1">备注</div>
                <el-input v-model="openForm.remark" data-testid="open-remark" maxlength="200"
                          placeholder="如：青霉素皮试阴性后执行"/>
              </div>
            </div>
            <div class="flex items-center gap-3 mt-3">
              <el-button v-perm="'opd:treatmentStation:add'" :loading="openForm.saving" data-testid="open-submit"
                         type="primary" @click="submitApply">开单（代录）
              </el-button>
              <span class="text-sm text-gray-600" data-testid="open-plan">
                待缴费 {{ money(openPlanAmount) }}（{{
                  openForm.totalTimes
                }} 次 × {{ money(priceOf(openForm.treatmentItemId)) }}）
              </span>
              <span
                  class="text-xs text-gray-400">处置类一次一单：总次数填 1，患者下次来做再开一单；只有理疗、康复这类疗程才按次数排期。开单只是生成待缴费账单，患者缴费后这里才能打卡；注射、输液、采血分别到注射室、门诊输液站、采血室办理</span>
            </div>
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
            <el-table-column fixed="right" label="操作" width="210">
              <template #default="{ row }">
                <el-button :icon="View" data-testid="btn-apply-detail" link type="primary" @click="openDetail(row)">
                  详情
                </el-button>
                <el-button :icon="RefreshRight" v-if="!Number(row.doneTimes) && Number(row.applyStatus) !== 2 && Number(row.payStatus) !== 1"
                           v-perm="'opd:treatmentStation:edit'" data-testid="btn-apply-reschedule" link
                           type="warning" @click="openApplyReschedule(row)">重排
                </el-button>
                <el-button :icon="CircleClose" v-if="Number(row.applyStatus) !== 2 && Number(row.payStatus) !== 1" v-perm="'opd:treatmentStation:delete'" data-testid="btn-apply-cancel"
                           link
                           type="danger" @click="doApplyCancel(row)">取消
                </el-button>
                <el-dropdown
                    v-if="(!Number(row.doneTimes) && Number(row.payStatus) !== 1) && hasPerm('opd:treatmentStation:delete')"
                    trigger="click">
                  <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                    更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
                  </el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                    <el-dropdown-item
                        :icon="Delete"
                        v-if="(!Number(row.doneTimes) && Number(row.payStatus) !== 1) && hasPerm('opd:treatmentStation:delete')"
                        data-testid="btn-apply-delete"
                        @click="doApplyDelete(row)"
                        divided
                    ><span style="color: var(--el-color-danger)">删除</span></el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </template>
            </el-table-column>
          </el-table>
          <div class="mt-3 flex justify-end">
            <el-pagination v-model:current-page="applyQuery.pageNum" v-model:page-size="applyQuery.pageSize" :total="applyTotal"
                           background layout="total, prev, pager, next"
                           @current-change="loadApplies"/>
          </div>
        </el-tab-pane>

        <!-- ============ C 执行与计费台账 ============ -->
        <el-tab-pane label="执行与计费台账" name="ledger">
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
            <el-table-column fixed="right" label="操作" width="110">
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
 *  B 处置单登记 —— 选患者→选这次就诊（挂号单）→选治疗室项目→定次数/开始日，开单即生成待缴费账单（此处开的是「代录」，医生开的在门诊医生站）；
 *  C 执行台账    —— 全量按次流水 + 计费状态分布，逾期/漏记账在这张表里被捞出来补。
 *
 * ⚠ 页面不判"能不能打卡"、不算进度：canExecute / overdue / progressText / canRetryCharge
 *   全在后端（TreatmentService.blockReason 单点），前端只渲染 + 把原因原话透传给用户。
 * ⚠ 日期筛选只管"看"：打卡写的是被点那一行的 recordId，切换日期不会把执行挪到另一天。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Refresh, Search, EditPen, VideoPlay, Delete, CircleClose, RefreshRight, View, Calendar, MoreFilled, ArrowDown} from '@element-plus/icons-vue'
import PatientSelect from '@/components/his/PatientSelect.vue';
import TreatmentStationExecEdit from './TreatmentStationExecEdit.vue';
import TreatmentStationRescheduleEdit from './TreatmentStationRescheduleEdit.vue';
import TreatmentStationApplyRescheduleEdit from './TreatmentStationApplyRescheduleEdit.vue';
import TreatmentStationDetail from './TreatmentStationDetail.vue';
import request from '@/api/request';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {EXEC, STATION_KIND_TREATMENT, chargeTag, execTag, fmtTime, money, today} from '@/lib/treatment';
import {
  deleteTreatmentApply,
  getTreatmentApplyListPage,
  getTreatmentExecListPage,
  getTreatmentExecStatusCount,
  getTreatmentItemSelectList,
  getTreatmentStats,
  treatmentApplyCancel,
  treatmentApplyUpsert,
  treatmentExecRetryCharge,
} from '@/api/treatment';
import {DEFAULT_PAGE_SIZE} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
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
    const res = await getTreatmentStats();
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
// ================= B 治疗室登记 =================
const openForm = reactive({
  patientId: null, patientName: '', registId: null, registOptions: [],
  treatmentItemId: null, itemOptions: [], itemLoading: false,
  bodyPart: '', diagnosis: '',
  totalTimes: 1, intervalDays: 1, startDate: today, remark: '', saving: false,
});
const priceOf = (itemId) => {
  const hit = openForm.itemOptions.find((i) => String(i.itemId) === String(itemId));
  return hit ? Number(hit.price || 0) : 0;
};
const openSelectedItem = computed(() => openForm.itemOptions.find((i) => String(i.itemId) === String(openForm.treatmentItemId)) || null);
const openPlanAmount = computed(() => (priceOf(openForm.treatmentItemId) * Number(openForm.totalTimes || 0)).toFixed(2));
const loadRegists = async (patientId) => {
  openForm.registOptions = [];
  openForm.registId = null;
  if (!patientId)
    return;
  try {
    const res = await request.get('/appoint/listPage', {params: {patientId, pageNum: 1, pageSize: 20}});
    if (res.code === 200) {
      // 已退号（regist_status=5）的就诊不能挂治疗，后端也会拒，这里直接不给选
      openForm.registOptions = (res.data?.records || []).filter((r) => Number(r.registStatus) !== 5);
      if (!openForm.registOptions.length)
        ElMessage.warning('该患者没有可开治疗的就诊记录（已退号的已过滤）');
    } 
  } catch (e) {
    console.error(e);
    
  }
};
const onPatientSelect = async (p) => {
  openForm.patientName = p?.patientName || '';
  await loadRegists(p?.id);
};
const searchItems = async () => {
  openForm.itemLoading = true;
  try {
    // 只出治疗室项目：注射/输液/采血各有自己的工位与计费口，混进来必然开错执行地
    const res = await getTreatmentItemSelectList({
      keyword: undefined, limit: 200, stationKind: STATION_KIND_TREATMENT,
    });
    if (res.code === 200)
      openForm.itemOptions = res.data || [];
  } catch (e) {
    console.error(e);
  } finally {
    openForm.itemLoading = false;
  }
};
const submitApply = async () => {
  if (!openForm.registId) {
    ElMessage.warning('请先选择患者与本次就诊');
    return;
  }
  if (!openForm.treatmentItemId) {
    ElMessage.warning('请选择治疗项目');
    return;
  }
  if (!openForm.startDate) {
    ElMessage.warning('请选择疗程开始日期');
    return;
  }
  if (!openForm.bodyPart.trim()) {
    ElMessage.warning('请填写处置部位（护士按部位执行）');
    return;
  }
  openForm.saving = true;
  try {
    const res = await treatmentApplyUpsert({
      registId: openForm.registId,
      treatmentItemId: openForm.treatmentItemId,
      totalTimes: Number(openForm.totalTimes),
      intervalDays: Number(openForm.intervalDays),
      startDate: openForm.startDate,
      bodyPart: openForm.bodyPart.trim(),
      diagnosis: openForm.diagnosis.trim() || undefined,
      remark: openForm.remark.trim() || undefined,
      // 来源不在前端传：后端按"登录人是否就是接诊医生"现算（医生申请 / 治疗室代录）
    });
    if (res.code === 200) {
      ElMessage.success(res.message || '登记成功');
      openForm.remark = '';
      openForm.bodyPart = '';
      openForm.diagnosis = '';
      // 治疗台也要一起刷：开单一次生成全部排期流水，不刷的话今天那次在治疗台上看不见
      await refreshAll();
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    openForm.saving = false;
  }
};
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
  searchItems();
  loadBoard();
  loadApplies();
  loadLedger();
});
</script>

<style scoped>
.el-tag {
  font-weight: 400;
}
</style>
