<template>
  <div>
    <el-card class="query-card mb-3" shadow="never">
      <div class="flex items-center justify-between mb-3">
        <div>
          <h2 class="text-lg font-semibold text-slate-800">药品字典</h2>
          <p class="mt-0.5 text-sm text-slate-500">药品主数据（编码/规格/剂型/价格/医保/特殊管理），由药库管理员维护；停用后不参与开方选药。</p>
        </div>
        <el-button v-perm="'pharmacy:drugDict:add'" :icon="Plus" data-testid="drugdict-add-btn" type="primary"
                   @click="openCreate">
          新增药品
        </el-button>
      </div>

      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="药品名称">
          <el-input
              v-model="query.drugName"
              clearable
              data-testid="drugdict-name"
              placeholder="药品名称"
              style="width: 220px"
              @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="药品类型">
          <el-select v-model="query.drugType" :fit-input-width="false" clearable placeholder="全部" style="width: 140px">
            <el-option v-for="o in drugTypeOptions" :key="o.value" :label="o.label" :value="o.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="特殊管理">
          <el-select v-model="query.specialFlag" :fit-input-width="false" clearable placeholder="全部" style="width: 150px">
            <el-option v-for="o in specialFlagOptions" :key="o.value" :label="o.label" :value="o.value"/>
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button :icon="Search" type="primary" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-testid="drugdict-table" stripe>
        <el-table-column label="药品编码" prop="drugCode" width="120"/>
        <el-table-column label="药品名称" min-width="180" prop="drugName" show-overflow-tooltip/>
        <el-table-column label="规格" min-width="120" prop="specification" show-overflow-tooltip/>
        <el-table-column label="剂型" prop="dosageForm" width="100"/>
        <el-table-column align="center" label="单位" prop="unit" width="70"/>
        <el-table-column align="center" label="类型" width="90">
          <template #default="{ row }">
            <el-tag size="small" type="info">{{ dictLabelText(drugTypeDict, row.drugType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="生产厂家" min-width="170" prop="manufacturer" show-overflow-tooltip/>
        <el-table-column align="right" label="零售价(元)" width="100">
          <template #default="{ row }">{{ row.retailPrice ?? '' }}</template>
        </el-table-column>
        <el-table-column align="center" label="医保" width="70">
          <template #default="{ row }">
            <el-tag v-if="Number(row.isMedicalInsurance) === 1" size="small" type="success">是</el-tag>
            <span v-else class="text-slate-400">否</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="特殊管理" width="120">
          <template #default="{ row }">
            <el-tag v-if="Number(row.specialFlag) > 0" size="small" type="danger">
              {{ dictLabelText(specialFlagDict, row.specialFlag) }}
            </el-tag>
            <span v-else class="text-slate-400">普通</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="Number(row.status) === 1 ? 'success' : 'info'" size="small">
              {{ dictLabelText(enableDict, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="200">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-perm="'pharmacy:drugDict:add'" :icon="Edit" link type="primary" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button v-perm="'pharmacy:drugDict:delete'" :icon="Delete" link type="danger" @click="remove(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="list-footer flex items-center justify-end">
        <el-pagination
            v-model:current-page="query.pageNum"
            v-model:page-size="query.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="total"
            layout="total, prev, pager, next, sizes"
            @current-change="loadList"
            @size-change="handleSearch"
        />
      </div>
    </el-card>

    <DrugDictEdit
        v-model="editVisible"
        :drug-id="editId"
        :drug-type-dict="drugTypeDict"
        :special-flag-dict="specialFlagDict"
        @saved="loadList"
    />
    <DrugDictDetail
        v-model="detailVisible"
        :drug-id="detailId"
        :drug-type-dict="drugTypeDict"
        :special-flag-dict="specialFlagDict"
        :enable-dict="enableDict"
    />
  </div>
</template>

<script setup>
/**
 * 药品字典（sys_drug 主数据）。
 * 维护归口：药库管理员（37）可新增/修改/删除；药剂师（5）/临床药师（13）/系统管理员（1）只读。
 * 开方选药走 /system/drug/selectList（只出启用药品），本页是主数据维护入口。
 */
import {onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Delete, Edit, Plus, Refresh, Search} from '@element-plus/icons-vue';
import {deleteDrugDictById, listDrugDictPage} from '@/api/pharmacy';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import DrugDictEdit from './DrugDictEdit.vue';
import DrugDictDetail from './DrugDictDetail.vue';

const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const query = reactive({
  drugName: '',
  drugType: null,
  specialFlag: null,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
const {tableMaxHeight} = useTableMaxHeight();

const drugTypeDict = ref([]);
const specialFlagDict = ref([]);
const enableDict = ref([]);
const toOptions = (dict) => dict.map((d) => ({label: d.dictLabel, value: Number(d.dictValue)}));
const drugTypeOptions = ref([]);
const specialFlagOptions = ref([]);
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(
        `${DICT_TYPE.DRUG_TYPE},${DICT_TYPE.DRUG_SPECIAL_FLAG},${DICT_TYPE.ENABLE_STATUS}`);
    const map = res?.data || {};
    drugTypeDict.value = map[DICT_TYPE.DRUG_TYPE] || [];
    specialFlagDict.value = map[DICT_TYPE.DRUG_SPECIAL_FLAG] || [];
    enableDict.value = map[DICT_TYPE.ENABLE_STATUS] || [];
    drugTypeOptions.value = toOptions(drugTypeDict.value);
    specialFlagOptions.value = toOptions(specialFlagDict.value);
  } catch (e) {
    console.error('加载药品字典字典失败', e);
  }
};

const loadList = async () => {
  loading.value = true;
  try {
    const res = await listDrugDictPage({
      drugName: query.drugName?.trim() || undefined,
      drugType: query.drugType ?? undefined,
      specialFlag: query.specialFlag ?? undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    });
    rows.value = res.data?.records || [];
    total.value = Number(res.data?.total || 0);
  } catch (e) {
    console.error(e);
  } finally {
    loading.value = false;
  }
};
const handleSearch = () => {
  query.pageNum = 1;
  loadList();
};
const resetQuery = () => {
  query.drugName = '';
  query.drugType = null;
  query.specialFlag = null;
  query.pageNum = 1;
  loadList();
};

const editVisible = ref(false);
const editId = ref(null);
const openCreate = () => {
  editId.value = null;
  editVisible.value = true;
};
const openEdit = (row) => {
  editId.value = String(row.id);
  editVisible.value = true;
};

const detailVisible = ref(false);
const detailId = ref(null);
const openDetail = (row) => {
  detailId.value = String(row.id);
  detailVisible.value = true;
};

const remove = async (row) => {
  try {
    await ElMessageBox.confirm(`确定删除药品「${row.drugName}」？已有库存或处方引用的药品不建议删除，可改为停用。`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    });
  } catch {
    return;
  }
  try {
    await deleteDrugDictById(String(row.id));
    ElMessage.success('已删除');
    loadList();
  } catch (e) {
    console.error(e);
  }
};

onMounted(() => {
  loadDicts();
  loadList();
});
</script>