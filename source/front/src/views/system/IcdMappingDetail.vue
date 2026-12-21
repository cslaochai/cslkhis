<template>
  <el-dialog v-model="visible" title="医保对照详情" width="640px">
    <el-descriptions :column="2" border size="small">
      <el-descriptions-item label="码类别">{{ row?.srcKindText || '—' }}</el-descriptions-item>
      <el-descriptions-item label="对照关系">{{ row?.relationText || '—' }}</el-descriptions-item>
      <el-descriptions-item label="临床码">{{ row?.srcCode || '—' }}</el-descriptions-item>
      <el-descriptions-item label="临床码名称">{{ row?.srcName || '—' }}</el-descriptions-item>
      <el-descriptions-item label="医保码">{{ row?.ybCode || '无对应码' }}</el-descriptions-item>
      <el-descriptions-item label="医保码名称">{{ row?.ybName || '—' }}</el-descriptions-item>
      <el-descriptions-item label="核对状态">
        <el-tag :type="row?.verified === 1 ? 'success' : 'info'" size="small">{{ row?.verifiedText || '—' }}</el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="核对人">{{ row?.verifier || '—' }}</el-descriptions-item>
      <el-descriptions-item :span="2" label="核对时间">{{ row?.verifyTime || '—' }}</el-descriptions-item>
      <el-descriptions-item :span="2" label="备注">{{ row?.remark || '—' }}</el-descriptions-item>
    </el-descriptions>
    <el-alert :closable="false" :title="effectText" :type="effectType" class="mt-3" show-icon/>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 医保对照详情（只读）。
 * 只读角色看不了「录入对照」，但必须能看见这条对照到底是什么、报盘时会不会生效。
 */
import {computed} from 'vue';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

/** 报盘实际会怎么走：这段是结论，不是说明 */
const effectText = computed(() => {
  const r = props.row;
  if (!r) return '';
  if (r.relation === 3) return '无对应码：使用该码的单据报盘会被整单拦下，需改选贯标码或补无对应码说明';
  if (r.verified !== 1) return '候选待核：未核对的对照不参与换码，报盘按「无对照」拦截';
  if (r.relation === 2) return '一对多：报盘时不自动换码，需编码员在清单编码里逐条选定具体医保码';
  return `报盘时 ${r.srcCode} 自动换成 ${r.ybCode}`;
});
const effectType = computed(() => {
  const r = props.row;
  if (!r) return 'info';
  if (r.relation === 3) return 'error';
  if (r.verified !== 1 || r.relation === 2) return 'warning';
  return 'success';
});
</script>
