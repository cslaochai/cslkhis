<template>
  <div class="p-4">
    <el-card shadow="never">
      <template #header>
        <div class="flex flex-wrap items-center justify-between gap-2">
          <span class="text-base font-medium">医嘱基础字典</span>
        </div>
      </template>

      <el-tabs v-model="activeType" data-testid="orderdict-tabs">
        <el-tab-pane v-for="t in TABS" :key="t.type" :label="t.label" :name="t.type"/>
      </el-tabs>

      <div class="mb-3 flex flex-wrap items-center gap-3">
        <el-input
            v-model="query.keyword"
            :prefix-icon="Search"
            class="!w-64"
            clearable
            data-testid="orderdict-search"
            placeholder="值 / 显示名"
            size="small"
            @keyup.enter="onSearch"
        />
        <el-select v-model="query.status" class="!w-32" clearable placeholder="状态" size="small">
          <el-option :value="1" label="启用"/>
          <el-option :value="0" label="停用"/>
        </el-select>
        <el-button :icon="Search" data-testid="orderdict-query" size="small" type="primary" @click="onSearch">查询
        </el-button>
        <el-button :icon="Refresh" size="small" @click="onReset">重置</el-button>
        <el-button v-perm="'ipd:orderDict:add'" :icon="Plus" data-testid="orderdict-add" plain size="small"
                   type="primary" @click="openCreate">
          新增{{ currentTab().label }}
        </el-button>
        <span class="text-xs text-slate-400">{{ currentTab().hint }}</span>
      </div>

      <el-table
          v-loading="loading"
          :data="rows"
          border
          data-testid="orderdict-table"
          row-key="id"
          size="small"
          style="width: 100%" data-fill-table :height="tableMaxHeight">
        <el-table-column label="值" prop="dictValue" width="140"/>
        <el-table-column label="显示名" min-width="160" prop="dictLabel"/>
        <el-table-column align="center" label="排序" prop="dictSort" width="80"/>
        <el-table-column align="center" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column align="center" label="医嘱使用量" prop="usageCount" width="110"/>
        <el-table-column align="center" label="来源" width="90">
          <template #default="{ row }">
            <el-tag v-if="row.builtIn" effect="plain" size="small" type="primary">内置</el-tag>
            <span v-else class="text-xs text-slate-500">自定义</span>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="160" prop="remark" show-overflow-tooltip/>
        <el-table-column fixed="right" label="操作" width="140">
          <template #default="{ row }">
            <el-button :icon="Edit" v-perm="'ipd:orderDict:add'" data-testid="orderdict-edit" link type="primary"
                       @click="openEdit(row)">编辑
            </el-button>
            <el-button :icon="Delete" v-perm="'ipd:orderDict:delete'" data-testid="orderdict-delete" link type="danger"
                       @click="remove(row)">删除
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="py-6 text-sm text-slate-400">该类型下还没有字典项</div>
        </template>
      </el-table>

      <div class="mt-3 flex justify-end">
        <el-pagination
            v-model:current-page="query.pageNum"
            v-model:page-size="query.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="total"
            layout="total, sizes, prev, pager, next"
            size="small"
            @current-change="loadList"
            @size-change="onSearch"
        />
      </div>
    </el-card>

    <!-- 新增 / 编辑字典项（子组件 OrderBaseDictEdit，row 为空走新增） -->
    <OrderBaseDictEdit v-model="editVisible" :row="editRow" :tab="currentTab()" @saved="onSaved"/>
  </div>
</template>

<script setup>
import {onMounted, reactive, ref, watch} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Plus, Refresh, Search, Delete, Edit} from '@element-plus/icons-vue';
import {deleteOrderDictById, getOrderDictListPage,} from '@/api/inpatientOrder';
import {loadOrderUsageOptions, ORDER_DICT_TYPE} from '@/lib/drugUsage';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import OrderBaseDictEdit from './OrderBaseDictEdit.vue';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const TABS = [
  {type: ORDER_DICT_TYPE.ROUTE, label: '给药途径', hint: '值存中文（历史医嘱 route 列就是中文）'},
  {type: ORDER_DICT_TYPE.FREQ, label: '用药频次', hint: '值存英文缩写（qd / bid / q12h…）'},
  {type: ORDER_DICT_TYPE.DOSE_UNIT, label: '剂量单位', hint: '值存单位字面量（g / mg / ml / 片…）'},
];
const activeType = ref(ORDER_DICT_TYPE.ROUTE);
const currentTab = () => TABS.find((t) => t.type === activeType.value) || TABS[0];
const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const query = reactive({
  keyword: '',
  status: null,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const loadList = async () => {
  loading.value = true;
  try {
    const res = await getOrderDictListPage({
      dictType: activeType.value,
      keyword: query.keyword || undefined,
      status: query.status ?? undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    });
    rows.value = res?.data?.records || [];
    total.value = Number(res?.data?.total || 0);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    loading.value = false;
  }
};
const onSearch = () => {
  query.pageNum = 1;
  loadList();
};
const onReset = () => {
  query.keyword = '';
  query.status = null;
  query.pageNum = 1;
  loadList();
};
watch(activeType, () => {
  query.pageNum = 1;
  loadList();
});
// ---------------- 新增 / 编辑（子组件 OrderBaseDictEdit，row 为空走新增） ----------------
const editVisible = ref(false);
const editRow = ref(null);
const openCreate = () => {
  editRow.value = null;
  editVisible.value = true;
};
const openEdit = (row) => {
  editRow.value = row;
  editVisible.value = true;
};
// 字典页改完要顺手把前端缓存的选项刷一遍，否则当前会话的下拉还是旧值
const onSaved = async () => {
  await loadOrderUsageOptions();
  loadList();
};
const remove = async (row) => {
  try {
    await ElMessageBox.confirm(`删除后新开医嘱的下拉里不再有「${row.dictLabel}」${row.usageCount ? `（当前有 ${row.usageCount} 条医嘱在用，历史医嘱不受影响）` : ''}。`, '删除字典项', {type: 'warning'});
  } catch {
    return;
  }
  try {
    await deleteOrderDictById(row.id, row.dictType);
    ElMessage.success('已删除');
    await loadOrderUsageOptions();
    loadList();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
onMounted(() => {
  loadList();
  loadOrderUsageOptions();
});
</script>
