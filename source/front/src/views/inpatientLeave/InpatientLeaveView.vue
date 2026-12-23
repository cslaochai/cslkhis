<template>
  <div data-testid="inpatient-leave-page">
    <!-- 统计卡 -->
    <div class="mb-3 grid grid-cols-12 gap-2">
      <el-card v-for="c in statCards" :key="c.k" class="!rounded-lg !py-1" shadow="never">
        <div class="text-center">
          <div :class="['text-xl font-semibold', c.cls]" :data-testid="'stat-' + c.k">{{ stats[c.k] ?? 0 }}</div>
          <div class="mt-0.5 text-[11px] text-slate-400">{{ c.label }}</div>
        </div>
      </el-card>
    </div>

    <!-- 在院患者横幅：选中即在院患者开请假单 -->
    <div class="mb-3 flex flex-wrap items-center gap-2">
      <el-select v-model="bannerAdmission" :fit-input-width="false" class="!w-80" clearable data-testid="lv-banner-admission"
                 filterable placeholder="选择在院患者直接开请假单" @change="onBannerPick">
        <el-option v-for="p in inpatients" :key="p.admissionId"
                   :label="`${p.bedNo || ''}床 ${p.patientName}（${p.wardName || p.deptName || ''}，待审批 ${p.activeLeaveCount ?? 0} 张）`"
                   :value="p.admissionId"/>
      </el-select>
      <el-button v-perm="'ipd:leave:add'" :icon="Plus" data-testid="lv-new" type="primary"
                 @click="openForm(null, null)">新建请假单
      </el-button>
    </div>

    <!-- 查询卡 -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <el-form :model="q" inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="q.keyword" clearable data-testid="lv-keyword" placeholder="单号/患者/住院号/去向"
                    style="width:220px" @keyup.enter="q.pageNum = 1; loadList()"/>
        </el-form-item>
        <el-form-item label="类别">
          <el-select v-model="q.leaveType" clearable data-testid="lv-filter-type" placeholder="类别"
                     style="width:150px">
            <el-option v-for="d in dict.type" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="q.leaveStatus" clearable data-testid="lv-filter-status" placeholder="状态"
                     style="width:120px">
            <el-option v-for="d in dict.status" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
          </el-select>
        </el-form-item>
        <el-form-item label="申请日期">
          <el-date-picker v-model="q.startDate" data-testid="lv-start" placeholder="申请起" style="width:150px"
                          type="date" value-format="YYYY-MM-DD"/>
          <el-date-picker v-model="q.endDate" data-testid="lv-end" placeholder="申请止" style="width:150px"
                          type="date" value-format="YYYY-MM-DD"/>
        </el-form-item>
        <el-form-item>
          <el-button :icon="Search" data-testid="lv-search" type="primary" @click="q.pageNum = 1; loadList()">查询
          </el-button>
          <el-button :icon="Refresh" data-testid="lv-reset" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 台账 -->
    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-testid="lv-table" stripe>
        <el-table-column label="单号" min-width="160" prop="leaveNo"/>
        <el-table-column label="患者" min-width="190">
          <template #default="{ row }">
            <div class="leading-tight">{{ row.patientName }}</div>
            <div class="text-xs text-slate-400">{{ row.admissionNo || '' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="科室/病区/床位" min-width="240" show-overflow-tooltip>
          <template #default="{ row }">{{ row.deptName || '' }} / {{ row.wardName || '' }} / {{
              row.bedNo || ''
            }}
          </template>
        </el-table-column>
        <el-table-column label="类别" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ typeText(row.leaveType) }}</template>
        </el-table-column>
        <el-table-column label="去向" min-width="160" prop="destination" show-overflow-tooltip/>
        <el-table-column label="随行/联系人" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{
              row.companionName
            }}{{ row.companionName ? `（${relationText(row.companionRelation)}）` : '' }}
          </template>
        </el-table-column>
        <el-table-column label="预计离院 → 返回" min-width="240">
          <template #default="{ row }">{{ fmt(row.expectedLeaveTime).slice(5, 16) }} →
            {{ fmt(row.expectedReturnTime).slice(5, 16) }}
          </template>
        </el-table-column>
        <el-table-column label="审批医师" prop="doctorName" width="110" show-overflow-tooltip/>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :data-testid="'lv-status-' + row.leaveNo" :type="statusTag(Number(row.leaveStatus))" size="small">
              {{ statusText(row.leaveStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="300">
          <template #default="{ row }">
            <OpCell :actions="opActions(row)"/>
          </template>
        </el-table-column>
      </el-table>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination v-model:current-page="q.pageNum" v-model:page-size="q.pageSize" :page-sizes="PAGE_SIZES"
                       :total="total" data-testid="lv-pagination" layout="total, sizes, prev, pager, next"
                       @current-change="loadList" @size-change="q.pageNum = 1; loadList()"/>
      </div>
    </el-card>

    <!-- 申请表单弹框 -->
    <InpatientLeaveEdit v-model="editVisible" :base="editBase" :dict-relation="dict.relation" :dict-type="dict.type"
                        :inpatients="inpatients" :row="editRow" @saved="reloadAll"/>

    <!-- 审批弹框（批准即医师电子签名 / 拒绝必填理由） -->
    <InpatientLeaveApprove v-model="approveVisible" :row="approveRow" @saved="reloadAll"/>

    <!-- 取消弹框 -->
    <el-dialog v-model="cxVisible" data-testid="lv-cancel-dialog" title="取消请假单" width="480px">
      <p class="mb-2 text-sm text-slate-500">仅「待审批/已批准」可取消。</p>
      <el-input v-model="cx.cancelReason" :rows="3" data-testid="lv-cancel-reason" maxlength="500" placeholder="取消原因（必填）"
                show-word-limit type="textarea"/>
      <template #footer>
        <el-button :loading="cxSaving" data-testid="lv-cancel-submit" type="danger" @click="doCancel">确认取消
        </el-button>
        <el-button data-testid="lv-cancel-cancel" @click="cxVisible = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 登记离院弹框（已批准 → 已离院） -->
    <el-dialog v-model="coVisible" data-testid="lv-checkout-dialog" title="登记离院" width="520px">
      <el-form label-width="110px">
        <el-form-item label="请假单"><span>{{ co.leaveNo }}</span></el-form-item>
        <el-form-item label="实际离院时间">
          <el-date-picker v-model="co.actualLeaveTime" data-testid="lv-checkout-time" type="datetime"
                          value-format="YYYY-MM-DD HH:mm:ss" placeholder="留空取当前时间" style="width:230px"/>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="co.remark" :rows="2" maxlength="500" show-word-limit type="textarea"
                    placeholder="可选" data-testid="lv-checkout-remark"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :loading="coSaving" type="primary" data-testid="lv-checkout-submit" @click="doCheckOut">确认离院
        </el-button>
        <el-button data-testid="lv-checkout-cancel" @click="coVisible = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 登记回院弹框（已离院 → 已返回） -->
    <el-dialog v-model="ciVisible" data-testid="lv-checkin-dialog" title="登记回院" width="520px">
      <el-form label-width="110px">
        <el-form-item label="请假单"><span>{{ ci.leaveNo }}</span></el-form-item>
        <el-form-item label="实际返回时间">
          <el-date-picker v-model="ci.actualReturnTime" data-testid="lv-checkin-time" type="datetime"
                          value-format="YYYY-MM-DD HH:mm:ss" placeholder="留空取当前时间" style="width:230px"/>
        </el-form-item>
        <el-form-item label="返回情况">
          <el-input v-model="ci.returnNote" :rows="2" maxlength="500" show-word-limit type="textarea"
                    placeholder="可选：返院情况、体征等" data-testid="lv-checkin-note"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :loading="ciSaving" type="primary" data-testid="lv-checkin-submit" @click="doCheckIn">确认回院
        </el-button>
        <el-button data-testid="lv-checkin-cancel" @click="ciVisible = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 详情（只读，行点击打开） -->
    <InpatientLeaveDetail v-model="detailVisible" :dict-relation="dict.relation" :dict-status="dict.status"
                          :dict-type="dict.type" :id="detailId"/>
  </div>
</template>

<script setup>

import OpCell from '@/components/his/OpCell.vue';
/**
 * 住院患者请假离院备案（菜单 320 / 路由 /inpatient-leave，后端 /patient/inpatient/leave）
 *
 * 备案流程：申请（护士/医生代填）→ 审批（批准即医师电子签名锁定，biz_type=10；或拒绝必填理由）。
 * 系统只做备案，不记录、不推断患者实际是否离院/返回。
 */
import {computed, onMounted, reactive, ref} from 'vue'
import {ElMessage} from 'element-plus'
import {Plus, Printer, Refresh, Search, CircleClose, CircleCheck, Edit, View, Promotion, Checked} from '@element-plus/icons-vue'
import {DICT_TYPE, loadDictDataMap} from '@/lib/dict-cache'
import {dictLabelText} from '@/lib/utils'
import {patientGenderText} from '@/lib/patientGender'
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination'
import {useTableMaxHeight} from '@/lib/useTableMaxHeight'
import InpatientLeaveApprove from './InpatientLeaveApprove.vue'
import InpatientLeaveDetail from './InpatientLeaveDetail.vue'
import InpatientLeaveEdit from './InpatientLeaveEdit.vue'
import {
  getLeaveBase,
  getLeaveById,
  getLeaveInpatients,
  getLeaveListPage,
  getLeaveStats,
  leaveCancel,
  leaveCheckIn,
  leaveCheckOut,
  leavePrint,
} from '@/api/inpatientLeave'
import {hasPerm} from '@/lib/perm'

const NS = {PENDING: 1, APPROVED: 2, LEFT_HOSPITAL: 3, RETURNED: 4, REJECTED: 5, CANCELLED: 6}

const esc = (v) => String(v ?? '').replace(/[&<>"]/g, (c) => ({
  '&': '&amp;',
  '<': '&lt;',
  '>': '&gt;',
  '"': '&quot;'
}[c]))
const fmt = (t) => (t ? String(t).slice(0, 19) : '')

// ---------------- 字典 ----------------
const dict = reactive({type: [], status: [], relation: []})
const loadDicts = async () => {
  try {
    const first = await loadDictDataMap([DICT_TYPE.LEAVE_TYPE, DICT_TYPE.LEAVE_STATUS, DICT_TYPE.NOTICE_RELATION].join(','))
    dict.type = first[DICT_TYPE.LEAVE_TYPE] || []
    dict.status = first[DICT_TYPE.LEAVE_STATUS] || []
    dict.relation = first[DICT_TYPE.NOTICE_RELATION] || []
  } catch (e) {
    console.error('加载请假离院字典失败', e)
  }
}
const typeText = (v) => dictLabelText(dict.type, v)
const statusText = (v) => dictLabelText(dict.status, v)
const relationText = (v) => dictLabelText(dict.relation, v)
const statusTag = (s) => {
  const n = Number(s)
  if (n === NS.PENDING) return 'warning'
  if (n === NS.APPROVED || n === NS.RETURNED) return 'success'
  if (n === NS.LEFT_HOSPITAL) return 'primary'
  if (n === NS.REJECTED) return 'danger'
  return 'info'
}

const gate = async (p, msg) => {
  try {
    const res = await p
    if (res.code === 200) return res
    ElMessage.error(res.message || msg)
    return null
  } catch (e) {
    return null
  }
}

// ---------------- 统计卡 ----------------
const stats = ref({})
const loadStats = async () => {
  const res = await gate(getLeaveStats(), '加载统计失败')
  if (res) stats.value = res.data || {}
}
const statCards = computed(() => [
  {k: 'pendingCount', label: '待审批', cls: 'text-amber-500'},
  {k: 'approvedCount', label: '已批准', cls: 'text-green-600'},
  {k: 'rejectedCount', label: '已拒绝', cls: 'text-red-500'},
  {k: 'cancelledCount', label: '已取消', cls: 'text-slate-400'},
])

// ---------------- 在院患者横幅 ----------------
const inpatients = ref([])
const bannerAdmission = ref(null)
const loadInpatients = async () => {
  const res = await gate(getLeaveInpatients({limit: 200}), '加载在院患者失败')
  if (res) inpatients.value = res.data || []
}
const onBannerPick = async (admissionId) => {
  if (!admissionId) return
  const res = await gate(getLeaveBase(admissionId), '带出患者信息失败')
  if (!res) return
  if (Number(res.data?.activeLeaveCount) > 0) {
    ElMessage.warning('该患者已有一张待审批的请假单，审批或取消后再申请')
    return
  }
  openForm({admissionId: String(admissionId)}, res.data)
}

// ---------------- 台账 ----------------
const q = reactive({
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
  keyword: '',
  leaveType: null,
  leaveStatus: null,
  startDate: null,
  endDate: null
})
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight()
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const loadList = async () => {
  loading.value = true
  const res = await gate(getLeaveListPage({...q}), '加载请假台账失败')
  if (res) {
    rows.value = res.data?.records || [];
    total.value = res.data?.total || 0
  }
  loading.value = false
}
const resetQuery = () => {
  Object.assign(q, {
    keyword: '',
    leaveType: null,
    leaveStatus: null,
    startDate: null,
    endDate: null,
    pageNum: 1
  })
  loadList()
}
const reloadAll = () => Promise.all([loadStats(), loadList(), loadInpatients()])

// ---------------- 申请表单 ----------------
const editVisible = ref(false)
const editRow = ref(null)
const editBase = ref(null)
const openForm = (row, base) => {
  editRow.value = row || null
  editBase.value = base || null
  editVisible.value = true
}

// ---------------- 审批（批准即电子签名 / 拒绝必填理由） ----------------
const approveVisible = ref(false)
const approveRow = ref(null)
const openApprove = (row) => {
  approveRow.value = row
  approveVisible.value = true
}

// ---------------- 取消 ----------------
const cxVisible = ref(false)
const cxSaving = ref(false)
const cx = reactive({id: null, leaveNo: '', cancelReason: ''})
const openCancel = (row) => {
  Object.assign(cx, {id: row.id, leaveNo: row.leaveNo, cancelReason: ''})
  cxVisible.value = true
}
const doCancel = async () => {
  if (!cx.cancelReason) return ElMessage.warning('取消原因不能为空')
  cxSaving.value = true
  const res = await gate(leaveCancel({id: cx.id, cancelReason: cx.cancelReason}), '取消失败')
  cxSaving.value = false
  if (!res) return
  ElMessage.success(res.message || '已取消')
  cxVisible.value = false
  reloadAll()
}

// ---------------- 登记离院（已批准 → 已离院） ----------------
const coVisible = ref(false)
const coSaving = ref(false)
const co = reactive({id: null, leaveNo: '', actualLeaveTime: '', remark: ''})
const openCheckOut = (row) => {
  Object.assign(co, {id: row.id, leaveNo: row.leaveNo, actualLeaveTime: '', remark: ''})
  coVisible.value = true
}
const doCheckOut = async () => {
  coSaving.value = true
  const res = await gate(leaveCheckOut({id: co.id, actualLeaveTime: co.actualLeaveTime || null, remark: co.remark || null}), '登记离院失败')
  coSaving.value = false
  if (!res) return
  ElMessage.success(res.message || '已登记离院')
  coVisible.value = false
  reloadAll()
}

// ---------------- 登记回院（已离院 → 已返回） ----------------
const ciVisible = ref(false)
const ciSaving = ref(false)
const ci = reactive({id: null, leaveNo: '', actualReturnTime: '', returnNote: ''})
const openCheckIn = (row) => {
  Object.assign(ci, {id: row.id, leaveNo: row.leaveNo, actualReturnTime: '', returnNote: ''})
  ciVisible.value = true
}
const doCheckIn = async () => {
  ciSaving.value = true
  const res = await gate(leaveCheckIn({id: ci.id, actualReturnTime: ci.actualReturnTime || null, returnNote: ci.returnNote || null}), '登记回院失败')
  ciSaving.value = false
  if (!res) return
  ElMessage.success(res.message || '已登记回院')
  ciVisible.value = false
  reloadAll()
}

// ---------------- 详情（只读） ----------------
const detailVisible = ref(false)
const detailId = ref(null)
const showDetail = (row) => {
  detailId.value = row.id
  detailVisible.value = true
}

// ---------------- 备案单打印 ----------------
const receiptHtml = (d) => {
  return `
    <div class="row"><span>姓名：${esc(d.patientName)}</span><span>性别：${esc(patientGenderText(d.gender))}</span>
      <span>年龄：${esc(d.age)}岁</span><span>住院号：${esc(d.admissionNo)}</span></div>
    <div class="row"><span>科室：${esc(d.deptName || '')}</span><span>病区/床号：${esc(d.wardName || '')} / ${esc(d.bedNo || '')}</span>
      <span>请假类别：<b>${esc(typeText(d.leaveType))}</b></span></div>
    <div class="row"><span>事由：${esc(d.reason)}</span><span>去向：${esc(d.destination)}</span></div>
    <div class="row"><span>随行/联系人：${esc(d.companionName)}（${esc(relationText(d.companionRelation))}）　电话：${esc(d.companionPhoneMasked || '')}</span></div>
    <div class="row"><span>预计离院：${esc(fmt(d.expectedLeaveTime))}</span><span>预计返回：${esc(fmt(d.expectedReturnTime))}</span></div>
    <h3>医师意见</h3><div class="para">${esc(d.doctorAdvice || '')}</div>
    <div class="sign">
      <span>审批医师（电子签名已锚定）：${esc(d.doctorName || '')}</span>
      <span>审批时间：${esc(fmt(d.approveTime))}</span>
    </div>
    <div class="foot">状态：${esc(statusText(d.leaveStatus))}　签名流水：${esc(d.signNo || '')}　第 ${esc(d.printCount || 1)} 次打印 · ${esc(d.printerName || '')} · 单号 ${esc(d.leaveNo)}</div>`
}
const onPrint = async (row) => {
  const got = await gate(getLeaveById(row.id), '加载详情失败')
  if (!got) return
  const d = got.data || {}
  const ackRes = await gate(leavePrint({id: row.id}), '打印计数失败')
  if (!ackRes) return
  const html = `<!doctype html><html><head><meta charset="utf-8"><title>${esc(d.leaveNo)}</title><style>
      @page { size: A4; margin: 12mm; }
      body { font-family: "Microsoft YaHei", sans-serif; color: #111; margin: 0; }
      h1 { font-size: 17px; text-align: center; margin: 0 0 6px; }
      .sub { text-align: center; font-size: 12px; color: #444; margin-bottom: 8px; }
      h3 { font-size: 12px; margin: 10px 0 4px; }
      .para { font-size: 12px; border: 1px solid #000; padding: 6px 8px; min-height: 34px; }
      .row { font-size: 12px; margin: 4px 0; display: flex; gap: 18px; flex-wrap: wrap; }
      .sign { margin-top: 16px; display: flex; justify-content: space-between; align-items: center; font-size: 12px; }
      .foot { margin-top: 10px; font-size: 10px; color: #555; border-top: 1px dashed #999; padding-top: 4px; }
    </style></head><body>
    <h1>住院患者请假离院备案单</h1>
    <div class="sub">单号：${esc(d.leaveNo)}</div>
    ${receiptHtml(d)}
    </body></html>`
  const win = window.open('', '_blank')
  if (!win) return ElMessage.error('浏览器拦截了新窗口，请允许弹出后重试')
  win.document.write(html)
  win.document.close()
  win.onload = () => win.print()
  await reloadAll()
}

onMounted(async () => {
  await loadDicts()
  await reloadAll()
})

// 操作列动作：按行给（同一页面不同状态/角色可用的动作数不同），内联/更多由 OpCell 按 3 个收口
const opActions = (row) => [
  {label: '详情', icon: View, type: 'primary', on: () => showDetail(row)},
  {label: '编辑', icon: Edit, type: 'primary', show: (Number(row.leaveStatus) === NS.PENDING) && (hasPerm('ipd:leave:add')), testid: 'lv-btn-edit', on: () => openForm(row)},
  {label: '审批', icon: CircleCheck, type: 'primary', show: (Number(row.leaveStatus) === NS.PENDING) && (hasPerm('ipd:leave:edit')), testid: 'lv-approve-' + row.leaveNo, on: () => openApprove(row)},
  {label: '离院登记', icon: Promotion, show: (Number(row.leaveStatus) === NS.APPROVED) && hasPerm('ipd:leave:add'), testid: 'lv-checkout-' + row.leaveNo, on: () => openCheckOut(row)},
  {label: '回院登记', icon: Checked, show: (Number(row.leaveStatus) === NS.LEFT_HOSPITAL) && hasPerm('ipd:leave:add'), testid: 'lv-checkin-' + row.leaveNo, on: () => openCheckIn(row)},
  {label: '取消', icon: CircleClose, show: ([NS.PENDING, NS.APPROVED].includes(Number(row.leaveStatus))) && hasPerm('ipd:leave:edit'), testid: 'lv-cancel-' + row.leaveNo, on: () => openCancel(row)},
  {label: '备案单', icon: Printer, show: (Number(row.leaveStatus) === NS.APPROVED) && hasPerm('ipd:leave:print'), testid: 'lv-print-' + row.leaveNo, on: () => onPrint(row)},
];
</script>