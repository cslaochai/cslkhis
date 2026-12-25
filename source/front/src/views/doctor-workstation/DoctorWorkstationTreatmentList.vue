<template>
  <el-dialog v-model="visible" destroy-on-close title="我开的处置" width="960px">
    <div class="mb-3 flex flex-wrap items-center gap-2">
      <!-- 从医生站某位患者点进来：默认只看这位患者，点 × 放开成「我今天开的全部」 -->
      <el-tag v-if="scopePatientId" closable @close="clearScope">
        仅看 {{ props.patientName || '本患者' }}
      </el-tag>
      <el-select v-model="query.applyStatus" clearable class="!w-32" placeholder="全部状态">
        <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value"/>
      </el-select>
      <el-input v-model="query.keyword" class="!w-56" clearable placeholder="患者姓名 / 处置单号"
                @clear="handleSearch" @keyup.enter="handleSearch"/>
      <el-button :icon="Search" type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="handleReset">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column label="处置单号" min-width="200" prop="applyNo" show-overflow-tooltip/>
      <el-table-column label="患者" min-width="100">
        <template #default="{ row }">{{ row.patientName || '' }}</template>
      </el-table-column>
      <el-table-column label="项目" min-width="130" prop="itemName" show-overflow-tooltip/>
      <el-table-column label="部位" min-width="150" prop="bodyPart" show-overflow-tooltip>
        <template #default="{ row }">{{ row.bodyPart || '—' }}</template>
      </el-table-column>
      <el-table-column align="center" label="进度" width="70">
        <template #default="{ row }">{{ row.progressText || '' }}</template>
      </el-table-column>
      <el-table-column label="开始日期" prop="startDate" width="115"/>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="execTag(row.applyStatus)" size="small">{{ row.applyStatusText || '' }}</el-tag>
        </template>
      </el-table-column>
    </el-table>

    <div class="mt-3 flex justify-end">
      <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :page-sizes="PAGE_SIZES"
          :total="total"
          background
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="load"
          @size-change="() => { query.pageNum = 1; load() }"
      />
    </div>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {Search} from '@element-plus/icons-vue';
import {getMyTreatmentApplyListPage} from '@/api/treatment';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {execTag} from '@/lib/treatment';

// ------------------------------------------------------------------
// 我开的处置（门诊医生站）——只读回看：开了哪些处置、做到第几次、还剩几次。
// 开单医生由后端从登录态取（myApplyListPage 不收前端医生参数）。
// 打卡、改期、计费核销都在门诊治疗室，这里不提供任何写操作。
// ------------------------------------------------------------------
const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 从医生站点进来时带当前患者：默认只看这位患者，可点标签 × 放开
  patientId: {default: null},
  patientName: {type: String, default: ''},
});
const emit = defineEmits(['update:modelValue']);
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});
// 患者范围（null = 我今天开的全部）
const scopePatientId = ref(null);

const statusOptions = [
  {label: '待执行', value: 0},
  {label: '已完成', value: 1},
  {label: '已取消', value: 2},
];
const query = reactive({
  applyStatus: null,
  keyword: '',
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const rows = ref([]);
const total = ref(0);
const loading = ref(false);

const load = async () => {
  loading.value = true;
  try {
    const res = await getMyTreatmentApplyListPage({
      patientId: scopePatientId.value ?? undefined,
      applyStatus: query.applyStatus ?? undefined,
      keyword: query.keyword || undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    });
    rows.value = res.data?.records || [];
    total.value = Number(res.data?.total || 0);
  } catch (e) /* 错误已由全局拦截器统一提示 */ {
    console.error('加载我开的处置失败', e);
  } finally {
    loading.value = false;
  }
};

const handleSearch = () => {
  query.pageNum = 1;
  load();
};
const handleReset = () => {
  query.applyStatus = null;
  query.keyword = '';
  query.pageNum = 1;
  load();
};
// 放开患者范围，回到「我今天开的全部」
const clearScope = () => {
  scopePatientId.value = null;
  query.pageNum = 1;
  load();
};

watch(() => props.modelValue, (v) => {
  if (v) {
    // 每次打开都跟随当前选中的患者
    scopePatientId.value = props.patientId || null;
    query.pageNum = 1;
    load();
  }
});
</script>
