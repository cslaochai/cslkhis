<template>
  <el-dialog
      v-model="visible"
      :title="title"
      class="ward-bed-dialog"
      :width="wide ? '900px' : '720px'"
      :top="wide ? '6vh' : '8vh'"
      destroy-on-close
      append-to-body
  >
    <div v-if="card" class="bed-detail">
      <div class="detail-head">
        <div class="head-main">
          <p class="head-name">
            {{ card.patientName || '—' }}
            <span class="head-meta">{{ card.genderText }}{{ card.age ? ' · ' + card.age + '岁' : '' }}</span>
          </p>
          <p class="head-sub">
            {{ card.wardName }} · {{ card.bedNo }} 床 ·
            <template v-if="card.admitDays != null">住院 {{ card.admitDays }} 天 · </template>
            {{ card.doctorName || '未指定医生' }}
          </p>
        </div>
        <div class="head-tags">
          <em v-if="card.critical" class="tag tag-danger">危重</em>
          <em v-if="card.nursingLevelText" class="tag">{{ card.nursingLevelText }}护理</em>
          <em v-if="card.alarmLevel" :class="['tag', card.alarmLevel === 'danger' ? 'tag-danger' : 'tag-warn']">
            {{ card.alarmLevel === 'danger' ? '需立即处理' : '需关注' }}
          </em>
        </div>
      </div>

      <p v-if="card.allergyHistory" class="detail-allergy">过敏：{{ card.allergyHistory }}</p>

      <section v-if="card.reasons && card.reasons.length" class="detail-section">
        <h4>需关注原因</h4>
        <ul class="reason-list">
          <li v-for="(r, i) in card.reasons" :key="i">{{ r }}</li>
        </ul>
      </section>

      <section class="detail-section">
        <h4>生命体征</h4>
        <div v-if="card.vitals && card.vitals.length" class="vital-grid">
          <div v-for="v in card.vitals" :key="v.label" :class="['vital', {bad: v.bad}]">
            <span>{{ v.label }}</span>
            <b>{{ v.value }}<em v-if="v.unit" class="vital-unit">{{ v.unit }}</em></b>
          </div>
        </div>
        <p v-else class="detail-empty">本床未采集到体征（床垫/监护仪未绑定或数据已过期）</p>
      </section>

      <section class="detail-section">
        <h4>床旁设备</h4>
        <p class="device-text">{{ card.deviceText || '未绑定床垫 / 监护仪' }}</p>
        <p v-if="card.pumpCount" class="device-text">
          输液泵在用 {{ card.pumpCount }} 台<template v-if="card.pumpAlarm"> · 存在阻塞告警</template>
        </p>
      </section>

      <section class="detail-section">
        <h4>本床未处理告警 <em>{{ events.length }}</em></h4>
        <ul v-if="events.length" class="event-list">
          <li v-for="ev in events" :key="ev.id">
            <span class="ev-time">{{ shortTime(ev.ts || ev.eventTime || ev.createTime) }}</span>
            <span class="ev-text">{{ ev.eventCodeText || ev.eventCode || ev.eventName }}</span>
          </li>
        </ul>
        <p v-else class="detail-empty">近 15 分钟无本床未处理告警</p>
      </section>
    </div>

    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 病区患者监护 / 病区护理大屏的下钻弹框：只回答「这一床现在什么情况」。
 *
 * 数据全部由大屏那一帧传进来（同一份 getBedMap + 床垫/监护最新遥测 + 未处理告警），
 * 弹框自己不另外取数 —— 二次取数会让弹框里的数字和身后那面墙对不上。
 * wide：墙屏（3~5 米外阅读）打开时放大到 900px，工作区页保持 720px。
 */
import {computed} from 'vue';
import {shortTime} from '@/lib/iotTelemetry';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  card: {type: Object, default: null},
  events: {type: Array, default: () => []},
  wide: {type: Boolean, default: false},
});

const emit = defineEmits(['update:modelValue']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const title = computed(() => `${props.card?.bedNo || ''} 床 · 患者明细`);
</script>

<style scoped>
.bed-detail {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.detail-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  background: #F8FAFC;
  border: 1px solid #E5E7EB;
  border-radius: 8px;
}

.head-name {
  font-size: 18px;
  font-weight: 600;
  color: #0F172A;
}

.head-meta {
  margin-left: 8px;
  font-size: 13px;
  font-weight: 400;
  color: #64748B;
}

.head-sub {
  margin-top: 4px;
  font-size: 13px;
  color: #64748B;
}

.head-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.tag {
  padding: 1px 6px;
  font-size: 11px;
  font-style: normal;
  color: #475569;
  background: #E2E8F0;
  border-radius: 4px;
}

.tag-danger {
  color: #B91C1C;
  background: #FEE2E2;
}

.tag-warn {
  color: #B45309;
  background: #FEF3C7;
}

.detail-allergy {
  margin: -4px 0 0;
  font-size: 13px;
  color: #B91C1C;
}

.detail-section h4 {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 8px;
  font-size: 14px;
  font-weight: 600;
  color: #1F2937;
}

.detail-section h4 em {
  font-size: 14px;
  font-style: normal;
  color: #1269B5;
}

.vital-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.vital {
  padding: 8px 10px;
  text-align: center;
  background: #F8FAFC;
  border: 1px solid #E5E7EB;
  border-radius: 6px;
}

.vital span {
  display: block;
  font-size: 12px;
  color: #64748B;
}

.vital b {
  font-size: 20px;
  font-variant-numeric: tabular-nums;
  color: #1F2937;
}

.vital-unit {
  margin-left: 3px;
  font-size: 11px;
  font-style: normal;
  font-weight: 400;
  color: #94A3B8;
}

.vital.bad b {
  color: #DC2626;
}

.reason-list,
.event-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.reason-list li {
  padding: 6px 8px;
  font-size: 13px;
  color: #1F2937;
  background: #FEF3C7;
  border-left: 3px solid #D97706;
  border-radius: 4px;
}

.event-list li {
  display: flex;
  gap: 10px;
  font-size: 13px;
  color: #1F2937;
}

.ev-time {
  flex-shrink: 0;
  color: #94A3B8;
  font-variant-numeric: tabular-nums;
}

.device-text {
  font-size: 13px;
  color: #475569;
}

.detail-empty {
  font-size: 13px;
  color: #94A3B8;
}
</style>
