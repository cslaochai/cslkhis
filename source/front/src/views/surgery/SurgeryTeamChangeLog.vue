<template>
  <!-- 改派留痕查看：医务科 / 病案质控事后审计，只读 -->
  <el-dialog v-model="visible" data-testid="p4-op-teamlog-dialog" title="改派记录" width="720px">
    <div v-if="row" class="mb-3 rounded border border-slate-200 bg-slate-50 p-3 text-sm">
      <div class="text-slate-900">
        {{ text(row.patientName) }}（{{ text(row.admissionNo) }}）
        <span class="ml-2 text-slate-600">{{ text(row.applyNo) }}</span>
      </div>
      <div class="text-[12px] text-slate-500">
        {{ text(row.plannedOperationName) }} · {{ text(row.operationRoom) }}
      </div>
    </div>
    <el-table v-loading="loading" :data="list" border size="small" style="width: 100%">
      <el-table-column label="变更时间" width="150">
        <template #default="{row: r}">{{ text(r.changeTime) }}</template>
      </el-table-column>
      <el-table-column label="角色" prop="roleLabel" width="96"/>
      <el-table-column label="人员变更">
        <template #default="{row: r}">
          {{ text(r.oldEmployeeName) }}
          <el-icon class="mx-1"><Right /></el-icon>
          {{ text(r.newEmployeeName) }}
        </template>
      </el-table-column>
      <el-table-column label="变更原因" min-width="180" show-overflow-tooltip>
        <template #default="{row: r}">{{ text(r.reason) }}</template>
      </el-table-column>
      <el-table-column label="患者书面同意" width="112">
        <template #default="{row: r}">
          <el-tag v-if="r.consentReconfirmed === 1" size="small" type="success">已重新签署</el-tag>
          <span v-else class="text-slate-400">未涉及</span>
        </template>
      </el-table-column>
      <el-table-column label="操作人" prop="operatorName" width="96"/>
      <template #empty>
        <span class="text-slate-400">这台手术还没有改派记录</span>
      </template>
    </el-table>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {Right} from '@element-plus/icons-vue';
import {listOperationTeamChanges} from '@/api/inpatientOperation';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});
const text = (v) => (v === null || v === undefined || v === '' ? '—' : v);

const list = ref([]);
const loading = ref(false);

const load = async () => {
  if (!props.row?.id) return;
  loading.value = true;
  try {
    const res = await listOperationTeamChanges(props.row.id);
    list.value = res.data || [];
  } catch (error) {
    // 业务错误已由全局拦截器提示
    console.error('加载改派记录失败:', error);
  } finally {
    loading.value = false;
  }
};

watch(() => props.modelValue, (open) => {
  if (!open) return;
  list.value = [];
  load();
});
</script>
