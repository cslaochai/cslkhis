<template>
  <el-dialog
      :model-value="modelValue"
      title="我的慢特病申请"
      width="960px"
      data-testid="chronic-my-apply-dialog"
      @update:model-value="v => emit('update:modelValue', v)"
  >
    <div class="mb-3 flex justify-end">
      <el-button type="primary" :icon="Plus" data-testid="chronic-my-apply-create" @click="formVisible = true">
        新建申请
      </el-button>
    </div>
    <el-table v-loading="loading" :data="rows" height="420" stripe>
      <el-table-column label="申请单号" prop="regNo" width="150"/>
      <el-table-column label="患者" width="150">
        <template #default="{row}">
          <div>{{ row.patientName }}</div>
          <div class="text-xs text-slate-400">{{ row.patientNo }}</div>
        </template>
      </el-table-column>
      <el-table-column label="病种" min-width="180" show-overflow-tooltip>
        <template #default="{row}">{{ row.diseaseName }}</template>
      </el-table-column>
      <el-table-column label="提交时间" prop="submitTime" width="170"/>
      <el-table-column label="状态" width="100">
        <template #default="{row}">
          <el-tag :type="tagType(row)" size="small">{{ statusText(row) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="审核意见" min-width="180" show-overflow-tooltip>
        <template #default="{row}">{{ row.rejectReason || '—' }}</template>
      </el-table-column>
    </el-table>
    <div class="mt-3 flex justify-end">
      <el-pagination
          v-model:current-page="page.pageNum"
          v-model:page-size="page.pageSize"
          :page-sizes="PAGE_SIZES"
          :total="page.total"
          layout="total, prev, pager, next"
          @current-change="load"
      />
    </div>

    <ChronicApplyFormDialog v-model="formVisible" source="doctor" @saved="onSaved"/>
  </el-dialog>
</template>

<script setup>
import {ref, watch} from 'vue';
import {Plus} from '@element-plus/icons-vue';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {DICT_TYPE, loadDictDataMap} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {getMyChronicApplyList} from '@/api/insuranceChronic';
import ChronicApplyFormDialog from '@/components/his/ChronicApplyFormDialog.vue';

const props = defineProps({modelValue: {type: Boolean, default: false}});
const emit = defineEmits(['update:modelValue']);

const loading = ref(false);
const rows = ref([]);
const page = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
const dicts = ref({});
const formVisible = ref(false);

const statusText = (row) => {
  if (Number(row.displayStatus) === 4) return '已过期';
  return dictLabelText(dicts.value[DICT_TYPE.YB_CHRONIC_STATUS], row.regStatus) || '—';
};
const tagType = (row) => {
  const s = Number(row.displayStatus);
  if (s === 1) return 'success';
  if (s === 0 || s === 3) return 'warning';
  if (s === 4) return 'danger';
  return 'info';
};

const load = async () => {
  loading.value = true;
  try {
    const res = await getMyChronicApplyList({pageNum: page.value.pageNum, pageSize: page.value.pageSize});
    rows.value = res.data?.records || [];
    page.value.total = res.data?.total || 0;
  } catch (e) {
    console.error('加载我的慢特病申请失败', e);
  } finally {
    loading.value = false;
  }
};

const onSaved = () => {
  page.value.pageNum = 1;
  load();
};

watch(() => props.modelValue, async (open) => {
  if (!open) return;
  if (!Object.keys(dicts.value).length) {
    dicts.value = await loadDictDataMap(DICT_TYPE.YB_CHRONIC_STATUS);
  }
  page.value.pageNum = 1;
  await load();
});
</script>
