<template>
  <!-- 急诊详情：只读。原来点「详情」在卡片下方挤出一块，撑高整张卡片把同区其他人顶走，
       改成弹框后看板布局不动，时间轴/趋势也有了横向空间 -->
  <el-dialog v-model="visible" destroy-on-close data-testid="emg-detail-dialog" title="急诊详情" width="760px">
    <div v-if="row" class="space-y-3">
      <!-- 抬头：患者 + 分级 + 状态 + MEWS + 绿通 -->
      <div class="flex items-center gap-3 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2">
        <span :class="['inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-sm font-bold text-white', GENDER_DOT[patientAvatarTone(row.gender)]]">
          {{ patientGenderSymbol(row.gender) }}
        </span>
        <div class="min-w-0 flex-1">
          <div class="truncate text-sm font-bold text-slate-900">
            {{ row.patientName }}
            <span class="text-xs font-normal text-slate-500">{{ row.age }}岁</span>
          </div>
          <div class="truncate font-mono text-xs text-slate-400">{{ row.emergencyNo }}</div>
        </div>
        <span :class="['inline-block shrink-0 rounded border px-1.5 py-0.5 text-xs font-medium', triageMeta.color || '']">
          {{ triageMeta.label }}
        </span>
        <span :class="['inline-block shrink-0 rounded px-1.5 py-0.5 text-xs font-bold', statusMeta.color || '']">
          {{ statusMeta.label }}
        </span>
        <span v-if="row.mewsScore != null" :class="['inline-block shrink-0 rounded px-1.5 py-0.5 text-xs font-bold',
              row.mewsScore >= 9 ? 'bg-red-100 text-red-700' : row.mewsScore >= 5 ? 'bg-amber-100 text-amber-700' : 'bg-slate-100 text-slate-500']">
          MEWS {{ row.mewsScore }}
        </span>
        <span v-if="row.greenChannel"
              class="shrink-0 rounded border border-emerald-200 bg-emerald-50 px-1.5 py-0.5 text-xs font-medium text-emerald-600">
          {{ row.greenChannel }}
        </span>
      </div>

      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="就诊科室">{{ row.deptName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="急诊医生">{{ row.doctorName || '待派单' }}</el-descriptions-item>
        <el-descriptions-item label="候诊时长">{{ waitText }}</el-descriptions-item>
        <el-descriptions-item label="分诊判级">{{ triageMeta.label }}</el-descriptions-item>
        <el-descriptions-item label="意识">{{ row.consciousnessText || '—' }}</el-descriptions-item>
        <el-descriptions-item label="生命体征">{{ row.vitalSigns || '—' }}</el-descriptions-item>
        <el-descriptions-item label="主诉" :span="2">{{ row.chiefComplaint || '—' }}</el-descriptions-item>
        <el-descriptions-item label="初步诊断" :span="2">{{ row.diagnosis || '—' }}</el-descriptions-item>
        <el-descriptions-item label="处置" :span="2">{{ row.treatment || '—' }}</el-descriptions-item>
        <el-descriptions-item v-if="row.observationStartTime" label="留观">
          {{ obsText }}
        </el-descriptions-item>
        <el-descriptions-item v-if="row.admissionId" label="入院ID">
          <span class="font-mono text-xs">{{ row.admissionId }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="登记时间">{{ fmt(row.createTime) || '—' }}</el-descriptions-item>
        <el-descriptions-item label="接诊时间">{{ fmt(row.diagnosisTime) || '—' }}</el-descriptions-item>
        <el-descriptions-item label="转归时间">{{ fmt(row.finishTime) || '—' }}</el-descriptions-item>
        <el-descriptions-item label="复评次数">{{ row.reevalCount == null ? '0' : row.reevalCount }}</el-descriptions-item>
      </el-descriptions>

      <EmergencyTimeline :row="row"/>
      <EmergencyMewsTrend :points="mewsPoints"/>
    </div>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {getEmergencyReevalList} from '@/api/emergency';
import {patientAvatarTone, patientGenderSymbol} from '@/lib/patientGender';
import EmergencyTimeline from './EmergencyTimeline.vue';
import EmergencyMewsTrend from './EmergencyMewsTrend.vue';

const GENDER_DOT = {male: 'bg-blue-500', female: 'bg-pink-500', unknown: 'bg-slate-400'};

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
  // 分级/状态字典由主页面下传（同一页两处出现不许各写一份）
  triageLevelMap: {type: Object, default: () => ({})},
  statusMap: {type: Object, default: () => ({})},
  wards: {type: Array, default: () => []},
});

const emit = defineEmits(['update:modelValue']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '');

const triageMeta = computed(() => props.triageLevelMap[props.row?.triageLevel] || {label: '未定级', color: ''});
const statusMeta = computed(() => props.statusMap[props.row?.emergencyStatus] || {label: '未知', color: ''});

const waitText = computed(() => {
  const minutes = props.row?.waitMinutes;
  if (minutes == null)
    return '—';
  return Number(minutes) < 60 ? `${minutes}分钟` : `${Math.floor(minutes / 60)}小时${minutes % 60}分钟`;
});

/** 留观：病区名 + 床号 + 起止，床位号只在病区内唯一，必须带病区一起看 */
const obsText = computed(() => {
  const r = props.row || {};
  const ward = props.wards.find((w) => String(w.wardId) === String(r.observationWardId));
  const wardName = ward ? ward.wardName : '';
  const span = r.observationEndTime
    ? `${fmt(r.observationStartTime)} ~ ${fmt(r.observationEndTime)}`
    : `${fmt(r.observationStartTime)} 起`;
  return `${wardName ? wardName + ' · ' : ''}${r.observationBed || '未占床'} · ${span}`;
});

// 复评流水按急诊记录取（详情自己取数，父页面不再为「展开」拉一次）
const reevalList = ref([]);
watch(visible, async (open) => {
  if (!open || !props.row?.id) {
    return;
  }
  reevalList.value = [];
  try {
    const res = await getEmergencyReevalList(props.row.id);
    reevalList.value = res.data || [];
  } catch {
    reevalList.value = [];
  }
});

/** MEWS 趋势点：复评历史 + 当前分（无复评时只有当前单点） */
const mewsPoints = computed(() => {
  const pts = reevalList.value.map((r) => ({t: (r.createTime || '').slice(5, 16), score: r.mewsScore}));
  if (props.row?.mewsScore != null)
    pts.push({t: '当前', score: props.row.mewsScore});
  return pts;
});
</script>