<template>
  <!-- 新增排班（批量：医生多选 × 日期区间）与修改排班（单条）是两个弹窗。
       以前一个弹窗靠 v-if="isEdit" 分叉，两套排版挤在一起，改一边就碰坏另一边。 -->
  <el-dialog v-model="visible" destroy-on-close title="新增排班" width="980px">
    <el-form :model="formData" label-position="left" label-width="96px">
      <div class="grid grid-cols-2 gap-4">
        <el-form-item label="科室" required>
          <DeptTreeSelect v-model="formData.deptId" mode="LEAF" dept-type="1" class="w-full"
                          placeholder="输入科室名称搜索" @change="handleDeptChange"/>
        </el-form-item>
        <el-form-item label="医生人员" required>
          <el-select v-model="formData.doctorIds" :disabled="!formData.deptId" :max-collapse-tags="1"
                     placeholder="选择医生（可多选，一次排完）" class="w-full"
                     collapse-tags collapse-tags-tooltip
                     data-testid="form-doctor" multiple @change="ensureDoctorRows">
            <el-option v-for="e in employees" :key="e.id" :value="e.id"
                       :label="`${e.empName} - ${getTitleLabel(titleMap, e.title)}`"
                       :data-testid="`doctor-opt-${e.id}`">
              <span>{{ e.empName }} - {{ getTitleLabel(titleMap, e.title) }}</span>
              <span v-if="dayStatusMap.get(String(e.id))"
                    :class="['ml-1 text-xs', statusClassFor(e.id)]">· {{ doctorStatusSummary(e.id) }}</span>
            </el-option>
          </el-select>
        </el-form-item>
        <!-- 阻塞预警：所选人员 + 目标日期区间内有「号源行」会直接与本次新增撞唯一键被拒绝 -->
        <el-alert v-if="hasBlockingWarning" type="warning" :closable="false" show-icon class="mb-3">
          <template #title>以下人员目标日期已有号源排班，继续提交会被唯一键拒绝</template>
          <div class="text-xs leading-6">
            <div v-for="w in selectedBlockingWarnings" :key="w.id">
              <span class="font-medium">{{ w.name }}</span>：{{ w.text }}
            </div>
            <div class="text-slate-500">如需调整，请先在排班面板删除该记录或改用其他时段/人员。</div>
          </div>
        </el-alert>
      </div>
      <!-- 已选人员 × 日期区间的排班/停诊/休息状态：选人 + 选区间后自动汇总，避免「以为没排其实停诊了」 -->
      <div v-if="(formData.doctorIds || []).length && dayStatusMap.size"
           class="mb-3 rounded border border-slate-200 bg-slate-50 p-2 text-xs leading-6 text-slate-600">
        <div v-for="id in formData.doctorIds" :key="id" class="flex flex-wrap items-baseline gap-x-2">
          <span class="font-medium text-slate-700">{{ doctorNameOf(id) }}</span>
          <span :class="statusClassFor(id)">{{ doctorStatusDetail(id) || '所选日期区间均未排班' }}</span>
        </div>
      </div>
      <!-- 出勤状态（标准 HIS 口径：休息/请假与某个班次是同一张格子上的并列状态，
           美维 HIS 排班格默认即「休息」，排班=把格子改成某个班——不是两个页面两套表单） -->
      <el-form-item data-testid="form-duty-status" label="出勤状态">
        <el-radio-group v-model="formData.dutyStatus">
          <el-radio v-for="o in DUTY_STATUS_OPTIONS" :key="o.value" :value="o.value">{{ o.label }}</el-radio>
        </el-radio-group>
        <div v-if="isRestBatch" class="w-full pt-1 text-xs text-slate-500">
          所选人员 × 日期区间整段落为考勤「{{ dutyStatusTextOf }}」，不产生号源；与已排出诊冲突的日期会逐条提示。
        </div>
      </el-form-item>
      <div class="grid grid-cols-2 gap-4">
        <el-form-item data-testid="form-date-range" label="排班日期" required>
          <el-date-picker
              v-model="formData.scheduleDateRange"
              :disabled-date="(time: Date) => time.getTime() < Date.now() - 86400000"
              :shortcuts="dateRangeShortcuts"
              class="!w-full"
              end-placeholder="结束日期"
              range-separator="至"
              start-placeholder="开始日期"
              type="daterange"
              value-format="YYYY-MM-DD"
          />
        </el-form-item>
        <el-form-item v-if="!isRestBatch" label="班次" required>
          <el-select v-model="shiftDictId" class="w-full" data-testid="form-shift-dict"
                     filterable placeholder="选择班次（时间段由班次带出）"
                     @change="applyShiftDict">
            <el-option v-for="s in shiftDictOptions" :key="s.id" :label="shiftDictLabel(s)" :value="s.id"/>
          </el-select>
        </el-form-item>
      </div>

      <el-form-item v-if="isRestBatch" label="备注">
        <el-input v-model="formData.remark" :rows="2" :maxlength="200" show-word-limit type="textarea"
                  placeholder="选填：请假事由、培训地点等" data-testid="form-rest-remark"/>
      </el-form-item>

      <div v-if="!isRestBatch && staffTypeHasSource(formData.staffType)"
           class="mb-3 rounded-lg border border-slate-200 bg-slate-50 p-3">
        <div class="mb-2 flex items-center justify-between">
          <span class="text-sm font-medium text-slate-700">默认值</span>
        </div>
        <div class="grid gap-x-3 gap-y-3"
             style="grid-template-columns: minmax(0,0.7fr) minmax(0,1.1fr) minmax(0,0.7fr) auto minmax(0,0.7fr)">
          <div class="flex items-center gap-1.5">
            <span class="shrink-0 text-sm text-slate-600">号源数</span>
            <!-- 一条排班 = 一个出诊诊次，最多 20 个号（15 分钟一个患者）；一天要 40 请拆上午/下午两条，后端同样拦 -->
            <el-input-number v-model="formData.totalSource" :max="sourceCap" :min="1" size="small" class="min-w-0 flex-1"
                             controls-position="right"/>
          </div>
          <div class="flex items-center gap-1.5">
            <span class="shrink-0 text-sm text-slate-600">挂号级别</span>
            <el-select v-model="formData.diagnosisTier" size="small" class="min-w-0 flex-1" data-testid="form-diagnosis-tier"
                       @change="onTierChange(formData, formData.diagnosisTier)">
              <el-option v-for="t in DIAGNOSIS_TIER_LIST" :key="t.value" :label="t.label" :value="t.value"/>
            </el-select>
          </div>
          <div class="flex items-center gap-1.5">
            <span class="shrink-0 text-sm text-slate-600">挂号费(元)</span>
            <!-- 金额唯一维护入口是「价格管理 → 政策价」，这里只读展示 -->
            <el-input-number v-model="formData.diagnosisFee" :disabled="true" :min="0" :precision="2"
                             :controls="false" size="small" class="min-w-0 flex-1"/>
          </div>
          <div class="flex items-center gap-1.5">
            <span class="text-sm text-slate-600">支持预约</span>
            <el-switch v-model="formData.isAppointment" :active-value="1" :inactive-value="0" size="small"/>
          </div>
          <div class="flex items-center gap-1.5">
            <span class="shrink-0 text-sm text-slate-600">预约号</span>
            <el-input-number v-model="formData.appointmentSource" :max="formData.totalSource" :min="0" size="small"
                             :disabled="formData.isAppointment !== 1"
                             class="min-w-0 flex-1" controls-position="right"/>
          </div>
        </div>
        <div class="mb-1 mt-2 flex items-center justify-between">
          <span class="text-sm font-medium text-slate-700"></span>
          <el-button :disabled="!(formData.doctorIds || []).length" data-testid="apply-defaults" size="small"
                     @click="applyDefaultsToAllRows">应用到全部人员
          </el-button>
        </div>
      </div>

      <!-- 医生 × 排班参数：一人一行。诊室必须一人一间（排队号前缀按诊室生成、大屏按诊室导诊，
           两位医生同一时段挤一间 = 患者跑错房间）；号源与费用按人可不同。 -->
      <div v-if="!isRestBatch && (formData.doctorIds || []).length" class="mb-3 rounded-lg border border-slate-200 p-3"
           data-testid="doctor-room-map">
        <div class="mb-1 text-sm font-medium text-slate-700">
          {{
            staffTypeHasSource(formData.staffType)
                ? '人员 × 排班'
                : `本次将为以下 ${(formData.doctorIds || []).length} 位${staffTypeText(formData.staffType)}人员建立出勤排班`
          }}
        </div>
        <el-table
            :data="(formData.doctorIds || []).map((id: any) => ({ id, room: formData.doctorRows[String(id)] || doctorRowDefaults() }))"
            max-height="240"
            size="small">
          <el-table-column label="人员" width="110">
            <template #default="{ row }">
              <span class="truncate text-sm text-slate-700">{{ doctorNameOf(row.id) }}</span>
            </template>
          </el-table-column>
          <!-- 号源/诊室/费用只对医生岗有意义：出勤岗整块不显示 -->
          <el-table-column v-if="staffTypeHasSource(formData.staffType)" label="诊室" width="140">
            <template #default="{ row }">
              <el-select v-model="row.room.roomId" class="!w-full" clearable placeholder="选择诊室" size="small">
                <el-option v-for="r in clinicRooms" :key="r.id" :label="r.name" :value="r.id"/>
              </el-select>
            </template>
          </el-table-column>
          <el-table-column v-if="staffTypeHasSource(formData.staffType)" label="号源" width="100">
            <template #default="{ row }">
              <el-input-number v-model="row.room.totalSource" :controls="false" :max="sourceCap" :min="1" class="!w-full"
                               size="small"/>
            </template>
          </el-table-column>
          <el-table-column v-if="staffTypeHasSource(formData.staffType)" label="挂号费" width="110">
            <template #default="{ row }">
              <!-- 金额随档位由价格管理统一定，行内不可改 -->
              <el-input-number v-model="row.room.diagnosisFee" :disabled="true" :controls="false" :min="0"
                               :precision="2" class="!w-full" size="small"/>
            </template>
          </el-table-column>
          <el-table-column v-if="staffTypeHasSource(formData.staffType)" label="挂号级别" width="140">
            <template #default="{ row }">
              <el-select v-model="row.room.diagnosisTier" size="small" class="!w-full"
                         @change="onTierChange(row.room, row.room.diagnosisTier)">
                <el-option v-for="t in DIAGNOSIS_TIER_LIST" :key="t.value" :label="t.label" :value="t.value"/>
              </el-select>
            </template>
          </el-table-column>
          <el-table-column v-if="staffTypeHasSource(formData.staffType)" align="center" label="支持预约" width="90">
            <template #default="{ row }">
              <el-switch v-model="row.room.isAppointment" :active-value="1" :inactive-value="0" size="small"/>
            </template>
          </el-table-column>
          <el-table-column v-if="staffTypeHasSource(formData.staffType)" label="预约号" min-width="100">
            <template #default="{ row }">
              <el-input-number v-model="row.room.appointmentSource" :controls="false"
                               :disabled="row.room.isAppointment !== 1"
                               :max="row.room.totalSource"
                               :min="0" class="!w-full" size="small"/>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <el-form-item v-if="!isRestBatch" label="状态">
        <el-radio-group v-model="formData.status">
          <el-radio :value="1">正常</el-radio>
          <el-radio :value="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button v-perm="'outpatient:schedule:add'" :loading="submitLoading" data-testid="add-submit" type="primary"
                 @click="handleSubmit">确定
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {createScheduleBatch, getScheduleList, getShiftSelectList, outpatientRestUpsert} from '@/api/appoint';
import {getClinicRoomListAll, getEmployeeList} from '@/api/system';
import {opdSourceCap, shiftOptionLabel, SHIFT_SCOPE_OUTPATIENT, STAFF_TYPE_DOCTOR, staffTypeHasSource, staffTypeText} from '@/lib/scheduleShift';
import {DUTY_STATUS_OPTIONS, DUTY_STATUS_TEXT} from '@/lib/staffSchedule';
import {batchDays, fmtISO} from '@/lib/scheduleDate';
import {getTitleLabel} from '@/lib/scheduleTitle';
import {DIAGNOSIS_TIER_LIST, loadTierPrices, tierAmount, tierDefaultOf} from '@/lib/diagnosisTier';
import {loadDeptTreeOptions, flattenDeptTree} from '@/lib/deptOptions';
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue';

/**
 * 新增排班（批量：人员多选 × 日期区间，人 × 日一次请求）。
 * 与「修改排班」是两个组件：新增的人员是多选、日期是区间、号源费用按人一行；
 * 修改是单条、人员单选、日期一天 —— 字段与版式都不同，不合并。
 *
 * 出勤状态（2026-10-26）：休息/请假/培训/停班与「上班」在同一个弹框内切换——
 * 上班走号源排班（班次/诊室/号源），休息类整段落考勤休息行（outpatientRestUpsert scope=3，不产生号源）。
 * 对标厂商：排班格上「休」与「某个班」是并列状态（美维 HIS 排班格默认即休息），不是两个入口两套表单。
 *
 * 科室列表由页面加载一次 prop 下发（面板筛选与这里同一份）；
 * 人员/诊室/班次是**表单专用候选**，在本组件里自加载，页面不再持有。
 */
const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 打开时预填：面板空格子点「加排班」带进来的 科室/人员/日期
  seed: {type: Object, default: null},
  titleMap: {type: Object, default: () => ({})},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const employees = ref([]);
const clinicRooms = ref([]);
const submitLoading = ref(false);
// 科室名册仅用于提交时回填科室名快照，下拉树由 DeptTreeSelect 自取
const deptList = ref([]);
const loadDeptList = async () => {
  if (deptList.value.length)
    return;
  try {
    const tree = await loadDeptTreeOptions({deptType: '1', mode: 'LEAF'});
    deptList.value = flattenDeptTree(tree);
  } catch (e) {
    console.error('加载科室列表失败:', e);
  }
};
const formData = ref({});

// ========== 下拉选人时提示：该人在所选日期区间内的排班/停诊/休息状态 ==========
// 排班员最常做的是「给某人排班」，但旧面板看不出这个人当天到底是未排、已排还是停诊/休息，
// 导致要么重复排（撞唯一键）、要么误以为没排。这里按 人×日 把已有排班（号源行 + 独立休息行）
// 汇总成状态，下拉选项与所选人员下方都直接标注，避免「以为没排其实停诊了」。
const existingSchedules = ref([]);
const loadExistingSchedules = async () => {
  const range = formData.value.scheduleDateRange;
  if (!formData.value.deptId || !range || range.length !== 2) {
    existingSchedules.value = [];
    return;
  }
  try {
    const res = await getScheduleList({
      deptId: formData.value.deptId,
      startDate: range[0],
      endDate: range[1],
      staffType: STAFF_TYPE_DOCTOR,
    });
    existingSchedules.value = res.data?.records || res.data || [];
  } catch (error) {
    console.error('加载已有排班状态失败:', error);
    existingSchedules.value = [];
  }
};
/**
 * 人×日 → 状态：号源行(status 0=停诊 / 1=已排) 与 独立休息行(dutyStatus 2~5=休/请假/培训/停班) 合并。
 * 同一人同一天若两条来源都在，号源行优先（停诊的号源比独立休息行更贴近业务事实）。
 */
const dayStatusMap = computed(() => {
  const map = new Map();
  for (const s of existingSchedules.value) {
    const did = String(s.doctorId);
    const date = s.scheduleDate;
    if (!did || !date) continue;
    if (!map.has(did)) map.set(did, new Map());
    const dayMap = map.get(did);
    if (dayMap.has(date)) continue;
    let kind, label;
    if (s.status === 0) {
      kind = 'stopped'; label = '停诊';
    } else if (s.dutyStatus != null && Number(s.dutyStatus) !== 1) {
      kind = 'rest'; label = s.dutyStatusText || '休';
    } else if (s.status === 1 || s.status != null) {
      kind = 'scheduled'; label = '已排';
    } else {
      continue;
    }
    dayMap.set(date, {kind, label});
  }
  return map;
});
const doctorStatusChips = (doctorId) => {
  const dayMap = dayStatusMap.value.get(String(doctorId));
  if (!dayMap) return [];
  return [...dayMap.entries()]
      .map(([date, info]) => ({date, ...info}))
      .sort((a, b) => (a.date < b.date ? -1 : 1));
};
// 选项/标签用的短摘要：把同状态归并，如「停诊 / 已排3天」
const doctorStatusSummary = (doctorId) => {
  const chips = doctorStatusChips(doctorId);
  if (!chips.length) return '未排班';
  const kinds = {};
  for (const c of chips) kinds[c.label] = (kinds[c.label] || 0) + 1;
  return Object.entries(kinds).map(([k, n]) => `${k}${n > 1 ? n + '天' : ''}`).join(' / ');
};
// 所选人员下方的逐日明细：如「11-16 停诊，11-17 已排」
const doctorStatusDetail = (doctorId) => {
  const chips = doctorStatusChips(doctorId);
  if (!chips.length) return '';
  return chips.map(c => `${c.date.slice(5)} ${c.label}`).join('，');
};
const statusClassFor = (doctorId) => {
  const chips = doctorStatusChips(doctorId);
  if (!chips.length) return 'text-slate-400';
  if (chips.some(c => c.kind === 'stopped')) return 'text-red-500 font-medium';
  if (chips.some(c => c.kind === 'rest')) return 'text-slate-500';
  if (chips.some(c => c.kind === 'scheduled')) return 'text-blue-600';
  return 'text-slate-400';
};

// ========== 阻塞预警：所选人员 + 目标日期区间内，已有「号源行」会与新增撞唯一键 ==========
// 号源行（status 0=停诊 / 1=正常）按 人×日 归集；独立休息行（dutyStatus 2~5、status 为空）是另一张表另一口径，
// 不挡号源插入，只在前面的下拉/明细里标「休息类」，不进阻塞预警。
const blockingByDoctor = computed(() => {
  const map = new Map();
  for (const s of existingSchedules.value) {
    if (s.status === undefined || s.status === null) continue; // 独立休息行，非号源行
    const did = String(s.doctorId);
    if (!map.has(did)) map.set(did, []);
    map.get(did).push(s);
  }
  return map;
});
const blockingWarningOf = (doctorId) => {
  const list = blockingByDoctor.value.get(String(doctorId)) || [];
  if (!list.length) return '';
  const targetDays = formData.value.scheduleDateRange?.length === 2
      ? batchDays(formData.value.scheduleDateRange) : [];
  const hit = list.filter(s => targetDays.includes(s.scheduleDate));
  if (!hit.length) return '';
  return hit.map(s => {
    const st = s.status === 0 ? '停诊' : '已排';
    const pub = s.publishStatusText ? `（${s.publishStatusText}）` : '';
    return `${s.scheduleDate.slice(5)} ${st}${pub}`;
  }).join('，');
};
const selectedBlockingWarnings = computed(() => {
  const ids = (formData.value.doctorIds || []).filter(Boolean);
  const out = [];
  for (const id of ids) {
    const text = blockingWarningOf(id);
    if (text) out.push({id, name: doctorNameOf(id), text});
  }
  return out;
});
const hasBlockingWarning = computed(() => selectedBlockingWarnings.value.length > 0);

/** 本次是否为「休息类」批量（出勤状态 2~5）：隐藏班次/号源/诊室，提交走考勤休息行 */
const isRestBatch = computed(() => Number(formData.value.dutyStatus) !== 1);
const dutyStatusTextOf = computed(() => DUTY_STATUS_TEXT[formData.value.dutyStatus] || '休息');

/** 今天（YYYY-MM-DD）：日期不可写过去的判定基准，ISO 串可直接字典序比较 */
const todayStr = computed(() => fmtISO(new Date()));

const dateRangeShortcuts = [
  {
    text: '今日',
    value: () => {
      const today = new Date();
      const dateStr = fmtISO(today);
      return [dateStr, dateStr];
    }
  },
  {
    text: '本周',
    value: () => {
      const today = new Date();
      const day = today.getDay();
      const diff = day === 0 ? 6 : day - 1;
      const start = new Date(today);
      start.setDate(today.getDate() - diff);
      const end = new Date(start);
      end.setDate(start.getDate() + 6);
      return [fmtISO(start), fmtISO(end)];
    }
  },
  {
    text: '下周',
    value: () => {
      const today = new Date();
      const day = today.getDay();
      const diff = day === 0 ? 6 : day - 1;
      const start = new Date(today);
      start.setDate(today.getDate() - diff + 7);
      const end = new Date(start);
      end.setDate(start.getDate() + 6);
      return [fmtISO(start), fmtISO(end)];
    }
  },
  {
    text: '本月',
    value: () => {
      const today = new Date();
      const first = new Date(today.getFullYear(), today.getMonth(), 1);
      const last = new Date(today.getFullYear(), today.getMonth() + 1, 0);
      return [fmtISO(first), fmtISO(last)];
    }
  }
];

const resetForm = (seed = {}) => {
  formData.value = {
    id: null,
    deptId: seed.deptId ?? null,
    deptName: seed.deptName ?? '',
    roomId: null,
    roomName: '',
    doctorId: seed.doctorId ?? null,
    doctorName: seed.doctorName ?? '',
    /**
     * 岗位类别写死为医生：本弹窗只排医生号源班，不再提供岗位切换
     * （其余岗位是纯出勤排班，走别处）。提交一律带 STAFF_TYPE_DOCTOR。
     */
    staffType: STAFF_TYPE_DOCTOR,
    /** 批量排班：新增时可多选医生（同科室多位医生一次排完）；编辑时长度恒为 1 */
    doctorIds: seed.doctorIds ? [...seed.doctorIds] : [],
    /**
     * 医生 → 该医生的排班参数（诊室/号源/费用/预约）。
     * 这些是「医生 × 班次」级的值：整批共用一个值，挂号台按条读出来就是同质数据
     * （五位医生号源都是 20、挂号费都是 0，看着像数据坏了）。所以每人一行可覆盖，
     * 表单顶上的同名字段在新增弹窗里只当「默认值」，改默认值不回刷已生成的行（要点「应用到全部」）。
     */
    doctorRows: {},
    scheduleDate: '',
    /** 批量日期范围（仅新增弹窗）：新增只认这个区间，排一天就起止填同一天 */
    scheduleDateRange: seed.scheduleDateRange ? [...seed.scheduleDateRange] : [],
    /** 班次ID（biz_shift.id）：排班唯一的时间段/班别来源，「班次」下拉选中才有值 */
    shiftId: null,
    startTime: '',
    endTime: '',
    totalSource: 20,
    // 已挂数：只给修改弹窗当号源下限用（总数不能小于已挂），提交时后端不认它
    usedSource: 0,
    registFee: 0,
    // 诊查费仅展示：打开时按档位从价格管理取，未取到显空（不再写 9 这种硬编码兜底）
    diagnosisFee: null,
    diagnosisTier: 1,
    isExpert: 0,
    expertFee: 0,
    isAppointment: 0,
    appointmentSource: 0,
    status: 1,
    /** 出勤状态：1 上班（走号源排班）；2~5 休息/请假/培训/停班（整段考勤休息行，不产生号源） */
    dutyStatus: 1,
    remark: '',
  };
};
const doctorRowDefaults = () => ({
  roomId: null,
  totalSource: formData.value.totalSource,
  registFee: formData.value.registFee,
  diagnosisFee: formData.value.diagnosisFee,
  diagnosisTier: formData.value.diagnosisTier,
  isExpert: formData.value.isExpert,
  expertFee: formData.value.expertFee,
  isAppointment: formData.value.isAppointment,
  appointmentSource: formData.value.appointmentSource,
});
/**
 * 档位切换 → 同步带出政策全额 + 展示用的专家标记。
 * isExpert/expertFee 只留作兼容旧数据展示（后端已标 @Deprecated，不参与计价），
 * 所以专家费一律置 0，避免再出现「医生站显示加收 61、实收按 70 走」这种双口径。
 */
const onTierChange = (target, tier) => {
  const amount = tierAmount(tier);
  if (target.diagnosisFee !== amount) {
    target.diagnosisFee = amount;
  }
  target.isExpert = Number(tier) >= 2 ? 1 : 0;
  target.expertFee = 0;
};
/**
 * 批量排班（多医生）：每位医生一行排班参数，其中诊室必须一人一间。
 * 为什么不共用一间：排队号前缀按诊室编号生成、大屏按诊室导诊，两位医生同一时段挤一间 = 患者跑错房间。
 * 规则：已有的行原样保留（人手工改过的不被冲掉）；新进来的医生按当前「默认值」补一行，
 *       诊室按科室诊室列表顺序取空闲，不够就留空，提交前由校验拦（启用态必须有诊室）。
 */
const ensureDoctorRows = () => {
  const ids = formData.value.doctorIds || [];
  const rooms = clinicRooms.value || [];
  const prev = formData.value.doctorRows || {};
  const used = new Set(ids.map((id) => prev[String(id)]?.roomId).filter(Boolean));
  const map = {};
  for (const id of ids) {
    const key = String(id);
    const kept = prev[key];
    if (kept) {
      const roomStillValid = kept.roomId != null && rooms.some((r) => r.id === kept.roomId);
      map[key] = roomStillValid ? kept : {...kept, roomId: null};
      if (roomStillValid)
        used.add(kept.roomId);
      continue;
    }
    const row = doctorRowDefaults();
    // 新医生行的档位/诊查费按该医生职称带出，而不是沿用顶部默认值。
    // 副主任医师 → 22 元、主任医师 → 31 元（原来两者都被算成专家号 70 元）
    const dft = tierDefaultOf(employees.value.find((e) => String(e.id) === String(id)));
    if (dft) {
      row.diagnosisTier = dft.diagnosisTier;
      row.diagnosisFee = dft.diagnosisFee;
      row.isExpert = dft.isExpert;
      row.expertFee = dft.expertFee;
    }
    const free = rooms.find((r) => !used.has(r.id));
    if (free) {
      row.roomId = free.id;
      used.add(free.id);
    }
    map[key] = row;
  }
  formData.value.doctorRows = map;
};
/** 把顶部的「默认值」刷进每一行（诊室不动：一间房已经分好了，重刷会把人挪房） */
const applyDefaultsToAllRows = () => {
  const map = formData.value.doctorRows || {};
  for (const key of Object.keys(map)) {
    const {roomId, ...rest} = doctorRowDefaults();
    map[key] = {...map[key], ...rest};
  }
  formData.value.doctorRows = {...map};
  ElMessage.success(`已把默认值应用到 ${Object.keys(map).length} 位人员`);
};
/** 选医生（或科室诊室列表到位）都要重算分配 */
watch(() => formData.value.doctorIds, ensureDoctorRows, {deep: true});
watch(clinicRooms, ensureDoctorRows);
// 选了科室且日期区间齐了，就拉一次该区间已有排班，给下拉与选项标注停诊/已排/休息
watch(() => [formData.value.deptId, formData.value.scheduleDateRange], () => {
  if (formData.value.deptId && formData.value.scheduleDateRange?.length === 2)
    loadExistingSchedules();
});
const doctorNameOf = (id) => (employees.value.find((e) => e.id === id)?.empName) || '';
const roomNameOf = (id) => (clinicRooms.value.find((r) => r.id === id)?.name) || '';
/** 新增批量实际会生成的条数：医生数 × 天数（天数只来自日期区间，排一天就是起止同一天） */
const batchPlanCount = computed(() => {
  const doctors = (formData.value.doctorIds || []).length || 0;
  const days = formData.value.scheduleDateRange?.length === 2 ? batchDays(formData.value.scheduleDateRange).length : 0;
  return doctors * days;
});
const batchPlanDesc = computed(() => {
  const days = formData.value.scheduleDateRange?.length === 2 ? batchDays(formData.value.scheduleDateRange).length : 0;
  const doctors = (formData.value.doctorIds || []).length || 0;
  if (!days || !doctors)
    return '';
  return isRestBatch.value
      ? `${doctors} 位人员 × ${days} 天 = ${batchPlanCount.value} 条${dutyStatusTextOf.value}标记`
      : `${doctors} 位${staffTypeText(formData.value.staffType)}人员 × ${days} 天 = ${batchPlanCount.value} 条`;
});
/** 表单里的时间段：只读展示，值由班次带出（手填时段等于绕开班次字典，统计口径就散了） */
const formTimeRange = computed(() => formData.value.startTime && formData.value.endTime
    ? `${formData.value.startTime}~${formData.value.endTime}` : '');

/** 号源上限：恒定 20（一条排班 = 一个出诊诊次，与后端 OpdSourceQuota.PER_SHIFT_MAX 同口径） */
const sourceCap = computed(() => opdSourceCap());

// ========== 班次字典（biz_shift）：排班的唯一时间段与班别来源 ==========
// 字典 id 是字符串（后端 BIGINT ToStringSerializer），v-model 用 string
const shiftDictOptions = ref([]);
const shiftDictId = ref(null);
/** 拉班次：选了科室只显示「该科室适用 + 全院通用」的启用班次；本页面只用门诊/急诊那半册 */
const loadShiftDict = async (deptId) => {
  try {
    const params = {status: 1, useScope: SHIFT_SCOPE_OUTPATIENT};
    if (deptId)
      params.deptId = deptId;
    const res = await getShiftSelectList(params);
    shiftDictOptions.value = res.data || [];
    return shiftDictOptions.value;
  } catch (error) {
    console.error('加载班次失败:', error);
    return [];
  }
};
const shiftDictLabel = (s) => `${shiftOptionLabel(s)} ${s.startTime}~${s.endTime}`;
/**
 * 选中班次：时间段由班次带出，表单里不再给改。
 * 需要非常规时段就到「班次字典」建一条，这里只负责选它。
 */
const applyShiftDict = (shiftId) => {
  const form = formData.value;
  const hit = shiftDictOptions.value.find((s) => String(s.id) === String(shiftId));
  if (!hit) {
    // 选项被清空只可能是班次停用/删除后从列表里消失了：把选中值一起清掉，别留一个提交必失败的假选中
    shiftDictId.value = null;
    form.shiftId = null;
    form.startTime = '';
    form.endTime = '';
    return;
  }
  form.shiftId = String(hit.id);
  form.startTime = hit.startTime;
  form.endTime = hit.endTime;
  // 换班次后号源超上限就地压回 20（一天 40 靠上午 + 下午两条排班凑），别等提交被后端打回
  const cap = opdSourceCap();
  if (Number(form.totalSource) > cap)
    form.totalSource = cap;
  Object.values(form.doctorRows || {}).forEach((row) => {
    if (Number(row.totalSource) > cap)
      row.totalSource = cap;
    if (Number(row.appointmentSource) > row.totalSource)
      row.appointmentSource = row.totalSource;
  });
};

// ========== 表单候选：人员 / 诊室（本组件自加载，页面不再持有） ==========
/**
 * 拉「可排班人员」候选（sql/195 起不限医生：护士/技师/药师/收费员都能排）。
 *
 * <b>按岗位类别取人，不按 emp_type</b>：emp_type 是员工档案上的冗余分类，与岗位表
 * sys_employee_post 不一致（档案说护士、岗位表说收费员），传它会在名册里出现
 * 「选得到、排上去才发现岗位不对」的人。后端按 staffType 走「岗位表 → 角色 → 类别」，
 * 传了 staffType 时 deptId 也按岗位所在科室过滤（而不是员工档案的主科室快照）。
 */
const loadEmployees = async (deptId, staffType) => {
  try {
    const params = {staffType: staffType ?? STAFF_TYPE_DOCTOR};
    if (deptId)
      params.deptId = deptId;
    const res = await getEmployeeList(params);
    employees.value = res.data?.records || res.data || [];
  } catch (error) {
    console.error('加载排班人员列表失败:', error);
  }
};
const loadClinicRooms = async (deptId) => {
  try {
    const params = {status: 1};
    if (deptId)
      params.deptId = deptId;
    const res = await getClinicRoomListAll(params);
    clinicRooms.value = res.data?.records || res.data || [];
  } catch (error) {
    console.error('加载诊室列表失败:', error);
  }
};

watch(visible, (open) => {
  if (!open)
    return;
  loadDeptList();
  const seed = props.seed || {};
  resetForm(seed);
  shiftDictId.value = null;
  // 诊查费档位价先取一次：金额权威在价格管理，页面只展示（取不到就显示空白，不兜硬编码价）
  loadTierPrices().then(() => onTierChange(formData.value, formData.value.diagnosisTier));
  // 人员候选按科室拉取（岗位写死医生）
  if (seed.deptId) {
    loadEmployees(seed.deptId, formData.value.staffType);
    loadClinicRooms(seed.deptId);
    loadShiftDict(seed.deptId);
  } else {
    loadEmployees(undefined, formData.value.staffType);
    loadShiftDict(null);
  }
  // 打开即拉一次目标区间已有排班（带 seed 的科室/日期也要算），用于「已有号源行会挡插入」的预警
  if (seed.deptId && formData.value.scheduleDateRange?.length === 2) {
    loadExistingSchedules();
  }
});

const handleDeptChange = (deptId) => {
  formData.value.doctorId = null;
  formData.value.doctorName = '';
  formData.value.doctorIds = [];
  formData.value.doctorRows = {};
  formData.value.roomId = null;
  formData.value.roomName = '';
  // 换科室：班次选项换成「新科室适用 + 通用」，原选中项可能不在新列表里 → 一律清掉重选
  shiftDictId.value = null;
  formData.value.shiftId = null;
  formData.value.startTime = '';
  formData.value.endTime = '';
  loadShiftDict(deptId);
  loadEmployees(deptId, formData.value.staffType);
  loadClinicRooms(deptId);
};

const handleSubmit = async () => {
  if (!formData.value.deptId) {
    ElMessage.warning('请选择科室');
    return;
  }
  const doctorIds = (formData.value.doctorIds || []).filter(Boolean);
  if (!doctorIds.length) {
    ElMessage.warning(`请选择${staffTypeText(formData.value.staffType)}人员（同科室多位可多选，一次排完）`);
    return;
  }
  // 日期口径：新增 = 只认日期区间，排一天就起止填同一天（编辑在另一个弹窗，单日）。
  if (formData.value.scheduleDateRange?.length !== 2) {
    ElMessage.warning('请选择排班日期');
    return;
  }
  const days = batchDays(formData.value.scheduleDateRange);
  // 与后端 batchUpsert 的 @Size(max=31) 同一口径，这里只是把提示提前到提交前
  if (days.length > 31) {
    ElMessage.warning(`日期区间最多 31 天（当前 ${days.length} 天），跨月请分批排`);
    return;
  }
  if (!days.length) {
    ElMessage.warning('请选择排班日期');
    return;
  }
  // 过去的日期一律不可写（服务端同样拦，日期选择器已禁选，这里兜住手输与批量范围）
  const today = todayStr.value;
  const pastDays = days.filter(d => d < today);
  if (pastDays.length) {
    ElMessage.warning(`排班日期不能早于今天：${pastDays.join('、')} 已过去，历史排班只读（以门诊日志为准）`);
    return;
  }
  // ===== 休息类批量（出勤状态 2~5）：人 × 日逐条落考勤休息行（门诊出诊域 scope=3），不产生号源 =====
  // 与后端 day-exclusion 互斥一致：该人该天已有上班行会被拒（先删/先转休再标），失败即停并报告进度。
  if (isRestBatch.value) {
    const total = doctorIds.length * days.length;
    let ok = 0;
    submitLoading.value = true;
    try {
      for (const id of doctorIds) {
        for (const day of days) {
          try {
            await outpatientRestUpsert({
              scheduleDate: day,
              orgType: 1,
              orgId: formData.value.deptId,
              employeeId: id,
              dutyStatus: formData.value.dutyStatus,
              publishStatus: 2,
              remark: formData.value.remark || '',
              scope: 3,
            });
            ok++;
          } catch (e) {
            ElMessage.error(`已保存 ${ok}/${total} 条；${doctorNameOf(id)} ${day} 标记失败：${e.message}`);
            emit('saved');
            return;
          }
        }
      }
    } finally {
      submitLoading.value = false;
    }
    ElMessage.success(`已为 ${doctorIds.length} 位人员 × ${days.length} 天标记「${dutyStatusTextOf.value}」，共 ${total} 条`);
    visible.value = false;
    emit('saved');
    return;
  }
  // 班次是时间段的唯一入口：没选班次就没有时间窗（服务端 resolveForScheduling 同样拦）
  if (!formData.value.shiftId) {
    ElMessage.warning('请选择班次');
    return;
  }
  const dept = deptList.value.find((d) => String(d.id) === String(formData.value.deptId));
  if (dept)
    formData.value.deptName = dept.deptName;
  // 新增是「每位医生一行、各填各的」（见 doctorRows：号源/费用/预约按人不同，
  // 整批共用一个值会让挂号台读出来全是同质数据）
  const pairs = doctorIds.map((id) => {
    const row = formData.value.doctorRows[String(id)] || doctorRowDefaults();
    const rid = row.roomId ?? null;
    return {
      doctorId: id,
      doctorName: doctorNameOf(id),
      roomId: rid,
      roomName: roomNameOf(rid),
      totalSource: row.totalSource,
      registFee: row.registFee,
      diagnosisFee: row.diagnosisFee,
      diagnosisTier: row.diagnosisTier ?? formData.value.diagnosisTier ?? 1,
      isExpert: row.isExpert,
      expertFee: 0,
      isAppointment: row.isAppointment,
      appointmentSource: row.isAppointment === 1 ? Math.min(row.appointmentSource, row.totalSource) : 0,
    };
  });
  if (formData.value.status !== 0 && staffTypeHasSource(formData.value.staffType)) {
    const noRoom = pairs.filter((p) => !p.roomId && !p.roomName);
    if (noRoom.length) {
      ElMessage.warning(`启用状态的医生排班必须选诊室：${noRoom.map((p) => p.doctorName).join('、')} 还没分到诊室`);
      return;
    }
  }
  submitLoading.value = true;
  try {
    const res = await createScheduleBatch({
      deptId: formData.value.deptId,
      deptName: formData.value.deptName,
      staffType: formData.value.staffType,
      shiftId: formData.value.shiftId,
      status: formData.value.status,
      scheduleDates: days,
      items: pairs.map((p) => ({
        doctorId: p.doctorId,
        doctorName: p.doctorName,
        roomId: p.roomId,
        roomName: p.roomName,
        totalSource: p.totalSource,
        registFee: p.registFee,
        // 诊查费不传：服务端按 diagnosisTier 从政策价重算（价格归财务）
        diagnosisTier: p.diagnosisTier,
        isExpert: p.isExpert,
        expertFee: p.expertFee,
        isAppointment: p.isAppointment,
        appointmentSource: p.appointmentSource,
      })),
    });
    ElMessage.success(res.data?.message || `成功创建 ${res.data?.created ?? days.length * pairs.length} 条排班`);
    visible.value = false;
    emit('saved');
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    submitLoading.value = false;
  }
};
</script>
