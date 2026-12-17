<template>
  <div class="flex h-full min-h-0 flex-col gap-3" data-testid="bed-team-config">
    <!-- 查询卡：病区是必选项，包床规则按病区维护 -->
    <el-card shadow="never">
      <div class="filter-bar">
        <DeptWardCascader v-model="wardPick" :ward-optional="false" placeholder="科室 / 病区"
                          width="300px" @change="onWardPick"/>
        <el-input v-model="query.keyword" class="!w-52" clearable placeholder="房间 / 床号 / 医疗组 / 责任护士"
                  @keyup.enter="loadAll"/>
        <el-button :loading="loading" type="primary" plain @click="loadAll">查询</el-button>
        <el-button v-perm="'ipd:bedTeam:edit'" :disabled="!query.wardId" type="primary" @click="openGroupCreate">
          新增医疗组
        </el-button>
      </div>
    </el-card>

    <el-card shadow="never" class="flex min-h-0 flex-1 flex-col">
      <el-tabs v-model="tab" class="flex min-h-0 flex-1 flex-col">
        <!-- ==================== 床位包干 ==================== -->
        <el-tab-pane label="床位包干" name="beds">
          <p class="mb-2 text-xs text-slate-400">
            医疗组归属在「医疗组」页签勾选床位维护；本页给每张床配责任护士，白班/夜班可分开，不选班次即整段负责。
          </p>
          <el-table v-loading="loading" :data="rows" border size="small" data-fill-table :height="tableMaxHeight">
            <el-table-column label="房间" prop="roomNo" width="80">
              <template #default="{ row }">{{ row.roomNo || '—' }}</template>
            </el-table-column>
            <el-table-column label="床位" prop="bedNo" width="90"/>
            <el-table-column label="科室" min-width="130" prop="deptName"/>
            <el-table-column label="医疗组" min-width="130">
              <template #default="{ row }">
                <span v-if="row.groupName">{{ row.groupName }}</span>
                <span v-else class="text-xs text-slate-400">未分组</span>
              </template>
            </el-table-column>
            <el-table-column label="主诊医师" min-width="110">
              <template #default="{ row }">{{ row.chiefDoctorName || '—' }}</template>
            </el-table-column>
            <el-table-column label="责任护士" min-width="110">
              <template #default="{ row }">
                <span v-if="row.nurseName">{{ row.nurseName }}</span>
                <span v-else class="text-xs text-slate-400">—</span>
              </template>
            </el-table-column>
            <el-table-column label="白班" min-width="100">
              <template #default="{ row }">{{ row.dayNurseName || '—' }}</template>
            </el-table-column>
            <el-table-column label="夜班" min-width="100">
              <template #default="{ row }">{{ row.nightNurseName || '—' }}</template>
            </el-table-column>
            <el-table-column align="center" label="操作" width="150">
              <template #default="{ row }">
                <el-button :icon="User" v-perm="'ipd:bedTeam:edit'" link type="primary" @click="openNurse(row)">
                  指定护士
                </el-button>
                <el-button :icon="CloseBold" v-if="row.nurseName" v-perm="'ipd:bedTeam:edit'" link type="danger"
                           @click="onClearNurse(row)">
                  解除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- ==================== 医疗组 ==================== -->
        <el-tab-pane label="医疗组" name="groups">
          <el-table v-loading="loading" :data="groups" border size="small" data-fill-table :height="tableMaxHeight">
            <el-table-column label="组编码" prop="groupCode" width="110"/>
            <el-table-column label="组名称" min-width="130" prop="groupName"/>
            <el-table-column label="科室" min-width="130" prop="deptName"/>
            <el-table-column label="病区" min-width="120">
              <template #default="{ row }">{{ row.wardName || '跨病区' }}</template>
            </el-table-column>
            <el-table-column label="主诊医师" min-width="110" prop="chiefDoctorName"/>
            <el-table-column align="center" label="包干床数" prop="bedCount" width="90"/>
            <el-table-column align="center" label="状态" width="80">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="plain" size="small">
                  {{ row.statusText }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="备注" min-width="160" prop="remark" show-overflow-tooltip/>
            <el-table-column align="center" label="操作" width="130">
              <template #default="{ row }">
                <el-button :icon="Edit" v-perm="'ipd:bedTeam:edit'" link type="primary" @click="openGroupEdit(row)">
                  编辑
                </el-button>
                <el-button :icon="Delete" v-perm="'ipd:bedTeam:edit'" link type="danger" @click="onDeleteGroup(row)">
                  删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="flex justify-end pt-2">
            <el-pagination v-model:current-page="groupPage.pageNum" v-model:page-size="groupPage.pageSize"
                           :page-sizes="PAGE_SIZES" :total="groupPage.total" background layout="total, sizes, prev, pager, next"
                           small @current-change="loadGroups" @size-change="onGroupSizeChange"/>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <BedTeamConfigEdit v-model="groupEditVisible" :id="editingGroupId" :ward-id="query.wardId" :wards="wards"
                       @saved="loadAll"/>
    <BedTeamNurseEdit v-model="nurseVisible" :row="nurseRow" :ward-id="query.wardId" @saved="loadRows"/>
  </div>
</template>

<script setup>
/**
 * 病区医护包床配置：床位 → 医疗组 / 责任护士。
 * 只维护配置层（哪几张床默认归谁），患者级归属在住院详情页「管床团队」里看和改。
 */
import {onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import DeptWardCascader from '@/components/his/DeptWardCascader.vue';
import {getInpatientWardList} from '@/api/inpatient';
import {deleteMedGroup, deleteNurseBed, getBedTeamRows, getMedGroupListPage} from '@/api/bedTeam';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import BedTeamConfigEdit from './BedTeamConfigEdit.vue';
import BedTeamNurseEdit from './BedTeamNurseEdit.vue';
import {CloseBold, Delete, Edit, User} from '@element-plus/icons-vue'
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const tab = ref('beds');
const wards = ref([]);
const query = reactive({wardId: null, keyword: ''});
/** 顶部科室/病区级联的绑定值（wardId 仍是查询口径） */
const wardPick = ref({deptId: null, wardId: null});
const rows = ref([]);
const groups = ref([]);
const groupPage = reactive({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
const loading = ref(false);

const groupEditVisible = ref(false);
const editingGroupId = ref(null);
const nurseVisible = ref(false);
const nurseRow = ref(null);

const loadWards = async () => {
  try {
    const res = await getInpatientWardList();
    wards.value = res.data || [];
    if (!query.wardId && wards.value.length) {
      query.wardId = wards.value[0].wardId;
      wardPick.value = {wardId: query.wardId, deptId: wards.value[0].deptId ?? null};
    }
  } catch (e) {
    console.error('[医护包床] 加载病区失败', e);
    ElMessage.error('加载病区失败');
  }
};

const loadRows = async () => {
  if (!query.wardId) return;
  const res = await getBedTeamRows({wardId: query.wardId, keyword: query.keyword});
  rows.value = res.data || [];
};

const loadGroups = async () => {
  if (!query.wardId) return;
  const res = await getMedGroupListPage({
    pageNum: groupPage.pageNum,
    pageSize: groupPage.pageSize,
    wardId: query.wardId,
    keyword: query.keyword,
  });
  groups.value = res.data?.records || [];
  groupPage.total = res.data?.total || 0;
};

const loadAll = async () => {
  if (!query.wardId) return;
  loading.value = true;
  try {
    await Promise.all([loadRows(), loadGroups()]);
  } catch (e) {
    console.error('[医护包床] 加载失败', e);
    ElMessage.error(e?.message || '加载失败');
  } finally {
    loading.value = false;
  }
};

const onWardChange = () => {
  groupPage.pageNum = 1;
  loadAll();
};

const onWardPick = (val) => {
  query.wardId = val?.wardId || null;
  wardPick.value = {wardId: query.wardId, deptId: val?.deptId ?? null};
  onWardChange();
};

const onGroupSizeChange = () => {
  groupPage.pageNum = 1;
  loadGroups();
};

const openGroupCreate = () => {
  editingGroupId.value = null;
  groupEditVisible.value = true;
};

const openGroupEdit = (row) => {
  editingGroupId.value = row.id;
  groupEditVisible.value = true;
};

const onDeleteGroup = async (row) => {
  try {
    await ElMessageBox.confirm(
        `删除医疗组「${row.groupName}」会同时解除它的 ${row.bedCount || 0} 张包干床位，已入院的患者归属不受影响。`,
        '确认删除', {type: 'warning'});
  } catch {
    return;
  }
  try {
    await deleteMedGroup(row.id);
    ElMessage.success('已删除');
    loadAll();
  } catch (e) {
    ElMessage.error(e?.message || '删除失败');
  }
};

const openNurse = (row) => {
  nurseRow.value = row;
  nurseVisible.value = true;
};

const onClearNurse = async (row) => {
  try {
    await ElMessageBox.confirm(`解除 ${row.bedNo} 床的责任护士「${row.nurseName}」？`, '确认解除', {type: 'warning'});
  } catch {
    return;
  }
  try {
    await deleteNurseBed({wardId: query.wardId, bedId: row.bedId, shift: 0});
    ElMessage.success('已解除');
    loadRows();
  } catch (e) {
    ElMessage.error(e?.message || '解除失败');
  }
};

onMounted(async () => {
  await loadWards();
  await loadAll();
});
</script>