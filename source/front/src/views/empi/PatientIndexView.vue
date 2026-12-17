<template>
  <div class="space-y-6">
    <!-- 统计卡片 -->
    <div class="grid grid-cols-2 gap-4 lg:grid-cols-4">
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <p class="text-xs text-slate-500">患者档案总数</p>
        <p class="text-lg font-bold text-slate-900" data-testid="p5-empi-stats-total">
          {{ stats.patientTotal ?? '' }}
        </p>
        <p class="text-[11px] text-slate-400">含已并入主档的影子档案</p>
      </div>
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <p class="text-xs text-slate-500">强重复组（身份证相同）</p>
        <p
            :class="Number(stats.strongDupGroups) > 0 ? 'text-red-600' : 'text-slate-900'"
            class="text-lg font-bold"
            data-testid="p5-empi-stats-dup"
        >
          {{ stats.strongDupGroups ?? '' }}
        </p>
        <p class="text-[11px] text-slate-400">手机号重复不计入（存在多人共用号码）</p>
      </div>
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <p class="text-xs text-slate-500">已并入主档的档案</p>
        <p class="text-lg font-bold text-slate-900" data-testid="p5-empi-stats-shadow">
          {{ stats.mergedCount ?? '' }}
        </p>
        <p class="text-[11px] text-slate-400">可在「合并历史」中撤销</p>
      </div>
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <p class="text-xs text-slate-500">唯一性 / 身份证完整率</p>
        <p class="text-lg font-bold text-slate-900" data-testid="p5-empi-stats-unique">
          {{ stats.uniqueRate ?? '' }}% / {{ stats.idCardCompleteRate ?? '' }}%
        </p>
        <p class="text-[11px] text-slate-400">5 级数据质量门槛 ≥ 80%</p>
      </div>
    </div>

    <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <el-tabs v-model="activeTab">
        <!-- ============ 质量问题清单 ============ -->
        <el-tab-pane label="质量问题" name="quality">
          <p class="mb-3 text-xs text-slate-400">
            先把问题列清楚，再决定处理哪个 —— 点了「去处理」会带着筛选条件跳到对应视图。
          </p>
          <el-table
              v-loading="qualityLoading"
              :data="qualityIssues"
              data-testid="p5-empi-quality"
              size="small"
          >
            <el-table-column label="问题" width="230">
              <template #default="{ row }">
                <el-tag :type="row.strong ? 'danger' : 'warning'" effect="plain" size="small">
                  {{ row.label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="数量" width="110">
              <template #default="{ row }">
                <span :class="Number(row.count) > 0 ? 'font-medium text-slate-900' : 'text-slate-400'">
                  {{ row.count }} {{ row.actionType === 'DUP' ? '组' : '份' }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="这意味着什么" min-width="360" prop="hint" show-overflow-tooltip/>
            <el-table-column fixed="right" label="操作" width="100">
              <template #default="{ row }">
                <el-button v-if="Number(row.count) > 0" link type="primary" @click="openIssue(row)">
                  去处理
                </el-button>
                <span v-else class="text-xs text-slate-300">—</span>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- ============ 疑似重复检测 ============ -->
        <el-tab-pane label="疑似重复检测" name="duplicate">
          <div class="mb-4 flex flex-wrap items-center gap-3">
            <el-input
                v-model="dupKeyword"
                class="!w-72"
                clearable
                data-testid="p5-empi-dup-keyword"
                placeholder="按姓名/患者号/手机号/身份证号过滤"
                @keyup.enter="loadDuplicates"
            >
              <template #prefix>
                <el-icon>
                  <Search/>
                </el-icon>
              </template>
            </el-input>
            <el-button :icon="Search" data-testid="p5-empi-dup-search" type="primary" @click="loadDuplicates">
              检测
            </el-button>
            <el-checkbox v-model="dupNameOnly" data-testid="p5-empi-dup-nameonly">
              含「仅姓名相同」
            </el-checkbox>
            <el-tag
                v-if="dupLevel"
                closable
                data-testid="p5-empi-dup-level"
                size="small"
                type="warning"
                @close="clearDupLevel"
            >
              只看：{{ levelText(dupLevel) }}
            </el-tag>
            <span class="text-xs text-slate-400">
              {{
                dupDetected ? `共 ${groups.length} 组可疑档案（结果是"值得看一眼"，不是"应该合并"）` : '尚未检测'
              }}
            </span>
          </div>

          <p v-if="dupNameOnly" class="mb-3 text-xs text-amber-600">
            仅姓名相同的组量极大（本院 27.8 万份档案里有 3 万余组，因姓名池小），逐组核对没有意义；
            必须配合姓名关键字使用，或直接看身份证 / 手机号 / 姓名+性别+生日三类。
          </p>
          <p v-if="!canMerge" class="mb-3 text-xs text-slate-400">
            当前岗位只有查看权限：合并档案需「患者主索引-修改」，撤销合并需「患者主索引-删除」，
            由病案室 / 信息科执行。
          </p>

          <el-empty
              v-if="!dupDetected && !loading"
              data-testid="p5-empi-dup-guide"
              description="点「检测」开始扫描：默认按身份证 / 手机号 / 姓名+性别+生日三种组合查重"
          />
          <el-empty
              v-else-if="!loading && groups.length === 0"
              data-testid="p5-empi-dup-empty"
              description="没有发现可疑的重复档案"
          />

          <div class="space-y-4" data-testid="p5-empi-groups">
            <div
                v-for="(g, gi) in groups"
                :key="g.groupKey"
                :data-testid="`p5-empi-group-${gi}`"
                class="rounded-lg border border-slate-200"
            >
              <div class="flex flex-wrap items-center gap-2 border-b border-slate-100 bg-slate-50 px-4 py-2">
                <el-tag :data-testid="`p5-empi-group-level-${gi}`" :type="levelTagType(g.matchLevel)" size="small">
                  {{ g.matchLevelText }}
                </el-tag>
                <span v-if="g.strong" class="text-xs font-medium text-red-600">强依据</span>
                <span class="text-xs text-slate-500">{{ g.members.length }} 份档案</span>
                <span :data-testid="`p5-empi-group-evidence-${gi}`" class="text-xs text-slate-400">
                  依据：{{ g.matchEvidence }}
                </span>
                <div class="ml-auto">
                  <el-button
                      v-perm="'patient:empi:edit'"
                      :data-testid="`p5-empi-group-merge-${gi}`"
                      :icon="Link"
                      size="small"
                      type="primary"
                      @click="openMerge(g)"
                  >
                    合并档案
                  </el-button>
                </div>
              </div>
              <div
                  :class="g.strong ? 'text-slate-600' : 'bg-amber-50 text-amber-700'"
                  :data-testid="`p5-empi-group-tip-${gi}`"
                  class="flex items-start gap-2 px-4 py-2 text-xs"
              >
                <el-icon v-if="!g.strong" class="mt-0.5 shrink-0">
                  <WarnTriangleFilled/>
                </el-icon>
                <span>{{ g.tip }}</span>
              </div>
              <el-table :data="g.members" class="w-full" size="small">
                <el-table-column label="患者号" prop="patientNo" width="140"/>
                <el-table-column label="姓名" prop="patientName" width="140"/>
                <el-table-column label="性别/年龄" width="100">
                  <template #default="{ row }">{{ row.genderText }} / {{ row.age ?? '' }}</template>
                </el-table-column>
                <el-table-column label="身份证号" min-width="180" prop="idCard">
                  <template #default="{ row }">
                    <span :class="row.idCard ? '' : 'text-slate-300'">{{ row.idCard || '（空）' }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="手机号" prop="phone" width="130">
                  <template #default="{ row }">
                    <span :class="row.phone ? '' : 'text-slate-300'">{{ row.phone || '（空）' }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="档案完整度" width="130">
                  <template #default="{ row }">
                    <span :class="row.completeRate >= 80 ? 'text-emerald-600' : 'text-amber-600'">
                      {{ row.completeRate }}%（缺 {{ row.missingFields?.length || 0 }} 项）
                    </span>
                  </template>
                </el-table-column>
                <el-table-column label="业务数据" width="110">
                  <template #default="{ row }">{{ row.totalDataCount }} 条</template>
                </el-table-column>
                <el-table-column fixed="right" label="操作" width="190">
                  <template #default="{ row }">
                    <el-button :icon="View" link type="primary" @click="openDetail(row)">详情</el-button>
                    <!-- 360 全景时间轴：只在患者上下文打开，不做独立菜单入口 -->
                    <el-button :icon="DataLine" link type="primary" @click.stop="openCdr(row)">360</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </div>
        </el-tab-pane>

        <!-- ============ 档案列表 ============ -->
        <el-tab-pane label="档案列表" name="list">
          <div class="mb-4 flex flex-wrap items-center gap-3">
            <el-input
                v-model="listQuery.keyword"
                class="!w-72"
                clearable
                data-testid="p5-empi-list-keyword"
                placeholder="按姓名/患者号/手机号/身份证号搜索"
                @keyup.enter="listQuery.pageNum = 1; loadList()"
            >
              <template #prefix>
                <el-icon>
                  <Search/>
                </el-icon>
              </template>
            </el-input>
            <el-checkbox
                v-model="listQuery.includeShadow"
                data-testid="p5-empi-include-shadow"
                @change="listQuery.pageNum = 1; loadList()"
            >
              包含已并入主档的影子档案
            </el-checkbox>
            <el-button :icon="Search" data-testid="p5-empi-list-search" type="primary"
                       @click="listQuery.pageNum = 1; loadList()">
              搜索
            </el-button>
            <el-tag
                v-if="listQuery.missingIdCard"
                closable
                data-testid="p5-empi-list-missing"
                size="small"
                type="warning"
                @close="clearMissingFilter"
            >
              只看：缺身份证号（{{ total }} 份）
            </el-tag>
          </div>

          <el-table v-if="listLoaded" v-loading="loading" :data="rows" data-testid="p5-empi-table" size="small" data-fill-table :height="tableMaxHeight">
            <el-table-column label="患者号" prop="patientNo" width="140"/>
            <el-table-column label="姓名" prop="patientName" width="130"/>
            <el-table-column label="性别/年龄" width="100">
              <template #default="{ row }">{{ row.genderText }} / {{ row.age ?? '' }}</template>
            </el-table-column>
            <el-table-column label="身份证号" min-width="170" prop="idCard">
              <template #default="{ row }">
                <span :class="row.idCard ? '' : 'text-slate-300'">{{ row.idCard || '（空）' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="手机号" prop="phone" width="130"/>
            <el-table-column label="档案完整度" width="140">
              <template #default="{ row }">
                <span :class="row.completeRate >= 80 ? 'text-emerald-600' : 'text-amber-600'">
                  {{ row.completeRate }}%
                </span>
              </template>
            </el-table-column>
            <el-table-column label="主索引" width="150">
              <template #default="{ row }">
                <el-tag v-if="Number(row.mergeStatus) === 1" size="small" type="warning">
                  已并入 {{ row.masterNo }}
                </el-tag>
                <el-tag v-else-if="Number(row.shadowCount) > 0" size="small" type="success">
                  主档（含 {{ row.shadowCount }} 份影子）
                </el-tag>
                <span v-else class="text-xs text-slate-400">主档</span>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="190">
              <template #default="{ row }">
                <el-button :icon="View" link type="primary" @click="openDetail(row)">详情</el-button>
                <el-button :icon="DataLine" link type="primary" @click.stop="openCdr(row)">360</el-button>
              </template>
            </el-table-column>
          </el-table>

          <!-- 不默认铺开全量：27.8 万份档案按页翻没有意义，也让首屏卡在 COUNT 上 -->
          <el-empty
              v-if="!listLoaded"
              data-testid="p5-empi-list-guide"
              :description="`共 ${stats.patientTotal ?? '—'} 份档案。输入姓名 / 患者号 / 手机号 / 身份证号后查询，不默认铺开全量。`"
          />

          <div v-if="listLoaded" class="mt-4 flex justify-end">
            <el-pagination
                v-model:current-page="listQuery.pageNum"
                v-model:page-size="listQuery.pageSize"
                :page-sizes="PAGE_SIZES"
                :total="total"
                layout="total, sizes, prev, pager, next"
                @current-change="loadList"
                @size-change="loadList"
            />
          </div>
        </el-tab-pane>

        <!-- ============ 合并历史 ============ -->
        <el-tab-pane label="合并历史" name="logs">
          <div class="mb-4 flex flex-wrap items-center gap-3">
            <el-input
                v-model="logQuery.keyword"
                class="!w-72"
                clearable
                data-testid="p5-empi-log-keyword"
                placeholder="按合并单号/患者号/姓名搜索"
                @keyup.enter="logQuery.pageNum = 1; loadLogs()"
            >
              <template #prefix>
                <el-icon>
                  <Search/>
                </el-icon>
              </template>
            </el-input>
            <el-button :icon="Search" type="primary" @click="logQuery.pageNum = 1; loadLogs()">搜索</el-button>
            <span class="text-xs text-slate-400">审计只增不删：已撤销的记录仍在这里</span>
          </div>

          <el-table v-loading="loading" :data="logs" data-testid="p5-empi-log-table" size="small" data-fill-table :height="tableMaxHeight">
            <el-table-column label="合并单号" prop="mergeNo" width="150"/>
            <el-table-column label="主档（保留）" min-width="170">
              <template #default="{ row }">{{ row.masterNo }} {{ row.masterName }}</template>
            </el-table-column>
            <el-table-column label="被并档案" min-width="170">
              <template #default="{ row }">{{ row.mergedNo }} {{ row.mergedName }}</template>
            </el-table-column>
            <el-table-column label="匹配级别" width="190">
              <template #default="{ row }">
                <el-tag :type="levelTagType(row.matchType)" size="small">{{ row.matchTypeText }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="理由" min-width="200" prop="reason" show-overflow-tooltip/>
            <el-table-column label="操作人" prop="operatorName" width="100"/>
            <el-table-column label="合并时间" prop="mergeTime" width="160"/>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="Number(row.logStatus) === 1 ? 'success' : 'info'" size="small">
                  {{ row.logStatusText }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="90">
              <template #default="{ row, $index }">
                <el-button
                    v-if="row.canRevert"
                    v-perm="'patient:empi:delete'"
                    :data-testid="`p5-empi-log-revert-${$index}`"
                    :icon="RefreshLeft"
                    link
                    type="danger"
                    @click="handleRevert(row)"
                >
                  撤销
                </el-button>
                <span v-else class="text-xs text-slate-300">—</span>
              </template>
            </el-table-column>
          </el-table>

          <div class="mt-4 flex justify-end">
            <el-pagination
                v-model:current-page="logQuery.pageNum"
                v-model:page-size="logQuery.pageSize"
                :total="logTotal"
                layout="total, prev, pager, next"
                @current-change="loadLogs"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- ============ 合并弹窗 ============ -->
    <el-dialog v-model="mergeVisible" data-testid="p5-empi-merge-dialog" title="合并患者档案" width="720px">
      <div class="space-y-4">
        <el-alert
            v-if="currentGroup && !currentGroup.strong"
            :closable="false"
            :title="currentGroup.matchLevelText"
            show-icon
            type="warning"
        >
          <template #default>
            <span class="text-xs">{{ currentGroup.tip }}</span>
          </template>
        </el-alert>

        <div>
          <p class="mb-1 text-sm font-medium text-slate-700">主档（保留，{{
              currentGroup?.strong ? '建议选有业务数据的那份' : '必须是核实为同一人的那份'
            }}）</p>
          <el-select v-model="mergeForm.masterId" class="!w-full" data-testid="p5-empi-merge-master">
            <el-option
                v-for="m in currentGroup?.members || []"
                :key="m.id"
                :label="memberLabel(m)"
                :value="String(m.id)"
            />
          </el-select>
        </div>

        <div>
          <p class="mb-1 text-sm font-medium text-slate-700">被并档案（合并后在册状态失效）</p>
          <el-select v-model="mergeForm.mergedId" class="!w-full" data-testid="p5-empi-merge-merged">
            <el-option
                v-for="m in (currentGroup?.members || []).filter((x: any) => String(x.id) !== mergeForm.masterId)"
                :key="m.id"
                :label="memberLabel(m)"
                :value="String(m.id)"
            />
          </el-select>
        </div>

        <div>
          <p class="mb-1 text-sm font-medium text-slate-700">
            合并理由（至少 {{ currentLevel?.minReasonLength ?? 10 }} 字，将写入审计）
          </p>
          <el-input
              v-model="mergeForm.reason"
              :placeholder="
              currentGroup?.strong
                ? '例如：同一患者两次建档，身份证号一致'
                : '写清是谁、依据什么材料核实的 —— 仅凭同名或同手机号不足以合并'
            "
              :rows="3"
              data-testid="p5-empi-merge-reason"
              type="textarea"
          />
        </div>

        <el-checkbox v-model="mergeForm.fillBlank" data-testid="p5-empi-merge-fillblank">
          把被并档案"有值而主档为空"的关键字段补全到主档（默认不补，只建立归属关系）
        </el-checkbox>

        <p class="text-xs text-slate-500">
          合并后：被并档案在主档下失效，但它的挂号/病历/收费等记录
          <span class="font-medium">原地保留</span>，查询时按主档归并显示 —— 不会搬动或删除任何业务数据。
        </p>
      </div>
      <template #footer>
        <el-button
            v-perm="'patient:empi:edit'"
            :loading="mergeSubmitting"
            data-testid="p5-empi-merge-submit"
            type="primary"
            @click="submitMerge"
        >
          确认合并
        </el-button>
        <el-button @click="mergeVisible = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- ============ 详情抽屉（已拆至 PatientIndexDetail.vue，组件按 id 自取详情） ============ -->
    <PatientIndexDetail v-model="detailVisible" :id="detailId"/>

    <!-- 360 全景时间轴：从主索引行打开，看这个人完整的就诊链路 -->
    <PatientCdrDialog v-model="cdrVisible" :patient-id="cdrPatientId"/>
  </div>
</template>

<script setup>
/**
 * 患者主索引（EMPI / P5.1）
 *
 * 这个页面对应「临床数据整合」这个功能角色：把多来源建档产生的重复档案找出来，
 * 由人确认后建立主索引关系。
 *
 * 三条必须写在页面上的口径（否则使用者会误以为系统会自动帮他合并）：
 *   - 这里**不做自动合并**，只把可疑组合摆出来让人判断；
 *   - 合并**不搬业务数据**，只是让系统知道"这两份是同一个人"；
 *   - 合并**可撤销**，所以每次合并都要求写清依据。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {Link, RefreshLeft, Search, WarnTriangleFilled, View, DataLine} from '@element-plus/icons-vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {hasPerm} from '@/lib/perm';
import {
  getDuplicateGroups,
  getMergeLogList,
  getPatientIndexDict,
  getPatientIndexList,
  getPatientIndexStats,
  getQualityIssues,
  mergePatientIndex,
  revertPatientMerge,
} from '@/api/patientIndex';
import PatientIndexDetail from './PatientIndexDetail.vue';
import PatientCdrDialog from '@/components/his/PatientCdrDialog.vue';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const activeTab = ref('quality');
const loading = ref(false);
// ---------- 质量问题清单 ----------
const qualityIssues = ref([]);
const qualityLoading = ref(false);
const loadQuality = async () => {
  qualityLoading.value = true;
  try {
    const res = await getQualityIssues();
    qualityIssues.value = res.data || [];
  } finally {
    qualityLoading.value = false;
  }
};
/**
 * 从问题清单跳转：重复类 → 检测页并按级别过滤；缺证件 → 档案列表只看无证件的档。
 * 跳过去要"直接看到结果"，所以这里必须主动拉一次，而不是只切标签。
 */
const openIssue = async (row) => {
  if (row.actionType === 'DUP') {
    dupLevel.value = row.level;
    dupKeyword.value = '';
    dupNameOnly.value = false;
    activeTab.value = 'duplicate';
    await loadDuplicates();
    return;
  }
  listQuery.keyword = '';
  listQuery.missingIdCard = true;
  listQuery.pageNum = 1;
  activeTab.value = 'list';
  await loadList();
};
// ---------- 字典 ----------
const levelMap = ref({});
const profileFields = ref({});
const loadDict = async () => {
  const res = await getPatientIndexDict();
  const map = {};
  (res.data?.matchLevels || []).forEach((l) => {
    map[l.code] = {text: l.text, strong: l.strong, minReasonLength: l.minReasonLength};
  });
  levelMap.value = map;
  profileFields.value = res.data?.profileFields || {};
};
// ---------- 概览 ----------
const stats = ref({});
const loadStats = async () => {
  const res = await getPatientIndexStats();
  stats.value = res.data || {};
};
// ---------- 疑似重复检测 ----------
const groups = ref([]);
const dupKeyword = ref('');
const dupNameOnly = ref(false);
/** 从问题清单带过来的级别筛选（null = 不筛） */
const dupLevel = ref(null);
/** 是否已点过"检测"：区分"还没扫"和"扫了没有"，两种空态文案不同 */
const dupDetected = ref(false);
const levelText = (lv) => levelMap.value[lv]?.text || '';
const clearDupLevel = () => {
  dupLevel.value = null;
  loadDuplicates();
};
const loadDuplicates = async () => {
  loading.value = true;
  try {
    const res = await getDuplicateGroups({
      keyword: dupKeyword.value || undefined,
      nameOnly: dupNameOnly.value,
      matchLevel: dupLevel.value || undefined,
    });
    groups.value = res.data || [];
    dupDetected.value = true;
  } finally {
    loading.value = false;
  }
};
const levelTagType = (level) => level === 1 ? 'danger' : level === 2 ? 'warning' : level === 3 ? 'info' : 'info';
/** 合并属业务写操作：系统管理员按 557 只保留只读码，页面要说清"为什么看不到合并按钮" */
const canMerge = computed(() => hasPerm('patient:empi:edit'));
// ---------- 档案列表 ----------
const listQuery = reactive({
  keyword: '',
  includeShadow: false,
  missingIdCard: false,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const rows = ref([]);
const total = ref(0);
/** 是否查过一次：27.8 万份档案不默认铺开，也避免首屏卡在 COUNT 上 */
const listLoaded = ref(false);
const loadList = async () => {
  loading.value = true;
  try {
    const res = await getPatientIndexList({...listQuery});
    rows.value = res.data?.records || [];
    total.value = Number(res.data?.total || 0);
    listLoaded.value = true;
  } finally {
    loading.value = false;
  }
};
const clearMissingFilter = () => {
  listQuery.missingIdCard = false;
  listQuery.pageNum = 1;
  loadList();
};
// ---------- 合并历史 ----------
const logs = ref([]);
const logQuery = reactive({keyword: '', pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const logTotal = ref(0);
const loadLogs = async () => {
  loading.value = true;
  try {
    const res = await getMergeLogList({...logQuery});
    logs.value = res.data?.records || [];
    logTotal.value = Number(res.data?.total || 0);
  } finally {
    loading.value = false;
  }
};
// ---------- 合并弹窗 ----------
const mergeVisible = ref(false);
const mergeSubmitting = ref(false);
const mergeForm = reactive({
  masterId: '',
  mergedId: '',
  reason: '',
  fillBlank: false,
});
const currentGroup = ref(null);
const memberLabel = (m) => `${m.patientNo} ${m.patientName}（${m.genderText || ''}${m.age != null ? ' ' + m.age + '岁' : ''}｜数据 ${m.totalDataCount} 条｜档案完整度 ${m.completeRate}%）`;
const openMerge = (group, masterId, mergedId) => {
  currentGroup.value = group;
  const members = group.members || [];
  // 默认主档 = 数据量最大的那份（数据在谁名下，就保留谁）
  mergeForm.masterId = masterId || (members[0] ? String(members[0].id) : '');
  const others = members.filter((m) => String(m.id) !== mergeForm.masterId);
  mergeForm.mergedId = mergedId || (others[0] ? String(others[0].id) : '');
  mergeForm.reason = '';
  mergeForm.fillBlank = false;
  mergeVisible.value = true;
};
const currentLevel = computed(() => {
  const g = currentGroup.value;
  if (!g)
    return null;
  // 选定的两方之间的真实级别以服务端为准，这里只用于展示"至少要写多少字"
  return levelMap.value[g.matchLevel] || null;
});
const submitMerge = async () => {
  if (!mergeForm.masterId || !mergeForm.mergedId) {
    ElMessage.warning('请选择主档与被并档案');
    return;
  }
  if (mergeForm.masterId === mergeForm.mergedId) {
    ElMessage.warning('主档与被并档案不能是同一份');
    return;
  }
  const minLen = currentLevel.value?.minReasonLength ?? 10;
  if ((mergeForm.reason || '').trim().length < minLen) {
    ElMessage.warning(`当前匹配级别的合并理由至少 ${minLen} 个字（越弱的依据越要写清是谁、依据什么核实的）`);
    return;
  }
  mergeSubmitting.value = true;
  try {
    const res = await mergePatientIndex({...mergeForm});
    ElMessage.success(`合并完成：${res.data?.mergedNo} 并入 ${res.data?.masterNo}，级别「${res.data?.matchTypeText}」。已写入审计，可撤销。`);
    mergeVisible.value = false;
    // 只刷新"本来就在看"的卡片：没查过的列表不因为合并过一次就突然铺开全量
    await loadStats();
    await loadQuality();
    await loadLogs();
    if (dupDetected.value) {
      await loadDuplicates();
    }
    if (listLoaded.value) {
      await loadList();
    }
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    mergeSubmitting.value = false;
  }
};
// ---------- 撤销 ----------
const handleRevert = async (log) => {
  try {
    const {value} = await ElMessageBox.prompt(`将把 ${log.mergedNo} ${log.mergedName} 从主档 ${log.masterNo} ${log.masterName} 中撤出，` +
        `该档案重新在册。请填写撤销理由：`, '撤销合并', {
      inputPlaceholder: '例如：核实后确认是两个人，误合并',
      inputValidator: (v) => !!v?.trim() || '撤销理由必填'
    });
    await revertPatientMerge({logId: log.id, revertReason: value});
    ElMessage.success('已撤销合并，档案重新在册');
    await loadStats();
    await loadQuality();
    await loadLogs();
    if (dupDetected.value) {
      await loadDuplicates();
    }
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
// ---------- 详情抽屉（已拆至 PatientIndexDetail.vue，组件按 id 自取详情） ----------
const detailVisible = ref(false);
const detailId = ref(null);
const openDetail = (row) => {
  detailId.value = row.id;
  detailVisible.value = true;
};
// 360 全景时间轴：从主索引行直入，患者由 row.id 带入
const cdrVisible = ref(false);
const cdrPatientId = ref(null);
const openCdr = (row) => {
  cdrPatientId.value = row.id;
  cdrVisible.value = true;
};
// ---------- 初始化 ----------
// 进页面只取"轻"的三项（字典 / 概览 / 合并历史）。
// 重复检测与档案列表都要扫全表，不能跟着挂载一起发：27.8 万份档案时
// 首屏会被查重拖到好几秒，而使用者第一眼要的只是"现在有多少档、有多少已合并"。
onMounted(async () => {
  await loadDict();
  await Promise.all([loadStats(), loadQuality(), loadLogs()]);
});
</script>
