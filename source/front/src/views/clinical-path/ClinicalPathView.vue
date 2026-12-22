<template>
  <div class="space-y-6">
    <el-tabs v-model="activeTab" :class="{'tabs-header-hidden': !!only}" data-testid="cp-tabs" @tab-change="onTabChange">
      <!-- 页签按岗位收口：模板维护与变异分析是维护/管理岗（qc:clinicalPath:add），
           在径管理与不入径登记是执行岗（qc:clinicalPath:edit）。医生只该看到后两个，
           医务科只该看到前两个 —— 四个页签平铺给所有人，才会出现「这 Tab 谁在用」的问题。 -->
      <el-tab-pane v-if="canSeeTab('templates')" label="路径模板" name="templates">
        <el-card class="query-card mb-3" shadow="never">
          <div class="query-grid-wrap">
            <el-form class="query-grid" label-width="70px">
              <el-form-item label="关键词">
                <el-input v-model="tplQuery.keyword" clearable data-testid="cp-tpl-keyword" placeholder="编码/名称/诊断"
                          @keyup.enter="loadTpl"/>
              </el-form-item>
              <el-form-item label="状态">
                <el-select v-model="tplQuery.status" :fit-input-width="false" clearable placeholder="全部状态">
                  <el-option v-for="d in statusDict" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
                </el-select>
              </el-form-item>
              <el-form-item label="适用科室" style="width: 300px">
                <DeptTreeSelect v-model="tplQuery.deptId" mode="LEAF" placeholder="全部科室" width="100%"/>
              </el-form-item>
            </el-form>
            <div class="query-grid-ops flex items-start gap-2">
              <el-button :icon="Search" type="primary" @click="() => { tplQuery.pageNum = 1; loadTpl() }">查询</el-button>
              <el-button :icon="Refresh" @click="resetTpl">重置</el-button>
              <el-button v-perm="'qc:clinicalPath:add'" :icon="Plus" data-testid="cp-tpl-add-btn" type="primary"
                         @click="openTplEdit()">新增模板
              </el-button>
            </div>
          </div>
        </el-card>

        <el-card class="table-card" shadow="never">
          <el-table v-loading="tplLoading" :data="tplRows" data-testid="cp-tpl-table" data-fill-table :height="tableMaxHeight">
            <el-table-column label="路径编码" prop="pathwayCode" width="130"/>
            <el-table-column label="路径名称" min-width="180" prop="pathwayName"/>
            <el-table-column label="适用科室" width="130">
              <template #default="{ row }">{{ row.deptName || '' }}</template>
            </el-table-column>
            <el-table-column label="适用病种" min-width="160" prop="diagnosis">
              <template #default="{ row }">{{ row.diagnosis || '' }}</template>
            </el-table-column>
            <el-table-column label="准入ICD-10" prop="icd10Prefix" show-overflow-tooltip width="120"/>
            <el-table-column label="版本" prop="version" width="70"/>
            <el-table-column align="right" label="总日数" prop="totalDays" width="80"/>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="pathwayStatusTag(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="发布人" prop="publishBy" width="110">
              <template #default="{ row }">{{ row.publishBy || '' }}</template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="260">
              <template #default="{ row }">
                <OpCell :actions="opActions(row)"/>
              </template>
            </el-table-column>
            <template #empty>
              <div class="py-6 text-sm text-slate-400">还没有路径模板，点「新增模板」开始维护</div>
            </template>
          </el-table>

          <el-pagination v-model:current-page="tplQuery.pageNum" v-model:page-size="tplQuery.pageSize" :page-sizes="PAGE_SIZES"
                         :total="tplTotal" class="mt-3 justify-end" layout="total, sizes, prev, pager, next"
                         @current-change="loadTpl" @size-change="() => { tplQuery.pageNum = 1; loadTpl() }"/>
        </el-card>
      </el-tab-pane>

      <!-- ============ 页签二：在径管理 ============ -->
      <el-tab-pane v-if="canSeeTab('enroll')" label="在径管理" name="enroll">
        <div class="space-y-4">
          <el-card shadow="never">
            <template #header>
              <span class="font-semibold text-slate-800">入径登记</span>
              <span class="ml-2 text-xs text-slate-400">在院且无在径记录的患者；一次住院同时仅一条在径</span>
            </template>
            <div class="query-grid-wrap">
              <el-form class="query-grid" label-width="70px" @submit.prevent>
                <el-form-item label="在院患者">
                  <el-input v-model="candKeyword" clearable data-testid="cp-cand-keyword" placeholder="姓名/患者号/入院号"
                            @keyup.enter="loadCandidates"/>
                </el-form-item>
                <el-form-item label="路径模板" style="width: 300px">
                  <el-select v-model="enrollForm.pathwayId" :fit-input-width="false" data-testid="cp-enroll-pathway-select"
                             filterable placeholder="选择路径模板">
                    <el-option v-for="p in activePathways" :key="p.id" :label="`${p.pathwayName} ${p.version}（${p.pathwayCode}）`"
                               :value="p.id"/>
                  </el-select>
                </el-form-item>
                <el-form-item label="入径日期">
                  <el-date-picker v-model="enrollForm.enrollDate" :clearable="false" class="w-full"
                                  placeholder="入径日期" type="date" value-format="YYYY-MM-DD"/>
                </el-form-item>
                <el-form-item label="知情同意">
                  <el-checkbox v-model="enrollForm.consentSigned" data-testid="cp-enroll-consent">已告知并签署知情同意书</el-checkbox>
                </el-form-item>
              </el-form>
              <div class="query-grid-ops flex items-start gap-2">
                <el-button :icon="Search" :loading="candLoading" @click="loadCandidates">查询在院患者</el-button>
                <el-button v-perm="'qc:clinicalPath:edit'" :disabled="!enrollForm.admissionId || !enrollForm.pathwayId || !enrollForm.consentSigned"
                           :loading="enrolling" data-testid="cp-enroll-btn" type="primary" @click="doEnroll">入径
                </el-button>
              </div>
            </div>
            <div class="mt-3 flex items-center gap-2 text-sm" data-testid="cp-picked-patient">
              <template v-if="pickedCandidate">
                <span class="text-slate-500">已选患者</span>
                <span class="font-semibold text-slate-800">{{ pickedCandidate.patientName }}</span>
                <span class="text-xs text-slate-400">{{ pickedCandidate.patientNo }} · {{ pickedCandidate.admissionNo }} ·
                  {{ pickedCandidate.deptName }} · {{ pickedCandidate.inpatientDiagnosis || pickedCandidate.diagnosis }}</span>
                <el-button link size="small" type="primary" @click="clearPicked">重新选择</el-button>
                <span v-if="admitMatchHint" :class="admitMatchHint.tone" class="ml-2 text-xs"
                      data-testid="cp-enroll-admit-hint">{{ admitMatchHint.text }}</span>
              </template>
              <span v-else class="text-xs text-slate-400">在下方在院患者列表点一行选中患者</span>
            </div>
            <el-table v-if="candidates.length" :data="candidates" class="mt-2" highlight-current-row
                      max-height="220" size="small" @row-click="pickCandidate">
              <el-table-column label="患者" prop="patientName" width="110"/>
              <el-table-column label="患者编号" prop="patientNo" width="140"/>
              <el-table-column label="入院记录号" prop="admissionNo" width="150"/>
              <el-table-column label="科室" prop="deptName" width="130"/>
              <el-table-column label="入院时间" prop="admitTime" width="160"/>
              <el-table-column label="入院诊断" min-width="180" prop="diagnosis" show-overflow-tooltip/>
              <el-table-column label="诊断编码" prop="admitDiagnosisCode" width="100"/>
              <el-table-column align="center" fixed="right" width="70">
                <template #default="{ row }">
                  <el-button link size="small" type="primary" @click.stop="pickCandidate(row)">
                    {{ String(row.admissionId) === String(enrollForm.admissionId) ? '已选' : '选中' }}
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>

          <el-card class="query-card" shadow="never">
            <div class="query-grid-wrap">
              <el-form class="query-grid" label-width="70px">
                <el-form-item class="is-daterange" label="入径日期">
                  <el-date-picker v-model="enQuery.enrollDate" class="w-full" placeholder="全部日期" type="date"
                                  value-format="YYYY-MM-DD"/>
                </el-form-item>
                <el-form-item label="模板">
                  <el-select v-model="enQuery.pathwayId" :fit-input-width="false" clearable filterable placeholder="全部模板">
                    <el-option v-for="p in activePathways" :key="p.id" :label="`${p.pathwayName} ${p.version}`"
                               :value="p.id"/>
                  </el-select>
                </el-form-item>
                <el-form-item label="状态">
                  <el-select v-model="enQuery.status" :fit-input-width="false" clearable placeholder="全部状态">
                    <el-option v-for="d in enrollStatusDict" :key="d.dictValue" :label="d.dictLabel"
                               :value="Number(d.dictValue)"/>
                  </el-select>
                </el-form-item>
                <el-form-item label="患者">
                  <el-input v-model="enQuery.patientName" clearable data-testid="cp-en-patient-search" placeholder="患者姓名"
                            @keyup.enter="() => { enQuery.pageNum = 1; loadEnroll() }"/>
                </el-form-item>
              </el-form>
              <div class="query-grid-ops flex items-start gap-2">
                <el-button :icon="Search" type="primary"
                           @click="() => { enQuery.pageNum = 1; loadEnroll() }">查询
                </el-button>
                <el-button :icon="Refresh" @click="resetEn">重置</el-button>
              </div>
            </div>
          </el-card>

          <el-card class="table-card" shadow="never">
            <el-table v-loading="enLoading" :data="enRows" data-testid="cp-enroll-table" data-fill-table :height="tableMaxHeight">
              <el-table-column label="入径单号" prop="enrollNo" width="160"/>
              <el-table-column label="路径" min-width="190">
                <template #default="{ row }">{{ row.pathwayName }} <span
                    class="text-xs text-slate-400">{{ row.pathwayCode }} {{ row.version }}</span></template>
              </el-table-column>
              <el-table-column label="患者" min-width="130">
                <template #default="{ row }">{{ row.patientName }} <span class="text-xs text-slate-400">{{
                    row.patientNo
                  }}</span></template>
              </el-table-column>
              <el-table-column label="科室" prop="deptName" width="120">
                <template #default="{ row }">{{ row.deptName || '' }}</template>
              </el-table-column>
              <el-table-column label="入径日期" prop="enrollDate" width="120"/>
              <el-table-column align="center" label="路径日" width="90">
                <template #default="{ row }">
                  <span class="font-semibold text-sky-700">{{ row.currentDay ?? '' }}</span>
                  <span class="text-xs text-slate-400">/{{ row.totalDays }}</span>
                </template>
              </el-table-column>
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <el-tag :type="enrollStatusTag(row.status)" size="small">{{ enrollStatusText(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column align="right" label="变异" prop="varianceCount" width="70"/>
              <el-table-column align="center" label="24h及时" width="90">
                <template #default="{ row }">
                  <el-tag v-if="row.timely === true" size="small" type="success">及时</el-tag>
                  <el-tag v-else-if="row.timely === false" size="small" type="warning">超时</el-tag>
                  <span v-else class="text-xs text-slate-400">—</span>
                </template>
              </el-table-column>
              <el-table-column label="来源" width="90">
                <template #default="{ row }">{{ enrollSourceLabel(row.enrollSource) }}</template>
              </el-table-column>
              <el-table-column fixed="right" label="操作" width="80">
                <template #default="{ row }">
                  <el-button :icon="View" link type="primary" @click="openEnrollDetail(row.id)">明细</el-button>
                </template>
              </el-table-column>
              <template #empty>
                <div class="py-6 text-sm text-slate-400">当前筛选条件下没有入径记录</div>
              </template>
            </el-table>

            <el-pagination v-model:current-page="enQuery.pageNum" v-model:page-size="enQuery.pageSize" :page-sizes="PAGE_SIZES"
                           :total="enTotal" class="mt-3 justify-end" layout="total, sizes, prev, pager, next"
                           @current-change="loadEnroll" @size-change="() => { enQuery.pageNum = 1; loadEnroll() }"/>
          </el-card>
        </div>
      </el-tab-pane>

      <!-- ============ 页签三：不入径登记 ============ -->
      <el-tab-pane v-if="canSeeTab('noenroll')" label="不入径登记" name="noenroll">
        <div class="space-y-4">
          <el-card class="query-card" shadow="never">
            <div class="query-grid-wrap">
              <el-form class="query-grid" label-width="70px">
                <el-form-item label="患者">
                  <el-input v-model="neQuery.keyword" clearable data-testid="cp-ne-keyword" placeholder="姓名/患者号/入院号"
                            @keyup.enter="() => { neQuery.pageNum = 1; loadNoEnroll() }"/>
                </el-form-item>
                <el-form-item label="原因类型">
                  <el-select v-model="neQuery.reasonType" :fit-input-width="false" clearable placeholder="全部原因">
                    <el-option v-for="d in reasonDict" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
                  </el-select>
                </el-form-item>
                <el-form-item label="科室" style="width: 300px">
                  <DeptTreeSelect v-model="neQuery.deptId" mode="LEAF" placeholder="全部科室" width="100%"/>
                </el-form-item>
              </el-form>
              <div class="query-grid-ops flex items-start gap-2">
                <el-button :icon="Search" type="primary" @click="() => { neQuery.pageNum = 1; loadNoEnroll() }">查询</el-button>
                <el-button :icon="Refresh" @click="resetNoEnroll">重置</el-button>
              </div>
            </div>
          </el-card>

          <el-card class="table-card" shadow="never">
            <template #header>
              <span class="font-semibold text-slate-800">不入径登记</span>
              <span class="ml-2 text-xs text-slate-400">一次住院未入径时登记原因，与在径互斥；共 {{ neTotal }} 条</span>
            </template>
            <el-table v-loading="neLoading" :data="neRows" data-testid="cp-noenroll-table" data-fill-table :height="tableMaxHeight">
              <el-table-column label="患者" min-width="130">
                <template #default="{ row }">{{ row.patientName }} <span class="text-xs text-slate-400">{{
                    row.patientNo
                  }}</span></template>
              </el-table-column>
              <el-table-column label="入院号" prop="admissionNo" width="160"/>
              <el-table-column label="科室" prop="deptName" width="120">
                <template #default="{ row }">{{ row.deptName || '' }}</template>
              </el-table-column>
              <el-table-column label="入院诊断" min-width="180" prop="diagnosis" show-overflow-tooltip/>
              <el-table-column label="原因类型" width="130">
                <template #default="{ row }">
                  <el-tag size="small" type="info">{{ reasonText(row.reasonType) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="原因说明" min-width="220" prop="reason" show-overflow-tooltip/>
              <el-table-column label="登记人" prop="recorderName" width="100"/>
              <el-table-column label="登记时间" prop="recordTime" width="160"/>
              <el-table-column fixed="right" label="操作" width="110">
                <template #default="{ row }">
                  <el-button link size="small" type="primary" @click="openNeEdit(row)">修改原因</el-button>
                </template>
              </el-table-column>
              <template #empty>
                <div class="py-6 text-sm text-slate-400">当前筛选条件下没有不入径登记</div>
              </template>
            </el-table>
            <el-pagination v-model:current-page="neQuery.pageNum" v-model:page-size="neQuery.pageSize" :page-sizes="PAGE_SIZES"
                           :total="neTotal" class="mt-3 justify-end" layout="total, sizes, prev, pager, next"
                           @current-change="loadNoEnroll" @size-change="() => { neQuery.pageNum = 1; loadNoEnroll() }"/>
          </el-card>
        </div>

        </el-tab-pane>

      <!-- ============ 页签四：变异分析 ============ -->
      <el-tab-pane v-if="canSeeTab('analysis')" label="变异分析" name="analysis">
        <div v-loading="anaLoading" class="space-y-4">
          <el-card class="query-card" shadow="never">
            <div class="query-grid-wrap">
              <el-form class="query-grid" label-width="70px">
                <el-form-item label="路径模板">
                  <el-select v-model="anaPathwayId" :fit-input-width="false" clearable data-testid="cp-ana-pathway-select"
                             filterable placeholder="全部模板">
                    <el-option v-for="p in allPathways" :key="p.id" :label="`${p.pathwayName} ${p.version}（${p.pathwayCode}）`"
                               :value="p.id"/>
                  </el-select>
                </el-form-item>
              </el-form>
              <div class="query-grid-ops flex items-start gap-2">
                <el-button :icon="Search" type="primary" @click="loadAnalysis">查询</el-button>
                <el-button :icon="Refresh" @click="() => { anaPathwayId = null; loadAnalysis() }">重置</el-button>
              </div>
            </div>
          </el-card>

          <div class="rounded-lg border border-slate-200 bg-white px-4 py-3 shadow-sm">
            <div class="grid grid-cols-3 gap-3 lg:grid-cols-5">
              <div v-for="c in anaCards" :key="c.label" class="text-center">
                <p :class="c.tone" class="text-xl font-bold leading-tight">{{ c.value }}</p>
                <p class="mt-0.5 text-xs text-slate-500">{{ c.label }}</p>
              </div>
            </div>
          </div>

          <el-card class="table-card" shadow="never">
            <template #header><span class="font-semibold text-slate-800">模板维度</span></template>
            <el-table :data="ana?.rows || []" data-testid="cp-ana-rows" size="small">
              <el-table-column label="路径编码" prop="pathwayCode" width="130"/>
              <el-table-column label="路径名称" min-width="240" prop="pathwayName" show-overflow-tooltip/>
              <el-table-column label="版本" prop="version" width="70"/>
              <el-table-column align="right" label="入径数" prop="enrollCount" width="90"/>
              <el-table-column align="right" label="完成" prop="finishCount" width="80"/>
              <el-table-column align="right" label="退径" prop="abortCount" width="80"/>
              <el-table-column align="right" label="变异条数" prop="varianceCount" width="90"/>
              <el-table-column align="right" label="例均变异" width="90">
                <template #default="{ row }">
                  {{ row.enrollCount ? (row.varianceCount / row.enrollCount).toFixed(1) : '—' }}
                </template>
              </el-table-column>
              <el-table-column align="right" label="完成率" width="90">
                <template #default="{ row }">{{ row.finishRate != null ? row.finishRate + '%' : '' }}</template>
              </el-table-column>
              <el-table-column align="right" label="24h及时率" width="95">
                <template #default="{ row }">{{ row.timelyRate != null ? row.timelyRate + '%' : '' }}</template>
              </el-table-column>
            </el-table>
          </el-card>

          <div class="grid grid-cols-2 gap-4">
            <el-card class="table-card" shadow="never">
              <template #header><span class="font-semibold text-slate-800">变异类型分布</span></template>
              <el-table :data="ana?.typeStats || []" data-testid="cp-ana-types" max-height="320" size="small">
                <el-table-column label="类型" min-width="140">
                  <template #default="{ row }">{{ varianceTypeText(row.varianceType) }}</template>
                </el-table-column>
                <el-table-column align="right" label="条数" prop="cnt" width="90"/>
              </el-table>
            </el-card>
            <el-card class="table-card" shadow="never">
              <template #header><span class="font-semibold text-slate-800">变异原因 TOP10</span></template>
              <el-table :data="ana?.topReasons || []" data-testid="cp-ana-reasons" max-height="320" size="small">
                <el-table-column label="原因" min-width="220" prop="reason" show-overflow-tooltip/>
                <el-table-column align="right" label="条数" prop="cnt" width="90"/>
              </el-table>
            </el-card>
          </div>
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 模板编辑弹窗（草稿）：表单状态、步骤清单与保存都在子组件里 -->
    <ClinicalPathTplEdit v-model="tplEditVisible" :item-type-dict="itemTypeDict" :row="tplRow" @saved="loadTpl"/>

    <!-- 模板详情（只读，组件按 id 自取） -->
    <ClinicalPathTplDetail v-model="tplViewVisible" :id="tplViewId" :item-type-dict="itemTypeDict"
                           :status-dict="statusDict"/>

    <!-- 入径详情工作区（含「登记变异」子弹框；完成/退径确认后组件内重取详情） -->
    <ClinicalPathEnrollDetail v-model="detailVisible" :enroll-status-dict="enrollStatusDict" :id="detailId"
                              :item-type-dict="itemTypeDict" :variance-type-dict="varianceTypeDict"
                              @saved="loadEnroll"
                              @changed="loadEnroll(); loadCandidates()"/>

    <!-- 不入径原因修改弹窗（原因类型与说明在子组件提交） -->
    <ClinicalPathNoEnrollEdit v-model="neEditVisible" :reason-dict="reasonDict" :row="neEditRow" @saved="loadNoEnroll"/>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref, watch} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Plus, Refresh, Search, View, CircleClose, Promotion, Edit} from '@element-plus/icons-vue'
import {
  deprecatePathway,
  enrollUpsert,
  getActivePathwayList,
  getPathwayAnalysis,
  listAdmissionsForEnroll,
  listEnrollPage,
  listNoEnrollPage,
  listPathwayPage,
  publishPathway,
} from '@/api/pathway';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue';
import {
  canDeprecate,
  canEditPathway,
  canPublish,
  enrollSourceLabel,
  enrollStatusTag,
  pathwayStatusTag,
} from '@/lib/pathway';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import ClinicalPathEnrollDetail from './ClinicalPathEnrollDetail.vue';
import ClinicalPathNoEnrollEdit from './ClinicalPathNoEnrollEdit.vue';
import ClinicalPathTplDetail from './ClinicalPathTplDetail.vue';
import ClinicalPathTplEdit from './ClinicalPathTplEdit.vue';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import OpCell from '@/components/his/OpCell.vue';

import {hasPerm, ensurePerms} from '@/lib/perm';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

// only：上级页面（专项质控）已经把四个页签平铺到自己那一行里，本组件只渲染其中一段，
// 自己的页签行藏掉（.tabs-header-hidden），避免页签套页签。
const props = defineProps({only: {type: String, default: null}});

const activeTab = ref(props.only || 'templates');
// 页签 → 权限码：模板/变异分析属维护与分析（add），在径/不入径属执行（edit）。
// 只有 add 的角色（医务科）看不到执行页签，只有 edit 的角色（医生）看不到模板与变异分析。
const TAB_PERM = {
  templates: 'qc:clinicalPath:add',
  enroll: 'qc:clinicalPath:edit',
  noenroll: 'qc:clinicalPath:edit',
  analysis: 'qc:clinicalPath:add',
};
const canSeeTab = (name) => (props.only ? name === props.only : hasPerm(TAB_PERM[name]));
const TAB_ORDER = ['templates', 'enroll', 'noenroll', 'analysis'];
const firstVisibleTab = () => props.only || TAB_ORDER.find(canSeeTab) || 'templates';
// 权限异步到达：当前页签被收掉时要落到第一个可见页签，否则 el-tabs 停在隐藏页签上显示空白
watch([() => hasPerm(TAB_PERM.templates), () => hasPerm(TAB_PERM.enroll)], () => {
  if (props.only) return;
  if (!canSeeTab(activeTab.value)) {
    activeTab.value = firstVisibleTab();
    onTabChange(activeTab.value);
  }
});
const today = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};
// ---------------- 字典 ----------------
const statusDict = ref([]);
const enrollStatusDict = ref([]);
const varianceTypeDict = ref([]);
const itemTypeDict = ref([]);
const reasonDict = ref([]);
const statusText = (v) => dictLabelText(statusDict.value, v);
const enrollStatusText = (v) => dictLabelText(enrollStatusDict.value, v);
const varianceTypeText = (v) => dictLabelText(varianceTypeDict.value, v);
const reasonText = (v) => dictLabelText(reasonDict.value, v);
// ---------------- 页签一：模板 ----------------
const tplLoading = ref(false);
const tplRows = ref([]);
const tplTotal = ref(0);
const tplQuery = reactive({
  keyword: '',
  status: null,
  deptId: null,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(`${DICT_TYPE.PATHWAY_STATUS},${DICT_TYPE.PATHWAY_ENROLL_STATUS},${DICT_TYPE.PATHWAY_VARIANCE_TYPE},${DICT_TYPE.PATHWAY_ITEM_TYPE},${DICT_TYPE.PATHWAY_NOENROLL_REASON}`);
    statusDict.value = res?.data?.[DICT_TYPE.PATHWAY_STATUS] || [];
    enrollStatusDict.value = res?.data?.[DICT_TYPE.PATHWAY_ENROLL_STATUS] || [];
    varianceTypeDict.value = res?.data?.[DICT_TYPE.PATHWAY_VARIANCE_TYPE] || [];
    itemTypeDict.value = res?.data?.[DICT_TYPE.PATHWAY_ITEM_TYPE] || [];
    reasonDict.value = res?.data?.[DICT_TYPE.PATHWAY_NOENROLL_REASON] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};
const loadTpl = async () => {
  tplLoading.value = true;
  try {
    const res = await listPathwayPage({
      keyword: tplQuery.keyword.trim() || undefined,
      status: tplQuery.status ?? undefined,
      deptId: tplQuery.deptId ?? undefined,
      pageNum: tplQuery.pageNum,
      pageSize: tplQuery.pageSize,
    });
    if (res.code === 200) {
      tplRows.value = res.data?.records || [];
      tplTotal.value = Number(res.data?.total || 0);
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    tplLoading.value = false;
  }
};
const resetTpl = () => {
  tplQuery.keyword = '';
  tplQuery.status = null;
  tplQuery.deptId = null;
  tplQuery.pageNum = 1;
  loadTpl();
};
// ---- 模板编辑弹窗（已拆到 ClinicalPathTplEdit，这里只管打开） ----
const tplEditVisible = ref(false);
const tplRow = ref(null);
const openTplEdit = (row) => {
  tplRow.value = row || null;
  tplEditVisible.value = true;
};
const onPublish = async (row) => {
  try {
    await ElMessageBox.confirm(`确认发布「${row.pathwayName} ${row.version}」？发布后锁定不可编辑，同编码只允许一张使用中。`, '发布模板', {
      confirmButtonText: '确认发布',
      cancelButtonText: '取消'
    });
    const res = await publishPathway({id: row.id});
    if (res.code === 200) {
      ElMessage.success('已发布为使用中');
      await loadTpl();
    } 
  } catch (e) {
    if (e !== 'cancel' && e?.message !== 'cancel')
      console.error(e);
  }
};
const onDeprecate = async (row) => {
  try {
    await ElMessageBox.confirm(`确认停用「${row.pathwayName} ${row.version}」？停用后不再可入径，存量在径不受影响。`, '停用模板', {
      confirmButtonText: '确认停用',
      cancelButtonText: '取消',
      type: 'warning'
    });
    const res = await deprecatePathway({id: row.id});
    if (res.code === 200) {
      ElMessage.success('已停用');
      await loadTpl();
    } 
  } catch (e) {
    if (e !== 'cancel' && e?.message !== 'cancel')
      console.error(e);
  }
};
// ---- 模板详情（已拆到 ClinicalPathTplDetail，组件按 id 自取） ----
const tplViewVisible = ref(false);
const tplViewId = ref('');
const openTplView = (row) => {
  tplViewId.value = String(row.id);
  tplViewVisible.value = true;
};
// ---------------- 页签二：在径管理 ----------------
const enLoading = ref(false);
const enRows = ref([]);
const enTotal = ref(0);
const enQuery = reactive({
  pathwayId: null,
  patientName: '',
  status: null,
  enrollDate: '',
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const activePathways = ref([]);
const loadActivePathways = async () => {
  try {
    const res = await getActivePathwayList({});
    if (res.code === 200)
      activePathways.value = res.data || [];
  } catch (e) {
    console.error('加载使用中模板失败', e);
  }
};
const loadEnroll = async () => {
  enLoading.value = true;
  try {
    const res = await listEnrollPage({
      pathwayId: enQuery.pathwayId ?? undefined,
      patientName: enQuery.patientName.trim() || undefined,
      status: enQuery.status ?? undefined,
      enrollDate: enQuery.enrollDate || undefined,
      pageNum: enQuery.pageNum,
      pageSize: enQuery.pageSize,
    });
    if (res.code === 200) {
      enRows.value = res.data?.records || [];
      enTotal.value = Number(res.data?.total || 0);
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    enLoading.value = false;
  }
};
const resetEn = () => {
  enQuery.pathwayId = null;
  enQuery.patientName = '';
  enQuery.status = null;
  enQuery.enrollDate = '';
  enQuery.pageNum = 1;
  loadEnroll();
};
// ---- 入径区 ----
const candidates = ref([]);
const candLoading = ref(false);
const candKeyword = ref('');
const enrollForm = reactive({admissionId: null, pathwayId: null, enrollDate: today(), consentSigned: false});
const enrolling = ref(false);
const pickedCandidate = computed(() =>
    candidates.value.find((c) => String(c.admissionId) === String(enrollForm.admissionId)) || null);
// 准入病种预提示：只读比对，最终以后端校验为准
const admitMatchHint = computed(() => {
  const c = pickedCandidate.value;
  const p = activePathways.value.find((x) => String(x.id) === String(enrollForm.pathwayId));
  if (!c || !p || !p.icd10Prefix) return null;
  const code = String(c.admitDiagnosisCode || '').trim();
  if (!code) return {text: '该患者入院诊断未填 ICD-10 编码，无法校验准入病种', tone: 'text-amber-600'};
  const prefixes = String(p.icd10Prefix).split(/[,，]/).map((s) => s.trim().toUpperCase()).filter(Boolean);
  const ok = prefixes.some((pre) => code.toUpperCase().startsWith(pre));
  return ok
      ? {text: `入院诊断 ${code} 符合模板准入病种`, tone: 'text-emerald-700'}
      : {text: `入院诊断 ${code} 不在模板准入编码（${p.icd10Prefix}）内`, tone: 'text-rose-600'};
});
const pickCandidate = (row) => {
  enrollForm.admissionId = row.admissionId;
};
const clearPicked = () => {
  enrollForm.admissionId = null;
};
const loadCandidates = async () => {
  candLoading.value = true;
  try {
    const res = await listAdmissionsForEnroll({keyword: candKeyword.value.trim() || undefined, limit: 50});
    if (res.code === 200)
      candidates.value = res.data || [];
    
  } catch (e) {
    console.error(e);
    
  } finally {
    candLoading.value = false;
  }
};
const doEnroll = async () => {
  if (!enrollForm.admissionId) {
    ElMessage.warning('请先选择入径患者');
    return;
  }
  if (!enrollForm.pathwayId) {
    ElMessage.warning('请选择路径模板');
    return;
  }
  if (!enrollForm.consentSigned) {
    ElMessage.warning('请先确认已告知患者并签署临床路径知情同意书');
    return;
  }
  const cand = candidates.value.find((c) => String(c.admissionId) === String(enrollForm.admissionId));
  try {
    await ElMessageBox.confirm(`确认为「${cand?.patientName || ''}（${cand?.admissionNo || ''}）」代录入径（来源记为「质控代录」）？入径日期 ${enrollForm.enrollDate}，一次住院同时仅一条在径。`, '入径登记', {
      confirmButtonText: '确认入径',
      cancelButtonText: '取消'
    });
    enrolling.value = true;
    const res = await enrollUpsert({
      admissionId: enrollForm.admissionId,
      pathwayId: enrollForm.pathwayId,
      enrollDate: enrollForm.enrollDate,
      consentSigned: 1,
      enrollSource: 2,
    });
    if (res.code === 200) {
      ElMessage.success(`已入径（${res.data?.enrollNo}）`);
      enrollForm.admissionId = null;
      enrollForm.pathwayId = null;
      enrollForm.consentSigned = false;
      await Promise.all([loadCandidates(), loadEnroll()]);
      openEnrollDetail(res.data?.id);
    } 
  } catch (e) {
    if (e !== 'cancel' && e?.message !== 'cancel') {
      console.error(e);
      ElMessage.error('入径失败');
    }
  } finally {
    enrolling.value = false;
  }
};
// ---- 入径详情（已拆到 ClinicalPathEnrollDetail：组件按 id 自取，完成/退径/登记变异都在组件里） ----
const detailVisible = ref(false);
const detailId = ref('');
const openEnrollDetail = (id) => {
  if (!id)
    return;
  detailId.value = id;
  detailVisible.value = true;
};
// ---------------- 页签三：不入径登记 ----------------
const neLoading = ref(false);
const neRows = ref([]);
const neTotal = ref(0);
const neQuery = reactive({keyword: '', reasonType: null, deptId: null, pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const loadNoEnroll = async () => {
  neLoading.value = true;
  try {
    const res = await listNoEnrollPage({
      keyword: neQuery.keyword.trim() || undefined,
      reasonType: neQuery.reasonType ?? undefined,
      deptId: neQuery.deptId ?? undefined,
      pageNum: neQuery.pageNum,
      pageSize: neQuery.pageSize,
    });
    if (res.code === 200) {
      neRows.value = res.data?.records || [];
      neTotal.value = Number(res.data?.total || 0);
    }
  } catch (e) {
    console.error(e);
  } finally {
    neLoading.value = false;
  }
};
const resetNoEnroll = () => {
  neQuery.keyword = '';
  neQuery.reasonType = null;
  neQuery.deptId = null;
  neQuery.pageNum = 1;
  loadNoEnroll();
};
const neEditVisible = ref(false);
const neEditRow = ref(null);
const openNeEdit = (row) => {
  neEditRow.value = row;
  neEditVisible.value = true;
};
// ---------------- 页签四：变异分析 ----------------
const anaLoading = ref(false);
const ana = ref(null);
const anaPathwayId = ref(null);
const allPathways = ref([]);
const loadAllPathways = async () => {
  try {
    // 模板已按三甲规模铺到 260+，单页上限 200 不够，循环翻页取全量
    const collected = [];
    let pageNum = 1;
    for (;;) {
      const res = await listPathwayPage({pageNum, pageSize: 200});
      const records = res.code === 200 ? (res.data?.records || []) : [];
      collected.push(...records);
      const total = Number(res.data?.total || 0);
      if (!records.length || collected.length >= total || pageNum >= 50) break;
      pageNum += 1;
    }
    allPathways.value = collected;
  } catch (e) {
    console.error('加载模板列表失败', e);
  }
};
const loadAnalysis = async () => {
  anaLoading.value = true;
  try {
    const res = await getPathwayAnalysis({pathwayId: anaPathwayId.value ?? undefined});
    if (res.code === 200)
      ana.value = res.data;
    
  } catch (e) {
    console.error(e);
    
  } finally {
    anaLoading.value = false;
  }
};
const anaCards = computed(() => [
  {label: '入径人次', value: ana.value?.enrollCount ?? 0, tone: 'text-[#1269B5]'},
  {label: '完成', value: ana.value?.finishCount ?? 0, tone: 'text-emerald-700'},
  {label: '退径', value: ana.value?.abortCount ?? 0, tone: 'text-slate-500'},
  {label: '变异条数', value: ana.value?.varianceCount ?? 0, tone: 'text-amber-600'},
  {label: '完成率(%)', value: ana.value?.finishRate ?? '', tone: 'text-emerald-700'},
  {label: '24h及时率(%)', value: ana.value?.timelyRate ?? '', tone: 'text-sky-700'},
  {label: '不入径登记', value: ana.value?.noEnrollCount ?? 0, tone: 'text-slate-600'},
]);
const onTabChange = (name) => {
  if (name === 'enroll') {
    loadActivePathways();
    loadCandidates();
    loadEnroll();
  } else if (name === 'noenroll') {
    loadNoEnroll();
  } else if (name === 'analysis') {
    loadAllPathways();
    loadAnalysis();
  }
};
onMounted(async () => {
  await loadDicts();
  // 首屏落到「自己有权限的页签」：只有执行权的医生不该先拉一遍模板列表再被切到在径
  await ensurePerms();
  activeTab.value = firstVisibleTab();
  if (activeTab.value === 'templates') {
    await loadTpl();
  } else {
    onTabChange(activeTab.value);
  }
});

// 操作列动作：按行给（同一页面不同状态/角色可用的动作数不同），内联/更多由 OpCell 按 3 个收口
const opActions = (row) => [
  {label: '查看', icon: View, type: 'primary', on: () => openTplView(row)},
  {label: '编辑', icon: Edit, type: 'primary', show: (canEditPathway(row.status)) && (hasPerm('qc:clinicalPath:add')), testid: 'cp-tpl-edit-btn', on: () => openTplEdit(row)},
  {label: '发布', icon: Promotion, type: 'success', show: (canPublish(row.status)) && (hasPerm('qc:clinicalPath:add')), testid: 'cp-tpl-publish-btn', on: () => onPublish(row)},
  {label: '停用', icon: CircleClose, show: (canDeprecate(row.status)) && hasPerm('qc:clinicalPath:add'), testid: 'cp-tpl-deprecate-btn', on: () => onDeprecate(row)},
];
</script>
