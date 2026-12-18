<template>
  <!-- 患者上下文弹框：住院医生站 / 住院病历工作台选中患者后直接打开，不再回台账页重新搜患者 -->
  <el-dialog v-model="visible" :title="`病危 / 病重通知 · ${snapshot.patientName || ''}`" data-testid="cn-panel-dialog"
             width="1120px" append-to-body>
    <div class="mb-3 flex flex-wrap items-center gap-x-4 gap-y-1.5 text-xs text-slate-600">
      <span>患者 <b class="text-sm text-slate-800">{{ snapshot.patientName || '' }}</b></span>
      <span>住院号 {{ snapshot.admissionNo || '' }}</span>
      <span>{{ snapshot.deptName || '' }} {{ snapshot.wardName || '' }} {{ snapshot.bedNo ? snapshot.bedNo + '床' : '' }}</span>
      <el-button v-perm="'ipd:criticalNotice:add'" :icon="Plus" class="!ml-auto" data-testid="cn-panel-new"
                 size="small" type="primary" @click="openForm(null)">新建通知单
      </el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border data-testid="cn-panel-table" empty-text="该患者暂无病危/病重通知"
              style="width: 100%">
      <el-table-column label="单号" min-width="140" prop="noticeNo"/>
      <el-table-column label="类别" width="76">
        <template #default="{ row }">
          <el-tag :type="Number(row.noticeType) === 1 ? 'danger' : 'warning'" size="small">
            {{ typeText(row.noticeType) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="告知时间" width="112">
        <template #default="{ row }">
          <div>{{ fmt(row.notifyTime).slice(0, 10) }}</div>
          <div class="text-slate-400">{{ fmt(row.notifyTime).slice(11, 19) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="告知医师" prop="doctorName" width="92"/>
      <el-table-column label="上级审签" min-width="120">
        <template #default="{ row }">
          <div v-if="row.seniorDoctorName">{{ row.seniorDoctorName }}</div>
          <div v-if="row.seniorDoctorName" class="text-slate-400">{{ signTagText(row.seniorSignStatus) }}</div>
          <el-tag v-else-if="Number(row.noticeStatus) === NS.ISSUED" size="small" type="warning">待上级审签</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTag(Number(row.noticeStatus))" size="small">{{ statusText(row.noticeStatus) }}</el-tag>
          <div class="text-slate-400">{{ signTagText(row.signStatus) }}</div>
        </template>
      </el-table-column>
      <el-table-column fixed="right" label="操作" width="320">
        <template #default="{ row }">
          <el-button :icon="View" link type="primary" @click.stop="showDetail(row)">详情</el-button>
          <el-button v-if="Number(row.noticeStatus) === NS.DRAFT" v-perm="'ipd:criticalNotice:add'" :icon="Edit"
                     data-testid="cn-panel-edit" link type="primary" @click.stop="openForm(row)">编辑
          </el-button>
          <el-button v-if="Number(row.noticeStatus) === NS.DRAFT" v-perm="'ipd:criticalNotice:edit'" :icon="EditPen"
                     :data-testid="'cn-panel-issue-' + row.noticeNo" link type="primary" @click.stop="onIssue(row)">签发
          </el-button>
          <el-dropdown
              v-if="(Number(row.noticeStatus) === NS.ISSUED && Number(row.signStatus) === 1 && Number(row.seniorSignStatus) !== 1) && hasPerm('ipd:criticalNotice:edit')
                    || (Number(row.noticeStatus) === NS.ISSUED) && hasPerm('ipd:criticalNotice:edit')
                    || (Number(row.noticeStatus) === NS.ACKED) && hasPerm('ipd:criticalNotice:print')
                    || ([NS.DRAFT, NS.ISSUED].includes(Number(row.noticeStatus))) && hasPerm('ipd:criticalNotice:edit')"
              trigger="click">
            <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
              更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
            </el-button>
            <template #dropdown>
              <el-dropdown-menu>
              <el-dropdown-item
                  v-if="(Number(row.noticeStatus) === NS.ISSUED && Number(row.signStatus) === 1 && Number(row.seniorSignStatus) !== 1) && hasPerm('ipd:criticalNotice:edit')"
                  :icon="Stamp"
                  :data-testid="'cn-panel-senior-' + row.noticeNo"
                  @click.stop="onSeniorReview(row)"
                  divided
              >上级审签</el-dropdown-item>
              <el-dropdown-item
                  v-if="(Number(row.noticeStatus) === NS.ISSUED) && hasPerm('ipd:criticalNotice:edit')"
                  :disabled="Number(row.signStatus) !== 1 || Number(row.seniorSignStatus) !== 1"
                  :icon="CircleCheck"
                  :title="Number(row.seniorSignStatus) === 1 ? '' : '须先由主治及以上上级医师完成电子审签，才能由家属签收'"
                  :data-testid="'cn-panel-ack-' + row.noticeNo"
                  @click.stop="openAck(row)"
              >签收</el-dropdown-item>
              <el-dropdown-item
                  v-if="(Number(row.noticeStatus) === NS.ACKED) && hasPerm('ipd:criticalNotice:print')"
                  :icon="Printer"
                  :data-testid="'cn-panel-print-' + row.noticeNo"
                  @click.stop="onPrint(row)"
              >回执</el-dropdown-item>
              <el-dropdown-item
                  v-if="([NS.DRAFT, NS.ISSUED].includes(Number(row.noticeStatus))) && hasPerm('ipd:criticalNotice:edit')"
                  :icon="CircleClose"
                  :data-testid="'cn-panel-void-' + row.noticeNo"
                  @click.stop="openVoid(row)"
              ><span style="color: var(--el-color-danger)">作废</span></el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
      </el-table-column>
    </el-table>

    <!-- 草稿表单（锁定当前患者） -->
    <CriticalNoticeEdit v-model="fVisible" :base="snapshot" :dict="dict" :fixed-admission="true" :inpatients="patientOptions"
                        :row="fRow" @saved="reload"/>

    <!-- 家属签收 -->
    <CriticalNoticeAck v-model="ackVisible" :dict="dict" :row="ackRow" @saved="reload"/>

    <!-- 作废 -->
    <el-dialog v-model="vVisible" append-to-body data-testid="cn-panel-void-dialog" title="作废通知单" width="480px">
      <p class="mb-2 text-sm text-slate-500">{{ vForm.noticeNo }}</p>
      <el-input v-model="vForm.voidReason" :rows="3" data-testid="cn-panel-void-reason" maxlength="500"
                placeholder="作废原因（必填：写清错在哪）" show-word-limit type="textarea"/>
      <template #footer>
        <el-button data-testid="cn-panel-void-submit" type="danger" @click="doVoid">确认作废</el-button>
        <el-button data-testid="cn-panel-void-cancel" @click="vVisible = false">取消</el-button>
      </template>
    </el-dialog>

    <CriticalNoticeDetail v-model="dvVisible" :dict="dict" :id="dvId"/>
    <SignPinDialog ref="pinDialogRef" v-model="pinDialogVisible"/>
  </el-dialog>
</template>

<script setup>
/**
 * 病危/病重通知·患者上下文弹框：住院医生站与住院病历工作台共用。
 * 患者固定为父页面当前选中的在院患者；开单、签发、上级审签、签收、回执、作废全部在这里闭环，
 * 与通知书台账页（CriticalNoticeView）走同一套后端接口与打印模板（@/lib/criticalNoticePrint）。
 */
import {computed, reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {
  CircleCheck,
  CircleClose,
  Edit,
  EditPen,
  Plus,
  Printer,
  Stamp,
  View,
  MoreFilled,
  ArrowDown
} from '@element-plus/icons-vue'
import {DICT_TYPE, loadDictDataMap} from '@/lib/dict-cache'
import {dictLabelText} from '@/lib/utils'
import {NS, fmt, statusTag, signTagText, gate} from '@/lib/criticalNotice'
import {printNoticeReceipt} from '@/lib/criticalNoticePrint'
import SignPinDialog from '@/components/his/SignPinDialog.vue'
import CriticalNoticeEdit from './CriticalNoticeEdit.vue'
import CriticalNoticeAck from './CriticalNoticeAck.vue'
import CriticalNoticeDetail from './CriticalNoticeDetail.vue'
import {
  getNoticeBase,
  getNoticeById,
  getNoticeListPage,
  noticeIssue,
  noticePrint,
  noticeSeniorReview,
  noticeVoid,
} from '@/api/criticalNotice'
import {hasPerm} from '@/lib/perm'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 当前住院记录ID（字符串雪花ID）
  admissionId: {type: [String, Number], default: null},
})

const emit = defineEmits(['update:modelValue', 'changed'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

// ---------------- 字典 ----------------
const dict = reactive({type: [], status: [], consciousness: [], relation: []})
const loadDicts = async () => {
  try {
    const map = await loadDictDataMap([
      DICT_TYPE.NOTICE_TYPE, DICT_TYPE.NOTICE_STATUS, DICT_TYPE.NOTICE_CONSCIOUSNESS, DICT_TYPE.NOTICE_RELATION,
    ].join(','))
    dict.type = map[DICT_TYPE.NOTICE_TYPE] || []
    dict.status = map[DICT_TYPE.NOTICE_STATUS] || []
    dict.consciousness = map[DICT_TYPE.NOTICE_CONSCIOUSNESS] || []
    dict.relation = map[DICT_TYPE.NOTICE_RELATION] || []
  } catch (e) {
    console.error('加载病危重通知字典失败', e)
  }
}
const typeText = (v) => dictLabelText(dict.type, v)
const statusText = (v) => dictLabelText(dict.status, v)

// ---------------- 当前患者快照与通知列表 ----------------
const snapshot = ref({})
const patientOptions = computed(() => snapshot.value.admissionId ? [{
  admissionId: snapshot.value.admissionId,
  patientName: snapshot.value.patientName,
  deptName: snapshot.value.deptName,
  bedNo: snapshot.value.bedNo,
}] : [])
const rows = ref([])
const loading = ref(false)
const loadSnapshot = async () => {
  snapshot.value = {}
  if (!props.admissionId) return
  const res = await gate(getNoticeBase(props.admissionId), '带出患者信息失败')
  if (res) snapshot.value = res.data || {}
}
const loadList = async () => {
  rows.value = []
  if (!props.admissionId) return
  loading.value = true
  const res = await gate(getNoticeListPage({admissionId: props.admissionId, pageNum: 1, pageSize: 100}), '加载该患者通知失败')
  if (res) rows.value = res.data?.records || []
  loading.value = false
}
const reload = async () => {
  await Promise.all([loadSnapshot(), loadList()])
  emit('changed')
}
watch(() => [props.modelValue, props.admissionId], async ([open]) => {
  if (!open) return
  await loadDicts()
  await reload()
})

// ---------------- 草稿表单 ----------------
const fVisible = ref(false)
const fRow = ref(null)
const openForm = (row) => {
  fRow.value = row || null
  fVisible.value = true
}

// ---------------- 签发 / 上级审签（本人 PIN） ----------------
const pinDialogRef = ref(null)
const pinDialogVisible = ref(false)
const askPinAnd = async (row, fn, cancelText, api) => {
  const pin = await pinDialogRef.value.askPin()
  if (pin == null) return ElMessage.info(cancelText)
  const res = await gate(api({id: row.id, pin}), fn)
  if (!res) return
  ElMessage.success(res.message || '操作成功')
  await reload()
}
const onIssue = (row) => askPinAnd(row, '签发失败', '已取消签名，通知单未签发', noticeIssue)
const onSeniorReview = (row) => askPinAnd(row, '上级审签失败', '已取消签名，通知单未提交上级审签', noticeSeniorReview)

// ---------------- 签收 ----------------
const ackVisible = ref(false)
const ackRow = ref(null)
const openAck = (row) => {
  ackRow.value = row
  ackVisible.value = true
}

// ---------------- 作废 ----------------
const vVisible = ref(false)
const vForm = reactive({id: null, noticeNo: '', voidReason: ''})
const openVoid = (row) => {
  Object.assign(vForm, {id: row.id, noticeNo: row.noticeNo, voidReason: ''})
  vVisible.value = true
}
const doVoid = async () => {
  if (!vForm.voidReason) return ElMessage.warning('作废原因不能为空（写清错在哪）')
  const res = await gate(noticeVoid({id: vForm.id, voidReason: vForm.voidReason}), '作废失败')
  if (!res) return
  ElMessage.success(res.message || '已作废')
  vVisible.value = false
  await reload()
}

// ---------------- 详情 ----------------
const dvVisible = ref(false)
const dvId = ref(null)
const showDetail = (row) => {
  dvId.value = row.id
  dvVisible.value = true
}

// ---------------- 回执打印 ----------------
const onPrint = async (row) => {
  const got = await gate(getNoticeById(row.id), '加载详情失败')
  if (!got) return
  const d = got.data || {}
  const ackRes = await gate(noticePrint({id: row.id}), '打印计数失败')
  if (!ackRes) return
  printNoticeReceipt({...d, printCount: Number(d.printCount || 0) + 1}, dict)
  await reload()
}
</script>