<template>
  <div v-if="route" class="rounded-md border border-slate-200 bg-slate-50/70 px-3 py-2.5">
    <div class="mb-2 flex items-center gap-2 text-xs text-slate-500">
      <span class="font-medium text-slate-700">审批路径</span>
      <span class="rounded bg-white px-1.5 py-0.5 ring-1 ring-slate-200">{{ route.statusLabel }}</span>
      <span v-if="route.nextNodeName" class="ml-auto">
        下一步：<span class="font-medium text-slate-800">{{ route.nextNodeName }}</span>
        <span v-if="route.nextHandlers" class="text-slate-500">（{{ route.nextHandlers }}）</span>
        <span v-else class="text-slate-400">（视条件而定）</span>
      </span>
      <span v-else-if="route.endingAfterSubmit" class="ml-auto text-slate-600">签完即结束</span>
      <span v-else class="ml-auto text-emerald-600">流程已结束</span>
    </div>
    <div class="flex flex-wrap items-start">
      <template v-for="(s, i) in route.steps" :key="s.nodeCode + '-' + i">
        <div class="flex flex-col items-center" :title="tipOf(s)">
          <span :class="dotClass(s)" class="mb-1 h-2 w-2 rounded-full ring-2"/>
          <span :class="nameClass(s)" class="whitespace-nowrap text-xs">{{ s.nodeName }}</span>
          <span v-if="subText(s)" class="max-w-[110px] truncate text-[11px] text-slate-400">{{ subText(s) }}</span>
        </div>
        <span v-if="i < route.steps.length - 1" class="mx-2 mt-[3px] h-0.5 w-8 bg-slate-300"/>
      </template>
    </div>
  </div>
  <div v-else-if="loaded && instanceId" class="rounded-md border border-dashed border-slate-200 px-3 py-2 text-xs text-slate-400">
    未取到流转记录，流程实例可能已清理
  </div>
</template>

<script lang="js" setup>
import {ref, watch} from 'vue'
import {flowRoute} from '@/api/workflow'

const props = defineProps({
  instanceId: {type: [String, Number], default: ''},
})
// 把路径抛给调用方：签完字的提示要能说出「流转至 X」，不必再请求一次
const emit = defineEmits(['loaded'])

const route = ref(null)
const loaded = ref(false)

const load = async () => {
  route.value = null
  loaded.value = false
  if (!props.instanceId)
    return
  try {
    const res = await flowRoute(props.instanceId)
    // 路径只辅助判断，拉不到就不显示，别让审批入口因它报错打不开
    if (res.code === 200)
      route.value = res.data
  } catch (e) {
    console.warn('审批路径加载失败', e)
  } finally {
    loaded.value = true
    emit('loaded', route.value)
  }
}

watch(() => props.instanceId, load, {immediate: true})

const dotClass = (s) => ({
  'bg-emerald-500 ring-emerald-100': s.state === 'FINISHED',
  'bg-sky-600 ring-sky-200': s.state === 'CURRENT',
  'bg-white ring-1 ring-slate-300': s.state === 'WAITING',
  'bg-slate-300 ring-slate-100': s.state === 'UNREACHED',
})

const nameClass = (s) => ({
  'text-slate-700': s.state === 'FINISHED',
  'font-medium text-sky-700': s.state === 'CURRENT',
  'text-slate-500': s.state === 'WAITING',
  'text-slate-400': s.state === 'UNREACHED',
})

/** 节点下的副行：已办写签字人，当前写「当前节点」，待办写候选人 */
const subText = (s) => {
  if (s.state === 'FINISHED') {
    if (s.approverName)
      return s.approverName
    return s.nodeType === 3 || s.nodeType === 4 ? '自动' : ''
  }
  if (s.state === 'CURRENT')
    return '当前节点'
  if (s.state === 'WAITING')
    return s.expectedHandlers || (s.nodeType === 3 || s.nodeType === 4 ? '自动' : '')
  return ''
}

const tipOf = (s) => {
  const parts = [s.stateLabel]
  if (s.approverName)
    parts.push(s.approverName)
  if (s.handleTime)
    parts.push(s.handleTime)
  if (s.message)
    parts.push(s.message)
  else if (s.expectedHandlers)
    parts.push('可办人：' + s.expectedHandlers)
  return parts.join(' · ')
}
</script>
