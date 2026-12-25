<template>
  <div class="survey-page">
    <!-- 看板：主 KPI（发放→回收→评分）+ 次 KPI（各环节存量） -->
    <el-card v-loading="statLoading" class="kpi-card" shadow="never">
      <div class="kpi-main">
        <div v-for="k in kpiMain" :key="k.key" class="kpi">
          <div class="kpi-label">{{ k.label }}</div>
          <div class="kpi-value">
            <span :class="['kpi-num', k.tone ? 'tone-' + k.tone : '']">{{ k.value }}</span>
            <span class="kpi-unit">{{ k.unit }}</span>
          </div>
          <div v-if="k.bar !== null" class="kpi-bar">
            <i :class="['kpi-bar-fill', k.tone ? 'tone-' + k.tone : '']"
               :style="{width: clampPct(k.bar) + '%'}"/>
          </div>
          <div v-else class="kpi-bar is-empty"></div>
          <div class="kpi-sub">{{ k.sub }}</div>
        </div>
      </div>
      <div class="kpi-sub-row">
        <div v-for="k in kpiSub" :key="k.key" class="kpi-s">
          <span class="kpi-s-label">{{ k.label }}</span>
          <span :class="['kpi-s-value', k.isRisk && Number(k.value) > 0 ? 'tone-danger' : '']">{{ k.value }}</span>
        </div>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-tabs v-model="activeTab">
        <!-- ============ 看板明细 ============ -->
        <el-tab-pane label="满意度看板" name="board">
          <div class="query-grid-wrap">
            <el-form class="query-grid" label-width="70px">
              <el-form-item label="问卷">
                <el-select v-model="statQuery.templateId" :fit-input-width="false" clearable filterable
                           placeholder="全部问卷">
                  <el-option v-for="t in tpRows" :key="t.id" :label="t.templateName" :value="t.id"/>
                </el-select>
              </el-form-item>
              <el-form-item label="场景">
                <el-select v-model="statQuery.scene" :fit-input-width="false" clearable placeholder="全部场景">
                  <el-option v-for="d in dicts.scene" :key="d.dictValue" :label="d.dictLabel"
                             :value="Number(d.dictValue)"/>
                </el-select>
              </el-form-item>
              <el-form-item class="is-daterange" label="发放日期">
                <el-date-picker v-model="statQuery.dateRange" end-placeholder="结束" range-separator="至"
                                start-placeholder="开始" type="daterange" value-format="YYYY-MM-DD"/>
              </el-form-item>
            </el-form>
            <div class="query-grid-ops">
              <el-button :icon="Search" type="primary" @click="loadStat">查询</el-button>
              <el-button :icon="Refresh"
                         @click="statQuery.templateId = null; statQuery.scene = null; statQuery.dateRange = null; loadStat()">
                重置
              </el-button>
            </div>
          </div>

          <div class="board">
            <div class="board-col">
              <section class="panel">
                <header class="panel-head">
                  <span class="panel-title">维度得分（5 分制）</span>
                  <span class="panel-hint">差值对比全院均分 {{ stat?.avgScore ?? '—' }}，最弱在上</span>
                </header>
                <el-table v-loading="statLoading" :data="stat?.byDimension || []" size="small">
                  <el-table-column label="评价维度" prop="name" width="110"/>
                  <el-table-column label="均分" min-width="220">
                    <template #default="{ row }">
                      <div class="score-cell">
                        <div class="score-track">
                          <i :class="['score-fill', dimTone(row.avgScore)]"
                             :style="{width: clampPct(Number(row.avgScore) * 20) + '%'}"/>
                        </div>
                        <span class="score-num">{{ row.avgScore }}</span>
                        <span :class="['score-delta', deltaOf(row.avgScore) >= 0 ? 'up' : 'down']">
                          {{ deltaText(row.avgScore) }}
                        </span>
                      </div>
                    </template>
                  </el-table-column>
                  <el-table-column align="right" label="作答数" prop="count" width="76"/>
                </el-table>
              </section>

              <section class="panel">
                <header class="panel-head">
                  <span class="panel-title">回收渠道</span>
                  <span class="panel-hint">发放数 / 回收率</span>
                </header>
                <div v-if="(stat?.byChannel || []).length" class="chan-list">
                  <div v-for="c in stat.byChannel" :key="c.key" class="chan-row">
                    <span class="chan-name">{{ c.name }}</span>
                    <span class="chan-count">{{ c.count }} 份</span>
                    <div class="chan-track">
                      <i :style="{width: clampPct(c.rate) + '%'}"/>
                    </div>
                    <span class="chan-rate">{{ c.rate ?? '—' }}%</span>
                  </div>
                </div>
                <div v-else class="panel-empty">暂无渠道数据</div>
              </section>
            </div>

            <section class="panel">
              <header class="panel-head">
                <span class="panel-title">科室短板 TOP10</span>
                <span class="panel-hint">百分制，由低到高</span>
              </header>
              <el-table v-loading="statLoading" :data="stat?.byDeptBottom || []" size="small">
                <el-table-column label="科室" min-width="120" prop="name"/>
                <el-table-column label="百分制" min-width="190">
                  <template #default="{ row }">
                    <div class="score-cell">
                      <div class="score-track">
                        <i :class="['score-fill', scoreTone(row.avgScore)]"
                           :style="{width: clampPct(row.avgScore) + '%'}"/>
                      </div>
                      <span class="score-num">{{ row.avgScore }}</span>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column align="right" label="答卷数" prop="count" width="76"/>
              </el-table>
            </section>
          </div>

          <section class="panel mt-4">
            <header class="panel-head">
              <span class="panel-title">按日发放</span>
              <span class="panel-hint">近 30 天，柱高为发放数，柱下为回收率</span>
            </header>
            <div v-if="(stat?.byDay || []).length" class="day-chart">
              <div v-for="d in stat.byDay" :key="d.name" class="day-col"
                   :title="`${d.name}　发放 ${d.count} 份　回收率 ${d.rate ?? 0}%`">
                <div class="day-bar-wrap">
                  <i :class="['day-bar', dayBarTone(d.rate)]" :style="{height: dayBarH(d.count) + '%'}"/>
                </div>
                <span class="day-count">{{ d.rate ?? 0 }}<em>%</em></span>
                <span class="day-date">{{ String(d.name).slice(5) }}</span>
              </div>
            </div>
            <div v-else class="panel-empty">所选区间没有发放记录</div>
          </section>
        </el-tab-pane>

        <!-- ============ 发放与回收 ============ -->
        <el-tab-pane label="发放与回收" name="dispatch">
          <div class="query-grid-wrap">
            <el-form class="query-grid" label-width="70px">
              <el-form-item label="关键词">
                <el-input v-model="dpQuery.keyword" clearable placeholder="单号 / 患者姓名 / 患者编号"
                          @keyup.enter="dpQuery.pageNum = 1; loadDispatch()"/>
              </el-form-item>
              <el-form-item label="回收状态">
                <el-select v-model="dpQuery.dispatchStatus" :fit-input-width="false" clearable placeholder="全部状态">
                  <el-option v-for="d in dicts.dispatchStatus" :key="d.dictValue" :label="d.dictLabel"
                             :value="Number(d.dictValue)"/>
                </el-select>
              </el-form-item>
              <el-form-item label="渠道">
                <el-select v-model="dpQuery.channel" :fit-input-width="false" clearable placeholder="全部渠道">
                  <el-option v-for="d in dicts.channel" :key="d.dictValue" :label="d.dictLabel"
                             :value="Number(d.dictValue)"/>
                </el-select>
              </el-form-item>
              <el-form-item class="is-daterange" label="发放日期">
                <el-date-picker v-model="dpQuery.dateRange" end-placeholder="结束" range-separator="至"
                                start-placeholder="开始" type="daterange" value-format="YYYY-MM-DD"/>
              </el-form-item>
              <el-form-item>
                <el-checkbox v-model="dpQuery.overdueOnly" @change="dpQuery.pageNum = 1; loadDispatch()">仅已过期未回收
                </el-checkbox>
              </el-form-item>
            </el-form>
            <div class="query-grid-ops">
              <el-button :icon="Search" type="primary" @click="dpQuery.pageNum = 1; loadDispatch()">查询</el-button>
              <el-button :icon="Refresh" @click="resetDispatch">重置</el-button>
            </div>
          </div>
          <el-table v-loading="dpLoading" :data="dpRows" border data-testid="survey-dispatch-table" size="small"
                    stripe data-fill-table :height="tableMaxHeight" style="width: 100%">
            <el-table-column label="发放单号" prop="dispatchNo" width="160"/>
            <el-table-column label="问卷" min-width="170" prop="templateName" show-overflow-tooltip/>
            <el-table-column label="患者" min-width="140" prop="patientName">
              <template #default="{ row }">
                <div>{{ row.patientName }}</div>
                <div class="text-gray-400 text-xs">{{ row.patientNo }}</div>
              </template>
            </el-table-column>
            <el-table-column label="联系电话" prop="phoneMasked" width="115">
              <template #default="{ row }">{{ row.phoneMasked || '' }}</template>
            </el-table-column>
            <el-table-column label="科室" min-width="100" prop="deptName" show-overflow-tooltip>
              <template #default="{ row }">{{ row.deptName || '' }}</template>
            </el-table-column>
            <el-table-column label="来源" width="85">
              <template #default="{ row }">{{ sourceText(row.sourceType) }}</template>
            </el-table-column>
            <el-table-column label="渠道" width="85">
              <template #default="{ row }">{{ channelText(row.channel) }}</template>
            </el-table-column>
            <el-table-column label="回收状态" width="110">
              <template #default="{ row }">
                <el-tag :type="dispatchTag(row.dispatchStatus)" size="small">{{
                    dispatchStatusText(row.dispatchStatus)
                  }}
                </el-tag>
                <el-tag v-if="row.overdue" class="ml-1" size="small" type="danger">逾期</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="截止时间" width="145">
              <template #default="{ row }">{{ fmtTime(row.expireTime) }}</template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="260">
              <template #default="{ row }">
                <OpCell :actions="opActions(row)"/>
              </template>
            </el-table-column>
          </el-table>
          <div class="pager">
            <el-pagination v-model:current-page="dpQuery.pageNum" v-model:page-size="dpQuery.pageSize"
                           :page-sizes="PAGE_SIZES" :total="dpTotal"
                           layout="total, sizes, prev, pager, next, jumper"
                           @size-change="dpQuery.pageNum = 1; loadDispatch()" @current-change="loadDispatch"/>
          </div>
        </el-tab-pane>

        <!-- ============ 答卷台账 ============ -->
        <el-tab-pane label="答卷台账" name="answer">
          <div class="query-grid-wrap">
            <el-form class="query-grid" label-width="70px">
              <el-form-item label="关键词">
                <el-input v-model="anQuery.keyword" clearable placeholder="答卷号 / 患者"
                          @keyup.enter="anQuery.pageNum = 1; loadAnswer()"/>
              </el-form-item>
              <el-form-item label="问卷">
                <el-select v-model="anQuery.templateId" :fit-input-width="false" clearable filterable
                           placeholder="全部问卷">
                  <el-option v-for="t in tpRows" :key="t.id" :label="t.templateName" :value="t.id"/>
                </el-select>
              </el-form-item>
              <el-form-item label="状态">
                <el-select v-model="anQuery.answerStatus" :fit-input-width="false" clearable placeholder="全部状态">
                  <el-option v-for="d in dicts.answerStatus" :key="d.dictValue" :label="d.dictLabel"
                             :value="Number(d.dictValue)"/>
                </el-select>
              </el-form-item>
              <el-form-item class="is-daterange" label="填报日期">
                <el-date-picker v-model="anQuery.dateRange" end-placeholder="结束" range-separator="至"
                                start-placeholder="开始" type="daterange" value-format="YYYY-MM-DD"/>
              </el-form-item>
              <el-form-item>
                <el-checkbox v-model="anQuery.lowScoreOnly" @change="anQuery.pageNum = 1; loadAnswer()">仅低分
                </el-checkbox>
              </el-form-item>
            </el-form>
            <div class="query-grid-ops">
              <el-button :icon="Search" type="primary" @click="anQuery.pageNum = 1; loadAnswer()">查询</el-button>
              <el-button :icon="Refresh" @click="resetAnswer">重置</el-button>
            </div>
          </div>
          <el-table v-loading="anLoading" :data="anRows" border data-testid="survey-answer-table" size="small"
                    stripe data-fill-table :height="tableMaxHeight" style="width: 100%">
            <el-table-column label="答卷号" prop="answerNo" width="160"/>
            <el-table-column label="问卷" min-width="160" prop="templateName" show-overflow-tooltip/>
            <el-table-column label="患者" prop="patientName" width="100"/>
            <el-table-column label="科室" min-width="110" prop="deptName" show-overflow-tooltip>
              <template #default="{ row }">{{ row.deptName || '' }}</template>
            </el-table-column>
            <el-table-column align="right" label="均分" width="70">
              <template #default="{ row }">{{ row.avgScore ?? '' }}</template>
            </el-table-column>
            <el-table-column align="right" label="百分制" width="80">
              <template #default="{ row }">
                <el-tag :type="scoreTag(row.score100)" size="small">{{ row.score100 ?? '' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column align="right" label="NPS" width="65">
              <template #default="{ row }">{{ row.nps ?? '' }}</template>
            </el-table-column>
            <el-table-column label="填报方式" width="100">
              <template #default="{ row }">{{ fillSourceText(row.fillSource) }}</template>
            </el-table-column>
            <el-table-column label="填报时间" width="140">
              <template #default="{ row }">{{ fmtTime(row.fillTime) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="130">
              <template #default="{ row }">
                <el-tag :type="Number(row.answerStatus) === 1 ? 'success' : 'info'" size="small">
                  {{ answerStatusText(row.answerStatus) }}
                </el-tag>
                <el-tag v-if="row.disputeCaseId" class="ml-1" size="small" type="danger">已转投诉</el-tag>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="140">
              <template #default="{ row }">
                <el-button :icon="View" link type="primary" @click.stop="openAnswer(row)">详情</el-button>
                <el-button :icon="CircleClose" v-if="row.canVoid" v-perm="'qc:survey:edit'" link type="danger"
                           @click.stop="openVoid(row)">作废
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="pager">
            <el-pagination v-model:current-page="anQuery.pageNum" v-model:page-size="anQuery.pageSize"
                           :page-sizes="PAGE_SIZES" :total="anTotal"
                           layout="total, sizes, prev, pager, next, jumper"
                           @size-change="anQuery.pageNum = 1; loadAnswer()" @current-change="loadAnswer"/>
          </div>
        </el-tab-pane>

        <!-- ============ 问卷模板 ============ -->
        <el-tab-pane label="问卷模板" name="template">
          <div class="query-grid-wrap">
            <el-form class="query-grid" label-width="70px">
              <el-form-item label="关键词">
                <el-input v-model="tpQuery.keyword" clearable placeholder="名称 / 编号"
                          @keyup.enter="tpQuery.pageNum = 1; loadTemplate()"/>
              </el-form-item>
              <el-form-item label="场景">
                <el-select v-model="tpQuery.scene" :fit-input-width="false" clearable placeholder="全部场景">
                  <el-option v-for="d in dicts.scene" :key="d.dictValue" :label="d.dictLabel"
                             :value="Number(d.dictValue)"/>
                </el-select>
              </el-form-item>
              <el-form-item label="状态">
                <el-select v-model="tpQuery.status" :fit-input-width="false" clearable placeholder="全部状态">
                  <el-option v-for="d in dicts.tplStatus" :key="d.dictValue" :label="d.dictLabel"
                             :value="Number(d.dictValue)"/>
                </el-select>
              </el-form-item>
            </el-form>
            <div class="query-grid-ops">
              <el-button :icon="Search" type="primary" @click="tpQuery.pageNum = 1; loadTemplate()">查询</el-button>
              <el-button :icon="Refresh" @click="resetTemplate">重置</el-button>
              <el-button v-perm="'qc:survey:add'" :icon="Plus" type="primary" @click="openTemplateCreate">新建问卷
              </el-button>
            </div>
          </div>
          <el-table v-loading="tpLoading" :data="tpRows" border data-testid="survey-template-table" size="small" stripe data-fill-table :height="tableMaxHeight" style="width: 100%">
            <el-table-column label="问卷编号" min-width="190" prop="templateNo" show-overflow-tooltip/>
            <el-table-column label="问卷名称" min-width="200" prop="templateName" show-overflow-tooltip/>
            <el-table-column label="场景" width="110">
              <template #default="{ row }">{{ sceneText(row.scene) }}</template>
            </el-table-column>
            <el-table-column align="right" label="题目数" prop="itemCount" width="90">
              <template #default="{ row }">{{ row.itemCount ?? (row.items || []).length }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="Number(row.status) === 1 ? 'success' : 'info'" size="small">{{
                    tplStatusText(row.status)
                  }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="创建时间" width="150">
              <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="200">
              <template #default="{ row }">
                <el-button :icon="Edit" v-perm="'qc:survey:add'" link type="primary" @click="openTemplateEdit(row)">
                  编辑
                </el-button>
                <el-button :icon="Number(row.status) === 1 ? CircleClose : CircleCheck" v-perm="'qc:survey:add'" :type="Number(row.status) === 1 ? 'info' : 'success'" link
                           @click="toggleTemplateStatus(row)">{{ Number(row.status) === 1 ? '停用' : '启用' }}
                </el-button>
                <el-button :icon="Delete" v-perm="'qc:survey:add'" link type="danger" @click="removeTemplate(row)">删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="pager">
            <el-pagination v-model:current-page="tpQuery.pageNum" v-model:page-size="tpQuery.pageSize"
                           :page-sizes="PAGE_SIZES" :total="tpTotal"
                           layout="total, sizes, prev, pager, next, jumper"
                           @size-change="tpQuery.pageNum = 1; loadTemplate()" @current-change="loadTemplate"/>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 发放单详情（行里已含全部展示字段，明文手机号不回后端取） -->
    <SurveyDispatchDetail v-model="dpDetailVisible" :dicts="dicts" :row="dpRow"/>

    <!-- 满意度答卷录入（发放单 + 题目由组件自取） -->
    <SurveyFillEdit v-model="fillVisible" :dicts="dicts" :row="fillRow"
                    @saved="loadDispatch(); loadAnswer(); loadStat()"/>

    <!-- 答卷详情（含逐题快照，组件按 id 自取） -->
    <SurveyAnswerDetail v-model="anDetailVisible" :dicts="dicts" :id="anDetailId"/>

    <!-- 作废答卷 -->
    <el-dialog v-model="voidVisible" title="作废答卷" width="460px">
      <el-input v-model="voidReason" :rows="3" placeholder="作废原因（必填：误录/患者中途挂断/重复提交等）"
                type="textarea"/>
      <div class="text-xs text-gray-400 mt-2">
        已转出投诉的答卷不允许重填，作废前请先在投诉台账结案。
      </div>
      <template #footer>
        <el-button :loading="voidBusy" type="danger" @click="submitVoid">确认作废</el-button>
        <el-button @click="voidVisible = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 问卷模板编辑（新建/编辑同一份表单，题目由组件自取） -->
    <SurveyTemplateEdit v-model="tpEditVisible" :dicts="dicts" :row="tpRow"
                        @saved="loadTemplate(); loadStat()"/>
  </div>
</template>

<script setup>
/**
 * 满意度评价（sql/164，菜单 616）
 *
 * 链路：问卷模板（问什么）→ 发放台账（该收谁、走哪个渠道、收回来没有）
 *      → 答卷 + 逐题答案（收回来的事实）→ 看板（服务端聚合）。
 *
 * 五条口径，改页面前先读完：
 * 1. **回收率的分母是发放行，不是答卷行**。没收回来的必须是一行可见的数据
 *    （待推送 / 待回收 / 已过期 / 已拒答），而不是"库里没有这条" —— 否则回收率永远好看。
 * 2. **看板数字全部来自 `/survey/stat`**，前端不数当前页、不自造任何统计。
 * 3. **按钮可用性一律读后端 can* 字段**（canFill / canPush / canRefuse / canVoid），
 *    不按 dispatch_status 码值 switch。
 * 4. 手机号列表只有 `phoneMasked`；明文只从 `dispatch/getById` 出（要 `qc:survey:edit`），
 *    且只用于代填弹框顶部给随访员照着拨号，**不写回任何表单再提交**。
 * 5. 低分（百分制 < 60 或任一维度均分 ≤ 2）由后端在同一事务里自动登记投诉单，
 *    前端不判阈值、也不许"顺手"提示可以转投诉 —— 判两遍就会有两套口径。
 *
 * 日期入参一律 `YYYY-MM-DD`（后端按日边界补 23:59:59），不传 ISO T 分隔。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage} from 'element-plus';
import {Plus, Refresh, Search, Delete, CircleClose, CircleCheck, Edit, View, CloseBold, Bell, EditPen} from '@element-plus/icons-vue'
import {
  deleteTemplate,
  getSurveyStat,
  getTemplateDetail,
  listAnswerPage,
  listDispatchPage,
  listTemplatePage,
  markDispatch,
  templateUpsert,
  voidAnswer,
} from '@/api/survey';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {hasPerm} from '@/lib/perm';
import SurveyAnswerDetail from './SurveyAnswerDetail.vue';
import SurveyDispatchDetail from './SurveyDispatchDetail.vue';
import SurveyFillEdit from './SurveyFillEdit.vue';
import SurveyTemplateEdit from './SurveyTemplateEdit.vue';
import OpCell from '@/components/his/OpCell.vue';

import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const activeTab = ref('board');
const fmtTime = (v) => (v ? String(v).slice(0, 16).replace('T', ' ') : '');
// ---------------- 字典（一次最多 5 个 type，超了整批返回空且不报错 → 分两批） ----------------
const dicts = reactive({
  scene: [], dimension: [], questionType: [], source: [], channel: [],
  dispatchStatus: [], answerStatus: [], fillSource: [], tplStatus: [],
});
const sceneText = (v) => dictLabelText(dicts.scene, v);
const sourceText = (v) => dictLabelText(dicts.source, v);
const channelText = (v) => dictLabelText(dicts.channel, v);
const dispatchStatusText = (v) => dictLabelText(dicts.dispatchStatus, v);
const answerStatusText = (v) => dictLabelText(dicts.answerStatus, v);
const fillSourceText = (v) => dictLabelText(dicts.fillSource, v);
const tplStatusText = (v) => dictLabelText(dicts.tplStatus, v);
const loadDicts = async () => {
  try {
    const a = await getDictDataMapList([
      DICT_TYPE.SURVEY_SCENE, DICT_TYPE.SURVEY_DIMENSION, DICT_TYPE.SURVEY_QUESTION_TYPE,
      DICT_TYPE.SURVEY_SOURCE, DICT_TYPE.SURVEY_CHANNEL,
    ].join(','));
    const b = await getDictDataMapList([
      DICT_TYPE.SURVEY_DISPATCH_STATUS, DICT_TYPE.SURVEY_ANSWER_STATUS,
      DICT_TYPE.SURVEY_FILL_SOURCE, DICT_TYPE.SURVEY_TPL_STATUS,
    ].join(','));
    dicts.scene = a?.data?.[DICT_TYPE.SURVEY_SCENE] || [];
    dicts.dimension = a?.data?.[DICT_TYPE.SURVEY_DIMENSION] || [];
    dicts.questionType = a?.data?.[DICT_TYPE.SURVEY_QUESTION_TYPE] || [];
    dicts.source = a?.data?.[DICT_TYPE.SURVEY_SOURCE] || [];
    dicts.channel = a?.data?.[DICT_TYPE.SURVEY_CHANNEL] || [];
    dicts.dispatchStatus = b?.data?.[DICT_TYPE.SURVEY_DISPATCH_STATUS] || [];
    dicts.answerStatus = b?.data?.[DICT_TYPE.SURVEY_ANSWER_STATUS] || [];
    dicts.fillSource = b?.data?.[DICT_TYPE.SURVEY_FILL_SOURCE] || [];
    dicts.tplStatus = b?.data?.[DICT_TYPE.SURVEY_TPL_STATUS] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};
const dispatchTag = (v) => ({1: 'info', 2: 'warning', 3: 'success', 4: 'danger', 5: 'info'}[Number(v)] || 'info');
const scoreTag = (v) => {
  const n = Number(v);
  if (Number.isNaN(n))
    return 'info';
  if (n >= 90)
    return 'success';
  if (n >= 60)
    return 'warning';
  return 'danger';
};
// ---------------- 看板 ----------------
const stat = ref(null);
const statLoading = ref(false);
const statQuery = reactive({
  templateId: null,
  scene: null,
  dateRange: null,
});
const loadStat = async () => {
  statLoading.value = true;
  try {
    const res = await getSurveyStat({
      templateId: statQuery.templateId ?? undefined,
      scene: statQuery.scene ?? undefined,
      dateFrom: statQuery.dateRange?.[0] ?? undefined,
      dateTo: statQuery.dateRange?.[1] ?? undefined,
    });
    if (res.code === 200)
      stat.value = res.data;
    
  } catch (e) {
    console.error(e);
    
  } finally {
    statLoading.value = false;
  }
};
/** 维度短板条：宽度按该维度得分占满量程比例，只是视觉，数字仍以文本为准 */
const clampPct = (v) => Math.max(0, Math.min(100, Number(v) || 0));
const rateTone = (v) => {
  const n = Number(v) || 0;
  return n >= 85 ? 'ok' : n >= 70 ? 'primary' : 'warn';
};
const satTone = (v) => {
  const n = Number(v) || 0;
  return n >= 90 ? 'ok' : n >= 80 ? 'primary' : 'warn';
};
const npsTone = (v) => {
  const n = Number(v) || 0;
  return n >= 50 ? 'ok' : n >= 0 ? 'primary' : 'danger';
};
/** 维度条按 5 分制取色：低于 3 分（不及格线 60 分）标红，3~4 分标橙 */
const dimTone = (v) => {
  const n = Number(v) || 0;
  return n < 3 ? 'is-danger' : n < 4 ? 'is-warn' : 'is-ok';
};
/** 百分制条：60 以下红，60~80 橙，80 以上主色 */
const scoreTone = (v) => {
  const n = Number(v) || 0;
  return n < 60 ? 'is-danger' : n < 80 ? 'is-warn' : 'is-ok';
};
const deltaOf = (v) => +(Number(v) - Number(stat.value?.avgScore ?? 0)).toFixed(2);
const deltaText = (v) => {
  const d = deltaOf(v);
  if (!Number.isFinite(d) || d === 0)
    return '持平';
  return (d > 0 ? '+' : '') + d.toFixed(2);
};
/** 主 KPI：发放 → 回收 → 评分，五项横向铺开，各带副文案说明构成 */
const kpiMain = computed(() => {
  const s = stat.value || {};
  return [
    {key: 'total', label: '发放总数', value: s.dispatchTotal ?? 0, unit: '份', bar: null, tone: '', sub: `待推送 ${s.pendingPushCount ?? 0} 份`},
    {
      key: 'rate', label: '回收率', value: s.recycleRate ?? 0, unit: '%', bar: s.recycleRate, tone: rateTone(s.recycleRate),
      sub: `已回收 ${s.recycledCount ?? 0} 份 · 待回收 ${s.waitingCount ?? 0} 份`
    },
    {
      key: 'avg', label: '平均百分制', value: s.avgScore100 ?? 0, unit: '分', bar: null, tone: '',
      sub: `有效答卷 ${s.answerTotal ?? 0} 份 · 作废 ${s.voidCount ?? 0} 份`
    },
    {
      key: 'sat', label: '满意率', value: s.satisfiedRate ?? 0, unit: '%', bar: s.satisfiedRate, tone: satTone(s.satisfiedRate),
      sub: `5 分制均分 ${s.avgScore ?? 0}`
    },
    {
      key: 'nps', label: 'NPS 净推荐值', value: s.nps ?? 0, unit: '', bar: (Number(s.nps) || 0) / 2 + 50, tone: npsTone(s.nps),
      sub: '推荐者占比 − 贬损者占比'
    },
  ];
});
/** 次 KPI：按发放 → 回收 → 评分 → 风险的链路顺序排，风险项非零才标红 */
const kpiSub = computed(() => {
  const s = stat.value || {};
  return [
    {key: 'recycled', label: '已回收', value: s.recycledCount ?? 0},
    {key: 'pending', label: '待推送', value: s.pendingPushCount ?? 0},
    {key: 'waiting', label: '已推送待回收', value: s.waitingCount ?? 0},
    {key: 'overdue', label: '已过期', value: s.overdueCount ?? 0, isRisk: true},
    {key: 'refused', label: '已拒答', value: s.refusedCount ?? 0},
    {key: 'answers', label: '有效答卷', value: s.answerTotal ?? 0},
    {key: 'low', label: '低分答卷', value: s.lowScoreCount ?? 0, isRisk: true},
    {key: 'disputed', label: '已转投诉', value: s.disputedCount ?? 0, isRisk: true},
  ];
});
/** 按日柱色：回收率 ≥70 主色，60~70 橙，<60 红（与 .day-bar 的 is-warn/is-danger 同名） */
const dayBarTone = (v) => {
  const n = Number(v) || 0;
  return n < 60 ? 'is-danger' : n < 70 ? 'is-warn' : '';
};
/** 按日柱高：相对区间内最大发放数，最低留 4% 让空日也可见 */
const dayBarH = (v) => {
  const max = Math.max(...(stat.value?.byDay || []).map((d) => Number(d.count) || 0), 1);
  return Math.max(4, Math.round((Number(v) || 0) / max * 100));
};
// ---------------- 发放与回收 ----------------
const dpLoading = ref(false);
const dpRows = ref([]);
const dpTotal = ref(0);
const dpQuery = reactive({
  keyword: '', channel: null, dispatchStatus: null,
  overdueOnly: false, dateRange: null,
  pageNum: 1, pageSize: DEFAULT_PAGE_SIZE,
});
const loadDispatch = async () => {
  dpLoading.value = true;
  try {
    const res = await listDispatchPage({
      keyword: dpQuery.keyword.trim() || undefined,
      channel: dpQuery.channel ?? undefined,
      dispatchStatus: dpQuery.dispatchStatus ?? undefined,
      overdueOnly: dpQuery.overdueOnly || undefined,
      dateFrom: dpQuery.dateRange?.[0] ?? undefined,
      dateTo: dpQuery.dateRange?.[1] ?? undefined,
      pageNum: dpQuery.pageNum, pageSize: dpQuery.pageSize,
    });
    if (res.code === 200) {
      dpRows.value = res.data?.records || [];
      dpTotal.value = Number(res.data?.total || 0);
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    dpLoading.value = false;
  }
};
const resetDispatch = () => {
  Object.assign(dpQuery, {
    keyword: '',
    channel: null,
    dispatchStatus: null,
    overdueOnly: false,
    dateRange: null,
    pageNum: 1
  });
  loadDispatch();
};
const mark = async (row, action) => {
  try {
    const res = await markDispatch({
      id: row.id,
      action,
      remark: action === 2 ? '电话未接通/患者拒答' : '随访员已电话联系'
    });
    if (res.code === 200) {
      ElMessage.success(action === 1 ? '已标记推送' : '已标记拒答');
      loadDispatch();
      loadStat();
    } 
  } catch (e) {
    console.error(e);
    
  }
};
// 只读详情（行点击）：列表行已含全部展示字段，不再回后端取明文手机号
const dpDetailVisible = ref(false);
const dpRow = ref(null);
const openDispatchDetail = (row) => {
  dpRow.value = row;
  dpDetailVisible.value = true;
};
// ---------------- 答卷录入（弹框已拆到 SurveyFillEdit，这里只管打开） ----------------
const fillVisible = ref(false);
const fillRow = ref(null);
const openFill = (row) => {
  fillRow.value = row;
  fillVisible.value = true;
};
// ---------------- 答卷台账 ----------------
const anLoading = ref(false);
const anRows = ref([]);
const anTotal = ref(0);
const anQuery = reactive({
  keyword: '', templateId: null, answerStatus: null,
  lowScoreOnly: false, dateRange: null,
  pageNum: 1, pageSize: DEFAULT_PAGE_SIZE,
});
const loadAnswer = async () => {
  anLoading.value = true;
  try {
    const res = await listAnswerPage({
      keyword: anQuery.keyword.trim() || undefined,
      templateId: anQuery.templateId ?? undefined,
      answerStatus: anQuery.answerStatus ?? undefined,
      lowScoreOnly: anQuery.lowScoreOnly || undefined,
      dateFrom: anQuery.dateRange?.[0] ?? undefined,
      dateTo: anQuery.dateRange?.[1] ?? undefined,
      pageNum: anQuery.pageNum, pageSize: anQuery.pageSize,
    });
    if (res.code === 200) {
      anRows.value = res.data?.records || [];
      anTotal.value = Number(res.data?.total || 0);
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    anLoading.value = false;
  }
};
const resetAnswer = () => {
  Object.assign(anQuery, {
    keyword: '',
    templateId: null,
    answerStatus: null,
    lowScoreOnly: false,
    dateRange: null,
    pageNum: 1
  });
  loadAnswer();
};
const anDetailVisible = ref(false);
const anDetailId = ref('');
const openAnswer = (row) => {
  anDetailId.value = String(row.id);
  anDetailVisible.value = true;
};
const voidVisible = ref(false);
const voidBusy = ref(false);
const voidId = ref('');
const voidReason = ref('');
const openVoid = (row) => {
  voidId.value = row.id;
  voidReason.value = '';
  voidVisible.value = true;
};
const submitVoid = async () => {
  if (!voidReason.value.trim()) {
    ElMessage.warning('作废原因必填');
    return;
  }
  voidBusy.value = true;
  try {
    const res = await voidAnswer({id: voidId.value, reason: voidReason.value.trim()});
    if (res.code === 200) {
      ElMessage.success('已作废：这张答卷不再进统计，但发放单退回未回收（作废不等于没问过）');
      voidVisible.value = false;
      loadAnswer();
      loadDispatch();
      loadStat();
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    voidBusy.value = false;
  }
};
// ---------------- 问卷模板 ----------------
const tpLoading = ref(false);
const tpRows = ref([]);
const tpTotal = ref(0);
const tpQuery = reactive({keyword: '', scene: null, status: null, pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const loadTemplate = async () => {
  tpLoading.value = true;
  try {
    const res = await listTemplatePage({
      keyword: tpQuery.keyword.trim() || undefined,
      scene: tpQuery.scene ?? undefined,
      status: tpQuery.status ?? undefined,
      pageNum: tpQuery.pageNum, pageSize: tpQuery.pageSize,
    });
    if (res.code === 200) {
      tpRows.value = res.data?.records || [];
      tpTotal.value = Number(res.data?.total || 0);
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    tpLoading.value = false;
  }
};
const resetTemplate = () => {
  Object.assign(tpQuery, {keyword: '', scene: null, status: null, pageNum: 1});
  loadTemplate();
};
// ---------------- 问卷模板编辑（弹框已拆到 SurveyTemplateEdit，这里只管打开） ----------------
const tpEditVisible = ref(false);
const tpRow = ref(null);
const openTemplateCreate = () => {
  tpRow.value = null;
  tpEditVisible.value = true;
};
const openTemplateEdit = (row) => {
  tpRow.value = row;
  tpEditVisible.value = true;
};
const removeTemplate = async (row) => {
  try {
    const res = await deleteTemplate(row.id);
    if (res.code === 200) {
      ElMessage.success('已删除');
      loadTemplate();
    } 
  } catch (e) {
    console.error(e);
    
  }
};
/**
 * 启停开关：`templateUpsert` 是整卷覆盖语义（`items` 带 `@NotEmpty`），
 * 没有"只改状态"的接口，所以先读回题目再原样提交 —— 少带一题就等于把卷子改短了。
 */
const toggleTemplateStatus = async (row) => {
  const next = Number(row.status) === 1 ? 0 : 1;
  try {
    const d = await getTemplateDetail(row.id);
    
    const items = (d.data?.items || []).map((i) => ({
      seqNo: i.seqNo, dimension: i.dimension, questionType: i.questionType, title: i.title,
      required: i.required, weight: i.weight, maxScore: i.maxScore,
    }));
    if (!items.length) {
      ElMessage.error('该问卷没有题目，请先补全再启停');
      return;
    }
    const res = await templateUpsert({
      id: row.id, templateName: row.templateName, scene: row.scene, status: next, items,
    });
    
    ElMessage.success(next === 1 ? '已启用' : '已停用（停用后不再自动发放，历史答卷不受影响）');
    loadTemplate();
  } catch (e) {
    console.error(e);
    
  }
};
const reloadAll = () => {
  loadStat();
  loadDispatch();
  loadAnswer();
  loadTemplate();
};
onMounted(async () => {
  await loadDicts();
  reloadAll();
});

// 操作列动作：按行给（同一页面不同状态/角色可用的动作数不同），内联/更多由 OpCell 按 3 个收口
const opActions = (row) => [
  {label: '详情', icon: View, type: 'primary', on: () => openDispatchDetail(row)},
  {label: '录入答卷', icon: EditPen, type: 'primary', show: (row.canFill) && (hasPerm('qc:survey:edit')), on: () => openFill(row)},
  {label: '标记已推送', icon: Bell, type: 'warning', show: (row.canPush) && (hasPerm('qc:survey:add')), on: () => mark(row, 1)},
  {label: '标记拒答', icon: CloseBold, on: () => mark(row, 2)},
];
</script>

<style scoped>
.survey-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

/* 查询条件与下方表格之间留出呼吸位，四个页签统一 */
.query-grid-wrap {
  margin-bottom: 16px;
}

/* ================= KPI ================= */
.kpi-card :deep(.el-card__body) {
  padding: 0;
}

.kpi-main {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
}

.kpi {
  min-width: 0;
  padding: 14px 18px 12px;
  border-right: 1px solid #f0f2f5;
}

.kpi:last-child {
  border-right: 0;
}

.kpi-label {
  font-size: 12px;
  color: #8a919f;
}

.kpi-value {
  display: flex;
  align-items: baseline;
  gap: 3px;
  margin-top: 7px;
}

.kpi-num {
  font-size: 26px;
  font-weight: 600;
  line-height: 1;
  color: #1f2733;
  font-variant-numeric: tabular-nums;
}

.kpi-unit {
  font-size: 12px;
  color: #8a919f;
}

.kpi-num.tone-ok {
  color: #0e9488;
}

.kpi-num.tone-primary {
  color: #1269b5;
}

.kpi-num.tone-warn {
  color: #e6a23c;
}

.kpi-num.tone-danger {
  color: #e05a4f;
}

.kpi-bar {
  height: 3px;
  margin-top: 9px;
  border-radius: 2px;
  background: #eef1f5;
  overflow: hidden;
}

.kpi-bar.is-empty {
  background: transparent;
}

.kpi-bar-fill {
  display: block;
  height: 100%;
  border-radius: 2px;
  background: #9aa6b5;
  transition: width .3s;
}

.kpi-bar-fill.tone-ok {
  background: #0e9488;
}

.kpi-bar-fill.tone-primary {
  background: #1269b5;
}

.kpi-bar-fill.tone-warn {
  background: #e6a23c;
}

.kpi-bar-fill.tone-danger {
  background: #e05a4f;
}

.kpi-sub {
  margin-top: 7px;
  font-size: 12px;
  color: #a8b0bd;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.kpi-sub-row {
  display: grid;
  grid-template-columns: repeat(8, minmax(0, 1fr));
  padding: 9px 18px;
  border-top: 1px solid #f0f2f5;
  background: #fafbfc;
}

.kpi-s {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 0 14px;
  border-right: 1px dashed #e9edf2;
}

.kpi-s:first-child {
  padding-left: 0;
}

.kpi-s:last-child {
  border-right: 0;
}

.kpi-s-label {
  font-size: 12px;
  color: #8a919f;
  white-space: nowrap;
}

.kpi-s-value {
  font-size: 16px;
  font-weight: 600;
  color: #2c3542;
  font-variant-numeric: tabular-nums;
}

.kpi-s-value.tone-danger {
  color: #e05a4f;
}

/* 窄屏（<1500）：次 KPI 折成两行四列，避免标签与数字挤在一起 */
@media (max-width: 1500px) {
  .kpi-sub-row {
    grid-template-columns: repeat(4, minmax(0, 1fr));
    row-gap: 8px;
  }

  .kpi-s:nth-child(4n) {
    border-right: 0;
  }
}

/* ================= 面板 ================= */
.board {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.board-col {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.panel {
  min-width: 0;
  padding: 12px 14px 4px;
  border: 1px solid #eef0f3;
  border-radius: 6px;
  background: #fff;
}

.panel-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
}

.panel-title {
  font-size: 13px;
  font-weight: 600;
  color: #2c3542;
}

.panel-title::before {
  content: '';
  display: inline-block;
  width: 3px;
  height: 12px;
  margin-right: 8px;
  border-radius: 2px;
  background: #1269b5;
  vertical-align: -1px;
}

.panel-hint {
  font-size: 12px;
  color: #a8b0bd;
  white-space: nowrap;
}

.panel-empty {
  padding: 22px 0;
  font-size: 12px;
  color: #a8b0bd;
  text-align: center;
}

/* 面板内表格：不画竖线，表头沿用全局蓝调主题 */
.panel :deep(.el-table .cell) {
  padding: 0 8px;
}

/* ================= 分值条 ================= */
.score-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.score-track {
  position: relative;
  flex: 1;
  height: 6px;
  border-radius: 3px;
  background: #f1f4f8;
  overflow: hidden;
}

.score-fill {
  position: absolute;
  top: 0;
  left: 0;
  height: 100%;
  border-radius: 3px;
  background: #1269b5;
  transition: width .3s;
}

.score-fill.is-ok {
  background: #1269b5;
}

.score-fill.is-warn {
  background: #e6a23c;
}

.score-fill.is-danger {
  background: #e05a4f;
}

.score-num {
  width: 44px;
  font-size: 13px;
  color: #2c3542;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.score-delta {
  width: 48px;
  font-size: 11px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.score-delta.up {
  color: #0e9488;
}

.score-delta.down {
  color: #e05a4f;
}

/* ================= 渠道 ================= */
.chan-list {
  padding-bottom: 8px;
}

.chan-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 7px 0;
  font-size: 13px;
  color: #2c3542;
}

.chan-name {
  width: 96px;
  flex: none;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.chan-count {
  width: 62px;
  flex: none;
  color: #8a919f;
  font-variant-numeric: tabular-nums;
}

.chan-track {
  flex: 1;
  height: 6px;
  border-radius: 3px;
  background: #f1f4f8;
  overflow: hidden;
}

.chan-track i {
  display: block;
  height: 100%;
  border-radius: 3px;
  background: #1269b5;
}

.chan-rate {
  width: 52px;
  flex: none;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

/* ================= 按日柱状 ================= */
.day-chart {
  display: flex;
  align-items: stretch;
  gap: 8px;
  height: 170px;
  padding: 2px 2px 8px;
  overflow-x: auto;
}

.day-col {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  min-width: 34px;
  max-width: 96px;
}

.day-bar-wrap {
  display: flex;
  align-items: flex-end;
  justify-content: center;
  flex: 1;
  width: 100%;
  min-height: 0;
}

.day-bar {
  display: block;
  width: 100%;
  max-width: 44px;
  border-radius: 2px 2px 0 0;
  background: #1269b5;
}

.day-bar.is-warn {
  background: #e6a23c;
}

.day-bar.is-danger {
  background: #e05a4f;
}

.day-count {
  font-size: 11px;
  color: #2c3542;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.day-count em {
  margin-left: 0;
  font-style: normal;
  color: #a8b0bd;
}

.day-date {
  font-size: 11px;
  color: #a8b0bd;
  white-space: nowrap;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
</style>
