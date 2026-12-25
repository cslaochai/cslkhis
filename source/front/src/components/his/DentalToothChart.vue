<template>
  <div class="dental-chart">
    <!-- 上颌：牙龈在上，牙冠咬合面朝下 -->
    <div class="dental-arch dental-arch-up">
      <div class="dental-row">
        <div class="dental-quadrant">
          <button v-for="code in upperRight" :key="code" type="button" class="dental-tooth"
                  :class="toothClass(code, 'upper')" :disabled="readonly" :title="toothTitle(code)"
                  @click="pick(code)">
            <img class="dental-img" :src="toothImage(code)" :style="{filter: toothFilter(code)}"
                 alt="" draggable="false">
            <span class="dental-no" :style="{color: toothStyle(code).color}">{{ code }}</span>
          </button>
        </div>
        <div class="dental-mid"></div>
        <div class="dental-quadrant">
          <button v-for="code in upperLeft" :key="code" type="button" class="dental-tooth"
                  :class="toothClass(code, 'upper')" :disabled="readonly" :title="toothTitle(code)"
                  @click="pick(code)">
            <img class="dental-img" :src="toothImage(code)" :style="{filter: toothFilter(code)}"
                 alt="" draggable="false">
            <span class="dental-no" :style="{color: toothStyle(code).color}">{{ code }}</span>
          </button>
        </div>
      </div>
    </div>

    <div class="dental-plane"><span>右</span><i></i><span>左</span></div>

    <!-- 下颌：牙龈在下，整颗牙垂直镜像让咬合面朝上 -->
    <div class="dental-arch dental-arch-down">
      <div class="dental-row">
        <div class="dental-quadrant">
          <button v-for="code in lowerRight" :key="code" type="button" class="dental-tooth"
                  :class="toothClass(code, 'lower')" :disabled="readonly" :title="toothTitle(code)"
                  @click="pick(code)">
            <img class="dental-img" :src="toothImage(code)" :style="{filter: toothFilter(code)}"
                 alt="" draggable="false">
            <span class="dental-no" :style="{color: toothStyle(code).color}">{{ code }}</span>
          </button>
        </div>
        <div class="dental-mid"></div>
        <div class="dental-quadrant">
          <button v-for="code in lowerLeft" :key="code" type="button" class="dental-tooth"
                  :class="toothClass(code, 'lower')" :disabled="readonly" :title="toothTitle(code)"
                  @click="pick(code)">
            <img class="dental-img" :src="toothImage(code)" :style="{filter: toothFilter(code)}"
                 alt="" draggable="false">
            <span class="dental-no" :style="{color: toothStyle(code).color}">{{ code }}</span>
          </button>
        </div>
      </div>
    </div>

    <!-- 图例：颜色即状态，跟牙位染色同一份映射 -->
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
 * 口腔牙位图（FDI 编码）：恒牙 32 颗、乳牙 20 颗。
 *
 * 视觉用写实牙齿贴图（public/teeth/tooth-1~8.png，白瓷 3D 渲染、透明底、已裁成牙冠并统一基线），
 * 每类牙一张：1 中切牙 2 侧切牙 3 尖牙 4 第一前磨牙 5 第二前磨牙 6 第一磨牙 7 第二磨牙 8 第三磨牙。
 * 排布按临床习惯：患者右侧在图左，上颌在上、下颌在下；贴图本身是上颌观（咬合面朝下），
 * 下颌整颗垂直镜像。状态不画框而是给贴图染色（filter 保留透明通道），像真实治疗标记。
 * 点牙位回传编码，怎么改状态由父组件决定（本组件不动数据）。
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

// FDI 个位即牙位序号：11→1（中切牙）…18→8（第三磨牙）；乳牙 51→1…55→5 复用同类别图
const toothType = (code) => {
  const n = Number(String(code).slice(-1))
  return n >= 1 && n <= 8 ? n : 1
}
const toothImage = (code) => `/teeth/tooth-${toothType(code)}.png`

// 牙位状态 → 图例色块。1-9 与 DentalToothStatusEnum 逐字对应
const STATUS_STYLE = {
  1: {background: '#ffffff', borderColor: '#8798ab', color: '#334155'},
  2: {background: '#FDE68A', borderColor: '#F59E0B', color: '#92400E'},
  3: {background: '#BFDBFE', borderColor: '#3B82F6', color: '#1E40AF'},
  4: {background: '#F3F4F6', borderColor: '#9CA3AF', color: '#6B7280'},
  5: {background: '#E9D5FF', borderColor: '#8B5CF6', color: '#5B21B6'},
  6: {background: '#A7F3D0', borderColor: '#10B981', color: '#065F46'},
  7: {background: '#BBF7D0', borderColor: '#22C55E', color: '#166534'},
  8: {background: '#FED7AA', borderColor: '#F97316', color: '#9A3412'},
  9: {background: '#FECACA', borderColor: '#EF4444', color: '#991B1B'},
}
const EMPTY_STYLE = {background: '#ffffff', borderColor: '#A7B6C6', color: '#8496a9'}
const STATUS_LABEL = {
  1: '正常', 2: '龋齿', 3: '充填体', 4: '缺失', 5: '冠修复',
  6: '根管治疗后', 7: '种植体', 8: '阻生', 9: '待拔除',
}

/**
 * 状态染色：直接给白牙贴图套 filter（保留了 alpha，牙形不变、缝隙不变）。
 * 缺失不染色，走半透明虚影 + 虚线框。
 */
const STATUS_FILTER = {
  1: '',
  2: 'sepia(1) saturate(2.6) hue-rotate(-14deg) brightness(.86)',
  3: 'sepia(.45) saturate(1.9) hue-rotate(168deg) brightness(.9)',
  4: '',
  5: 'sepia(1) saturate(2.1) hue-rotate(4deg) brightness(1.02)',
  6: 'sepia(.55) saturate(1.5) hue-rotate(232deg) brightness(.94)',
  7: 'grayscale(.82) brightness(.78) contrast(1.32)',
  8: 'sepia(1) saturate(2.5) hue-rotate(-26deg) brightness(.94)',
  9: 'sepia(.9) saturate(2.5) hue-rotate(-46deg) brightness(.9)',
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

const statusOf = (code) => {
  const item = toothMap.value[code]
  return item ? Number(item.status) : null
}

const toothStyle = (code) => STATUS_STYLE[statusOf(code)] || EMPTY_STYLE

const isMissing = (code) => statusOf(code) === 4

const toothFilter = (code) => STATUS_FILTER[statusOf(code)] || ''

const toothClass = (code, jaw) => ({
  'dental-lower': jaw === 'lower',
  'dental-missing': isMissing(code),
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
  padding: 8px 10px 6px;
  background: linear-gradient(180deg, #f9fcfd 0%, #eef4fa 100%);
  border: 1px solid #e2eaf3;
  border-radius: 10px;
  box-shadow: inset 0 1px 0 #fff, 0 1px 3px rgba(35, 60, 90, .06);
}

/* 上下颌各留一点空，牙列靠牙合平面居中 */
.dental-arch {
  position: relative;
  padding: 2px 0 0;
}

.dental-arch-down {
  padding: 0 0 2px;
}

.dental-row {
  position: relative;
  display: flex;
  align-items: flex-end;
  z-index: 1;
}

.dental-quadrant {
  display: flex;
  gap: 0;
}

.dental-mid {
  width: 14px;
  align-self: stretch;
  background: linear-gradient(180deg, transparent 6%, #dde5ee 6%, #dde5ee 94%, transparent 94%);
  background-size: 1px 100%;
  background-position: center;
  background-repeat: no-repeat;
}

.dental-plane {
  position: relative;
  width: 100%;
  height: 10px;
  margin: 0;
  font-size: 11px;
  color: #9aa8b8;
}

.dental-plane i {
  position: absolute;
  left: 26px;
  right: 26px;
  top: 50%;
  height: 1px;
  background: linear-gradient(90deg, transparent, #cfdae6 8%, #cfdae6 92%, transparent);
}

.dental-plane span {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  padding: 0 3px;
}

.dental-plane span:first-child {
  left: 0;
}

.dental-plane span:last-child {
  right: 0;
}

/* 按钮宽度由贴图撑开：每类牙画布宽 = 自身牙冠宽 + 8px，排起来就是紧邻的真实牙列 */
.dental-tooth {
  position: relative;
  height: 68px;
  padding: 0;
  margin: 0 -1px;
  border: 0;
  background: transparent;
  cursor: pointer;
  display: flex;
  align-items: flex-end;
}

.dental-tooth:disabled {
  cursor: default;
}

.dental-img {
  display: block;
  height: 100%;
  width: auto;
  transition: transform .12s ease, filter .12s ease;
  user-select: none;
  -webkit-user-drag: none;
  /* 咬合侧清晰，牙颈侧淡出，接上牙床而不是一条生硬横切边 */
  -webkit-mask-image: linear-gradient(180deg, transparent 0, #000 7px, #000 100%);
  mask-image: linear-gradient(180deg, transparent 0, #000 7px, #000 100%);
}

/* 下颌整颗上下翻转，咬合面朝上；牙颈改在视觉底部淡出 */
.dental-lower .dental-img {
  transform: scaleY(-1);
  -webkit-mask-image: linear-gradient(0deg, transparent 0, #000 7px, #000 100%);
  mask-image: linear-gradient(0deg, transparent 0, #000 7px, #000 100%);
}

.dental-tooth:hover .dental-img {
  transform: translateY(-1px);
}

.dental-tooth:disabled:hover .dental-img {
  transform: none;
}

.dental-lower:hover .dental-img,
.dental-lower:disabled:hover .dental-img {
  transform: scaleY(-1) translateY(1px);
}

/* 缺失：贴图压成虚影，补一圈虚线表示缺位 */
.dental-missing .dental-img {
  opacity: .16;
  filter: grayscale(1) !important;
}

.dental-missing::after {
  content: '';
  position: absolute;
  left: 22%;
  right: 22%;
  top: 12%;
  bottom: 8%;
  border: 1px dashed #9ca3af;
  border-radius: 42% 42% 30% 30%;
  pointer-events: none;
}

.dental-lower.dental-missing::after {
  top: 8%;
  bottom: 12%;
  border-radius: 30% 30% 42% 42%;
}

.dental-active .dental-img {
  filter: drop-shadow(0 0 3px rgba(18, 105, 181, .75));
}

.dental-active::after {
  content: '';
  position: absolute;
  inset: -1px 1px;
  border: 1.5px solid #1269B5;
  border-radius: 6px;
  pointer-events: none;
}

.dental-no {
  position: absolute;
  left: 0;
  right: 0;
  top: 42%;
  text-align: center;
  font-size: 10px;
  font-weight: 700;
  font-family: ui-monospace, "SF Mono", Menlo, Consolas, monospace;
  letter-spacing: -.4px;
  pointer-events: none;
  user-select: none;
  text-shadow: 0 0 2px #fff, 0 0 2px #fff, 0 1px 0 #fff;
}

.dental-lower .dental-no {
  top: auto;
  bottom: 42%;
}

.dental-legend {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  margin-top: 10px;
  font-size: 13px;
  color: #6b7280;
}

.dental-legend-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.dental-legend-item i {
  display: inline-block;
  width: 10px;
  height: 12px;
  border: 1px solid;
  border-radius: 3px 3px 5px 5px;
  box-shadow: inset 0 1px 2px rgba(255, 255, 255, .9);
}
</style>
