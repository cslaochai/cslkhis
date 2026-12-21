<template>
  <div>
    <!-- 统一待办：一张列表包住「待办」与「全部消息」两个视图，范围与来源都进查询条件。
         数据范围=待办时聚合「消息待办(handle_status=0) + 流程待办(PENDING)」；
         数据范围=全部消息时只列消息（含已读、通知型、已处理），交给后端分页。
         处置按来源走各自弹框：消息 → MessageProcessDialog（危急值/听班呼叫/检查报告/检验报告/会诊
         在组件内各自成页），流程 → FlowTaskHandleEdit（通过/驳回）。 -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <!-- 顶部两个页签照厂商医生工作站的口径（东华 iMedical 是「待办工作 / 待阅工作 / 在途申请 / 我的消息」）：
           「待办 / 全部消息」是视图身份，不该混进查询条件下拉 -->
      <div class="mb-3 flex items-center justify-between gap-4">
        <div class="flex items-center gap-1.5">
          <button :class="tabClass('TODO')" type="button" @click="switchScope('TODO')">待办</button>
          <button :class="tabClass('READ')" type="button" @click="switchScope('READ')">待阅</button>
          <button :class="tabClass('MINE')" type="button" @click="switchScope('MINE')">我发起</button>
          <button :class="tabClass('ALL')" type="button" @click="switchScope('ALL')">全部消息</button>
        </div>
        <div class="flex shrink-0 items-center gap-3 text-xs text-slate-500">
          <template v-if="isTodo">
            <span>待办 <strong class="text-slate-800">{{ todoMerged.length }}</strong></span>
            <span :class="overdueTotal ? 'text-red-600' : ''">超时 <strong>{{ overdueTotal }}</strong></span>
            <span :class="urgentTotal ? 'text-amber-600' : ''">紧急 <strong>{{ urgentTotal }}</strong></span>
          </template>
          <span class="text-slate-400">共 {{ totalCount }} 条</span>
        </div>
      </div>
      <el-form :model="searchForm" class="flex flex-wrap items-center gap-2" inline>
        <!-- 「已办」不单独做页签：同一张表按办理状态切，签过的单还在原位，不必在两个入口之间找 -->
        <el-form-item v-if="isTodo || isDone" label="办理状态">
            <el-select v-model="searchForm.todoState" class="!w-28" @change="handleTodoStateChange">
              <el-option label="待办理" value="PENDING"/>
              <el-option label="已处理" value="DONE"/>
            </el-select>
          </el-form-item>
        <el-form-item label="来源">
            <!-- 来源 = 消息的业务类型（急诊候诊超时 / 危急值 / 听班呼叫 …）+ 流程待办；
                 不同类型点「处理」弹的是不同页面，这里选哪一类就只看哪一类 -->
            <el-select v-model="searchForm.source" class="!w-44" clearable filterable placeholder="全部"
                       @change="handleConditionChange">
              <el-option v-if="isTodo || isDone || isMine" label="流程" value="FLOW"/>
              <el-option v-for="opt in MESSAGE_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value"/>
            </el-select>
          </el-form-item>
          <el-form-item label="关键字">
            <el-input v-model="searchForm.keyword" class="!w-52" clearable placeholder="标题/内容/流程/单据号"
                      @keyup.enter="handleSearch"/>
          </el-form-item>
          <el-form-item v-if="isArchive" label="阅读状态">
            <el-select v-model="searchForm.readStatus" class="!w-28" clearable placeholder="全部"
                       @change="handleConditionChange">
              <el-option label="未读" value="0"/>
              <el-option label="已读" value="1"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" type="primary" @click="handleSearch">搜索</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
    </el-card>

    <el-card v-loading="loading" class="table-card" shadow="never">
      <!-- 行左侧色条取 severity（urgent 红 / warning 橙）：厂商工作站的紧急置顶就是这么表达的。
           整行可点：点哪一行就弹哪一条的详情/处置弹框，不必再找「处理」按钮（操作列按钮保留给键盘/精确操作） -->
      <el-table :data="displayRows" :height="tableMaxHeight" :row-class-name="rowClassName" stripe
                style="width: 100%" @row-click="onRowClick">
        <el-table-column align="center" label="来源" width="130">
          <template #default="{ row }">
            <span :class="['inline-block rounded px-2 py-0.5 text-xs font-medium', row.sourceClass]">
              {{ row.sourceLabel }}
            </span>
          </template>
        </el-table-column>
        <!-- 事项只放标题 + 一行业务摘要（患者/单号/科室），正文在「处理/查看」的弹框里看 -->
        <el-table-column label="事项" min-width="190">
          <template #default="{ row }">
            <div class="flex items-start gap-2">
              <span v-if="row.unread" class="mt-1.5 h-2 w-2 flex-shrink-0 rounded-full bg-red-500"></span>
              <div class="min-w-0">
                <div class="truncate text-slate-700" :title="row.title">{{ row.title }}</div>
                <div v-if="row.chipText" class="mt-0.5 truncate text-xs text-slate-400" :title="row.chipText">
                  {{ row.chipText }}
                </div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="发送人" show-overflow-tooltip width="110">
          <template #default="{ row }">{{ row.sender }}</template>
        </el-table-column>
        <!-- 处理人：审批节点是岗位池（18 个药师都能办），列出全名单才有意义——
             列里只放「首个 + 等 N 人」保住宽度，悬浮看整份名单（催办送给谁就照这份说） -->
        <el-table-column label="处理人" width="140">
          <template #default="{ row }">
            <el-popover v-if="row.handlerNames?.length" placement="top" trigger="hover" :width="240">
              <template #reference>
                <span class="cursor-default truncate text-slate-700">{{ handlerBrief(row.handlerNames) }}</span>
              </template>
              <div class="max-h-56 overflow-auto text-xs leading-6 text-slate-600">
                <div v-for="(name, idx) in row.handlerNames" :key="idx">{{ name }}</div>
              </div>
            </el-popover>
            <span v-else class="truncate text-slate-400">{{ row.belongTo || '—' }}</span>
          </template>
        </el-table-column>
        <!-- 阅读状态是消息专属列：「我发起」里还混着流程行，这一列对流程永远是「—」 -->
        <el-table-column v-if="isArchive && !isMine" align="center" label="阅读状态" width="90">
          <template #default="{ row }">
            <span :class="['inline-block rounded px-2 py-0.5 text-xs font-medium', row.readClass]">
              {{ row.readLabel }}
            </span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="处理状态" width="100">
          <template #default="{ row }">
            <span :class="['inline-block rounded px-2 py-0.5 text-xs font-medium', row.stateClass]">
              {{ row.stateLabel }}
            </span>
          </template>
        </el-table-column>
        <!-- 已办行的 time 是处理时刻，表头跟着换，别让「提交时间」挂着处理时间 -->
        <el-table-column :label="isDone ? '处理时间' : '提交时间'" prop="time" width="175"/>
        <!-- 不变「截止时间」空列，改成「时限」：待办看剩余/超时，已办回看原时间，没有时限写「无时限」 -->
        <el-table-column label="时限" width="150">
          <template #default="{ row }">
            <span v-if="row.deadlineText" :class="['text-xs font-medium', row.deadlineClass]">{{ row.deadlineText }}</span>
            <span v-else class="text-xs text-slate-400">无时限</span>
          </template>
        </el-table-column>
        <el-table-column align="center" fixed="right" label="操作" width="250">
          <template #default="{ row }">
            <!-- 流程行的动作按页签分工，别一处塞全：
                 待办 = 单据 / 通过 / 驳回（审批动作只在这里）；
                 已办 = 单据 / 流转（签完的单子回看整条链）；
                 我发起 = 单据 / 催办 / 流转（发起人能做的只有催当前审批人）。
                 看单不跳业务页：审批人（如院领导）没有业务菜单，跳页会被路由守卫弹回工作台。 -->
            <template v-if="row.source === 'FLOW'">
              <el-button :icon="Document" v-if="canOpenBiz(row.raw)" link type="primary" @click.stop="openBiz(row.raw)">单据</el-button>
              <el-button :icon="Bell" v-if="isMine && row.raw.taskStatus === 'PENDING'" :disabled="row.reminded"
                         :title="row.reminded ? '已催办，4 小时内不重复提醒' : '催办给 ' + (handlerBrief(row.handlerNames) || '当前审批人')"
                         link type="warning" @click.stop="urgeFlow(row.raw)">催办</el-button>
              <el-button :icon="Share" v-if="isMine || isDone" link type="primary" @click.stop="openRoute(row.raw)">流转</el-button>
              <template v-if="isTodo">
                <el-button :icon="CircleCheck" link type="success" @click.stop="openFlow(row.raw, 'PASS')">通过</el-button>
                <el-button :icon="CircleClose" link type="danger" @click.stop="openFlow(row.raw, 'REJECT')">驳回</el-button>
              </template>
            </template>
            <!-- 处理/查看统一可点：能不能办由后端按权限与业务规则兜底，
                 列表不再用「请切换岗位」把人挡在门外（处理人一列已写清该谁办）。
                 我发起档里的消息是别人待办的，只给回看，不代别人处置 -->
            <el-button v-else-if="row.raw.handleStatus === 0 && !isMine" :icon="View" link type="primary"
                       @click.stop="openMessage(row.raw)">处理</el-button>
            <el-button v-else :icon="View" link type="primary" @click.stop="openMessage(row.raw)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="displayRows.length === 0 && !loading" class="py-12 text-center text-sm text-slate-400">
        {{ isDone ? '暂无已办' : (isMine ? '暂无发起的流程' : (isArchive ? '暂无消息' : '暂无待办')) }}
      </div>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination
            v-model:current-page="pagination.pageNum"
            v-model:page-size="pagination.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="totalCount"
            layout="total, sizes, prev, pager, next, jumper"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <MessageProcessDialog v-model="processVisible" :message="processTarget" @processed="loadData"/>
    <FlowTaskHandleEdit v-model="handleVisible" :mode="handleMode" :task="handleTask" @saved="loadData"/>
    <FlowRouteDialog v-model="routeVisible" :instance-id="routeInstanceId"/>

    <!-- 流程单据只读详情：审批人从这里看单并直接通过/驳回，全程不离开本页、不跳业务路由。
         七个弹框常驻挂载、各自一个开关：按 flowCode 打开对应那个，v-if 会在 modelValue 已为 true 时
         错过组件内的 watch(visible) 首载。已办行也走这里回看，但不给动作条。 -->
    <RefundDetail
        v-model="bizVisible.refund"
        :apply-status-options="refundDicts.applyStatusOptions"
        :id="bizIds.refund"
        :pay-method-options="refundDicts.payMethodOptions"
        :refund-method-options="refundDicts.refundMethodOptions"
        :refund-type-options="refundDicts.refundTypeOptions"
    >
      <template v-if="bizTask" #actions>
        <TodoBizActions @handle="(m) => handleFromDetail('refund', m)"/>
      </template>
    </RefundDetail>
    <PurchaseOrderDetail
        v-model="bizVisible.purchase"
        :approval-dict="purchaseDicts.approvalDict"
        :category-dict="purchaseDicts.categoryDict"
        :order-id="bizIds.purchase"
    >
      <template v-if="bizTask" #actions>
        <TodoBizActions @handle="(m) => handleFromDetail('purchase', m)"/>
      </template>
    </PurchaseOrderDetail>
    <CheckupPackageDetail v-model="bizVisible.checkupPackage" :id="bizIds.checkupPackage" readonly>
      <template v-if="bizTask" #actions>
        <TodoBizActions @handle="(m) => handleFromDetail('checkupPackage', m)"/>
      </template>
    </CheckupPackageDetail>
    <PriceChangeDetail v-model="bizVisible.priceChange" :id="bizIds.priceChange">
      <template v-if="bizTask" #actions>
        <TodoBizActions @handle="(m) => handleFromDetail('priceChange', m)"/>
      </template>
    </PriceChangeDetail>
    <DrugInboundDetail
        v-model="bizVisible.drugInbound"
        :id="bizIds.drugInbound"
        :status-dict="inboundDicts.status"
        :type-dict="inboundDicts.type"
    >
      <template v-if="bizTask" #actions>
        <TodoBizActions @handle="(m) => handleFromDetail('drugInbound', m)"/>
      </template>
    </DrugInboundDetail>
    <ArchiveBorrowDetail
        v-model="bizVisible.archiveBorrow"
        :id="bizIds.archiveBorrow"
        :status-dict="archiveBorrowDicts.status"
        :type-dict="archiveBorrowDicts.type"
    >
      <template v-if="bizTask" #actions>
        <TodoBizActions @handle="(m) => handleFromDetail('archiveBorrow', m)"/>
      </template>
    </ArchiveBorrowDetail>
    <DeviceRentalDetail v-model="bizVisible.deviceRental" :id="bizIds.deviceRental">
      <template v-if="bizTask" #actions>
        <TodoBizActions @handle="(m) => handleFromDetail('deviceRental', m)"/>
      </template>
    </DeviceRentalDetail>
    <ArrearsDisposalDetail v-model="bizVisible.arrearsDisposal" :id="bizIds.arrearsDisposal">
      <template v-if="bizTask" #actions>
        <TodoBizActions @handle="(m) => handleFromDetail('arrearsDisposal', m)"/>
      </template>
    </ArrearsDisposalDetail>
  </div>
</template>

<script lang="js" setup>
import {computed, onMounted, reactive, ref} from 'vue'
import {useRoute} from 'vue-router'
import {Refresh, Search, View, CircleClose, CircleCheck, Document, Bell, Share} from '@element-plus/icons-vue'
import {ElMessage} from 'element-plus'
import {getMessageList, readMessage} from '@/api/system'
import {flowMyHandled, flowMyStarted, flowMyTasks, flowUrge} from '@/api/workflow'
import {hasAnyPermission, hasPermission, loadPermissions} from '@/lib/permission'
import {
  MESSAGE_TYPE_OPTIONS,
  messageDeadline,
  messageActionOwner,
  messageActionPermissions,
  messageHandleStatusMeta,
  messageLabel,
  messagePayloadChips,
  messageTagClass,
} from '@/lib/messageCatalog'
import MessageProcessDialog from '@/components/his/MessageProcessDialog.vue'
import FlowTaskHandleEdit from '@/views/workflow/FlowTaskHandleEdit.vue'
import FlowRouteDialog from '@/views/workflow/FlowRouteDialog.vue'
import RefundDetail from '@/views/refund/RefundDetail.vue'
import PurchaseOrderDetail from '@/views/pharmacy/PurchaseOrderDetail.vue'
import CheckupPackageDetail from '@/views/checkup/CheckupPackageDetail.vue'
import PriceChangeDetail from '@/views/price/PriceChangeDetail.vue'
import DrugInboundDetail from '@/views/pharmacy/DrugInboundDetail.vue'
import ArchiveBorrowDetail from '@/views/medical-record/ArchiveBorrowDetail.vue'
import DeviceRentalDetail from '@/views/equipment/DeviceRentalDetail.vue'
import ArrearsDisposalDetail from '@/views/arrears/ArrearsDisposalDetail.vue'
import TodoBizActions from './TodoBizActions.vue'
import {loadDictDataMap} from '@/lib/dict-cache'
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination'
import {useTableMaxHeight} from '@/lib/useTableMaxHeight'

// 待办视图两类来源各自一次取满（PageParam 上限 200），在内存里合并排序分页；
// 全部消息视图数据量无上限，走后端分页，前端只拿当前页。
const TODO_FETCH_SIZE = 200

const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight()

const route = useRoute()
const loading = ref(false)
const pagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0})
const searchForm = ref({
  // 数据范围：TODO 待办（默认）/ ALL 全部消息；/messages 老链接重定向过来带 scope=ALL
  scope: String(route.query.scope || '').toUpperCase() === 'ALL' ? 'ALL' : 'TODO',
  // 办理状态：待办理 / 已处理——「已办」不再是独立页签，它只是待办表的另一种状态
  todoState: 'PENDING',
  source: '',
  keyword: '',
  readStatus: '',
})
const isTodo = computed(() => searchForm.value.scope === 'TODO' && searchForm.value.todoState !== 'DONE')
const isMine = computed(() => searchForm.value.scope === 'MINE')
// 已处理 = 我签过字的流程（后端按流转轨迹取），与消息档案是两套数据源
const isDone = computed(() => searchForm.value.scope === 'TODO' && searchForm.value.todoState === 'DONE')
// 非「待办」档且非「已办」档（待阅 / 我发起 / 全部消息）都是消息档案，走后端分页
const isArchive = computed(() => !isTodo.value && !isDone.value)
// 后端分页的档位：纯消息档案 + 已办；「我发起」要合流程行，走内存分页
const isPaged = computed(() => isDone.value || (isArchive.value && !isMine.value))

const rows = ref([])
const todoMerged = ref([])
const canHandleFlow = ref(false)
const canHandleMessage = ref(false)

/** 截止时间已过且仍待处理 → 标红（时限类消息才有截止时间，其余显示「—」） */
const isOverdue = (deadline, handleStatus) => {
  if (!deadline || handleStatus !== 0)
    return false
  const at = new Date(String(deadline).replace(' ', 'T'))
  return !isNaN(at.getTime()) && at.getTime() < Date.now()
}

/** 时限文案：待办看「剩 X / 超时 X」，已办只回看原截止时间，没有时限返回空串（列表显示「无时限」） */
const deadlineTextOf = (deadline, handleStatus) => {
  if (!deadline)
    return ''
  if (handleStatus !== 0)
    return deadline
  const at = new Date(String(deadline).replace(' ', 'T'))
  if (isNaN(at.getTime()))
    return deadline
  const diff = at.getTime() - Date.now()
  const mins = Math.floor(Math.abs(diff) / 60000)
  const span = mins >= 1440
    ? `${Math.floor(mins / 1440)}天${Math.floor((mins % 1440) / 60)}时`
    : mins >= 60 ? `${Math.floor(mins / 60)}时${mins % 60}分` : `${mins}分`
  return diff < 0 ? `超时 ${span}` : `剩 ${span}`
}

const deadlineClassOf = (deadline, handleStatus) => {
  if (!deadline)
    return ''
  if (handleStatus !== 0)
    return 'text-slate-400'
  return isOverdue(deadline, handleStatus) ? 'text-red-600' : 'text-amber-600'
}

/** payload 里已有的「已经超了多久」的客观事实：病案超期天数、急诊候诊超目标时长、转诊已等待时长。
 *  这些不是推算出来的截止时间，是业务侧算好的时长，可直接当「时限」列的红色/橙色提示。 */
const payloadOf = (m) => {
  try {
    return typeof m.payload === 'string' ? JSON.parse(m.payload) : (m.payload || null)
  } catch {
    return null
  }
}

const elapsedTextOf = (m) => {
  const p = payloadOf(m)
  if (!p)
    return null
  const days = Number(p.overdueDays ?? 0)
  if (days > 0)
    return {text: `超期 ${days}天`, cls: 'text-red-600', red: true}
  const wait = Number(p.waitMinutes ?? 0)
  const target = Number(p.targetSeeMinutes ?? 0)
  if (wait > 0 && target > 0 && wait > target)
    return {text: `超时 ${wait - target}分`, cls: 'text-red-600', red: true}
  const hours = Number(p.waitedHours ?? 0)
  if (hours > 0)
    return {text: `已等待 ${hours}时`, cls: 'text-amber-600', red: false}
  return null
}

/** 发送人：人工发出的写操作人姓名；定时任务自动发的（create_by 为空或 system:xxx）统一显示「系统」 */
const senderOf = (createBy) => {
  const name = String(createBy || '').trim()
  if (!name || name.startsWith('system:'))
    return '系统'
  return name
}

const normalizeMessage = (m) => {
  const meta = messageHandleStatusMeta(m.handleStatus)
  const deadline = messageDeadline(m)
  const deadlineText = deadlineTextOf(deadline, m.handleStatus)
  // 有明确截止时间就用倒计时；没有就用业务侧已算好的「超时/超期/已等待」事实
  const elapsed = m.handleStatus === 0 ? elapsedTextOf(m) : null
  return {
    key: 'M-' + m.messageId,
    source: 'MESSAGE',
    bizType: m.bizType,
    sourceLabel: messageLabel(m.bizType),
    sourceClass: messageTagClass(m.bizType),
    title: m.title || '(无标题)',
    // 列表只放标题：正文可能上千字，点「处理/查看」在弹框里看
    sender: senderOf(m.createBy),
    belongTo: m.receiverName || '',
    // 业务摘要（患者/单号/科室…取 payload 前两项），给标题补上下文，比一整段正文克制
    chipText: messagePayloadChips(m.payload).slice(0, 2).map(c => c.text).join(' · '),
    severity: m.severity || '',
    unread: m.readStatus === 0,
    readLabel: m.readStatus === 0 ? '未读' : '已读',
    readClass: m.readStatus === 0 ? 'bg-red-100 text-red-700' : 'bg-slate-100 text-slate-600',
    // 通知型（handle_status=NULL）没有处置回执，显示「—」而不是假装待处理
    stateLabel: meta?.label || '',
    stateClass: meta?.tagClass || 'bg-slate-100 text-slate-500',
    canProcess: m.handleStatus === 0 && canHandleMessage.value && hasAnyPermission(messageActionPermissions(m.bizType)),
    ownerRole: messageActionOwner(m.bizType),
    time: m.sendTime || '',
    deadline,
    overdue: isOverdue(deadline, m.handleStatus) || Boolean(elapsed?.red),
    deadlineText: deadlineText || elapsed?.text || '',
    deadlineClass: deadlineText ? deadlineClassOf(deadline, m.handleStatus) : (elapsed?.cls || ''),
    raw: m,
    sortTime: m.sendTime || '',
  }
}

/** 处理人摘要：单个直接给名字，多人给「首个 等 N 人」，全名单在悬浮层里 */
const handlerBrief = (names) => {
  if (!names?.length)
    return ''
  return names.length > 1 ? `${names[0]} 等 ${names.length} 人` : names[0]
}

const normalizeFlow = (t) => ({
  key: 'F-' + t.taskId,
  source: 'FLOW',
  bizType: '',
  sourceLabel: '流程待办',
  sourceClass: 'bg-sky-100 text-sky-700',
  title: t.flowName || '(未命名流程)',
  subtitle: '当前节点：' + (t.nodeName || ''),
  sender: senderOf(t.createBy || t.startUserName),
  belongTo: t.assigneeName || '',
  handlerNames: t.handlerNames || [],
  chipText: '当前节点：' + (t.nodeName || ''),
  severity: '',
  unread: false,
  readLabel: '',
  readClass: 'bg-slate-100 text-slate-500',
  stateLabel: t.statusLabel || '待审批',
  stateClass: 'bg-sky-100 text-sky-700',
  canProcess: false,
  ownerRole: '',
  time: t.createTime || '',
  deadline: t.dueTime || '',
  overdue: isOverdue(t.dueTime, 0),
  deadlineText: deadlineTextOf(t.dueTime, 0),
  deadlineClass: deadlineClassOf(t.dueTime, 0),
  // 已催办（含定时超时提醒）后按钮置灰：前端拦一道，后端还有 4 小时判重兜底
  reminded: Boolean(t.remindTime),
  raw: t,
  sortTime: t.createTime || '',
})

/** 行左侧色条取消息 severity（urgent 危急值 / warning 待办提醒）；可点行额外加手型光标 */
const rowClassName = ({row}) => {
  const classes = []
  if (row.severity === 'urgent')
    classes.push('row-urgent')
  if (row.severity === 'warning')
    classes.push('row-warning')
  if (row.source === 'MESSAGE' && !isMine.value)
    classes.push('row-clickable')
  return classes.join(' ')
}

/** 点行打开该条的详情/处置弹框；流程行直接开单据（审批就在里面批），Messages 行开消息 */
const onRowClick = (row, column) => {
  if (column?.type === 'selection')
    return
  // 流程行：点行=看单（已办为只读回看，待办底带通过/驳回）
  if (row.source === 'FLOW') {
    if (canOpenBiz(row.raw)) {
      openBiz(row.raw)
    }
    return
  }
  if (isMine.value)
    return
  openMessage(row.raw)
}

/** 顶部页签样式：选中态用主色，非选中态浅底 —— 与厂商工作站的「待办/消息」标签一致 */
const tabClass = (scope) => [
  'rounded-md px-4 py-1.5 text-sm transition',
  searchForm.value.scope === scope
    ? 'bg-[#1269B5] font-medium text-white shadow-sm'
    : 'bg-slate-100 text-slate-600 hover:bg-slate-200',
]

/* ---------- 页签切换 ---------- */
const switchScope = (scope) => {
  // 点「待办」页签时，若当前停在已处理就先退回待办理——页签点的是身份，不是上一次的筛选
  if (scope === 'TODO' && searchForm.value.scope === 'TODO') {
    if (searchForm.value.todoState === 'DONE') {
      searchForm.value.todoState = 'PENDING'
      handleTodoStateChange()
    }
    return
  }
  searchForm.value.scope = scope
  searchForm.value.todoState = 'PENDING'
  handleScopeChange()
}

const handleTodoStateChange = () => {
  if (isDone.value && searchForm.value.source && searchForm.value.source !== 'FLOW')
    searchForm.value.source = ''
  pagination.value.pageNum = 1
  loadData()
}

const overdueTotal = computed(() => todoMerged.value.filter(r => r.overdue).length)
const urgentTotal = computed(() => todoMerged.value.filter(r => r.severity === 'urgent').length)

const totalCount = computed(() => (isPaged.value ? pagination.value.total : todoMerged.value.length))
const displayRows = computed(() => {
  if (isPaged.value)
    return rows.value
  const start = (pagination.value.pageNum - 1) * pagination.value.pageSize
  return todoMerged.value.slice(start, start + pagination.value.pageSize)
})

/* ---------- 待办视图：消息待办 + 流程待办 内存合并 ---------- */
const loadTodo = async () => {
  const src = searchForm.value.source
  const messageParams = {handleStatus: 0, pageNum: 1, pageSize: TODO_FETCH_SIZE}
  // 来源选的是具体业务类型时，只拉这一类消息
  if (src && src !== 'FLOW')
    messageParams.bizType = src
  const messageRes = await getMessageList(messageParams)
  const messageRows = (messageRes.data?.records || []).map(normalizeMessage)

  let flowRows = []
  if (canHandleFlow.value && (!src || src === 'FLOW')) {
    const flowRes = await flowMyTasks({pageNum: 1, pageSize: TODO_FETCH_SIZE})
    flowRows = flowRes.code === 200 ? (flowRes.data?.records || []).map(normalizeFlow) : []
  }

  const kw = searchForm.value.keyword.trim().toLowerCase()
  // 排序照厂商工作站的轻重顺序：危急值(urgent) → 已超时 → 其余按时间倒序，
  // 而不是单纯按时间排让危急值淹没在一堆通知里
  const weight = r => (r.severity === 'urgent' ? 0 : r.overdue ? 1 : 2)
  todoMerged.value = [...messageRows, ...flowRows]
      .filter(r => !src || (src === 'FLOW' ? r.source === 'FLOW' : r.bizType === src))
      .filter(r => !kw || [r.title, r.subtitle, r.belongTo, r.raw.businessId, r.raw.flowName, r.raw.nodeName]
          .some(v => String(v || '').toLowerCase().includes(kw)))
      .sort((a, b) => weight(a) - weight(b) || String(b.sortTime).localeCompare(String(a.sortTime)))
  clampPage()
}

/** 已办行：节点 + 审批意见做副标题，时间列取处理时间，不再有通过/驳回 */
const normalizeHandled = (t) => ({
  key: 'H-' + t.taskId,
  source: 'FLOW',
  bizType: '',
  sourceLabel: '流程已办',
  sourceClass: 'bg-emerald-100 text-emerald-700',
  title: t.flowName || '(未命名流程)',
  subtitle: '节点：' + (t.nodeName || '') + (t.handleMessage ? ' · 意见：' + t.handleMessage : ''),
  sender: '',
  belongTo: t.assigneeName || '',
  chipText: '节点：' + (t.nodeName || '') + (t.handleMessage ? ' · 意见：' + t.handleMessage : ''),
  severity: '',
  unread: false,
  readLabel: '',
  readClass: 'bg-slate-100 text-slate-500',
  stateLabel: t.statusLabel || '已处理',
  stateClass: t.taskStatus === 'REJECT' ? 'bg-red-100 text-red-700' : 'bg-emerald-100 text-emerald-700',
  canProcess: false,
  ownerRole: '',
  time: t.handleTime || '',
  deadline: '',
  overdue: false,
  deadlineText: '',
  deadlineClass: '',
  raw: t,
  sortTime: t.handleTime || '',
})

/* ---------- 已办视图：我签过字的流程，后端分页 ---------- */
const loadDone = async () => {
  const params = {pageNum: pagination.value.pageNum, pageSize: pagination.value.pageSize}
  if (searchForm.value.keyword)
    params.keyword = searchForm.value.keyword
  const res = await flowMyHandled(params)
  rows.value = (res.data?.records || []).map(normalizeHandled)
  pagination.value.total = Number(res.data?.total || 0)
}

/* ---------- 我发起：我发出的消息 + 我发起的流程实例，内存合并 ---------- */
const loadMine = async () => {
  const src = searchForm.value.source
  const msgParams = {mine: true, pageNum: 1, pageSize: TODO_FETCH_SIZE}
  if (src && src !== 'FLOW')
    msgParams.bizType = src
  const msgRes = await getMessageList(msgParams)
  const messageRows = (msgRes.data?.records || []).map(normalizeMessage)

  let flowRows = []
  if (canHandleFlow.value && (!src || src === 'FLOW')) {
    const flowRes = await flowMyStarted({pageNum: 1, pageSize: TODO_FETCH_SIZE})
    flowRows = flowRes.code === 200 ? (flowRes.data?.records || []).map(normalizeStarted) : []
  }

  const kw = searchForm.value.keyword.trim().toLowerCase()
  todoMerged.value = [...messageRows, ...flowRows]
      .filter(r => !src || (src === 'FLOW' ? r.source === 'FLOW' : r.bizType === src))
      .filter(r => !kw || [r.title, r.subtitle, r.belongTo, r.raw.businessId, r.raw.flowName, r.raw.nodeName]
          .some(v => String(v || '').toLowerCase().includes(kw)))
      .sort((a, b) => String(b.sortTime).localeCompare(String(a.sortTime)))
  clampPage()
}

/**
 * 我发起行：我的单走到哪、现在压在谁手上。
 * 没有 PENDING 任务 = 已通过/驳回/撤回，此时不给催办（后端也没有可催的对象）。
 */
const normalizeStarted = (t) => {
  const running = t.taskStatus === 'PENDING'
  return {
    key: 'S-' + (t.instanceId || t.taskId),
    source: 'FLOW',
    bizType: '',
    sourceLabel: '我发起',
    sourceClass: 'bg-indigo-100 text-indigo-700',
    title: t.flowName || '(未命名流程)',
    subtitle: running ? '当前节点：' + (t.nodeName || '') : (t.statusLabel || ''),
    sender: '',
    belongTo: running ? (t.assigneeName || '') : '',
    handlerNames: running ? (t.handlerNames || []) : [],
    chipText: running ? '当前节点：' + (t.nodeName || '') : (t.statusLabel || ''),
    severity: '',
    unread: false,
    readLabel: '',
    readClass: 'bg-slate-100 text-slate-500',
    stateLabel: t.statusLabel || '',
    stateClass: running ? 'bg-sky-100 text-sky-700' : 'bg-slate-100 text-slate-600',
    canProcess: false,
    ownerRole: '',
    time: t.createTime || '',
    deadline: running ? (t.dueTime || '') : '',
    overdue: isOverdue(t.dueTime, 0),
    deadlineText: running ? deadlineTextOf(t.dueTime, 0) : '',
    deadlineClass: running ? deadlineClassOf(t.dueTime, 0) : '',
    reminded: Boolean(t.remindTime),
    raw: t,
    sortTime: t.createTime || '',
  }
}

/* ---------- 全部消息视图：后端分页 ---------- */
const loadArchive = async () => {
  const src = searchForm.value.source
  const params = {pageNum: pagination.value.pageNum, pageSize: pagination.value.pageSize}
  // 待阅 = 通知型（handle_status 为空，看完即算）；我发起 = 按发送人取自己发出的
  if (searchForm.value.scope === 'READ')
    params.notifyOnly = true
  if (searchForm.value.scope === 'MINE')
    params.mine = true
  if (searchForm.value.keyword)
    params.keyword = searchForm.value.keyword
  if (src && src !== 'FLOW')
    params.bizType = src
  if (searchForm.value.readStatus !== '')
    params.readStatus = searchForm.value.readStatus
  const res = await getMessageList(params)
  rows.value = (res.data?.records || []).map(normalizeMessage)
  pagination.value.total = Number(res.data?.total || 0)
}

const loadData = async () => {
  loading.value = true
  try {
    if (isDone.value)
      await loadDone()
    else if (isMine.value)
      await loadMine()
    else if (isArchive.value)
      await loadArchive()
    else
      await loadTodo()
  } catch (e) {
    console.error('加载统一待办失败', e)
  } finally {
    loading.value = false
  }
}

/** 页码越界夹回（内存分页删行后常见） */
const clampPage = () => {
  const pages = Math.max(1, Math.ceil(todoMerged.value.length / pagination.value.pageSize))
  if (pagination.value.pageNum > pages)
    pagination.value.pageNum = pages
}

const handleSearch = () => {
  pagination.value.pageNum = 1
  loadData()
}
const handleConditionChange = () => {
  pagination.value.pageNum = 1
  loadData()
}
const handleScopeChange = () => {
  // 流程待办只存在于「待办」范围，切到全部消息时清掉这个来源
  if (isArchive.value && searchForm.value.source === 'FLOW')
    searchForm.value.source = ''
  // 已办只有流程一种来源，消息类型筛选带过来会让下拉显示的条件与实际查询不符
  if (isDone.value && searchForm.value.source && searchForm.value.source !== 'FLOW')
    searchForm.value.source = ''
  pagination.value.pageNum = 1
  loadData()
}
const handleReset = () => {
  searchForm.value = {scope: 'TODO', todoState: 'PENDING', source: '', keyword: '', readStatus: ''}
  pagination.value.pageNum = 1
  loadData()
}
const handleSizeChange = (val) => {
  pagination.value.pageSize = val
  pagination.value.pageNum = 1
  if (isPaged.value)
    loadData()
  else
    clampPage()
}
const handleCurrentChange = (val) => {
  pagination.value.pageNum = val
  if (isPaged.value)
    loadData()
}

/* ---------- 消息处置（按来源由 MessageProcessDialog 分支渲染） ---------- */
const processVisible = ref(false)
const processTarget = ref(null)
const openMessage = async (m) => {
  // 打开即置读：看过 ≠ 办完，待办型仍需「处理」里走各自闭环
  if (m.readStatus === 0) {
    try {
      await readMessage(m.messageId)
      m.readStatus = 1
    } catch (e) {
      console.error('标记已读失败', e)
    }
  }
  processTarget.value = m
  processVisible.value = true
}

/* ---------- 流程待办处置 ---------- */
const handleVisible = ref(false)
const handleMode = ref('PASS')
const handleTask = ref(null)
const openFlow = (task, mode) => {
  handleTask.value = task
  handleMode.value = mode
  handleVisible.value = true
}

/* 已办行回看流转：只读路径，不给动作 */
const routeVisible = ref(false)
const routeInstanceId = ref('')
const openRoute = (task) => {
  routeInstanceId.value = task?.instanceId || ''
  routeVisible.value = true
}

/** 催办：只推站内信给当前节点审批人，不动单据状态；4 小时内重复点由后端拦（后端已提示，这里不再弹） */
const urgeFlow = async (task) => {
  try {
    const res = await flowUrge({taskId: task.taskId})
    ElMessage.success(`已催办，送达 ${res.data ?? 0} 人`)
    await loadTodo()
  } catch (e) {
    console.error('催办失败', e)
  }
}

/**
 * 流程任务对应的单据只读详情：审批人在这里看单、在这里批，**全程不跳业务路由**。
 * 院领导这类「只审不办」的角色没有任何业务菜单，跳页会被路由守卫判「不属于当前角色」弹回工作台，
 * 等于闭眼批单；其余审批人（药师、病案室、设备科、财务科）也不该为了审一张单去持有整块业务菜单。
 * PATIENT_CONSULT 是患者端问答、EMR_QC_REVIEW 走的是病历提交回执，不在此表 → 不显示「单据」按钮。
 */
const FLOW_BIZ_DETAIL = {
  REFUND_APPLY: {visible: 'refund', id: 'refund'},
  PURCHASE_ORDER: {visible: 'purchase', id: 'purchase'},
  CHECKUP_PACKAGE_PRICE: {visible: 'checkupPackage', id: 'checkupPackage'},
  PRICE_CHANGE_APPROVAL: {visible: 'priceChange', id: 'priceChange'},
  DRUG_INBOUND: {visible: 'drugInbound', id: 'drugInbound'},
  ARCHIVE_BORROW: {visible: 'archiveBorrow', id: 'archiveBorrow'},
  DEVICE_RENTAL: {visible: 'deviceRental', id: 'deviceRental'},
  ARREARS_DISPOSAL: {visible: 'arrearsDisposal', id: 'arrearsDisposal'},
}

const bizVisible = reactive({
  refund: false,
  purchase: false,
  checkupPackage: false,
  priceChange: false,
  drugInbound: false,
  archiveBorrow: false,
  deviceRental: false,
  arrearsDisposal: false,
})
const bizIds = reactive({
  refund: null,
  purchase: null,
  checkupPackage: null,
  priceChange: null,
  drugInbound: null,
  archiveBorrow: null,
  deviceRental: null,
  arrearsDisposal: null,
})
// 当前看单对应的任务：已办回看时为 null（不给通过/驳回），待办行才有动作条
const bizTask = ref(null)
// 单据详情里的字典：待办页不常驻这几个字典，第一次需要时才拉（按域只拉一次）
const refundDicts = reactive({
  applyStatusOptions: [],
  refundTypeOptions: [],
  refundMethodOptions: [],
  payMethodOptions: [],
})
const purchaseDicts = reactive({approvalDict: [], categoryDict: []})
const inboundDicts = reactive({status: [], type: []})
const archiveBorrowDicts = reactive({status: [], type: []})
const bizDictLoaded = reactive({refund: false, purchase: false, inbound: false, archiveBorrow: false})

const ensureBizDicts = async (flowCode) => {
  if (flowCode === 'REFUND_APPLY' && !bizDictLoaded.refund) {
    bizDictLoaded.refund = true
    const map = await loadDictDataMap('his_refund_apply_type,his_refund_apply_status,his_refund_method,his_pay_method')
    refundDicts.refundTypeOptions = map.his_refund_apply_type || []
    refundDicts.applyStatusOptions = map.his_refund_apply_status || []
    refundDicts.refundMethodOptions = map.his_refund_method || []
    refundDicts.payMethodOptions = map.his_pay_method || []
  }
  if (flowCode === 'PURCHASE_ORDER' && !bizDictLoaded.purchase) {
    bizDictLoaded.purchase = true
    const map = await loadDictDataMap('his_purchase_approval_status,his_equipment_category')
    purchaseDicts.approvalDict = map.his_purchase_approval_status || []
    purchaseDicts.categoryDict = map.his_equipment_category || []
  }
  if (flowCode === 'DRUG_INBOUND' && !bizDictLoaded.inbound) {
    bizDictLoaded.inbound = true
    const map = await loadDictDataMap('his_inbound_status,his_drug_inbound_type')
    inboundDicts.status = map.his_inbound_status || []
    inboundDicts.type = map.his_drug_inbound_type || []
  }
  if (flowCode === 'ARCHIVE_BORROW' && !bizDictLoaded.archiveBorrow) {
    bizDictLoaded.archiveBorrow = true
    const map = await loadDictDataMap('his_archive_borrow_type,his_archive_borrow_status')
    archiveBorrowDicts.type = map.his_archive_borrow_type || []
    archiveBorrowDicts.status = map.his_archive_borrow_status || []
  }
}

const canOpenBiz = (task) => Boolean(task?.businessId) && Boolean(FLOW_BIZ_DETAIL[task.flowCode])

const openBiz = async (task) => {
  const slot = task?.businessId ? FLOW_BIZ_DETAIL[task.flowCode] : null
  if (!slot) {
    return
  }
  // 只有「待办」页签的单据详情给动作条：已办已签字、我发起是等别人签，都不该出现通过/驳回
  bizTask.value = isTodo.value ? task : null
  bizIds[slot.id] = task.businessId
  bizVisible[slot.visible] = true
  await ensureBizDicts(task.flowCode)
}

/** 单据详情底部点「通过/驳回」：先收起详情，再在本页弹处置框（不跳路由） */
const handleFromDetail = (slot, mode) => {
  const task = bizTask.value
  bizVisible[slot] = false
  if (task) {
    openFlow(task, mode)
  }
}

onMounted(async () => {
  await loadPermissions()
  canHandleFlow.value = hasPermission('workflow:task:handle')
  canHandleMessage.value = hasPermission('portal:messages:edit')
  loadData()
})
</script>

<style scoped>
/* 行左侧色条取 severity：危急值(urgent) 红、待办提醒(warning) 橙。
   el-table 的 row-class-name 加在 tr 上，scoped 里必须 :deep 才能命中子组件节点。 */
:deep(.el-table .row-urgent td:first-child) {
  box-shadow: inset 3px 0 0 #ef4444;
}

:deep(.el-table .row-warning td:first-child) {
  box-shadow: inset 3px 0 0 #f59e0b;
}

/* 可点行给手型，免得用户还得去猜哪列是操作入口 */
:deep(.el-table .row-clickable) {
  cursor: pointer;
}
</style>
