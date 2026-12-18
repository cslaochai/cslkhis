<template>
  <el-dialog v-model="visible" title="审批流转" width="600px">
    <FlowRouteBar v-if="instanceId" :instance-id="instanceId"/>
    <div v-else class="py-6 text-center text-sm text-slate-400">该单据没有流程实例</div>
  </el-dialog>
</template>

<script lang="js" setup>
import {computed} from 'vue'
import FlowRouteBar from '@/components/his/FlowRouteBar.vue'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  instanceId: {type: [String, Number], default: ''},
})
const emit = defineEmits(['update:modelValue'])

// 已办回看：签完字的单子也要能看清整条链、每个人签在哪一步（全仓禁 defineModel）
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})
</script>
