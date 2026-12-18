<template>
  <div class="wf-designer">
    <div class="wf-toolbar">
      <el-button size="small" @click="backToList">
        <el-icon style="margin-right: 4px"><ArrowLeft/></el-icon>
        返回流程列表
      </el-button>
      <el-divider direction="vertical"/>
      <el-input v-model="form.flowName" :disabled="loading" placeholder="流程名称" size="small" style="width: 160px"/>
      <el-input v-model="form.flowCode" :disabled="!!form.id || loading" placeholder="流程编码(唯一)"
                size="small" style="width: 190px; margin-left: 8px"/>
      <el-input v-model="form.flowDesc" :disabled="loading" placeholder="说明（意图识别会看这句）"
                size="small" style="width: 260px; margin-left: 8px"/>
      <el-tag v-if="isPublished" size="small" style="margin-left: 12px" type="success">已发布</el-tag>
      <el-tag v-else-if="form.id" size="small" style="margin-left: 12px" type="warning">草稿</el-tag>
      <el-tag v-else size="small" style="margin-left: 12px" type="info">新建</el-tag>

      <div style="margin-left: auto; display: flex; gap: 8px">
        <el-button :disabled="loading" size="small" @click="resetDesigner">
          <el-icon style="margin-right: 4px"><RefreshLeft/></el-icon>
          重置画布
        </el-button>
        <el-button v-if="nodes.length > 1" size="small" @click="autoLayout">
          <el-icon style="margin-right: 4px"><MagicStick/></el-icon>
          一键美化
        </el-button>
        <el-button v-if="!isPublished" :loading="saving" size="small" @click="saveDraft">保存草稿</el-button>
        <el-button :loading="publishing" size="small" type="success" @click="saveAndPublish">
          {{ isPublished ? '保存并重新发布' : '保存并发布' }}
        </el-button>
      </div>
    </div>

    <div class="wf-body">
      <!-- 左：节点面板 -->
      <div class="wf-panel wf-panel-left">
        <div class="panel-title">拖节点到画布</div>
        <div
            v-for="item in palette"
            :key="item.key"
            class="palette-item"
            draggable="true"
            @dragstart="onDragStart($event, item)"
        >
          <span class="palette-icon" :style="{ color: item.color }">{{ item.icon }}</span>
          <span class="palette-label">{{ item.label }}</span>
          <span class="palette-hint">{{ item.hint }}</span>
        </div>

        <el-divider style="margin: 14px 0"/>
        <div class="panel-title">流转线条件写法</div>
        <div class="tips">
          只支持 <code>变量路径 运算符 字面量</code>：<br/>
          <code>ROUTE.flowCode == 'ANSWER_REPORT'</code><br/>
          <code>qcScore &gt; 60</code><br/>
          兜底分支的条件写 <code>DEFAULT</code>。
        </div>
      </div>

      <!-- 中：画布 -->
      <div class="wf-canvas">
        <div class="wf-drop-zone" @dragover.prevent @drop.stop.prevent="onDrop">
          <VueFlow
              v-model:edges="edges"
              v-model:nodes="nodes"
              :connect-on-click="false"
              :default-edge-options="{ type: 'smoothstep', label: '' }"
              :delete-key-code="null"
              :max-zoom="2"
              :min-zoom="0.2"
              :node-types="nodeTypes"
              fit-view-on-init
              @connect="onConnect"
              @edge-click="onEdgeClick"
              @error="onFlowError"
              @node-click="onNodeClick"
              @pane-click="onPaneClick"
          >
            <Background :gap="16" pattern-color="#e2e8f0"/>
            <Controls position="bottom-left"/>
            <MiniMap position="bottom-right"/>
          </VueFlow>
        </div>
        <div v-if="!nodes.length" class="canvas-empty">从左侧拖入节点开始设计流程</div>
      </div>

      <!-- 右：属性面板 -->
      <div class="wf-panel wf-panel-right">
        <template v-if="selectedNode">
          <div class="panel-title">节点属性</div>
          <div class="form-row">
            <label>节点编码</label>
            <code class="code-block">{{ selectedNode.id }}</code>
          </div>
          <div class="form-row">
            <label>节点名称</label>
            <el-input v-model="selectedNode.data.label" size="small"/>
          </div>

          <template v-if="selectedNode.data.nodeType === 1">
            <div class="form-row">
              <label>角色</label>
              <el-select
                v-model="assigneeRoles"
                multiple
                filterable
                collapse-tags
                collapse-tags-tooltip
                :fit-input-width="false"
                placeholder="按岗位角色选（科主任、院领导…）"
                size="small"
                style="width: 100%"
              >
                <el-option v-for="r in roleOptions" :key="r.roleCode" :label="r.roleName" :value="r.roleCode"/>
              </el-select>
            </div>
            <div class="form-row">
              <label>指定人员</label>
              <el-select
                v-model="assigneeUsers"
                multiple
                filterable
                collapse-tags
                collapse-tags-tooltip
                :fit-input-width="false"
                placeholder="可选：只让这几个具体的人审"
                size="small"
                style="width: 100%"
              >
                <el-option
                  v-for="e in employeeOptions"
                  :key="e.id"
                  :label="`${e.empName}（${e.empCode || e.id}）`"
                  :value="String(e.id)"
                />
              </el-select>
            </div>
            <div class="form-hint">{{ assigneeHint }}</div>
            <div class="form-hint">角色与人同时选＝并集；或签任一通过即过，会签需全部通过</div>
            <div class="form-row">
              <label>签核方式</label>
              <el-select v-model="selectedNode.data.nodeRatio" size="small" style="width: 100%">
                <el-option label="或签（任一通过）" value="0"/>
                <el-option label="会签（全部通过）" value="100"/>
                <el-option label="票签 60%" value="60"/>
                <el-option label="票签 80%" value="80"/>
              </el-select>
            </div>
          </template>

          <template v-if="selectedNode.data.nodeType === 4">
            <div class="form-row">
              <label>条件分支</label>
            </div>
            <div class="gw-branch-list">
              <div v-for="b in gatewayBranches" :key="b.id" class="gw-branch-row" @click="openBranchEdge(b)">
                <span class="cond">{{ b.cond }}</span>
                <span class="arrow">→</span>
                <span class="target">{{ b.target }}</span>
              </div>
              <div v-if="!gatewayBranches.length" class="form-hint">还没有流出线，从菱形右侧圆点拖出两条</div>
            </div>
            <div class="form-hint">点一条分支改条件表达式；引擎按顺序取第一条命中的</div>
          </template>

          <template v-if="selectedNode.data.nodeType === 3 || selectedNode.data.nodeType === 4">
            <div class="form-row">
              <label>{{ selectedNode.data.nodeType === 4 ? 'AI 动作（可选）' : 'AI 动作' }}</label>
              <el-select v-model="selectedNode.data.aiAction" clearable placeholder="不选＝纯条件分支（只看流转线条件）"
                         size="small" style="width: 100%">
                <el-option label="能力调用（调 AI 出结果）" value="CAPABILITY"/>
                <el-option label="意图识别（输出意图码/先判意图再分支）" value="ROUTE"/>
              </el-select>
            </div>
            <div v-if="selectedNode.data.aiAction" class="form-row">
              <label>提示词模板编码</label>
              <el-input v-model="selectedNode.data.aiTemplateName" placeholder="flow-answer-general" size="small"/>
            </div>
            <div v-if="selectedNode.data.aiAction === 'CAPABILITY'" class="form-row">
              <label>能力键（可不填）</label>
              <el-input v-model="selectedNode.data.aiCapabilityKey" placeholder="flow_ai_node" size="small"/>
            </div>
            <div v-if="selectedNode.data.aiAction" class="form-row">
              <label>节点输入 JSON</label>
              <el-input v-model="selectedNode.data.aiInputJson" :rows="3" placeholder="{}" size="small" type="textarea"/>
            </div>
          </template>

          <el-button size="small" text type="danger" @click="deleteSelectedNode">删除此节点</el-button>
        </template>
        <template v-else>
          <div class="panel-title">操作提示</div>
          <ul class="tips">
            <li>左侧节点拖到画布即可创建</li>
            <li>拖动节点调整位置，位置会随保存写入 coordinate</li>
            <li>从节点右侧圆点拖到下一节点左侧圆点，建立流转</li>
            <li>点击节点在右侧改名称/审批人/签核方式/AI 配置</li>
            <li>点击连线改流转类型与条件表达式</li>
            <li>草稿必须发布后才会被启动或意图识别命中</li>
          </ul>
        </template>
      </div>
    </div>

    <!-- 连线属性 -->
    <el-dialog v-model="edgeDialogVisible" title="流转属性" width="460px">
      <div class="form-row">
        <label>起点 → 目标</label>
        <code class="code-block">{{ editingEdge.source }} → {{ editingEdge.target }}</code>
      </div>
      <div class="form-row">
        <label>流转类型</label>
        <el-radio-group v-model="editingEdge.skipType" size="small">
          <el-radio-button value="PASS">正常流转</el-radio-button>
          <el-radio-button value="COND">条件流转</el-radio-button>
          <el-radio-button value="REJECT">驳回</el-radio-button>
        </el-radio-group>
      </div>
      <div v-if="editingEdge.skipType === 'COND'" class="form-row">
        <label>条件表达式</label>
        <el-input v-model="editingEdge.conditionExpr" placeholder="ROUTE.flowCode == 'ANSWER_REPORT'；兜底写 DEFAULT"
                  size="small"/>
      </div>
      <template #footer>
        <el-button size="small" text type="danger" @click="deleteEditingEdge">删除连线</el-button>
        <el-button size="small" @click="edgeDialogVisible = false">取消</el-button>
        <el-button size="small" type="primary" @click="applyEdgeEdit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script lang="js" setup>
import {computed, markRaw, nextTick, onMounted, ref} from 'vue'
import {useRoute, useRouter} from 'vue-router'
import {VueFlow, useVueFlow} from '@vue-flow/core'
import {Background} from '@vue-flow/background'
import {Controls} from '@vue-flow/controls'
import {MiniMap} from '@vue-flow/minimap'
import {ArrowLeft, MagicStick, RefreshLeft} from '@element-plus/icons-vue'
import {ElMessage, ElMessageBox} from 'element-plus'
import WorkflowNode from '@/views/workflow/WorkflowNode.vue'
import {flowDefinitionDetail, flowDefinitionListPage, flowDefinitionPublish, flowDefinitionUpsert} from '@/api/workflow'
import {getEmployeeList, getRoleList} from '@/api/system'
import {buildAssignee, describeAssignee, parseAssignee} from '@/lib/flowAssignee'

import '@vue-flow/core/dist/style.css'
import '@vue-flow/core/dist/theme-default.css'
import '@vue-flow/controls/dist/style.css'
import '@vue-flow/minimap/dist/style.css'

const nodeTypes = {
  start: markRaw(WorkflowNode),
  approval: markRaw(WorkflowNode),
  auto: markRaw(WorkflowNode),
  gateway: markRaw(WorkflowNode),
  end: markRaw(WorkflowNode),
}

const {screenToFlowCoordinate, fitView} = useVueFlow()

const palette = [
  {key: 'start', label: '开始', icon: '●', color: '#0E9488', nodeType: 0, hint: '唯一入口', flowType: 'start'},
  {key: 'approval', label: '审批节点', icon: '✎', color: '#1269B5', nodeType: 1, hint: '人工闸', flowType: 'approval'},
  {key: 'auto', label: 'AI 自动节点', icon: '✦', color: '#0E9488', nodeType: 3, hint: '调能力/出结果', flowType: 'auto'},
  {key: 'gateway', label: '条件网关', icon: '◆', color: '#B45309', nodeType: 4, hint: '按条件选路', flowType: 'gateway'},
  {key: 'end', label: '结束', icon: '○', color: '#64748b', nodeType: 2, hint: '终态', flowType: 'end'},
]

const FLOW_TYPE_OF = {0: 'start', 1: 'approval', 2: 'end', 3: 'auto', 4: 'gateway'}

const route = useRoute()
const router = useRouter()

const form = ref({id: null, flowCode: '', flowName: '', flowDesc: ''})
const isPublished = ref(false)
const nodes = ref([])
const edges = ref([])
const selectedNode = ref(null)
const loading = ref(false)
const saving = ref(false)
const publishing = ref(false)

const edgeDialogVisible = ref(false)
const editingEdge = ref({})

// 画布基线：载入 / 保存成功时的纯前端快照，重置只回滚到这里，不请求后端
const baseline = ref(null)

function captureState() {
  return JSON.parse(JSON.stringify({
    form: form.value,
    isPublished: isPublished.value,
    nodes: nodes.value.map(n => ({
      id: n.id,
      type: n.type,
      position: {x: n.position?.x ?? 0, y: n.position?.y ?? 0},
      data: n.data,
    })),
    edges: edges.value.map(e => ({
      id: e.id,
      source: e.source,
      target: e.target,
      skipType: e.skipType || 'PASS',
      conditionExpr: e.conditionExpr || '',
      label: e.label || '',
    })),
  }))
}

async function applyState(state) {
  form.value = {...state.form}
  isPublished.value = state.isPublished
  selectedNode.value = null
  edgeDialogVisible.value = false
  nodes.value = state.nodes.map(n => ({...n, position: {...n.position}, data: {...n.data}}))
  // 同载入顺序：节点先注册，再挂流转线，否则报 "Edge source or target is missing"
  await nextTick()
  edges.value = state.edges.map(e => ({...e}))
  nextTick(() => fitView({padding: 0.2}))
}

// 审批人：页面按「角色 + 指定人员」选，落库仍是引擎认的 role:XXX@@user:YYY 串
const roleOptions = ref([])
const employeeOptions = ref([])

function patchAssignee(patch) {
  const node = selectedNode.value
  if (!node) return
  const current = parseAssignee(node.data.permissionFlag)
  node.data.permissionFlag = buildAssignee(
    patch.roles === undefined ? current.roles : patch.roles,
    patch.users === undefined ? current.users : patch.users
  )
}

const assigneeRoles = computed({
  get: () => parseAssignee(selectedNode.value?.data?.permissionFlag).roles,
  set: (v) => patchAssignee({roles: v})
})

const assigneeUsers = computed({
  get: () => parseAssignee(selectedNode.value?.data?.permissionFlag).users,
  set: (v) => patchAssignee({users: v})
})

const assigneeHint = computed(() => describeAssignee(selectedNode.value?.data?.permissionFlag))

/** 角色/人员候选：一次加载，设计器内切节点不重复请求 */
async function loadAssigneeOptions() {
  try {
    const res = await getRoleList({status: 1})
    roleOptions.value = res.data || []
  } catch (e) {
    console.error('[流程设计器] 角色下拉加载失败', e)
    roleOptions.value = []
  }
  try {
    const res = await getEmployeeList({status: 1})
    employeeOptions.value = res.data?.records || res.data || []
  } catch (e) {
    console.error('[流程设计器] 员工下拉加载失败', e)
    employeeOptions.value = []
  }
}

let draggedItem = null

function onFlowError(err) {
  console.error('[VueFlow]', err)
}

function onDragStart(e, item) {
  draggedItem = item
  e.dataTransfer.effectAllowed = 'move'
  e.dataTransfer.setData('text/plain', item.key)
}

function nextNodeCode(nodeType) {
  if (nodeType === 0) return 'START'
  if (nodeType === 2) return 'END'
  const used = new Set(nodes.value.map(n => n.id))
  let i = 1
  let code = `N${i}`
  while (used.has(code)) {
    i += 1
    code = `N${i}`
  }
  return code
}

function onDrop(e) {
  if (!draggedItem) return
  const position = screenToFlowCoordinate({x: e.clientX, y: e.clientY})
  const nodeType = draggedItem.nodeType
  const code = nextNodeCode(nodeType)
  nodes.value = [...nodes.value, {
    id: code,
    type: FLOW_TYPE_OF[nodeType],
    position,
    data: {
      label: draggedItem.label,
      nodeType,
      permissionFlag: '',
      nodeRatio: '0',
      aiAction: '',
      aiTemplateName: '',
      aiCapabilityKey: '',
      aiInputJson: '',
    },
  }]
  draggedItem = null
}

function onNodeClick({node}) {
  selectedNode.value = node
}

function onPaneClick() {
  selectedNode.value = null
}

function onConnect({source, target}) {
  if (source === target) {
    ElMessage.warning('不能连到自身')
    return
  }
  if (edges.value.some(e => e.source === source && e.target === target)) {
    ElMessage.warning('这条流转已存在')
    return
  }
  edges.value.push({
    id: `e-${source}-${target}-${Date.now()}`,
    source,
    target,
    label: '',
    skipType: 'PASS',
    conditionExpr: '',
  })
}

function onEdgeClick({edge}) {
  editingEdge.value = {...edge}
  edgeDialogVisible.value = true
}

// 点菱形后右侧面板列出它的流出线：图上不铺文字，条件在这里看、在这里改
const gatewayBranches = computed(() => {
  const id = selectedNode.value?.id
  if (!id) return []
  const byId = new Map(nodes.value.map(n => [n.id, n]))
  return edges.value.filter(e => e.source === id).map(e => ({
    id: e.id,
    cond: e.skipType === 'COND'
        ? (e.conditionExpr === 'DEFAULT' ? '否则' : (e.conditionExpr || '未填条件'))
        : '正常流转',
    target: byId.get(e.target)?.data?.label || e.target,
    edge: e,
  }))
})

function openBranchEdge(item) {
  editingEdge.value = {...item.edge}
  edgeDialogVisible.value = true
}

function applyEdgeEdit() {
  const target = edges.value.find(e => e.id === editingEdge.value.id)
  if (!target) {
    edgeDialogVisible.value = false
    return
  }
  target.skipType = editingEdge.value.skipType
  target.conditionExpr = editingEdge.value.skipType === 'COND' ? (editingEdge.value.conditionExpr || '') : ''
  decorateEdge(target)
  edgeDialogVisible.value = false
}

// 「多分支」看的是有几个不同去向，不是有几条线：体检套餐两条线都去院领导，
// 对看图的还是一个「是」，按线数判断会把它当路由网关、把标签换成 `== 1`
function distinctTargetsOf(source) {
  return new Set(edges.value.filter(e => e.source === source).map(e => e.target)).size
}

function edgeLabel(edge) {
  if (edge.skipType === 'REJECT') return '驳回'
  if (edge.skipType !== 'COND') return ''
  const fanOut = distinctTargetsOf(edge.source)
  // 只有「是/否」两支时标一个词；真正的多路分流（意图识别：报告解读 / 挂号 / 通用）
  // 每条线自己走到不同节点，节点名已经说明去哪，再挂 `ANSWER_REGISTRATION` 只会压在菱形上
  if (fanOut > 2) return ''
  return edge.conditionExpr === 'DEFAULT' ? '否则' : '是'
}

// 画布上只留一个短标签（> 50000 / 否则）说明走哪条，线本身用统一颜色——
// 条件线单独配色只是把噪声加上去，真正要看的分流规则点开节点在右侧面板里给
function decorateEdge(edge) {
  edge.label = edgeLabel(edge)
  if (edge.skipType === 'COND') {
    edge.labelStyle = {fill: '#475569', fontSize: 11}
    edge.labelBgStyle = {fill: '#ffffff', stroke: 'none'}
    edge.labelBgPadding = [2, 4]
    edge.labelBgBorderRadius = 3
  }
  return edge
}

function deleteEditingEdge() {
  edges.value = edges.value.filter(e => e.id !== editingEdge.value.id)
  edgeDialogVisible.value = false
}

function deleteSelectedNode() {
  const id = selectedNode.value?.id
  if (!id) return
  nodes.value = nodes.value.filter(n => n.id !== id)
  edges.value = edges.value.filter(e => e.source !== id && e.target !== id)
  selectedNode.value = null
}

// ---------- 载入 ----------
function parseCoordinate(text) {
  if (!text) return null
  const [x, y] = String(text).split('|')[0].split(',')
  const nx = Number(x)
  const ny = Number(y)
  if (Number.isNaN(nx) || Number.isNaN(ny)) return null
  return {x: nx, y: ny}
}

async function loadDefinition(id) {
  loading.value = true
  try {
    const res = await flowDefinitionDetail(id)
    if (res.code !== 200 || !res.data) {
      ElMessage.error('流程定义不存在')
      backToList()
      return
    }
    const detail = res.data
    form.value = {
      id: String(detail.id),
      flowCode: detail.flowCode,
      flowName: detail.flowName,
      flowDesc: detail.flowDesc || '',
    }
    isPublished.value = detail.status === 1
    const autoPos = {}
    const nodeList = detail.nodes || []
    const restored = nodeList.map((n, index) => {
      autoPos[n.nodeCode] = {x: 80 + index * 220, y: 120}
      return {
        id: n.nodeCode,
        type: FLOW_TYPE_OF[n.nodeType] || 'approval',
        position: parseCoordinate(n.coordinate) || autoPos[n.nodeCode],
        data: {
          label: n.nodeName,
          nodeType: n.nodeType,
          permissionFlag: n.permissionFlag || '',
          nodeRatio: n.nodeRatio || '0',
          aiAction: n.aiAction || '',
          aiTemplateName: n.aiTemplateName || '',
          aiCapabilityKey: n.aiCapabilityKey || '',
          aiInputJson: n.aiInputJson || '',
        },
      }
    })
    nodes.value = restored
    // 先让节点进入画布注册，再挂流转线：先挂边会报 "Edge source or target is missing"
    await nextTick()
    edges.value = (detail.skips || []).map((s, i) => {
      const edge = {
        // 条件线可能「多条不同条件指向同一目标」（体检套餐：isNew==1 与 discountAmount>2000 都去院领导），
        // 只用 源-目标-类型 拼 id 会撞成同一条，加序号区分
        id: `e-${s.nowNodeCode}-${s.nextNodeCode}-${s.skipType || 'PASS'}-${i}`,
        source: s.nowNodeCode,
        target: s.nextNodeCode,
        skipType: s.skipType || 'PASS',
        conditionExpr: s.conditionExpr || '',
      }
      return edge
    })
    // 标签要等所有线都进画布再算：edgeLabel 依赖该网关的出线总数（决定标「是」还是标条件值）
    edges.value.forEach(e => decorateEdge(e))
    spreadGatewayBranches()
    assignGatewayHandles()
    mergeParallelEdgeLabels()
    baseline.value = captureState()
  } finally {
    loading.value = false
  }
}

// 判断框要两个出口：右侧走「是」，下顶点走「否则」。全从右侧同一个顶点出，
// 画出来就是一根线劈两半，看不出哪条线对应哪个判断结果
function assignGatewayHandles() {
  const byGw = new Map()
  edges.value.forEach(e => {
    if (!byGw.has(e.source)) byGw.set(e.source, [])
    byGw.get(e.source).push(e)
  })
  byGw.forEach((list, gwId) => {
    const gw = nodes.value.find(n => n.id === gwId)
    if (!gw || Number(gw.data.nodeType) !== 4 || list.length < 2) return
    const fallback = list.find(e => e.skipType === 'COND' && e.conditionExpr === 'DEFAULT')
    if (fallback) {
      fallback.sourceHandle = 'gw-bottom'
    } else {
      list.slice(1).forEach(e => {
        e.sourceHandle = 'gw-bottom'
      })
    }
  })
}

// 同一对节点之间可能有多条条件线（体检套餐：isNew==1 与 discountAmount>2000 都去院领导，
// 引擎条件串不支持 || 只能拆行）。它们画在同一条路径上，标签会叠成一坨——只留第一个「是」
function mergeParallelEdgeLabels() {
  const groups = new Map()
  edges.value.forEach(e => {
    const key = `${e.source}|${e.target}`
    if (!groups.has(key)) groups.set(key, [])
    groups.get(key).push(e)
  })
  groups.forEach(list => {
    if (list.length < 2) return
    const conds = list.filter(e => e.skipType === 'COND' && e.conditionExpr !== 'DEFAULT')
    conds.slice(1).forEach(e => {
      e.label = ''
    })
  })
}

// 条件网关的两条流出线，如果目标节点跟网关排在同一行，画出来就是一条线穿过后面的节点，
// 看着像「只有一个分支」。载入时把第二条起的目标及其下游整棵子树纵向错开，
// 让 是/否 两支真正分叉；只改内存坐标，用户点保存才落库。
function spreadGatewayBranches() {
  const byId = new Map(nodes.value.map(n => [n.id, n]))
  const outgoing = new Map()
  edges.value.forEach(e => {
    if (!outgoing.has(e.source)) outgoing.set(e.source, [])
    outgoing.get(e.source).push(e.target)
  })
  const gateways = nodes.value.filter(n => Number(n.data.nodeType) === 4)
  gateways.forEach(gw => {
    const outs = edges.value.filter(e => e.source === gw.id)
    // 按目标去重：多条条件线可以指向同一个节点（体检套餐 isNew / discountAmount 都去院领导），
    // 按线遍历会把它挪两次、互相抵消
    const targetIds = [...new Set(outs.map(e => e.target))]
    if (targetIds.length < 2) return
    const targets = targetIds.map(id => byId.get(id)).filter(Boolean)
    if (targets.length < 2) return
    const rows = new Set(targets.map(t => Math.round(t.position.y / 20)))
    if (rows.size > 1) return
    // 从「网关」这一层算起，汇合点（结束节点）也可能同时是上一支的下游，用 moved 去重
    const moved = new Set([gw.id])
    targets.forEach((t, i) => {
      if (i === 0) return
      const shift = 150 * i
      const stack = [t.id]
      while (stack.length) {
        const id = stack.pop()
        if (moved.has(id)) continue
        moved.add(id)
        const node = byId.get(id)
        if (node) node.position = {x: node.position.x, y: node.position.y + shift}
        ;(outgoing.get(id) || []).forEach(next => stack.push(next))
      }
    })
  })
}

async function resetBlank() {
  form.value = {id: null, flowCode: '', flowName: '', flowDesc: ''}
  isPublished.value = false
  selectedNode.value = null
  nodes.value = [
    {
      id: 'START', type: 'start', position: {x: 120, y: 200},
      data: {label: '开始', nodeType: 0, permissionFlag: '', nodeRatio: '0', aiAction: '', aiTemplateName: '', aiCapabilityKey: '', aiInputJson: ''},
    },
    {
      id: 'END', type: 'end', position: {x: 620, y: 200},
      data: {label: '结束', nodeType: 2, permissionFlag: '', nodeRatio: '0', aiAction: '', aiTemplateName: '', aiCapabilityKey: '', aiInputJson: ''},
    },
  ]
  // 同上：节点先注册，再挂边
  await nextTick()
  edges.value = [{id: 'e-START-END-PASS', source: 'START', target: 'END', skipType: 'PASS', label: '正常流转', conditionExpr: ''}]
  baseline.value = captureState()
}

async function setupFromRoute() {
  const id = route.params.id
  if (id && id !== 'undefined') {
    await loadDefinition(id)
  } else {
    await resetBlank()
  }
}

onMounted(setupFromRoute)
onMounted(loadAssigneeOptions)

/**
 * 一键重置：只回滚当前画布，不请求后端、不改动已保存的版本。
 * 基线 = 进入页面时载入的那份 / 最近一次保存成功后的快照，全部在前端。
 */
async function resetDesigner() {
  if (!baseline.value) return
  try {
    await ElMessageBox.confirm(
      '将丢弃画布上尚未保存的节点、连线与属性改动，回到上次载入或保存时的样子。只重置当前页面，不请求后端。',
      '重置画布',
      {type: 'warning', confirmButtonText: '重置', cancelButtonText: '取消'}
    )
  } catch {
    return
  }
  await applyState(baseline.value)
  ElMessage.success('已重置到上次载入/保存时的状态')
}

function backToList() {
  router.push('/workflow/definition')
}

// ---------- 一键美化 ----------
// 分层布局：深度列 + 重心排序 + 列内垂直居中。
// 老版本只有「按深度分列、每列从 y=60 往下堆」，短列全贴顶、同列顺序沿用脏坐标，
// 多入边节点还会被 BFS 先到先得抄到浅列——点下去基本看不出变化
function autoLayout() {
  if (nodes.value.length < 2) return
  const sizeOf = n => {
    const t = Number(n.data.nodeType)
    const fallback = t === 4 ? {w: 110, h: 110}
        : (t === 0 || t === 2) ? {w: 78, h: 78}
            : {w: 180, h: 96}
    return {w: n.dimensions?.width || fallback.w, h: n.dimensions?.height || fallback.h}
  }
  // 深度用「从开始节点的最短距离」：网关的两条分支要落在同一列上下排开，
  // 用最长路径会把「否则→结束」推到下一列，兜底线又横穿审批节点、看着还是一条直线
  const outgoing = new Map()
  edges.value.forEach(e => {
    if (!outgoing.has(e.source)) outgoing.set(e.source, [])
    outgoing.get(e.source).push(e.target)
  })
  const incoming = new Set(edges.value.map(e => e.target))
  const depth = new Map()
  let frontier = nodes.value
      .filter(n => Number(n.data.nodeType) === 0 || !incoming.has(n.id))
      .map(n => {
        depth.set(n.id, 0)
        return n.id
      })
  if (!frontier.length) {
    frontier = [nodes.value[0].id]
    depth.set(nodes.value[0].id, 0)
  }
  while (frontier.length) {
    const id = frontier.shift()
    const d = depth.get(id) || 0
    ;(outgoing.get(id) || []).forEach(t => {
      if (depth.has(t)) return
      depth.set(t, d + 1)
      frontier.push(t)
    })
  }
  const columns = new Map()
  nodes.value.forEach(n => {
    const d = depth.get(n.id) || 0
    if (!columns.has(d)) columns.set(d, [])
    columns.get(d).push(n)
  })
  const depthKeys = [...columns.keys()].sort((a, b) => a - b)
  // 同列顺序按上游的平均行号（重心法），并对「否则」边加偏置压到下方
  const rank = new Map()
  depthKeys.forEach(d => columns.get(d).forEach((n, i) => rank.set(n.id, i)))
  depthKeys.slice(1).forEach(d => {
    const col = columns.get(d)
    col.forEach(n => {
      const parents = edges.value
          .filter(e => e.target === n.id)
          .map(e => {
            const r = rank.get(e.source)
            if (r === undefined) return null
            return e.skipType === 'COND' && e.conditionExpr === 'DEFAULT' ? r + 0.9 : r
          })
          .filter(v => v !== null)
      n.__bary = parents.length ? parents.reduce((a, b) => a + b, 0) / parents.length : 0
    })
    col.sort((a, b) => (a.__bary - b.__bary) || (a.position.y - b.position.y))
    col.forEach((n, i) => rank.set(n.id, i))
  })
  const GAP_X = 96
  const GAP_Y = 44
  const TOP = 80
  let x = 60
  const layout = depthKeys.map(d => {
    const col = columns.get(d)
    const colW = Math.max(...col.map(n => sizeOf(n).w))
    const colH = col.reduce((sum, n) => sum + sizeOf(n).h, 0) + GAP_Y * (col.length - 1)
    const box = {col, x, colW, colH}
    x += colW + GAP_X
    return box
  })
  const totalH = Math.max(...layout.map(c => c.colH))
  layout.forEach(c => {
    // 列内垂直居中：各列以同一条中轴线对齐，整图不再一列贴顶、一列居中
    let y = TOP + (totalH - c.colH) / 2
    c.col.forEach(n => {
      const s = sizeOf(n)
      n.position = {x: c.x + (c.colW - s.w) / 2, y}
      y += s.h + GAP_Y
    })
  })
  nodes.value.forEach(n => {
    delete n.__bary
  })
  nextTick(() => fitView({padding: 0.12}))
}

// ---------- 保存 ----------
function validate() {
  if (!form.value.flowCode || !form.value.flowName) {
    ElMessage.warning('流程编码与名称都要填')
    return false
  }
  if (!nodes.value.length) {
    ElMessage.warning('至少需要一个节点')
    return false
  }
  if (!nodes.value.some(n => n.data.nodeType === 0)) {
    ElMessage.warning('缺少开始节点')
    return false
  }
  if (!nodes.value.some(n => n.data.nodeType === 2)) {
    ElMessage.warning('缺少结束节点')
    return false
  }
  // 审批节点没配审批人＝运行时 createTasks 直接抛错、流程卡住；保存前拦住
  const noApprover = nodes.value.filter(n => {
    if (n.data.nodeType !== 1) return false
    const {roles, users} = parseAssignee(n.data.permissionFlag)
    return !roles.length && !users.length
  })
  if (noApprover.length) {
    ElMessage.warning(`审批节点「${noApprover[0].data.label}」还没选审批角色或人员`)
    return false
  }
  return true
}

function toPayload() {
  return {
    id: form.value.id ? String(form.value.id) : null,
    flowCode: form.value.flowCode,
    flowName: form.value.flowName,
    flowDesc: form.value.flowDesc,
    nodes: nodes.value.map((n, index) => ({
      nodeCode: n.id,
      nodeName: n.data.label,
      nodeType: n.data.nodeType,
      permissionFlag: n.data.permissionFlag || null,
      nodeRatio: n.data.nodeRatio || '0',
      aiAction: n.data.aiAction || null,
      aiCapabilityKey: n.data.aiCapabilityKey || null,
      aiTemplateName: n.data.aiTemplateName || null,
      aiInputJson: n.data.aiInputJson || null,
      coordinate: `${Math.round(n.position.x)},${Math.round(n.position.y)}`,
      sortNo: index + 1,
    })),
    skips: edges.value.map((e, index) => ({
      nowNodeCode: e.source,
      nextNodeCode: e.target,
      skipType: e.skipType || 'PASS',
      conditionExpr: e.skipType === 'COND' ? (e.conditionExpr || 'DEFAULT') : null,
      sortNo: index + 1,
    })),
  }
}

async function persist() {
  const wasNew = !form.value.id
  const res = await flowDefinitionUpsert(toPayload())
  if (res.code !== 200) return false
  if (wasNew) {
    // upsert 出参是裸 Long，19 位雪花 id 过 JSON 会丢精度（1888942329123456789 → ...789000），
    // 不能拿来当主键二次提交。改从 listPage 回查字符串 id（VO 侧已 ToStringSerializer）
    const listed = await flowDefinitionListPage({keyword: form.value.flowCode, pageNum: 1, pageSize: 10})
    const row = (listed.data?.records || []).find(r => r.flowCode === form.value.flowCode)
    if (!row?.id) throw new Error('保存成功但回查不到流程 ID')
    form.value.id = String(row.id)
    router.replace({name: 'WorkflowDesigner', params: {id: form.value.id}})
  }
  // 保存成功即成为新的基线：之后「重置画布」回到这一版
  baseline.value = captureState()
  return true
}

async function saveDraft() {
  if (!validate()) return
  saving.value = true
  try {
    if (await persist()) ElMessage.success('草稿已保存，发布后才生效')
  } catch (e) {
    console.error('保存流程草稿失败', e)
    ElMessage.error(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function saveAndPublish() {
  if (!validate()) return
  publishing.value = true
  try {
    if (!await persist()) return
    const res = await flowDefinitionPublish(String(form.value.id))
    if (res.code === 200) {
      isPublished.value = true
      ElMessage.success('已发布，新启动的实例与意图识别都会用这版')
    }
  } catch (e) {
    console.error('保存并发布失败', e)
    ElMessage.error(e?.message || '发布失败')
  } finally {
    publishing.value = false
  }
}
</script>

<style scoped>
.wf-designer {
  height: calc(100vh - 64px);
  display: flex;
  flex-direction: column;
  background: #f8fafc;
}

.wf-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  padding: 10px 16px;
  background: #fff;
  border-bottom: 1px solid #e2e8f0;
  flex-shrink: 0;
}

.wf-body {
  display: flex;
  flex: 1;
  min-height: 0;
}

.wf-panel {
  width: 250px;
  padding: 12px;
  background: #fff;
  border-right: 1px solid #e2e8f0;
  overflow-y: auto;
  flex-shrink: 0;
}

.wf-panel-right {
  border-right: none;
  border-left: 1px solid #e2e8f0;
}

.panel-title {
  margin-bottom: 10px;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
}

.palette-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  margin-bottom: 6px;
  border: 1px dashed #cbd5e1;
  border-radius: 6px;
  cursor: grab;
  font-size: 13px;
  user-select: none;
  transition: all .15s;
}

.palette-item:hover {
  border-color: #1269B5;
  background: #f1f5f9;
}

.palette-icon {
  width: 16px;
  text-align: center;
}

.palette-label {
  flex-shrink: 0;
}

.palette-hint {
  margin-left: auto;
  font-size: 11px;
  color: #94a3b8;
}

.wf-canvas {
  position: relative;
  flex: 1;
  min-width: 0;
}

.wf-drop-zone {
  position: absolute;
  inset: 0;
  overflow: hidden;
}

.wf-drop-zone :deep(.vue-flow) {
  width: 100%;
  height: 100%;
}

.canvas-empty {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #94a3b8;
  font-size: 14px;
  pointer-events: none;
}

.form-row {
  margin-bottom: 12px;
}

.form-row label {
  display: block;
  margin-bottom: 4px;
  font-size: 12px;
  color: #64748b;
}

.form-hint {
  margin-top: 2px;
  font-size: 11px;
  color: #94a3b8;
}

.gw-branch-list {
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  overflow: hidden;
}

.gw-branch-row {
  display: flex;
  gap: 6px;
  align-items: baseline;
  padding: 6px 8px;
  font-size: 12px;
  color: #334155;
  cursor: pointer;
  border-bottom: 1px solid #f1f5f9;
}

.gw-branch-row:last-child {
  border-bottom: none;
}

.gw-branch-row:hover {
  background: #f8fafc;
}

.gw-branch-row .cond {
  font-family: ui-monospace, monospace;
  color: #0f172a;
}

.gw-branch-row .arrow {
  color: #94a3b8;
}

.gw-branch-row .target {
  font-weight: 600;
}

.code-block {
  display: inline-block;
  padding: 2px 6px;
  background: #f1f5f9;
  border-radius: 4px;
  font-size: 12px;
  color: #0ea5e9;
}

.tips {
  padding-left: 18px;
  color: #64748b;
  font-size: 12px;
  line-height: 1.9;
}

.tips code {
  padding: 1px 4px;
  background: #f1f5f9;
  border-radius: 3px;
}
</style>
