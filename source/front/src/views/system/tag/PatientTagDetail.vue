<template>
  <!-- 标签详情（只读）：列表行数据已带全部展示字段，直接渲染防闪白；不提供编辑入口 -->
  <el-dialog v-model="visible" title="标签详情" width="500px" destroy-on-close>
    <el-form label-width="80px" v-if="row">
      <el-form-item label="标签名称">
        <span
            :style="{ backgroundColor: row.tagColor || '#409EFF' }"
            class="inline-block rounded px-2 py-0.5 text-xs font-medium text-white"
        >
          {{ row.tagName }}
        </span>
      </el-form-item>
      <el-form-item label="缩写">
        <span v-if="row.shortName">{{ row.shortName }}</span>
        <span v-else class="text-slate-400">-</span>
      </el-form-item>
      <el-form-item label="标签颜色">
        <div class="flex items-center gap-2">
          <div
              :style="{ backgroundColor: row.tagColor || '#409EFF' }"
              class="h-5 w-5 rounded border border-slate-200"
          ></div>
          <span class="text-xs text-slate-500">{{ row.tagColor || '-' }}</span>
        </div>
      </el-form-item>
      <el-form-item label="创建时间">
        <span class="text-sm text-slate-600">{{ row.createTime || '-' }}</span>
      </el-form-item>
      <el-form-item label="更新时间">
        <span class="text-sm text-slate-600">{{ row.updateTime || '-' }}</span>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed} from 'vue';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 列表行数据（SysPatientTagVO），含名称/缩写/颜色/创建与更新时间
  row: {type: Object, default: null},
});

const emit = defineEmits(['update:modelValue']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});
</script>
