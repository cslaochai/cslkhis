<template>
  <div class="wf-node" :class="[typeClass, { picked: selected }]">
    <template v-if="nodeType === 4">
      <div class="gw-shape">
        <div class="gw-label">{{ data.label || '条件' }}</div>
      </div>
    </template>
    <template v-else>
      <div class="wf-node-title">{{ data.label || '节点' }}</div>
      <div v-if="nodeType === 1 && data.permissionFlag" class="wf-node-perm">{{ data.permissionFlag }}</div>
      <div v-if="nodeType === 3" class="wf-node-sub" :class="subClass">{{ aiText }}</div>
      <div v-if="nodeType === 1" class="wf-node-tag" :class="tagClass">{{ tagText }}</div>
    </template>
    <Handle v-if="nodeType !== 0" :position="Position.Left" type="target"/>
    <Handle v-if="nodeType !== 2" :position="Position.Right" type="source"/>
    <!-- 判断框按流程图惯例有两个出口：右边「是」，下顶点「否则」，
         否则两条线从同一个点出来，看起来就是一根线劈成两半，分不清谁走哪 -->
    <Handle v-if="nodeType === 4" id="gw-bottom" type="source" :position="Position.Bottom"/>
  </div>
</template>

<script lang="js" setup>
import {computed} from 'vue'
import {Handle, Position} from '@vue-flow/core'

// Vue Flow 会把这些 NodeProps 当 props 传入；不声明就会作为 fallthrough 挂到根元素，
// 拖拽时响应式代理与 DOM 属性冲突报 "Unhandled error during native event handler"
const props = defineProps({
  id: {type: [String, Number], default: ''},
  type: {type: String, default: 'default'},
  selected: {type: Boolean, default: false},
  dragging: {type: Boolean, default: false},
  connectable: {type: Boolean, default: true},
  draggable: {type: Boolean, default: true},
  resizing: {type: Boolean, default: false},
  zIndex: {type: Number, default: 0},
  data: {type: Object, default: () => ({})},
  dimensions: {type: Object, default: () => ({width: 0, height: 0})},
  handleBounds: {type: String, default: '0'},
  sourcePosition: {type: String, default: 'right'},
  targetPosition: {type: String, default: 'left'},
  parentNodeId: {type: String, default: null},
  z: {type: Number, default: 0},
  dragHandle: {type: String, default: null},
})

// 类型一律读 props.data：useNode() 里的 node 是画布自己的节点对象，
// 首次挂载时其 data 还没同步过来，读它会全部退回默认值——网关被画成审批节点、
// 开始/结束也带「或签」标签，正是这么来的（data.label 走 props 所以标题一直是对的）。
const nodeType = computed(() => Number(props.data?.nodeType ?? 1))
const ratio = computed(() => props.data?.nodeRatio ?? '0')
// 样式类按「类型名」给：CSS 里是 .wf-node-start/-approval/-auto/-gateway/-end，
// 之前模板拼的是 wf-node-${nodeType}（wf-node-0/1/2/4），全对不上——
// 于是开始/结束不长成圆、条件网关也没了琥珀虚线，只剩基础蓝框
const TYPE_CLASS = {0: 'wf-node-start', 1: 'wf-node-approval', 2: 'wf-node-end', 3: 'wf-node-auto', 4: 'wf-node-gateway'}
const typeClass = computed(() => TYPE_CLASS[nodeType.value] || 'wf-node-approval')
const tagText = computed(() => {
  const r = Number(ratio.value)
  if (!r) return '或签'
  if (r >= 100) return '会签'
  return `票签 ${r}%`
})
const tagClass = computed(() => {
  const r = Number(ratio.value)
  if (!r) return 'tag-or'
  if (r >= 100) return 'tag-all'
  return 'tag-vote'
})
const aiText = computed(() => {
  const data = props.data || {}
  const action = data.aiAction
  if (!action) {
    // 网关：没配 AI 动作就是纯条件分支，引擎只按流转线条件选路，不调模型
    return nodeType.value === 4 ? '条件分支' : '未配 AI 动作'
  }
  return action === 'ROUTE' ? '意图识别' : (data.aiTemplateName || '能力调用')
})
const subClass = computed(() => {
  if (props.data?.aiAction) return 'wf-node-ai'
  return nodeType.value === 4 ? 'wf-node-branch' : 'wf-node-warn'
})
</script>

<style scoped>
.wf-node {
  background: #fff;
  border: 2px solid #1269B5;
  border-radius: 10px;
  padding: 10px 14px;
  min-width: 150px;
  box-shadow: 0 2px 6px rgba(15, 23, 42, .08);
  cursor: grab;
}

.wf-node:active {
  cursor: grabbing;
}

.wf-node:hover {
  box-shadow: 0 4px 14px rgba(18, 105, 181, .25);
}

.wf-node.picked {
  border-color: #B45309;
  box-shadow: 0 0 0 3px rgba(180, 83, 9, .18);
}

.wf-node-start {
  border-color: #0E9488;
  background: #ecfdf8;
  border-radius: 50%;
  width: 78px;
  height: 78px;
  min-width: 0;
  padding: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  text-align: center;
}

.wf-node-end {
  border-color: #64748b;
  background: #f8fafc;
  border-radius: 50%;
  width: 78px;
  height: 78px;
  min-width: 0;
  padding: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  text-align: center;
}

.wf-node-auto {
  border-color: #0E9488;
  background: #f0fdfa;
}

/* 条件网关画成菱形：它不承载审批人，只按流出线的条件选路。
   方框会让它看起来「又是一个审批步骤」，菱形是流程图的通用语义——这里是判断，不是待办。
   外层保持 110×110，旋转 45° 后四个顶点正好落在四边中点，左右 Handle 天然贴住菱形顶点。 */
.wf-node-gateway {
  position: relative;
  width: 110px;
  height: 110px;
  min-width: 0;
  padding: 0;
  border: none;
  background: transparent;
  box-shadow: none;
}

.wf-node-gateway:hover {
  box-shadow: none;
}

.wf-node-gateway .gw-shape {
  position: absolute;
  inset: 0;
  transform: rotate(45deg);
  border: 2px dashed #B45309;
  border-radius: 6px;
  background: #fffbeb;
  box-sizing: border-box;
}

.wf-node-gateway:hover .gw-shape {
  background: #fef3c7;
}

.wf-node-gateway.picked .gw-shape {
  box-shadow: 0 0 0 3px rgba(180, 83, 9, .18);
}

.wf-node-gateway .gw-label {
  position: absolute;
  top: 50%;
  left: 50%;
  width: 74px;
  transform: translate(-50%, -50%) rotate(-45deg);
  text-align: center;
  font-size: 12px;
  font-weight: 600;
  line-height: 1.25;
  color: #7c2d12;
  word-break: break-all;
}

.wf-node-title {
  font-size: 14px;
  font-weight: 600;
  color: #1e293b;
  word-break: break-all;
}

.wf-node-start .wf-node-title,
.wf-node-end .wf-node-title {
  font-size: 12px;
  line-height: 1.3;
}

.wf-node-perm,
.wf-node-sub {
  font-size: 11px;
  color: #64748b;
  margin-top: 4px;
  font-family: ui-monospace, monospace;
}

.wf-node-ai {
  color: #0E9488;
}

/* 网关未配 AI 动作＝纯条件分支，用琥珀色与「AI」区分开 */
.wf-node-branch {
  color: #B45309;
}

/* 自动节点没配 AI 动作是真缺配置，灰着提示 */
.wf-node-warn {
  color: #94a3b8;
}

.wf-node-tag {
  display: inline-block;
  margin-top: 6px;
  font-size: 10px;
  padding: 1px 6px;
  border-radius: 4px;
}

.tag-or {
  background: #e0f2fe;
  color: #075985;
}

.tag-all {
  background: #fee2e2;
  color: #b91c1c;
}

.tag-vote {
  background: #fef3c7;
  color: #a16207;
}

:deep(.vue-flow__handle) {
  width: 10px;
  height: 10px;
  background: #1269B5;
  border: 2px solid #fff;
  box-shadow: 0 0 0 1px #1269B5;
}
</style>
