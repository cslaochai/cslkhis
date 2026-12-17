<template>
  <div class="space-y-6">
    <!-- 概览 -->
    <div v-if="overview" v-loading="overviewLoading" class="grid grid-cols-2 gap-4 lg:grid-cols-5"
         data-testid="p5-qc-overview">
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <p class="text-xs text-slate-500">质控单总数</p>
        <p class="mt-1 text-2xl font-semibold text-slate-900" data-testid="p5-qc-stat-total">{{ overview.total }}</p>
        <p class="mt-1 text-xs text-slate-400">待处理 {{ overview.pendingCount }} 份</p>
      </div>
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <p class="text-xs text-slate-500">不通过</p>
        <p class="mt-1 text-2xl font-semibold text-red-600" data-testid="p5-qc-stat-failed">{{
            overview.failedCount
          }}</p>
        <p class="mt-1 text-xs text-slate-400">通过 {{ overview.passedCount }} 份</p>
      </div>
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <p class="text-xs text-slate-500">平均分</p>
        <p class="mt-1 text-2xl font-semibold text-slate-900" data-testid="p5-qc-stat-avg">
          {{ overview.avgScore === null ? '无样本' : overview.avgScore }}</p>
        <p class="mt-1 text-xs text-slate-400">
          综合质控已评分 {{ overview.scoredCount }} 份 · 无得分的单 {{ overview.unscoredCount }} 份（旧版 / AI 内涵质控，不计入）
        </p>
      </div>
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <p class="text-xs text-slate-500">甲级率</p>
        <p class="mt-1 text-2xl font-semibold text-emerald-600" data-testid="p5-qc-stat-gradea">
          {{ rateText(overview.gradeARate) }}</p>
        <p class="mt-1 text-xs text-slate-400">
          甲 {{ overview.gradeACount }} · 乙 {{ overview.gradeBCount }} · 丙 {{ overview.gradeCCount }}（综合质控）
        </p>
      </div>
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <p class="text-xs text-slate-500">问题明细</p>
        <p class="mt-1 text-2xl font-semibold text-amber-600" data-testid="p5-qc-stat-issues">{{
            overview.issueCount
          }}</p>
        <p class="mt-1 text-xs text-slate-400">涉及 {{ overview.issueRecordCount }} 份病历</p>
      </div>
    </div>

    <!-- 维度分布 -->
    <div v-if="overview" class="grid grid-cols-1 gap-4 sm:grid-cols-3">
      <div
          v-for="d in dimensions"
          :key="d.dimension"
          :data-testid="`p5-qc-dim-${d.dimension}`"
          class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm"
      >
        <div class="flex items-center justify-between">
          <span class="text-sm font-medium text-slate-900">{{ d.dimensionText }}</span>
          <span :style="{ background: `${dimColor[d.dimension]}1A`, color: dimColor[d.dimension] }"
                class="rounded px-1.5 py-0.5 text-xs">
            {{ num(d.issueCount) }} 条
          </span>
        </div>
        <p :style="{ color: dimColor[d.dimension] }" class="mt-2 text-2xl font-semibold">{{ num(d.deductTotal) }}</p>
        <p class="mt-1 text-xs text-slate-400">累计扣分</p>
      </div>
    </div>

    <el-tabs v-model="activeTab">
      <!-- ---------------- 质控单 ---------------- -->
      <el-tab-pane label="质控单" name="qc">
        <div class="rounded-lg border border-slate-200 bg-white shadow-sm">
          <div class="flex flex-wrap items-center gap-2 border-b border-slate-100 px-4 py-3">
            <el-select v-model="qcQuery.recordSource" clearable data-testid="p5-qc-f-source" placeholder="来源"
                       style="width: 130px" @change="() => { qcQuery.pageNum = 1; loadQcList() }">
              <el-option label="门诊病历" value="OUTPATIENT"/>
              <el-option label="住院文书" value="INPATIENT"/>
            </el-select>
            <el-select v-model="qcQuery.qcType" clearable data-testid="p5-qc-f-type" placeholder="质控类型"
                       style="width: 150px" @change="() => { qcQuery.pageNum = 1; loadQcList() }">
              <el-option v-for="o in qcTypeOptions" :key="o.code" :label="o.text" :value="o.code"/>
            </el-select>
            <el-select v-model="qcQuery.triggerSource" clearable data-testid="p5-qc-f-trigger" placeholder="触发来源"
                       style="width: 130px" @change="() => { qcQuery.pageNum = 1; loadQcList() }">
              <el-option :value="1" label="人工"/>
              <el-option :value="2" label="结诊自动"/>
              <el-option :value="3" label="定时补扫"/>
            </el-select>
            <el-select v-model="qcQuery.qcResult" clearable data-testid="p5-qc-f-result" placeholder="结论"
                       style="width: 110px" @change="() => { qcQuery.pageNum = 1; loadQcList() }">
              <el-option :value="1" label="通过"/>
              <el-option :value="0" label="不通过"/>
            </el-select>
            <el-select v-model="qcQuery.qcStatus" clearable data-testid="p5-qc-f-status" placeholder="处理状态"
                       style="width: 120px" @change="() => { qcQuery.pageNum = 1; loadQcList() }">
              <el-option :value="1" label="待处理"/>
              <el-option :value="2" label="已处理"/>
              <el-option :value="3" label="已忽略"/>
            </el-select>
            <el-input v-model="qcQuery.keyword" clearable data-testid="p5-qc-f-keyword"
                      placeholder="质控单号 / 病历号 / 患者姓名" style="width: 240px"
                      @keyup.enter="() => { qcQuery.pageNum = 1; loadQcList() }">
              <template #prefix>
                <el-icon>
                  <Search/>
                </el-icon>
              </template>
            </el-input>
            <el-button type="primary" @click="() => { qcQuery.pageNum = 1; loadQcList() }">查询</el-button>
            <el-button
                @click="() => { qcQuery.recordSource = ''; qcQuery.qcType = undefined; qcQuery.triggerSource = undefined; qcQuery.qcResult = undefined; qcQuery.qcStatus = undefined; qcQuery.keyword = ''; qcQuery.pageNum = 1; loadQcList() }">
              清除
            </el-button>
          </div>

          <div v-loading="qcLoading" class="p-4">
            <el-table :data="qcList" border data-testid="p5-qc-table" size="small" data-fill-table :height="tableMaxHeight">
              <el-table-column label="质控单号" width="170">
                <template #default="{ row }">
                  <span class="text-xs font-medium text-slate-700">{{ row.qcNo }}</span>
                </template>
              </el-table-column>
              <el-table-column label="来源" width="90">
                <template #default="{ row }">
                  <div class="text-xs">{{ row.recordSourceText || '' }}</div>
                  <div class="text-xs text-slate-400">{{ row.recordTypeText || '' }}</div>
                </template>
              </el-table-column>
              <el-table-column label="病历 / 患者" width="180">
                <template #default="{ row }">
                  <div class="text-xs">{{ row.recordNo || '' }}</div>
                  <div class="text-xs text-slate-400">{{ row.patientName || '' }} <span
                      v-if="row.deptName">· {{ row.deptName }}</span></div>
                </template>
              </el-table-column>
              <el-table-column label="类型" width="110">
                <template #default="{ row }">
                  <span class="text-xs">{{ row.qcTypeText }}</span>
                </template>
              </el-table-column>
              <el-table-column label="触发来源" width="100">
                <template #default="{ row }">
                  <span class="text-xs">{{ row.triggerSourceText || '' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="得分" width="80">
                <template #default="{ row }">
                  <span class="text-sm font-semibold" data-testid="p5-qc-row-score">{{ scoreText(row.score) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="等级" width="70">
                <template #default="{ row }">
                  <el-tag v-if="row.gradeText" :type="gradeTag(row.gradeText)" size="small">{{ row.gradeText }}</el-tag>
                  <span v-else class="text-xs text-slate-400">—</span>
                </template>
              </el-table-column>
              <el-table-column label="结论" width="90">
                <template #default="{ row }">
                  <el-tag :type="row.qcResult === 1 ? 'success' : 'danger'" size="small">{{ row.qcResultText }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="问题数" width="80">
                <template #default="{ row }">
                  <span class="text-xs" data-testid="p5-qc-row-issuecount">{{ num(row.errorCount) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="最高严重度" width="100">
                <template #default="{ row }">
                  <!-- 0 = 无问题，是引擎的取值（不是"没质控"）。用 v-if="row.severityMax" 会因为 0 在 JS 里是 falsy
                       而整格渲染成「—」，满分的病历看起来像数据缺失。 -->
                  <el-tag v-if="row.severityMax !== null && row.severityMax !== undefined"
                          :type="severityTag(row.severityMax)"
                          size="small">{{ row.severityMaxText }}
                  </el-tag>
                  <span v-else class="text-xs text-slate-400">—</span>
                </template>
              </el-table-column>
              <el-table-column label="处理状态" width="90">
                <template #default="{ row }">
                  <span class="text-xs">{{ row.qcStatusText }}</span>
                </template>
              </el-table-column>
              <el-table-column label="质控人 / 时间" width="150">
                <template #default="{ row }">
                  <div class="text-xs">{{ row.qcBy || '' }}</div>
                  <div class="text-xs text-slate-400">{{ row.qcTime || '' }}</div>
                </template>
              </el-table-column>
              <el-table-column fixed="right" label="操作" width="130">
                <template #default="{ row }">
                  <el-button :icon="View" :data-testid="`p5-qc-open-${row.qcNo}`" link type="primary"
                             @click.stop="openDetail(row)">明细
                  </el-button>
                  <el-button :icon="CircleCheck" v-if="hasPermission('qc:recordQc:edit')" :loading="aiLoading" link
                             type="warning" @click.stop="runAiQc(row)">AI复核
                  </el-button>
                </template>
              </el-table-column>
              <template #empty>
                <div class="py-6 text-sm text-slate-400">暂无质控单，可到「待质控病历」执行质控</div>
              </template>
            </el-table>

            <div class="mt-3 flex items-center justify-between">
              <p class="text-xs text-slate-500" data-testid="p5-qc-total">共 {{ qcTotal }} 张质控单</p>
              <el-pagination
                  v-model:current-page="qcQuery.pageNum"
                  v-model:page-size="qcQuery.pageSize"
                  :page-sizes="PAGE_SIZES"
                  :total="qcTotal"
                  layout="sizes, prev, pager, next"
                  @current-change="loadQcList"
                  @size-change="() => { qcQuery.pageNum = 1; loadQcList() }"
              />
            </div>
          </div>
        </div>
      </el-tab-pane>

      <!-- ---------------- 三级质控流转（G18） ---------------- -->
      <el-tab-pane label="三级质控流转" name="flow">
        <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
          <div class="flex items-center gap-2">
            <el-select v-model="flowQuery.flowStatus" clearable data-testid="g18-f-status" placeholder="流转状态"
                       style="width: 140px" @change="() => { flowQuery.pageNum = 1; loadFlowList() }">
              <el-option
                  v-for="(t, v) in { 1: '科级待审', 2: '病案室待审', 3: '医务处待审', 4: '终审通过', 5: '整改中' }"
                  :key="v" :label="t" :value="Number(v)"/>
            </el-select>
            <el-select v-model="flowQuery.currentLevel" clearable data-testid="g18-f-level" placeholder="当前级"
                       style="width: 120px" @change="() => { flowQuery.pageNum = 1; loadFlowList() }">
              <el-option :value="1" label="科级"/>
              <el-option :value="2" label="病案室"/>
              <el-option :value="3" label="医务处"/>
            </el-select>
            <el-input v-model="flowQuery.keyword" clearable data-testid="g18-f-keyword"
                      placeholder="流转单号 / 患者姓名 / 科室" style="width: 240px"
                      @keyup.enter="() => { flowQuery.pageNum = 1; loadFlowList() }">
              <template #prefix>
                <el-icon>
                  <Search/>
                </el-icon>
              </template>
            </el-input>
            <el-button v-perm="'qc:recordQc:add'" class="!ml-auto" data-testid="g18-open-start" type="primary"
                       @click="openStartDialog">发起流转
            </el-button>
            <el-button :icon="Refresh" circle @click="loadFlowList"/>
          </div>
          <el-table v-loading="flowLoading" :data="flowList" class="mt-3" data-testid="g18-flow-table" size="default" data-fill-table :height="tableMaxHeight">
            <el-table-column label="流转单号" prop="flowNo" width="150"/>
            <el-table-column label="患者" prop="patientName" width="100"/>
            <el-table-column label="科室" min-width="130" prop="deptName"/>
            <el-table-column label="来源" width="80">
              <template #default="{ row }">{{ row.recordSourceText }}</template>
            </el-table-column>
            <el-table-column label="流转状态" width="110">
              <template #default="{ row }">
                <el-tag :data-testid="`g18-status-${row.id}`" :type="flowStatusTag(row.flowStatus)" size="small">
                  {{ flowStatusText(row.flowStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="当前级" width="90">
              <template #default="{ row }">{{ row.currentLevelText }}</template>
            </el-table-column>
            <el-table-column label="最近退回缺陷" min-width="180">
              <template #default="{ row }">
                <span v-if="row.returnReason" class="text-xs text-amber-600">{{ row.returnReason }}</span>
                <span v-else class="text-xs text-slate-300">—</span>
              </template>
            </el-table-column>
            <el-table-column label="终审定级" width="90">
              <template #default="{ row }">{{ flowGradeText(row.grade) }}</template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="90">
              <template #default="{ row }">
                <el-button :icon="View" :data-testid="`g18-detail-${row.id}`" link type="primary"
                           @click="openFlowDrawer(row)">详情
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination v-model:current-page="flowQuery.pageNum" :page-size="flowQuery.pageSize" :total="flowTotal"
                         class="mt-3 justify-end" layout="total, prev, pager, next"
                         @current-change="loadFlowList"/>
        </div>
      </el-tab-pane>

      <!-- ---------------- 待质控病历 ---------------- -->
      <el-tab-pane label="待质控病历" name="candidate">
        <div class="rounded-lg border border-slate-200 bg-white shadow-sm">
          <div class="flex flex-wrap items-center gap-2 border-b border-slate-100 px-4 py-3">
            <el-radio-group v-model="candQuery.recordSource" data-testid="p5-qc-cand-source"
                            @change="switchSource(candQuery.recordSource)">
              <el-radio-button value="INPATIENT">住院文书</el-radio-button>
              <el-radio-button value="OUTPATIENT">门诊病历</el-radio-button>
            </el-radio-group>
            <el-select v-if="candQuery.recordSource === 'INPATIENT'" v-model="candQuery.recordType"
                       clearable data-testid="p5-qc-cand-recordtype" placeholder="文书类型" style="width: 140px"
                       @change="() => { candQuery.pageNum = 1; loadCandidates() }">
              <el-option v-for="o in recordTypeOptions" :key="o.value" :label="o.label" :value="o.value"/>
            </el-select>
            <el-select v-model="candQuery.recordStatus" clearable data-testid="p5-qc-cand-status" placeholder="病历状态"
                       style="width: 120px" @change="() => { candQuery.pageNum = 1; loadCandidates() }">
              <el-option v-for="o in recordStatusOptions" :key="o.value" :label="o.label" :value="o.value"/>
            </el-select>
            <el-checkbox v-model="candQuery.onlyUnQced" data-testid="p5-qc-cand-onlyunqced"
                         @change="() => { candQuery.pageNum = 1; loadCandidates() }">只看未质控
            </el-checkbox>
            <el-input v-model="candQuery.keyword" clearable data-testid="p5-qc-cand-keyword"
                      placeholder="病历号 / 患者姓名"
                      style="width: 200px" @keyup.enter="() => { candQuery.pageNum = 1; loadCandidates() }">
              <template #prefix>
                <el-icon>
                  <Search/>
                </el-icon>
              </template>
            </el-input>
            <el-button type="primary" @click="() => { candQuery.pageNum = 1; loadCandidates() }">查询</el-button>
            <el-button v-perm="'qc:recordQc:add'" :loading="qcRunning" data-testid="p5-qc-batch" type="warning"
                       @click="runBatch">
              批量质控（{{ candSelection.length }}）
            </el-button>
          </div>

          <div v-loading="candLoading" class="p-4">
            <el-table ref="candTableRef" :data="candList" border data-testid="p5-qc-cand-table" size="small"
                      @selection-change="onSelectionChange" data-fill-table :height="tableMaxHeight">
              <el-table-column type="selection" width="45"/>
              <el-table-column label="病历号" width="160">
                <template #default="{ row }">
                  <div class="text-xs font-medium">{{ row.recordNo }}</div>
                  <div class="text-xs text-slate-400">{{ row.recordTypeText || row.recordSourceText }}</div>
                </template>
              </el-table-column>
              <el-table-column label="患者" width="140">
                <template #default="{ row }">
                  <div class="text-xs">{{ row.patientName || '' }}</div>
                  <div class="text-xs text-slate-400">{{ row.genderText || '' }} · {{ row.age ?? '' }}岁</div>
                </template>
              </el-table-column>
              <el-table-column label="科室 / 医师" width="140">
                <template #default="{ row }">
                  <div class="text-xs">{{ row.deptName || '' }}</div>
                  <div class="text-xs text-slate-400">{{ row.doctorName || '' }}</div>
                </template>
              </el-table-column>
              <el-table-column label="状态" width="80">
                <template #default="{ row }">
                  <span class="text-xs">{{ row.recordStatusText || '' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="记录时间" width="150">
                <template #default="{ row }">
                  <span class="text-xs text-slate-500">{{ row.recordTime || '' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="最近质控" width="220">
                <template #default="{ row }">
                  <template v-if="row.qced">
                    <span :data-testid="`p5-qc-cand-lastqc-${row.recordNo}`" class="text-xs">
                      {{ scoreText(row.lastScore) }} 分 / {{
                        row.lastGrade || ''
                      }}级 / {{ row.lastResult === 1 ? '通过' : '不通过' }}
                    </span>
                    <div class="text-xs text-slate-400">{{ row.lastQcTime || '' }}</div>
                  </template>
                  <span v-else :data-testid="`p5-qc-cand-unqced-${row.recordNo}`"
                        class="text-xs text-slate-400">从未质控</span>
                </template>
              </el-table-column>
              <el-table-column fixed="right" label="操作" width="100">
                <template #default="{ row }">
                  <el-button :icon="CircleCheck" v-perm="'qc:recordQc:add'" :data-testid="`p5-qc-run-${row.recordNo}`" :loading="qcRunning"
                             link type="primary"
                             @click.stop="runQc(row)">执行质控
                  </el-button>
                </template>
              </el-table-column>
              <template #empty>
                <div class="py-6 text-sm text-slate-400">没有符合条件的病历</div>
              </template>
            </el-table>

            <div class="mt-3 flex items-center justify-between">
              <p class="text-xs text-slate-500" data-testid="p5-qc-cand-total">共 {{ candTotal }} 份</p>
              <el-pagination
                  v-model:current-page="candQuery.pageNum"
                  v-model:page-size="candQuery.pageSize"
                  :page-sizes="PAGE_SIZES"
                  :total="candTotal"
                  layout="sizes, prev, pager, next"
                  @current-change="loadCandidates"
                  @size-change="() => { candQuery.pageNum = 1; loadCandidates() }"
              />
            </div>
          </div>
        </div>

        <!-- 最近一次执行结果 -->
        <div v-if="lastResult" class="mt-4 rounded-lg border border-slate-200 bg-white p-4 shadow-sm"
             data-testid="p5-qc-lastresult">
          <div class="flex items-center justify-between">
            <h2 class="text-sm font-semibold text-slate-900">最近一次质控结论</h2>
            <span class="text-xs text-slate-500">{{ lastResult.qcNo }}</span>
          </div>
          <!-- 执行接口返回的是**落库后回读的质控单 VO**，不是引擎内部的 QcResult。
               所以这里只能读 VO 字段（qcResult / errorCount / severityMax），
               读 pass / vetoCount / summary 会取到 undefined ——
               `!undefined` 为 true，满分级别的病历会被显示成「不通过」，是最容易被放过的假 bug。 -->
          <div class="mt-2 flex flex-wrap items-center gap-4 text-sm">
            <span>病历：<b>{{ lastResult.recordNo || '' }}</b>（{{
                lastResult.recordSourceText
              }}{{ lastResult.recordTypeText ? ' · ' + lastResult.recordTypeText : '' }}）</span>
            <span>患者：<b>{{ lastResult.patientName || '' }}</b></span>
            <span>得分：<b data-testid="p5-qc-last-score">{{ scoreText(lastResult.score) }}</b></span>
            <span>等级：<b>{{ lastResult.gradeText || '' }}</b></span>
            <span>结论：<b :class="lastResult.qcResult === 1 ? 'text-emerald-600' : 'text-red-600'"
                          :data-testid="'p5-qc-last-result'">{{
                lastResult.qcResultText
              }}</b></span>
            <span>问题：<b data-testid="p5-qc-last-issuecount">{{ num(lastResult.errorCount) }}</b> 条</span>
            <span>最高严重度：<b>{{ lastResult.severityMaxText || '' }}</b></span>
          </div>
          <p class="mt-2 text-xs text-slate-500" data-testid="p5-qc-last-summary">
            {{
              num(lastResult.errorCount) ? lastResult.errorDetail : '未发现问题，得分 ' + scoreText(lastResult.score) + ' 分'
            }}
          </p>
          <el-table :data="lastResult.issues || []" border class="mt-3" data-testid="p5-qc-last-issues" size="small">
            <el-table-column label="维度" width="80">
              <template #default="{ row }">
                <span :style="{ color: dimColor[row.dimension] }" class="text-xs">{{ row.dimensionText }}</span>
              </template>
            </el-table-column>
            <el-table-column label="严重度" width="80">
              <template #default="{ row }">
                <el-tag :type="severityTag(row.severity)" size="small">{{ row.severityText }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="规则" width="90">
              <template #default="{ row }">
                <span class="text-xs">{{ row.ruleCode }}</span>
              </template>
            </el-table-column>
            <el-table-column label="字段" width="90">
              <template #default="{ row }">
                <span class="text-xs">{{ row.fieldName }}</span>
              </template>
            </el-table-column>
            <el-table-column label="问题" min-width="260">
              <template #default="{ row }">
                <div class="text-xs leading-5">{{ row.errorDetail }}</div>
              </template>
            </el-table-column>
            <el-table-column label="原文证据" min-width="160">
              <template #default="{ row }">
                <span class="text-xs text-slate-500">{{ row.evidence }}</span>
              </template>
            </el-table-column>
            <el-table-column label="扣分" width="70">
              <template #default="{ row }">
                <span class="text-xs">-{{ row.deduct }}</span>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>

      <!-- ---------------- 超时草稿看板 ---------------- -->
      <el-tab-pane label="超时草稿" name="overdue">
        <div class="rounded-lg border border-slate-200 bg-white shadow-sm">
          <div class="flex flex-wrap items-center gap-2 border-b border-slate-100 px-4 py-3">
            <el-select v-model="overdueQuery.handoverStatus" clearable placeholder="移交状态" style="width: 140px"
                       @change="() => { overdueQuery.pageNum = 1; loadOverdue() }">
              <el-option v-for="o in handoverStatusOptions" :key="o.value" :label="o.label" :value="o.value"/>
            </el-select>
            <el-input v-model="overdueQuery.keyword" clearable placeholder="病历号 / 患者姓名"
                      style="width: 200px"
                      @keyup.enter="() => { overdueQuery.pageNum = 1; loadOverdue() }">
              <template #prefix>
                <el-icon>
                  <Search/>
                </el-icon>
              </template>
            </el-input>
            <el-button type="primary" @click="() => { overdueQuery.pageNum = 1; loadOverdue() }">查询</el-button>
          </div>

          <div v-loading="overdueLoading" class="p-4">
            <el-table :data="overdueList" border data-testid="p5-qc-overdue-table" size="small" data-fill-table :height="tableMaxHeight">
              <el-table-column label="病历号" width="160" prop="recordNo"/>
              <el-table-column label="患者" width="140">
                <template #default="{ row }">
                  <div class="text-xs">{{ row.patientName || '' }}</div>
                  <div class="text-xs text-slate-400">{{ overdueGenderText(row.gender) }} · {{ row.age ?? '' }}岁</div>
                </template>
              </el-table-column>
              <el-table-column label="科室" min-width="120" prop="deptName"/>
              <el-table-column label="经治医师" width="110" prop="doctorName"/>
              <el-table-column label="就诊日期" width="110" prop="visitDate"/>
              <el-table-column label="超期天数" width="90">
                <template #default="{ row }">
                  <span :class="row.overdueDays > 3 ? 'text-red-600' : 'text-amber-600'" class="text-xs font-medium">
                    {{ row.overdueDays ?? 0 }} 天
                  </span>
                </template>
              </el-table-column>
              <el-table-column label="移交状态" width="100">
                <template #default="{ row }">
                  <span class="text-xs">{{ row.handoverStatusText || '' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="承接人" width="110" prop="receiverName"/>
              <el-table-column label="移交原因" min-width="120" prop="reasonText"/>
              <template #empty>
                <div class="py-6 text-sm text-slate-400">没有超时未提交的草稿</div>
              </template>
            </el-table>

            <div class="mt-3 flex items-center justify-between">
              <p class="text-xs text-slate-500" data-testid="p5-qc-overdue-total">共 {{ overdueTotal }} 份</p>
              <el-pagination
                  v-model:current-page="overdueQuery.pageNum"
                  v-model:page-size="overdueQuery.pageSize"
                  :page-sizes="PAGE_SIZES"
                  :total="overdueTotal"
                  layout="sizes, prev, pager, next"
                  @current-change="loadOverdue"
                  @size-change="() => { overdueQuery.pageNum = 1; loadOverdue() }"/>
            </div>
          </div>
        </div>
      </el-tab-pane>

      <!-- ---------------- 规则清单 ---------------- -->
      <el-tab-pane label="规则清单" name="rules">
        <div v-if="emptyRules.length"
             class="mb-4 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-xs text-amber-800"
             data-testid="p5-qc-empty-alert">
          <div class="flex items-start gap-2">
            <el-icon class="mt-0.5">
              <WarningFilled/>
            </el-icon>
            <div>
              <p class="font-medium">有 {{ emptyRules.length }} 条规则至今一次都没命中过：</p>
              <p class="mt-1 leading-6">
                <span v-for="r in emptyRules" :key="r.ruleCode" class="mr-2 inline-block">{{ r.ruleName }}（{{
                    r.ruleCode
                  }}）</span>
              </p>
              <p class="mt-1 text-amber-700">0 命中是观测值，不等于"这条规则没问题"，也不等于"这条规则一定生效了"。</p>
            </div>
          </div>
        </div>

        <div class="rounded-lg border border-slate-200 bg-white shadow-sm">
          <div v-loading="ruleLoading" class="p-4">
            <el-table :data="ruleList" border data-testid="p5-qc-rules" size="small" data-fill-table :height="tableMaxHeight">
              <el-table-column label="编码" width="70">
                <template #default="{ row }">
                  <span class="text-xs font-medium">{{ row.ruleCode }}</span>
                </template>
              </el-table-column>
              <el-table-column label="规则" min-width="200">
                <template #default="{ row }">
                  <div class="text-xs">{{ row.ruleName }}</div>
                  <div class="text-xs text-slate-400">{{ row.basis }}</div>
                </template>
              </el-table-column>
              <el-table-column label="维度" width="80">
                <template #default="{ row }">
                  <span :style="{ color: dimColor[row.dimension] }" class="text-xs">{{ row.dimensionText }}</span>
                </template>
              </el-table-column>
              <el-table-column label="严重度" width="80">
                <template #default="{ row }">
                  <el-tag :type="severityTag(row.severity)" size="small">{{ row.severityText }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="适用范围" width="180">
                <template #default="{ row }">
                  <span class="text-xs text-slate-500">{{ row.scopeText }}</span>
                </template>
              </el-table-column>
              <el-table-column label="单条扣分" width="80">
                <template #default="{ row }">
                  <span class="text-xs">{{ row.deduct }}</span>
                </template>
              </el-table-column>
              <el-table-column label="命中次数" width="110">
                <template #default="{ row }">
                  <el-tag v-if="row.empty" :data-testid="`p5-qc-rule-empty-${row.ruleCode}`" size="small"
                          type="warning">0 命中
                  </el-tag>
                  <span v-else :data-testid="`p5-qc-rule-hit-${row.ruleCode}`" class="text-xs font-medium text-red-600">{{
                      num(row.hitCount)
                    }}</span>
                </template>
              </el-table-column>
              <el-table-column label="涉及质控单" width="100">
                <template #default="{ row }">
                  <span class="text-xs">{{ num(row.qcCount) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="累计扣分" width="90">
                <template #default="{ row }">
                  <span class="text-xs">{{ num(row.deductTotal) }}</span>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </div>
      </el-tab-pane>

      <!-- ---------------- 指标看板（P3-6） ---------------- -->
      <el-tab-pane label="指标" lazy name="indicator">
        <QcIndicatorView/>
      </el-tab-pane>

      <!-- ---------------- 数据质量（原 605 全院数据质量监测，P2 并入院历质控） ---------------- -->
      <el-tab-pane v-if="hasPermission('qc:dataQuality:list')" label="数据质量" lazy name="dataQuality">
        <DataQualityView/>
      </el-tab-pane>
    </el-tabs>

    <!-- 质控单明细抽屉 -->
    <MedicalRecordQcDetail :id="qcDetailId" v-model="drawerVisible" @saved="onQcHandled"/>

    <!-- ============== AI 内涵质控结果（P3-5） ============== -->
    <el-dialog v-model="aiDialog" title="AI 内涵质控结果" width="820px">
      <div v-if="aiResult">
        <p v-if="aiResult.degraded"
           class="mb-3 rounded border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
          本次未经过大模型（{{ aiResult.degradeReason || '模型不可用' }}），以下只是必填项规则结论，不代表已完成内涵审查。
        </p>
        <div class="mb-3 text-sm">
          <span class="font-medium">{{ aiResult.summary }}</span>
          <span class="ml-2 text-xs text-slate-400">
            问题 {{ aiResult.issueCount }} 项 · 最高严重度 {{ aiResult.maxSeverity }} · 耗时 {{ aiResult.latencyMs }}ms
          </span>
        </div>
        <el-table :data="aiResult.issues || []" max-height="420" size="small">
          <el-table-column label="严重度" width="80">
            <template #default="{ row }">
              <el-tag :type="severityTag(row.severity)" size="small">
                {{ row.severity === 3 ? '否决' : row.severity === 2 ? '重要' : '提示' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="来源" width="80">
            <template #default="{ row }">{{ row.source === 'LLM' ? '模型' : '规则' }}</template>
          </el-table-column>
          <el-table-column label="字段" prop="fieldName" width="120"/>
          <el-table-column label="问题" min-width="240" prop="errorDetail" show-overflow-tooltip/>
          <el-table-column label="整改建议" min-width="240" prop="suggestion" show-overflow-tooltip/>
          <template #empty>
            <div class="py-4 text-sm text-slate-400">AI 未给出问题</div>
          </template>
        </el-table>
        <p v-if="aiResult.qcNo" class="mt-2 text-xs text-slate-500">
          结果已写入质控单 {{ aiResult.qcNo }}，可在「质控单」页签按类型「AI内涵质控」查看。
        </p>
      </div>
      <template #footer>
        <el-button @click="aiDialog = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- ============== 发起三级质控流转弹窗 ============== -->
    <el-dialog v-model="startDialog" data-testid="g18-start-dialog" title="发起三级质控流转" width="780px">
      <div class="flex items-center gap-2">
        <el-radio-group v-model="startQuery.recordSource"
                        @change="() => { startQuery.pageNum = 1; loadStartCandidates() }">
          <el-radio-button value="INPATIENT">住院病历</el-radio-button>
          <el-radio-button value="OUTPATIENT">门诊病历</el-radio-button>
        </el-radio-group>
        <el-input v-model="startQuery.keyword" clearable data-testid="g18-start-keyword" placeholder="病历号 / 患者姓名"
                  style="width: 220px"
                  @keyup.enter="() => { startQuery.pageNum = 1; loadStartCandidates() }"/>
      </div>
      <el-table v-loading="startLoading" :data="startList" class="mt-3" data-testid="g18-start-table"
                highlight-current-row @current-change="(row: any) => (startRow = row)" data-fill-table :height="tableMaxHeight">
        <el-table-column label="病历号" prop="recordNo" width="140"/>
        <el-table-column label="患者" prop="patientName" width="100"/>
        <el-table-column label="科室" min-width="130" prop="deptName"/>
        <el-table-column label="诊断" min-width="160" prop="diagnosis" show-overflow-tooltip/>
      </el-table>
      <el-pagination v-model:current-page="startQuery.pageNum" :page-size="startQuery.pageSize" :total="startTotal"
                     class="mt-2 justify-end" layout="total, prev, pager, next"
                     @current-change="loadStartCandidates"/>
      <p class="mt-2 text-xs text-slate-400">发起后进入科级待审；同一病历同时只允许一条在途流转。</p>
      <template #footer>
        <el-button v-perm="'qc:recordQc:add'" :disabled="!startRow" data-testid="g18-start-confirm" type="primary"
                   @click="submitStart">发起流转
        </el-button>
        <el-button @click="startDialog = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- ============== 三级质控流转详情抽屉（时间线 + 分级操作） ============== -->
    <MedicalRecordQcFlowDetail :id="flowRowId" v-model="flowDrawer" @saved="reloadFlow"/>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref, watch} from 'vue';
import {Refresh, Search, WarningFilled, CircleCheck, View} from '@element-plus/icons-vue';
import {ElMessage} from 'element-plus';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import MedicalRecordQcDetail from './MedicalRecordQcDetail.vue';
import MedicalRecordQcFlowDetail from './MedicalRecordQcFlowDetail.vue';
import DataQualityView from './DataQualityView.vue';
import QcIndicatorView from './QcIndicatorView.vue';
import {hasPermission} from '@/lib/permission';
import {executeEmrQc} from '@/api/ai';
import {dimColor, num, scoreText, severityTag} from '@/lib/quality';
import {
  executeQualityControl,
  executeQualityControlBatch,
  getQcFlowListPage,
  getQcOverdueDraftPage,
  getQcTypeDict,
  getQualityControlList,
  getQualityControlOverview,
  listQcCandidatePage,
  listQcRuleMetric,
  startQcFlow,
} from '@/api/qualityControl';
import {flowGradeText, flowStatusTag, flowStatusText,} from '@/lib/recordQcFlow';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});
// ---------------- 概览 ----------------
const overviewLoading = ref(false);
const overview = ref(null);
// ---------------- 质控单 ----------------
const qcLoading = ref(false);
const qcList = ref([]);
const qcTotal = ref(0);
const qcQuery = reactive({
  recordSource: '',
  qcType: undefined,
  triggerSource: undefined,
  qcStatus: undefined,
  qcResult: undefined,
  keyword: '',
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
// ---------------- 详情抽屉（见 MedicalRecordQcDetail.vue） ----------------
const drawerVisible = ref(false);
const qcDetailId = ref(null);
// ---------------- 待质控病历 ----------------
const candLoading = ref(false);
const candList = ref([]);
const candTotal = ref(0);
const candSelection = ref([]);
const candTableRef = ref();
const candQuery = reactive({
  recordSource: 'INPATIENT',
  recordStatus: undefined,
  recordType: undefined,
  onlyUnQced: false,
  keyword: '',
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
// ---------------- 超时草稿看板 ----------------
const overdueLoading = ref(false);
const overdueList = ref([]);
const overdueTotal = ref(0);
const overdueQuery = reactive({
  handoverStatus: undefined,
  keyword: '',
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const handoverStatusOptions = [
  {value: 0, label: '未移交'},
  {value: 1, label: '待代补'},
];
const qcRunning = ref(false);
const lastResult = ref(null);
// ---------------- 规则清单 ----------------
const ruleLoading = ref(false);
const ruleList = ref([]);
const qcTypeOptions = ref([]);
const activeTab = ref('qc');
const recordStatusOptions = [
  {value: 1, label: '草稿'},
  {value: 2, label: '已提交'},
  {value: 3, label: '已归档'},
  {value: 4, label: '已作废'},
];
const recordTypeOptions = [
  {value: 1, label: '入院记录'},
  {value: 2, label: '首次病程'},
  {value: 3, label: '日常病程'},
  {value: 4, label: '术前小结'},
  {value: 5, label: '手术记录'},
  {value: 6, label: '术后首次病程'},
  {value: 7, label: '出院记录'},
  {value: 8, label: '死亡记录'},
  {value: 9, label: '会诊记录'},
  {value: 10, label: '转科记录'},
  {value: 11, label: '输血记录'},
];
// ---------------- 加载 ----------------
const loadOverview = async () => {
  overviewLoading.value = true;
  try {
    const res = await getQualityControlOverview();
    overview.value = res.data;
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  } finally {
    overviewLoading.value = false;
  }
};
const loadQcList = async () => {
  qcLoading.value = true;
  try {
    const params = {pageNum: qcQuery.pageNum, pageSize: qcQuery.pageSize};
    if (qcQuery.recordSource)
      params.recordSource = qcQuery.recordSource;
    if (qcQuery.qcType !== undefined && qcQuery.qcType !== null)
      params.qcType = qcQuery.qcType;
    if (qcQuery.triggerSource !== undefined && qcQuery.triggerSource !== null)
      params.triggerSource = qcQuery.triggerSource;
    if (qcQuery.qcStatus !== undefined && qcQuery.qcStatus !== null)
      params.qcStatus = qcQuery.qcStatus;
    if (qcQuery.qcResult !== undefined && qcQuery.qcResult !== null)
      params.qcResult = qcQuery.qcResult;
    if (qcQuery.keyword)
      params.keyword = qcQuery.keyword.trim();
    const res = await getQualityControlList(params);
    qcList.value = res.data?.records || [];
    qcTotal.value = Number(res.data?.total ?? 0);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  } finally {
    qcLoading.value = false;
  }
};
const loadCandidates = async () => {
  candLoading.value = true;
  try {
    const params = {
      recordSource: candQuery.recordSource,
      pageNum: candQuery.pageNum,
      pageSize: candQuery.pageSize,
    };
    if (candQuery.recordStatus)
      params.recordStatus = candQuery.recordStatus;
    if (candQuery.recordType && candQuery.recordSource === 'INPATIENT')
      params.recordType = candQuery.recordType;
    if (candQuery.onlyUnQced)
      params.onlyUnQced = true;
    if (candQuery.keyword)
      params.keyword = candQuery.keyword.trim();
    const res = await listQcCandidatePage(params);
    candList.value = res.data?.records || [];
    candTotal.value = Number(res.data?.total ?? 0);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  } finally {
    candLoading.value = false;
  }
};
const loadOverdue = async () => {
  overdueLoading.value = true;
  try {
    const params = {
      pageNum: overdueQuery.pageNum,
      pageSize: overdueQuery.pageSize,
    };
    if (overdueQuery.handoverStatus !== undefined && overdueQuery.handoverStatus !== null)
      params.handoverStatus = overdueQuery.handoverStatus;
    if (overdueQuery.keyword)
      params.keyword = overdueQuery.keyword.trim();
    const res = await getQcOverdueDraftPage(params);
    overdueList.value = res.data?.records || [];
    overdueTotal.value = Number(res.data?.total ?? 0);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  } finally {
    overdueLoading.value = false;
  }
};
const overdueGenderText = (g) => (g === 1 ? '男' : g === 2 ? '女' : '');
watch(activeTab, (v) => {
  if (v === 'overdue')
    loadOverdue();
});
const loadRules = async () => {
  ruleLoading.value = true;
  try {
    const res = await listQcRuleMetric();
    ruleList.value = res.data || [];
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  } finally {
    ruleLoading.value = false;
  }
};
const loadDicts = async () => {
  try {
    const res = await getQcTypeDict();
    qcTypeOptions.value = res.data || [];
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  }
};
const refreshAll = async () => {
  await Promise.all([loadOverview(), loadQcList(), loadCandidates(), loadRules()]);
};
// ---------------- 质控单操作 ----------------
const openDetail = (row) => {
  qcDetailId.value = row.id;
  drawerVisible.value = true;
};
// 明细抽屉里处理完成/忽略后：列表与概览一起刷新
const onQcHandled = async () => {
  await Promise.all([loadQcList(), loadOverview()]);
};
// ---------------- AI 内涵质控（P3-5） ----------------
const aiDialog = ref(false);
const aiLoading = ref(false);
const aiResult = ref(null);

// AI 只吃病历主键，由服务端回读原文；落库后列表按 qcType=4 另起一张质控单，不覆盖规则质控结果
async function runAiQc(row) {
  if (!row?.recordId) {
    ElMessage.warning('该质控单没有关联病历ID，无法执行 AI 复核');
    return;
  }
  aiLoading.value = true;
  aiResult.value = null;
  try {
    const res = await executeEmrQc({recordId: row.recordId, saveResult: true});
    aiResult.value = res.data || null;
    aiDialog.value = true;
    await Promise.all([loadQcList(), loadOverview()]);
  } finally {
    aiLoading.value = false;
  }
}

// ---------------- 执行质控 ----------------
const runQc = async (row) => {
  qcRunning.value = true;
  try {
    const res = await executeQualityControl({
      recordSource: candQuery.recordSource,
      recordId: row.recordId,
      qcType: 0,
    });
    lastResult.value = res.data;
    ElMessage.success(`${row.recordNo}：${res.data?.score ?? ''} 分 / ${res.data?.gradeText ?? ''}级 / ${res.data?.qcResultText ?? ''}`);
    await Promise.all([loadQcList(), loadCandidates(), loadOverview(), loadRules()]);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  } finally {
    qcRunning.value = false;
  }
};
const runBatch = async () => {
  if (!candSelection.value.length) {
    ElMessage.warning('请先勾选要质控的病历');
    return;
  }
  qcRunning.value = true;
  try {
    const res = await executeQualityControlBatch({
      recordSource: candQuery.recordSource,
      recordIds: candSelection.value.map((row) => row.recordId),
      qcType: 0,
    });
    const results = res.data || [];
    // 出参是 VO：结论看 qcResult（1 通过 / 0 不通过），不是引擎内部的 pass
    const failed = results.filter((r) => Number(r.qcResult) === 0).length;
    lastResult.value = results[0] || null;
    ElMessage.success(`已质控 ${results.length} 份，其中 ${failed} 份不通过`);
    candTableRef.value?.clearSelection?.();
    await Promise.all([loadQcList(), loadCandidates(), loadOverview(), loadRules()]);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  } finally {
    qcRunning.value = false;
  }
};
const onSelectionChange = (rows) => {
  candSelection.value = rows;
};
const switchSource = (source) => {
  candQuery.recordSource = source;
  candQuery.pageNum = 1;
  candQuery.recordStatus = undefined;
  candQuery.recordType = undefined;
  candSelection.value = [];
  candTableRef.value?.clearSelection?.();
  loadCandidates();
};
// ---------------- 展示辅助 ----------------
const rateText = (v) => (v === null || v === undefined ? '无样本' : `${Number(v).toFixed(1)}%`);
const gradeTag = (g) => (g === '甲' ? 'success' : g === '乙' ? 'warning' : g === '丙' ? 'danger' : 'info');
const dimensions = computed(() => overview.value?.dimensionIssues || []);
const emptyRules = computed(() => ruleList.value.filter((r) => r.empty));
// ---------------- 三级质控流转（G18） ----------------
// 状态机在后端收口；本页按 flow.flowStatus / currentLevel 只做按钮显隐，
// 不在前端判断「谁有权限」，操作人由服务端记录。
const flowLoading = ref(false);
const flowList = ref([]);
const flowTotal = ref(0);
const flowQuery = reactive({
  flowStatus: undefined,
  currentLevel: undefined,
  keyword: '',
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const loadFlowList = async () => {
  flowLoading.value = true;
  try {
    const params = {pageNum: flowQuery.pageNum, pageSize: flowQuery.pageSize};
    if (flowQuery.flowStatus !== undefined && flowQuery.flowStatus !== null)
      params.flowStatus = flowQuery.flowStatus;
    if (flowQuery.currentLevel !== undefined && flowQuery.currentLevel !== null)
      params.currentLevel = flowQuery.currentLevel;
    if (flowQuery.keyword)
      params.keyword = flowQuery.keyword.trim();
    const res = await getQcFlowListPage(params);
    flowList.value = res.data?.records || [];
    flowTotal.value = Number(res.data?.total ?? 0);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  } finally {
    flowLoading.value = false;
  }
};
// 发起弹窗：从候选病历选一份（复用候选接口，含门诊/住院来源切换）
const startDialog = ref(false);
const startQuery = reactive({recordSource: 'INPATIENT', keyword: '', pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const startList = ref([]);
const startTotal = ref(0);
const startLoading = ref(false);
const startRow = ref(null);
const loadStartCandidates = async () => {
  startLoading.value = true;
  try {
    const params = {
      recordSource: startQuery.recordSource,
      pageNum: startQuery.pageNum,
      pageSize: startQuery.pageSize,
    };
    if (startQuery.keyword)
      params.keyword = startQuery.keyword.trim();
    const res = await listQcCandidatePage(params);
    startList.value = res.data?.records || [];
    startTotal.value = Number(res.data?.total ?? 0);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  } finally {
    startLoading.value = false;
  }
};
const openStartDialog = () => {
  startRow.value = null;
  startDialog.value = true;
  loadStartCandidates();
};
const submitStart = async () => {
  if (!startRow.value) {
    ElMessage.warning('请先选择一份病历');
    return;
  }
  try {
    // recordSource 必带：住院文书与门诊病历是两张表两套 id，后端按来源分表取病案
  await startQcFlow({recordId: startRow.value.recordId, recordSource: startRow.value.recordSource});
    ElMessage.success('已发起，进入科级待审');
    startDialog.value = false;
    await loadFlowList();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  }
};
// 详情抽屉（含时间线 + 分级操作，见 MedicalRecordQcFlowDetail.vue）
const flowDrawer = ref(false);
const flowRowId = ref(null);
const openFlowDrawer = (row) => {
  flowRowId.value = row.id;
  flowDrawer.value = true;
};
// 抽屉内操作成功后的原行为：关抽屉 → 刷列表 → 若该单仍在列表则带新数据重开
const reloadFlow = async () => {
  const id = flowRowId.value;
  flowDrawer.value = false;
  await loadFlowList();
  if (id) {
    const fresh = flowList.value.find((f) => Number(f.id) === Number(id));
    if (fresh)
      openFlowDrawer(fresh);
  }
};
onMounted(async () => {
  await loadDicts();
  await refreshAll();
  await loadFlowList();
});
</script>
