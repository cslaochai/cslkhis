<template>
  <div class="ai-admin">
    <el-tabs v-model="activeTab">
      <!-- ============ 知识库问答 ============ -->
      <el-tab-pane label="知识库问答" name="qa">
        <el-card shadow="never">
          <div class="flex gap-2 mb-4">
            <el-input v-model="kQuestion" clearable maxlength="200"
                      placeholder="问院内制度/就诊须知/检查注意事项" @keyup.enter="askK()"/>
            <el-button :loading="kLoading" type="primary" @click="askK()">提问</el-button>
          </div>
          <template v-if="kResult">
            <el-alert v-if="kResult.degraded" :closable="false" :description="kResult.degradeReason"
                      class="mb-3" show-icon title="未经过大模型，以下为知识库原文片段" type="warning"/>
            <div class="text-base leading-relaxed mb-4">{{ kResult.answer }}</div>
            <div v-if="kResult.sources?.length" class="border-t pt-3">
              <p class="text-sm text-gray-500 mb-2">引用来源（{{ kResult.sources.length }}）</p>
              <div v-for="(s, i) in kResult.sources" :key="i" class="border rounded p-3 mb-2">
                <div class="flex items-center gap-2 mb-1">
                  <span class="font-medium">{{ s.docTitle }}</span>
                  <el-tag v-if="s.category" size="small" effect="plain">{{ s.category }}</el-tag>
                </div>
                <p class="text-sm text-gray-600">{{ s.snippet }}</p>
              </div>
            </div>
            <p class="text-xs text-gray-400 mt-3">耗时 {{ kResult.latencyMs }} ms · 知识库问答只做科普解释，不做医疗判定</p>
          </template>
        </el-card>
      </el-tab-pane>

      <!-- ============ 提示词管理 ============ -->
      <el-tab-pane label="提示词管理" name="prompt">
        <el-card class="query-card mb-3" shadow="never">
          <el-form inline>
            <el-form-item label="关键词">
              <el-input v-model="promptQuery.keyword" clearable placeholder="模板名" style="width:200px" @keyup.enter="searchPromptList"/>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="searchPromptList">查询</el-button>
              <el-button @click="resetPromptSearch">重置</el-button>
            </el-form-item>
          </el-form>
        </el-card>
        <el-card class="table-card" shadow="never">
          <el-table v-loading="promptLoading" :data="promptRows" stripe data-fill-table :height="tableMaxHeight">
            <el-table-column label="模板编码" prop="templateCode" min-width="180"/>
            <el-table-column label="模板名称" prop="templateName" min-width="180"/>
            <el-table-column label="当前生效版本" width="200" align="center">
              <template #default="{ row }">
                <el-tag size="small">v{{ row.version }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="修改人备注" prop="remark" min-width="200" show-overflow-tooltip/>
            <el-table-column label="更新时间" width="200">
              <template #default="{ row }">{{ formatT(row.updateTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="140" align="center">
              <template #default="{ row }">
                <el-button :icon="View" link type="primary" @click.stop="openPromptDetail(row)">详细</el-button>
                <el-button :icon="Edit" link type="primary" @click.stop="openPromptEdit(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="list-footer flex items-center justify-end mt-3">
            <el-pagination v-model:current-page="promptQuery.pageNum" v-model:page-size="promptQuery.pageSize"
                           :page-sizes="PAGE_SIZES" :total="promptTotal"
                           layout="total, sizes, prev, pager, next, jumper"
                           @current-change="loadPromptList" @size-change="searchPromptList"/>
          </div>
        </el-card>

        <!-- 详情弹框：左侧历史版本，右侧内容 -->
        <el-dialog v-model="promptDialogVisible" :title="currentPromptName" width="60%" top="8vh">
          <template #header>
            <span style="font-weight:600;">{{ currentPromptName }}
              <el-tag v-if="currentVersionRow?.isActive === 1" type="success" size="small" style="margin-left:8px;">当前生效</el-tag>
            </span>
          </template>
          <div class="prompt-layout">
            <div style="width:240px; flex-shrink:0; border-right:1px solid var(--el-border-color-lighter); padding-right:12px;">
              <div style="font-weight:600; margin-bottom:8px;">历史版本</div>
              <el-scrollbar height="450px">
                <div v-for="v in promptHistory" :key="v.id"
                     class="prompt-item" :class="{active: v.id === currentVersionRow?.id}"
                     @click="switchVersion(v)">
                  <div style="font-weight:600;">v{{ v.version }}
                    <el-tag v-if="v.isActive === 1" size="small" type="success" style="margin-left:4px;">生效</el-tag>
                  </div>
                  <div style="font-size:12px; color:#9ca3af; margin-top:2px;">{{ formatT(v.updateTime) }}</div>
                  <div v-if="v.remark" style="font-size:12px; color:#6b7280; margin-top:2px;">{{ v.remark }}</div>
                  <el-button v-if="v.isActive !== 1" size="small" type="warning" plain style="margin-top:4px;"
                             @click.stop="activateVersion(v)">切回此版本</el-button>
                </div>
              </el-scrollbar>
            </div>
            <div style="flex:1; padding-left:16px;">
              <div style="margin-bottom:10px;">v{{ currentVersionRow?.version }} 内容</div>
              <el-input v-model="currentPromptContent" type="textarea" :rows="18"
                        :readonly="!editingPrompt"
                        style="font-family: monospace; font-size:13px;"/>
              <template v-if="editingPrompt">
                <div style="margin-top:10px;">
                  <div style="font-size:13px; margin-bottom:4px;">备注（本次改了什么）</div>
                  <el-input v-model="promptRemark" type="textarea" :rows="3" placeholder="备注"/>
                </div>
                <div style="margin-top:12px; text-align:right;">
                  <el-button type="primary" :loading="promptSaving" @click="savePrompt">保存新版本</el-button>
                  <el-button @click="promptDialogVisible = false">取消</el-button>
                </div>
              </template>
            </div>
          </div>
        </el-dialog>
      </el-tab-pane>

      <!-- ============ 知识库管理 ============ -->
      <el-tab-pane v-if="canManage" label="知识库管理" name="manage">
        <el-card class="query-card mb-3" shadow="never">
          <div class="flex items-start justify-between gap-4">
            <el-form :model="docQuery" inline>
              <el-form-item label="标题">
                <el-input v-model="docQuery.title" clearable placeholder="按标题搜索" style="width: 200px" @keyup.enter="searchDocs"/>
              </el-form-item>
              <el-form-item>
                <el-button :icon="Search" type="primary" @click="searchDocs">搜索</el-button>
                <el-button :icon="Refresh" @click="resetDoc">重置</el-button>
              </el-form-item>
            </el-form>
            <div class="flex shrink-0 items-start gap-2">
              <el-button :icon="Plus" type="primary" @click="openIngest">录入文档</el-button>
              <el-button plain @click="seedCorpus">灌入示例</el-button>
            </div>
          </div>
        </el-card>

        <el-card class="table-card" shadow="never">
          <el-table v-loading="docLoading" :data="docRows" stripe data-fill-table :height="tableMaxHeight">
            <el-table-column label="标题" prop="title" min-width="200" show-overflow-tooltip/>
            <el-table-column label="分类" prop="category" min-width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ row.category || '' }}</template>
            </el-table-column>
            <el-table-column label="内容来源" prop="sourceName" min-width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ row.sourceName || '' }}</template>
            </el-table-column>
            <el-table-column label="版本" prop="version" min-width="70" align="center"/>
            <el-table-column label="来源" min-width="90" align="center">
              <template #default="{ row }">{{ sourceTypeText(row.sourceType) }}</template>
            </el-table-column>
            <el-table-column label="索引" min-width="110" align="center">
              <template #default="{ row }">
                <el-progress v-if="rebuildMap[row.id]?.running" :percentage="rebuildMap[row.id].progress" :stroke-width="6"
                             style="width: 84px; margin: 0 auto;"/>
                <el-tag v-else-if="!row.chunkCount" size="small" type="info">未索引</el-tag>
                <span v-else>{{ row.chunkCount }} 块</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" min-width="80" align="center">
              <template #default="{ row }">
                <el-tag :type="row.status === 0 ? 'success' : 'info'" size="small">{{ row.status === 0 ? '正常' : '停用' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="创建时间" prop="createTime" min-width="160"/>
            <el-table-column fixed="right" label="操作" width="250" align="center">
              <template #default="{ row }">
                <el-button :icon="Edit" link type="primary" @click.stop="openDocEdit(row)">编辑</el-button>
                <el-button :icon="VideoPlay" v-if="rebuildMap[row.id]?.running" disabled link type="primary">重建中 {{ rebuildMap[row.id].progress }}%</el-button>
                <el-button :icon="Refresh" v-else link type="primary" @click.stop="startRebuild(row)">重建索引</el-button>
                <el-dropdown trigger="click">
                  <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                    更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
                  </el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                    <el-dropdown-item
                        :icon="row.status === 0 ? CircleClose : CircleCheck"
                        @click.stop="toggleStatus(row)"
                        divided
                    >{{ row.status === 0 ? '停用' : '启用' }}</el-dropdown-item>
                    <el-dropdown-item
                        :icon="Delete"
                        @click="removeDoc(row)"
                    ><span style="color: var(--el-color-danger)">删除</span></el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </template>
            </el-table-column>
          </el-table>
          <div class="list-footer flex items-center justify-end mt-3">
            <el-pagination v-model:current-page="docQuery.pageNum" v-model:page-size="docQuery.pageSize"
                           :page-sizes="PAGE_SIZES" :total="docTotal"
                           layout="total, sizes, prev, pager, next, jumper"
                           @size-change="onDocSizeChange" @current-change="loadDocs"/>
          </div>
        </el-card>
      </el-tab-pane>

      <!-- ============ 问答观测 ============ -->
      <el-tab-pane v-if="canManage" label="问答观测" name="obs">
        <el-card class="query-card mb-3" shadow="never">
          <div class="flex items-start justify-between gap-4">
            <el-form :model="obsQuery" inline>
              <el-form-item label="问题">
                <el-input v-model="obsQuery.question" clearable placeholder="问题关键词" style="width: 200px" @keyup.enter="searchObs"/>
              </el-form-item>
              <el-form-item label="回答方式">
                <el-select v-model="obsQuery.degraded" :fit-input-width="false" clearable style="width: 120px">
                  <el-option label="全部" value="ALL"/>
                  <el-option label="正常（模型回答）" :value="0"/>
                  <el-option label="降级（原文片段）" :value="1"/>
                </el-select>
              </el-form-item>
              <el-form-item label="用户反馈">
                <el-select v-model="obsQuery.feedback" :fit-input-width="false" clearable style="width: 120px">
                  <el-option label="全部" value="ALL"/>
                  <el-option label="未反馈" :value="0"/>
                  <el-option label="有用" :value="1"/>
                  <el-option label="无用" :value="2"/>
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-button :icon="Search" type="primary" @click="searchObs">查询</el-button>
                <el-button :icon="Refresh" @click="resetObs">重置</el-button>
              </el-form-item>
            </el-form>
          </div>
        </el-card>

        <el-card class="table-card" shadow="never">
          <el-table v-loading="obsLoading" :data="obsRows" stripe data-fill-table :height="tableMaxHeight">
            <el-table-column label="提问时间" prop="createTime" min-width="150"/>
            <el-table-column label="问题" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ row.question }}</template>
            </el-table-column>
            <el-table-column label="回答" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">
                <el-link type="primary" @click="openObs(row)">{{ (row.answer || '').slice(0, 80) }}</el-link>
              </template>
            </el-table-column>
            <el-table-column label="命中文档" min-width="160">
              <template #default="{ row }">
                <template v-if="row.hitDocs">
                  <el-tag v-for="(d, i) in row.hitDocs.split(';')" :key="i" size="small" effect="plain" class="mr-1 mb-1">{{ d }}</el-tag>
                </template>
                <span v-else class="text-gray-400 text-sm">无</span>
              </template>
            </el-table-column>
            <el-table-column label="命中块" prop="hitCount" width="70" align="center"/>
            <el-table-column label="耗时" width="90" align="right">
              <template #default="{ row }">{{ row.latencyMs }} ms</template>
            </el-table-column>
            <el-table-column label="回答方式" width="90" align="center">
              <template #default="{ row }">
                <el-tag :type="row.degraded === 1 ? 'warning' : 'success'" size="small">
                  {{ row.degraded === 1 ? '降级' : '模型' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="提问人" prop="operatorName" min-width="90">
              <template #default="{ row }">{{ row.operatorName || '' }}</template>
            </el-table-column>
            <el-table-column label="反馈" width="130" align="center">
              <template #default="{ row }">
                <el-button link :type="row.feedback === 1 ? 'primary' : 'default'" @click="feedbackObs(row, 1)">有用</el-button>
                <el-button link :type="row.feedback === 2 ? 'danger' : 'default'" @click="feedbackObs(row, 2)">无用</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="list-footer flex items-center justify-end mt-3">
            <el-pagination v-model:current-page="obsQuery.pageNum" v-model:page-size="obsQuery.pageSize"
                           :page-sizes="PAGE_SIZES" :total="obsTotal"
                           layout="total, sizes, prev, pager, next, jumper"
                           @size-change="onObsSizeChange" @current-change="loadObs"/>
          </div>
        </el-card>

        <!-- 回答详情 -->
        <el-dialog v-model="obsVisible" :title="'问答记录 · ' + (obsRow?.createTime || '')" width="680px" append-to-body>
          <div v-if="obsRow" class="obs-detail">
            <div class="obs-block">
              <div class="obs-label">问题</div>
              <div class="obs-text">{{ obsRow.question }}</div>
            </div>
            <div class="obs-block">
              <div class="obs-label">回答</div>
              <div class="obs-text obs-answer">{{ obsRow.answer }}</div>
            </div>
            <div class="obs-block">
              <div class="obs-label">命中文档</div>
              <div v-if="obsRow.hitDocs">
                <el-tag v-for="(d, i) in obsRow.hitDocs.split(';')" :key="i" size="small" effect="plain" class="mr-1 mb-1">{{ d }}</el-tag>
              </div>
              <span v-else class="text-gray-400">无</span>
            </div>
            <div class="obs-meta">
              <el-tag :type="obsRow.degraded === 1 ? 'warning' : 'success'" size="small">
                {{ obsRow.degraded === 1 ? '降级' : '模型回答' }}
              </el-tag>
              <span v-if="obsRow.degradeReason" class="obs-reason">{{ obsRow.degradeReason }}</span>
              <span>命中 {{ obsRow.hitCount }} 块 · {{ obsRow.latencyMs }} ms</span>
              <span>提问人：{{ obsRow.operatorName || '' }}</span>
            </div>
          </div>
        </el-dialog>
      </el-tab-pane>

      <!-- ============ 评测中心 ============ -->
      <el-tab-pane v-if="canManage" label="评测中心" name="eval">
        <!-- 评测用例 -->
        <el-card class="query-card mb-3" shadow="never">
          <div class="flex items-center justify-between mb-3">
            <span class="card-title">评测用例</span>
            <div class="flex gap-2">
              <el-button :loading="evalRunning" type="primary" @click="runEval">运行评测</el-button>
              <el-button :icon="Plus" @click="openEvalCaseEdit()">新增用例</el-button>
            </div>
          </div>
          <el-table v-loading="evalCaseLoading" :data="evalCaseRows" stripe>
            <el-table-column label="评测问题" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">{{ row.question }}</template>
            </el-table-column>
            <el-table-column label="期望命中文档" min-width="220">
              <template #default="{ row }">
                <template v-if="row.expectedDocTitles">
                  <el-tag v-for="(d, i) in row.expectedDocTitles.split(';')" :key="i" size="small" effect="plain" class="mr-1 mb-1">{{ d }}</el-tag>
                </template>
                <span v-else class="text-gray-400 text-sm">{{ row.expectedDocIds }}</span>
              </template>
            </el-table-column>
            <el-table-column label="说明" prop="remark" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ row.remark || '' }}</template>
            </el-table-column>
            <el-table-column label="创建时间" prop="createTime" min-width="150"/>
            <el-table-column label="操作" width="110" align="center">
              <template #default="{ row }">
                <el-button :icon="Edit" link type="primary" @click="openEvalCaseEdit(row)">编辑</el-button>
                <el-button :icon="Delete" link type="danger" @click="removeEvalCase(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="list-footer flex items-center justify-end mt-3">
            <el-pagination v-model:current-page="evalCaseQuery.pageNum" v-model:page-size="evalCaseQuery.pageSize"
                           :page-sizes="PAGE_SIZES" :total="evalCaseTotal"
                           layout="total, sizes, prev, pager, next, jumper"
                           @size-change="onEvalCaseSizeChange" @current-change="loadEvalCases"/>
          </div>
        </el-card>

        <!-- 运行历史 -->
        <el-card class="table-card" shadow="never">
          <div class="flex items-center justify-between mb-3">
            <span class="card-title">运行历史（改切块参数 / embedding / 提示词后跑一次，纵向对比回归）</span>
            <el-button :icon="Refresh" @click="loadEvalRuns">刷新</el-button>
          </div>
          <el-table v-loading="evalRunLoading" :data="evalRunRows" stripe>
            <el-table-column label="运行时间" prop="createTime" min-width="150"/>
            <el-table-column label="用例数" prop="caseCount" width="70" align="center"/>
            <el-table-column label="命中用例" prop="hitCaseCount" width="80" align="center"/>
            <el-table-column label="召回率" width="90" align="right">
              <template #default="{ row }">
                <span :class="row.status === 2 && row.recallAtK >= 80 ? 'metric-good' : 'metric-mid'">{{ row.recallAtK }}%</span>
              </template>
            </el-table-column>
            <el-table-column label="MRR" width="80" align="right">
              <template #default="{ row }">
                <span class="metric-mid">{{ row.mrr }}</span>
              </template>
            </el-table-column>
            <el-table-column label="平均耗时" width="90" align="right">
              <template #default="{ row }">{{ row.avgLatencyMs }} ms</template>
            </el-table-column>
            <el-table-column label="配置快照" prop="configSnapshot" min-width="180" show-overflow-tooltip/>
            <el-table-column label="状态" width="80" align="center">
              <template #default="{ row }">
                <el-tag :type="row.status === 2 ? 'success' : 'danger'" size="small">
                  {{ row.status === 2 ? '完成' : '失败' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90" align="center">
              <template #default="{ row }">
                <el-button :icon="Document" link type="primary" @click="openEvalRunDetail(row)">结果</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="list-footer flex items-center justify-end mt-3">
            <el-pagination v-model:current-page="evalRunQuery.pageNum" v-model:page-size="evalRunQuery.pageSize"
                           :page-sizes="PAGE_SIZES" :total="evalRunTotal"
                           layout="total, sizes, prev, pager, next, jumper"
                           @size-change="onEvalRunSizeChange" @current-change="loadEvalRuns"/>
          </div>
        </el-card>

        <!-- 运行结果明细 -->
        <el-dialog v-model="evalRunDetailVisible" :title="'评测结果 · ' + (evalRunRow?.createTime || '')" width="860px" append-to-body>
          <div class="eval-run-summary">
            用例 {{ evalRunRow?.caseCount }} · 命中 {{ evalRunRow?.hitCaseCount }} · 召回率
            <b :class="evalRunRow?.status === 2 && evalRunRow?.recallAtK >= 80 ? 'metric-good' : 'metric-mid'">{{ evalRunRow?.recallAtK }}%</b>
            · MRR <b>{{ evalRunRow?.mrr }}</b> · 平均 {{ evalRunRow?.avgLatencyMs }} ms
          </div>
          <el-table v-loading="evalRunDetailLoading" :data="evalRunDetailRows" stripe max-height="420">
            <el-table-column label="命中" width="70" align="center">
              <template #default="{ row }">
                <el-tag :type="row.hitFlag === 1 ? 'success' : 'danger'" size="small">{{ row.hitFlag === 1 ? '命中' : '未命中' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="位次" width="70" align="center">
              <template #default="{ row }">{{ row.hitRank > 0 ? '#' + row.hitRank : '' }}</template>
            </el-table-column>
            <el-table-column label="问题" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ row.question }}</template>
            </el-table-column>
            <el-table-column label="期望命中文档" min-width="150">
              <template #default="{ row }">
                <template v-if="row.expectedDocTitles">
                  <el-tag v-for="(d, i) in row.expectedDocTitles.split(';')" :key="i" size="small" effect="plain" class="mr-1 mb-1">{{ d }}</el-tag>
                </template>
                <span v-else class="text-gray-400 text-sm">{{ row.expectedDocIds }}</span>
              </template>
            </el-table-column>
            <el-table-column label="实际命中" min-width="150">
              <template #default="{ row }">
                <template v-if="row.hitDocTitles">
                  <el-tag v-for="(d, i) in row.hitDocTitles.split(';')" :key="i" size="small" class="mr-1 mb-1" type="info">{{ d }}</el-tag>
                </template>
                <span v-else class="text-gray-400 text-sm">无</span>
              </template>
            </el-table-column>
            <el-table-column label="命中块" prop="hitCount" width="80" align="center"/>
          </el-table>
        </el-dialog>
      </el-tab-pane>
    </el-tabs>

    <AiAdminIngestAdd v-model="ingestVisible" @saved="onIngestSaved"/>
    <AiAdminDocEdit v-model="editVisible" :id="editId" @saved="onDocEditSaved" @rebuilt="onDocEditRebuilt"/>
    <AiAdminEvalCaseEdit v-model="evalCaseEditVisible" :row="evalCaseEditRow" @saved="onEvalCaseSaved"/>
  </div>
</template>

<script setup>
import {computed, onBeforeUnmount, onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {
  askKnowledge,
  deleteKnowledgeDocById,
  deleteKnowledgeEvalCase,
  feedbackKnowledgeQueryLog,
  getKnowledgeDocPage,
  getKnowledgeEvalRunDetail,
  getKnowledgeRebuildProgress,
  listKnowledgeEvalCase,
  listKnowledgeEvalRun,
  listKnowledgeQueryLog,
  runKnowledgeEval,
  seedKnowledgeCorpus,
  submitRebuildKnowledgeDoc,
  updateKnowledgeDocStatus,
} from '@/api/ai';
import { listPromptTemplates, listPromptHistory, upsertPromptTemplate, activatePromptTemplate } from '@/api/ai';
import {sourceTypeText} from '@/lib/ai';
import {hasPerm} from '@/lib/perm';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import AiAdminIngestAdd from './AiAdminIngestAdd.vue';
import AiAdminDocEdit from './AiAdminDocEdit.vue';
import AiAdminEvalCaseEdit from './AiAdminEvalCaseEdit.vue';
import {
  CircleCheck,
  CircleClose,
  Delete,
  Document,
  Edit,
  Refresh,
  VideoPlay,
  View,
  MoreFilled,
  ArrowDown
} from '@element-plus/icons-vue'
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const activeTab = ref('qa');

// ---------------- 提示词管理 ----------------
const promptQuery = reactive({ pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, keyword: '' })
const promptRows = ref([])
const promptTotal = ref(0)
const promptLoading = ref(false)
const promptDialogVisible = ref(false)
const promptHistory = ref([])
const currentPromptName = ref('')
const currentPromptCode = ref('')
const currentVersionRow = ref(null)
const currentPromptContent = ref('')
const editingPrompt = ref(false)
const promptRemark = ref('')
const promptSaving = ref(false)
const formatT = (t) => t ? String(t).replace('T', ' ').slice(0, 19) : ''
onMounted(async () => {
  await loadPromptList()
})
const loadPromptList = async () => {
  promptLoading.value = true
  try {
    const res = await listPromptTemplates(promptQuery)
    promptRows.value = res?.data?.records || []
    promptTotal.value = Number(res?.data?.total || 0)
  } finally {
    promptLoading.value = false
  }
}
const searchPromptList = () => {
  promptQuery.pageNum = 1
  loadPromptList()
}
const resetPromptSearch = () => {
  promptQuery.keyword = ''
  promptQuery.pageNum = 1
  loadPromptList()
}
const openPromptDetail = async (row) => {
  currentPromptName.value = row.templateName
  currentPromptCode.value = row.templateCode
  promptDialogVisible.value = true
  editingPrompt.value = false
  const res = await listPromptHistory(row.templateCode)
  promptHistory.value = res?.data || []
  // is_active=1 的已经在后端排最前
  const active = promptHistory.value.find(v => v.isActive === 1) || promptHistory.value[0]
  switchVersion(active)
}
const openPromptEdit = async (row) => {
  await openPromptDetail(row)
  editingPrompt.value = true
}
const activateVersion = async (v) => {
  await ElMessageBox.confirm(`确定切回 v${v.version} 吗？`, '版本回退', { type: 'warning' })
  await activatePromptTemplate(v.id)
  ElMessage.success('已切回 v' + v.version)
  // 刷新历史列表
  const res = await listPromptHistory(currentPromptCode.value)
  promptHistory.value = res?.data || []
  switchVersion(promptHistory.value.find(x => x.isActive === 1))
  await loadPromptList()
}
const switchVersion = (v) => {
  currentVersionRow.value = v
  currentPromptContent.value = v?.content || ''
}
const savePrompt = async () => {
  promptSaving.value = true
  try {
    const res = await upsertPromptTemplate({
      templateCode: currentPromptCode.value,      content: currentPromptContent.value,
      remark: promptRemark.value,
    })
    ElMessage.success('已保存，版本 ' + res?.data)
    promptRemark.value = ''
    editingPrompt.value = false
    promptDialogVisible.value = false
    await loadPromptList()
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    promptSaving.value = false
  }
}
// ---------------- 知识库问答 ----------------
const kQuestion = ref('');
const kLoading = ref(false);
const kResult = ref(null);
const askK = async () => {
  const text = kQuestion.value.trim();
  if (!text) {
    ElMessage.warning('请输入问题');
    return;
  }
  kLoading.value = true;
  kResult.value = null;
  try {
    const res = await askKnowledge({question: text});
    kResult.value = res?.data || null;
  } catch (e) {
    console.error('知识库问答失败', e);
  } finally {
    kLoading.value = false;
  }
};
// ---------------- 知识库维护 ----------------
// 必须用 computed：权限集合是异步到达的，裸布尔会停在「集合还没到 = 无权限」，永久不显示
const canManage = computed(() => hasPerm('ai:knowledge:manage'));
const docQuery = reactive({
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
  title: '',
});
const docLoading = ref(false);
const docRows = ref([]);
const docTotal = ref(0);
const loadDocs = async () => {
  if (!canManage.value)
    return;
  docLoading.value = true;
  try {
    const res = await getKnowledgeDocPage({
      pageNum: docQuery.pageNum,
      pageSize: docQuery.pageSize,
      title: docQuery.title || undefined,
    });
    docRows.value = res?.data?.records || [];
    docTotal.value = res?.data?.total || 0;
  } catch (e) {
    console.error('加载知识文档失败', e);
  } finally {
    docLoading.value = false;
  }
};
const searchDocs = () => {
  docQuery.pageNum = 1;
  loadDocs();
};
const onDocSizeChange = () => {
  docQuery.pageNum = 1;
  loadDocs();
};
// 录入弹框（表单与提交已拆至 AiAdminIngestAdd.vue，这里只管开关与刷新）
const ingestVisible = ref(false);
const openIngest = () => {
  ingestVisible.value = true;
};
const onIngestSaved = () => {
  docQuery.pageNum = 1;
  loadDocs();
};
// 文档编辑弹框（已拆至 AiAdminDocEdit.vue，组件按 id 自取详情，保存后回写列表）
const editVisible = ref(false);
const editId = ref(null);
const openDocEdit = (row) => {
  editId.value = row.id;
  editVisible.value = true;
};
const onDocEditSaved = () => {
  docQuery.pageNum = 1;
  loadDocs();
};
// 编辑弹框「保存&重索引」：接管该文档的重建任务，行内显示进度并轮询
const onDocEditRebuilt = ({docId, taskId}) => {
  if (rebuildMap[docId]?.running) {
    return;
  }
  rebuildMap[docId] = {running: true, progress: 0, taskId};
  pollRebuild(docId, taskId);
};
const removeDoc = async (row) => {
  await ElMessageBox.confirm(`确认删除知识文档「${row.title}」？其切块与索引将一并删除，历史版本保留。`, '删除确认', {
    type: 'warning',
  });
  try {
    await deleteKnowledgeDocById({id: row.id});
    ElMessage.success('已删除');
    loadDocs();
  } catch (e) {
    console.error('删除知识文档失败', e);
  }
};
// 单文档重建索引（异步任务 + 进度轮询；任务在服务端内存态，重启后失效需重试）
const rebuildMap = reactive({});
const rebuildPollTimers = new Map();
const REBUILD_POLL_INTERVAL = 1500;
const startRebuild = async (row) => {
  if (rebuildMap[row.id]?.running) {
    return;
  }
  try {
    const res = await submitRebuildKnowledgeDoc({id: row.id});
    const taskId = res?.data;
    if (!taskId) {
      ElMessage.warning('提交重建任务失败，请重试');
      return;
    }
    rebuildMap[row.id] = {running: true, progress: 0, taskId};
    pollRebuild(row.id, taskId);
  } catch (e) {
    console.error('提交重建索引失败', e);
    
  }
};
const pollRebuild = (rowId, taskId) => {
  const timer = setTimeout(async () => {
    rebuildPollTimers.delete(rowId);
    try {
      const res = await getKnowledgeRebuildProgress({taskId});
      const t = res?.data;
      if (!t) {
        ElMessage.warning('重建任务已失效（服务可能重启），请重新点击重建索引');
        delete rebuildMap[rowId];
        return;
      }
      if (t.status === 1) {
        rebuildMap[rowId] = {running: true, progress: t.progress ?? 0, taskId};
        pollRebuild(rowId, taskId);
      } else if (t.status === 2) {
        ElMessage.success(`索引重建完成，共 ${t.chunkCount ?? 0} 块`);
        delete rebuildMap[rowId];
        loadDocs();
      } else {
        ElMessage.error(t.errorMsg || '重建索引失败');
        delete rebuildMap[rowId];
      }
    } catch (e) {
      console.error('查询重建进度失败', e);
      delete rebuildMap[rowId];
      
    }
  }, REBUILD_POLL_INTERVAL);
  rebuildPollTimers.set(rowId, timer);
};
const clearRebuildPollers = () => {
  rebuildPollTimers.forEach((t) => clearTimeout(t));
  rebuildPollTimers.clear();
};
const toggleStatus = async (row) => {
  const toStop = row.status === 0;
  if (toStop) {
    await ElMessageBox.confirm(`确认停用知识文档「${row.title}」？停用后问答检索将不再命中该文档。`, '停用确认', {
      type: 'warning',
    });
  }
  try {
    await updateKnowledgeDocStatus({id: row.id, status: toStop ? 1 : 0});
    ElMessage.success(toStop ? '已停用' : '已启用');
    loadDocs();
  } catch (e) {
    console.error('更新文档状态失败', e);
  }
};
const seedCorpus = async () => {
  try {
    const res = await seedKnowledgeCorpus();
    ElMessage.success(`已灌入 ${res?.data ?? 0} 篇示例语料（已建索引）`);
    loadDocs();
  } catch (e) {
    console.error('灌入语料失败', e);
  }
};

// ---------------- 问答观测（在线观测：日志留痕 + 反馈） ----------------
const obsQuery = reactive({
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
  question: '',
  degraded: 'ALL',
  feedback: 'ALL',
});
const obsLoading = ref(false);
const obsRows = ref([]);
const obsTotal = ref(0);
const loadObs = async () => {
  obsLoading.value = true;
  try {
    const res = await listKnowledgeQueryLog({
      pageNum: obsQuery.pageNum,
      pageSize: obsQuery.pageSize,
      question: obsQuery.question || undefined,
      degraded: obsQuery.degraded === 'ALL' ? undefined : obsQuery.degraded,
      feedback: obsQuery.feedback === 'ALL' ? undefined : obsQuery.feedback,
    });
    obsRows.value = res?.data?.records || [];
    obsTotal.value = Number(res?.data?.total || 0);
  } catch (e) {
    console.error('加载问答观测日志失败', e);
  } finally {
    obsLoading.value = false;
  }
};
const searchObs = () => {
  obsQuery.pageNum = 1;
  loadObs();
};
const resetObs = () => {
  obsQuery.question = '';
  obsQuery.degraded = 'ALL';
  obsQuery.feedback = 'ALL';
  obsQuery.pageNum = 1;
  loadObs();
};
const onObsSizeChange = () => {
  obsQuery.pageNum = 1;
  loadObs();
};
// 反馈（顶/踩）：重复提交覆盖，成功后本地更新行状态
const feedbackObs = async (row, fb) => {
  try {
    await feedbackKnowledgeQueryLog({id: row.id, feedback: fb});
    row.feedback = fb;
    ElMessage.success(fb === 1 ? '已标记为有用' : '已标记为无用');
  } catch (e) {
    console.error('提交反馈失败', e);
  }
};
const obsVisible = ref(false);
const obsRow = ref(null);
const openObs = (row) => {
  obsRow.value = row;
  obsVisible.value = true;
};

// ---------------- 评测中心（离线评测：recall@k / MRR） ----------------
// 评测用例
const evalCaseQuery = reactive({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const evalCaseLoading = ref(false);
const evalCaseRows = ref([]);
const evalCaseTotal = ref(0);
const loadEvalCases = async () => {
  evalCaseLoading.value = true;
  try {
    const res = await listKnowledgeEvalCase({
      pageNum: evalCaseQuery.pageNum,
      pageSize: evalCaseQuery.pageSize,
    });
    evalCaseRows.value = res?.data?.records || [];
    evalCaseTotal.value = Number(res?.data?.total || 0);
  } catch (e) {
    console.error('加载评测用例失败', e);
  } finally {
    evalCaseLoading.value = false;
  }
};
const onEvalCaseSizeChange = () => {
  evalCaseQuery.pageNum = 1;
  loadEvalCases();
};
const evalCaseEditVisible = ref(false);
const evalCaseEditRow = ref(null);
const openEvalCaseEdit = (row) => {
  evalCaseEditRow.value = row || null;
  evalCaseEditVisible.value = true;
};
const onEvalCaseSaved = () => {
  loadEvalCases();
};
const removeEvalCase = async (row) => {
  await ElMessageBox.confirm(`确认删除评测用例「${row.question}」？`, '删除确认', {type: 'warning'});
  try {
    await deleteKnowledgeEvalCase({id: row.id});
    ElMessage.success('已删除');
    loadEvalCases();
  } catch (e) {
    console.error('删除评测用例失败', e);
  }
};
// 运行评测（同步执行，完成后提示指标并刷新历史）
const evalRunning = ref(false);
const runEval = async () => {
  await ElMessageBox.confirm('将对全部评测用例执行检索并计算召回率 / MRR，运行时间取决于用例数，确认开始？', '运行评测', {
    type: 'warning',
  });
  evalRunning.value = true;
  try {
    const res = await runKnowledgeEval();
    const r = res?.data;
    if (r?.status === 2) {
      ElMessage.success(`评测完成：召回率 ${r.recallAtK}%，MRR ${r.mrr}（命中 ${r.hitCaseCount}/${r.caseCount}）`);
    } else {
      ElMessage.error(r?.errorMsg || '评测运行失败');
    }
    loadEvalRuns();
    loadEvalCases();
  } catch (e) {
    console.error('运行评测失败', e);
  } finally {
    evalRunning.value = false;
  }
};
// 运行历史
const evalRunQuery = reactive({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const evalRunLoading = ref(false);
const evalRunRows = ref([]);
const evalRunTotal = ref(0);
const loadEvalRuns = async () => {
  evalRunLoading.value = true;
  try {
    const res = await listKnowledgeEvalRun({
      pageNum: evalRunQuery.pageNum,
      pageSize: evalRunQuery.pageSize,
    });
    evalRunRows.value = res?.data?.records || [];
    evalRunTotal.value = Number(res?.data?.total || 0);
  } catch (e) {
    console.error('加载评测运行历史失败', e);
  } finally {
    evalRunLoading.value = false;
  }
};
const onEvalRunSizeChange = () => {
  evalRunQuery.pageNum = 1;
  loadEvalRuns();
};
// 运行结果明细
const evalRunDetailVisible = ref(false);
const evalRunRow = ref(null);
const evalRunDetailLoading = ref(false);
const evalRunDetailRows = ref([]);
const openEvalRunDetail = async (row) => {
  evalRunRow.value = row;
  evalRunDetailVisible.value = true;
  evalRunDetailLoading.value = true;
  try {
    const res = await getKnowledgeEvalRunDetail({id: row.id});
    evalRunDetailRows.value = res?.data || [];
  } catch (e) {
    console.error('加载评测运行明细失败', e);
  } finally {
    evalRunDetailLoading.value = false;
  }
};

onMounted(() => {
  loadDocs();
  loadEvalCases();
  loadEvalRuns();
});
onBeforeUnmount(clearRebuildPollers);
</script>

<style scoped>
.card-title {
  font-weight: 600;
  font-size: 14px;
}

.metric-good {
  color: #2e7d32;
  font-weight: 600;
}

.metric-mid {
  color: #1269b5;
  font-weight: 600;
}

.eval-run-summary {
  font-size: 13px;
  color: #606266;
  margin-bottom: 10px;
}

.obs-detail {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.obs-block {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 4px;
  padding: 10px 12px;
}

.obs-label {
  font-size: 12px;
  font-weight: 600;
  color: #909399;
  margin-bottom: 6px;
}

.obs-text {
  font-size: 13px;
  color: #333;
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.7;
}

.obs-answer {
  max-height: 320px;
  overflow-y: auto;
}

.obs-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: #909399;
}

.obs-reason {
  color: #e6a23c;
}

.prompt-layout { display: flex; gap: 12px; }
.prompt-item { padding: 8px 10px; cursor: pointer; border-radius: 6px; font-size: 13px; border: 1px solid var(--el-border-color-lighter); margin-bottom: 6px; }
.prompt-item:hover { background: var(--el-fill-color-light); border-color: var(--el-border-color); }
.prompt-item.active { background: var(--el-color-primary-light-8); color: var(--el-color-primary); border-color: var(--el-color-primary); }
.ai-admin {
  padding: 16px;
}

.admin-header {
  margin-bottom: 12px;
}

.admin-title {
  margin: 0;
  font-size: 18px;
}

.admin-sub {
  margin: 4px 0 0;
  color: #6b7280;
  font-size: 13px;
}

.filter-card {
  margin-bottom: 12px;
}

.filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.flex-1 {
  flex: 1;
}

.audit-expand {
  padding: 4px 12px;
  font-size: 13px;
  color: #374151;
}

.audit-expand p {
  margin: 4px 0;
}

.expand-label {
  display: inline-block;
  width: 90px;
  color: #9ca3af;
}

.pager {
  margin-top: 12px;
  justify-content: flex-end;
}

.qa-row {
  display: flex;
  gap: 12px;
}

.qa-row .el-input {
  flex: 1;
}

.qa-alert {
  margin-top: 12px;
}

.qa-answer {
  margin-top: 12px;
  padding: 12px;
  background: #f0f7ff;
  border-left: 3px solid #1269B5;
  border-radius: 4px;
  font-size: 14px;
  white-space: pre-wrap;
}

.qa-sources {
  margin-top: 12px;
}

.qa-sources-title {
  margin: 0 0 6px;
  font-size: 13px;
  color: #6b7280;
}

.qa-source {
  padding: 8px 10px;
  border: 1px solid #e5e7eb;
  border-radius: 4px;
  margin-bottom: 6px;
}

.qa-source-title {
  font-size: 13px;
  font-weight: 600;
  color: #374151;
  margin-right: 8px;
}

.qa-source-cat {
  font-size: 12px;
  color: #9ca3af;
}

.qa-source-snippet {
  margin: 4px 0 0;
  font-size: 12px;
  color: #6b7280;
}

.qa-meta {
  margin: 10px 0 0;
  font-size: 12px;
  color: #9ca3af;
}

.qa-config-hint {
  margin-bottom: 12px;
}

.qa-semantic-card {
  margin-top: 24px;
}

.semantic-expand {
  padding: 4px 12px;
  font-size: 13px;
  color: #374151;
}

.semantic-expand p {
  margin: 4px 0;
}

.qa-relation-card {
  margin-top: 24px;
}

.relation-arrow {
  color: #909399;
  font-weight: 700;
}
</style>
