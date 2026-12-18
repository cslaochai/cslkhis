/// 待办里的审批动作条：只做「通过 / 驳回」，点开的是待办页自己的处置弹框，不跳业务页。
<template>
  <span class="inline-flex">
    <el-button :icon="CircleCheck" type="success" @click="emit('handle', 'PASS')">通过</el-button>
    <el-button :icon="CircleClose" type="danger" @click="emit('handle', 'REJECT')">驳回</el-button>
  </span>
</template>

<script setup>
/**
 * 单据详情弹框底部的审批动作（统一待办专用）。
 *
 * 为什么放在详情弹框里：审批人要「看完这张单再拍板」，此前是关掉详情、再点行上的通过/驳回，
 * 两步之间没有任何上下文。现在详情底部直接给两枚按钮，处置弹框仍在同一个页面里弹出（不跳路由）。
 */
import {CircleCheck, CircleClose} from '@element-plus/icons-vue'

const emit = defineEmits(['handle'])
</script>