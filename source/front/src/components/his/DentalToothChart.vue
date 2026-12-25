<template>
  <div class="dental-chart">
    <!-- 上颌 -->
    <div class="dental-row">
      <div class="dental-quadrant">
        <button v-for="code in upperRight" :key="code" :class="toothClass(code, 'upper')"
                :disabled="readonly" :style="toothStyle(code)" :title="toothTitle(code)" type="button"
                @click="pick(code)">
          <span class="dental-no">{{ code }}</span>
        </button>
      </div>
      <div class="dental-mid"></div>
      <div class="dental-quadrant">
        <button v-for="code in upperLeft" :key="code" :class="toothClass(code, 'upper')"
                :disabled="readonly" :style="toothStyle(code)" :title="toothTitle(code)" type="button"
                @click="pick(code)">
          <span class="dental-no">{{ code }}</span>
        </button>
      </div>
    </div>

    <div class="dental-plane"></div>

    <!-- 下颌 -->
    <div class="dental-row">
      <div class="dental-quadrant">
        <button v-for="code in lowerRight" :key="code" :class="toothClass(code, 'lower')"
                :disabled="readonly" :style="toothStyle(code)" :title="toothTitle(code)" type="button"
                @click="pick(code)">
          <span class="dental-no">{{ code }}</span>
        </button>
      </div>
      <div class="dental-mid"></div>
      <div class="dental-quadrant">
        <button v-for="code in lowerLeft" :key="code" :class="toothClass(code, 'lower')"
                :disabled="readonly" :style="toothStyle(code)" :title="toothTitle(code)" type="button"
                @click="pick(code)">
          <span class="dental-no">{{ code }}</span>
        </button>
      </div>
    </div>

    <!-- 图例：颜色即状态，跟牙位图同一份映射，不另写一套 -->
    <div class="dental-legend">
      <span v-for="item in legend" :key="item.code" class="dental-legend-item">
        <i :style="{background: item.style.background, borderColor: item.style.borderColor}"></i>{{ item.label }}
      </span>
    </div>
  </div>
</template>

<script lang="js" setup>
import {computed} from 'vue'

/**
 * 口腔牙位图（FDI 编码）：恒牙 32 格、乳牙 20 格。
 *
 * 排布按临床习惯：患者右侧在图左侧，上颌在上、下颌在下，中间留中线与牙合平面。
 * 颜色直接表达牙位状态，点格子回传牙位编码，具体怎么改状态由父组件决定（本组件不动数据）。
 */
const props = defineProps({
  teeth: {type: Array, default: () => []},
  // 牙列（1-恒牙 2-乳牙）
  dentition: {type: Number, default: 1},
  readonly: {type: Boolean, default: false},
  // 当前选中的牙位编码，仅用于高亮
  activeTooth: {type: String, default: ''},
})
const emit = defineEmits(['select'])

const PERMANENT = {
  upperRight: ['18', '17', '16', '15', '14', '13', '12', '11'],
  upperLeft: ['21', '22', '23', '24', '25', '26', '27', '28'],
  lowerRight: ['48', '47', '46', '45', '44', '43', '42', '41'],
  lowerLeft: ['31', '32', '33', '34', '35', '36', '37', '38'],
}
const PRIMARY = {
  upperRight: ['55', '54', '53', '52', '51'],
  upperLeft: ['61', '62', '63', '64', '65'],
  lowerRight: ['85', '84', '83', '82', '81'],
  lowerLeft: ['71', '72', '73', '74', '75'],
}

const grid = computed(() => (Number(props.dentition) === 2 ? PRIMARY : PERMANENT))
const upperRight = computed(() => grid.value.upperRight)
const upperLeft = computed(() => grid.value.upperLeft)
const lowerRight = computed(() => grid.value.lowerRight)
const lowerLeft = computed(() => grid.value.lowerLeft)

// 牙位状态 → 颜色。1-9 与 DentalToothStatusEnum 逐字对应
const STATUS_STYLE = {
  1: {background: '#ffffff', borderColor: '#d1d5db', color: '#374151'},
  2: {background: '#FDE68A', borderColor: '#F59E0B', color: '#92400E'},
  3: {background: '#BFDBFE', borderColor: '#3B82F6', color: '#1E40AF'},
  4: {background: '#F3F4F6', borderColor: '#9CA3AF', color: '#6B7280'},
  5: {background: '#E9D5FF', borderColor: '#8B5CF6', color: '#5B21B6'},
  6: {background: '#A7F3D0', borderColor: '#10B981', color: '#065F46'},
  7: {background: '#BBF7D0', borderColor: '#22C55E', color: '#166534'},
  8: {background: '#FED7AA', borderColor: '#F97316', color: '#9A3412'},
  9: {background: '#FECACA', borderColor: '#EF4444', color: '#991B1B'},
}
const EMPTY_STYLE = {background: '#ffffff', borderColor: '#e5e7eb', color: '#cbd5e1'}
const STATUS_LABEL = {
  1: '正常', 2: '龋齿', 3: '充填体', 4: '缺失', 5: '冠修复',
  6: '根管治疗后', 7: '种植体', 8: '阻生', 9: '待拔除',
}
const legend = computed(() =>
  [1, 2, 3, 4, 5, 6, 7, 8, 9].map(code => ({
    code,
    label: STATUS_LABEL[code],
    style: STATUS_STYLE[code],
  })),
)

const toothMap = computed(() => {
  const map = {}
  for (const item of props.teeth || []) {
    if (item && item.toothCode) {
      map[item.toothCode] = item
    }
  }
  return map
})

const toothStyle = (code) => {
  const item = toothMap.value[code]
  const status = item ? Number(item.status) : null
  return STATUS_STYLE[status] || EMPTY_STYLE
}

const toothClass = (code, jaw) => ({
  'dental-upper': jaw === 'upper',
  'dental-lower': jaw === 'lower',
  'dental-missing': Number(toothMap.value[code]?.status) === 4,
  'dental-active': props.activeTooth === code,
})

const toothTitle = (code) => {
  const item = toothMap.value[code]
  if (!item) {
    return `${code} 牙位：未记录`
  }
  const label = STATUS_LABEL[Number(item.status)] || '未记录'
  return item.note ? `${code} 牙位：${label}｜${item.note}` : `${code} 牙位：${label}`
}

const pick = (code) => {
  if (props.readonly) {
    return
  }
  emit('select', code)
}
</script>

<style scoped>
.dental-chart {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}

.dental-row {
  display: flex;
  align-items: stretch;
  gap: 4px;
}

.dental-quadrant {
  display: flex;
  gap: 4px;
}

.dental-mid {
  width: 22px;
}

.dental-plane {
  width: 100%;
  height: 1px;
  background: #e5e7eb;
  margin: 6px 0;
}

.dental-upper,
.dental-lower {
  width: 34px;
  height: 46px;
  border: 1px solid #e5e7eb;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: box-shadow .15s, transform .15s;
  padding: 0;
}

.dental-upper {
  border-radius: 15px 15px 6px 6px;
}

.dental-lower {
  border-radius: 6px 6px 15px 15px;
}

.dental-upper.dental-active,
.dental-lower.dental-active {
  box-shadow: 0 0 0 2px #1269B5;
  transform: translateY(-1px);
}

.dental-missing {
  border-style: dashed !important;
}

.dental-no {
  font-size: 11px;
  line-height: 1;
  font-weight: 600;
  pointer-events: none;
}

.dental-upper:disabled,
.dental-lower:disabled {
  cursor: default;
}

.dental-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 8px;
  font-size: 12px;
  color: #6b7280;
}

.dental-legend-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.dental-legend-item i {
  display: inline-block;
  width: 12px;
  height: 12px;
  border: 1px solid;
  border-radius: 3px;
}
</style>
