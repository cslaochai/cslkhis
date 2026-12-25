<template>
  <!-- 手术间主数据（原挂在「手术排期」里的弹框，2026-12-15 独立成菜单，落在手术管理下） -->
  <div>
    <el-card class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="searchForm" inline>
          <el-form-item label="编码 / 名称">
            <el-input
                v-model="searchForm.keyword"
                clearable
                placeholder="如 OR03 / 3号手术间"
                style="width: 220px;"
                @keyup.enter="handleSearch"
            />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="searchForm.status" clearable placeholder="全部" style="width: 120px;">
              <el-option :value="1" label="启用"/>
              <el-option :value="0" label="停用"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" type="primary" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="flex shrink-0 items-start gap-3">
          <el-button v-perm="'ipd:surgery:roomMaintain'" :icon="Plus" type="primary" @click="openEdit(null)">新增手术间</el-button>
        </div>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="pagedRows" stripe data-fill-table :height="tableMaxHeight">
        <el-table-column label="编码" prop="roomCode" width="110"/>
        <el-table-column label="名称" min-width="150" prop="roomName"/>
        <el-table-column label="位置" min-width="200" prop="location">
          <template #default="{ row }">{{ text(row.location) }}</template>
        </el-table-column>
        <el-table-column align="center" label="排序" prop="sortOrder" width="80"/>
        <el-table-column align="center" label="状态" width="90">
          <template #default="{ row }">
            <span class="text-[12px]" :class="row.status === 1 ? 'text-emerald-700' : 'text-slate-400'">
              {{ row.status === 1 ? '启用' : '停用' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="230">
          <template #default="{ row }">
            <OpCell :actions="opActions(row)"/>
          </template>
        </el-table-column>
        <template #empty>
          <div class="py-6 text-[12px] text-slate-400">暂无手术间</div>
        </template>
      </el-table>
      <div class="list-footer mt-3 flex items-center justify-end">
        <el-pagination
            v-model:current-page="pagination.pageNum"
            v-model:page-size="pagination.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="filteredRows.length"
            layout="total, sizes, prev, pager, next"
        />
      </div>
    </el-card>

    <OperationRoomEdit v-model="editVisible" :row="editRow" @saved="loadData"/>
    <OperationRoomEquipment
        v-model="equipmentVisible"
        :editable="canEdit"
        :room-id="equipmentRoom.id"
        :room-name="equipmentRoom.roomName"
    />
  </div>
</template>

<script setup>
/**
 * 手术间主数据。
 *
 * 只做一件事：维护排台总表的「台」——排台总表的列取自这里启用中的手术间，
 * 列序取 sort_order；停用即不再出列（历史手术单用的是名称快照，不受影响）。
 * 装备清单按手术间维护，和主数据是两件事，走独立弹框。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Plus, Refresh, Search, Delete, CircleClose, CircleCheck, Edit, Document} from '@element-plus/icons-vue'
import {deleteOperationRoom, getOperationRoomAll, saveOperationRoom} from '@/api/inpatientOperation';
import {hasPerm} from '@/lib/perm';
import {PAGE_SIZES} from '@/lib/pagination';
import OperationRoomEdit from './OperationRoomEdit.vue';
import OperationRoomEquipment from './OperationRoomEquipment.vue';
import OpCell from '@/components/his/OpCell.vue';

import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const text = (v) => (v === null || v === undefined || v === '' ? '' : String(v));

// 装备清单独立一枚码：归口手术室（护士）与设备科（设备与供应室管理员）维护，
// 系统管理员只做系统配置、医师只管开申请，都不持这枚码。
const canEdit = computed(() => hasPerm('ipd:surgery:roomEquipment'));

const searchForm = reactive({keyword: '', status: ''});
const applied = reactive({keyword: '', status: ''});
const handleSearch = () => {
  applied.keyword = searchForm.keyword.trim();
  applied.status = searchForm.status;
  pagination.pageNum = 1;
};
const handleReset = () => {
  searchForm.keyword = '';
  searchForm.status = '';
  handleSearch();
};

const rows = ref([]);
const loading = ref(false);
const pagination = reactive({pageNum: 1, pageSize: PAGE_SIZES[0]});

const filteredRows = computed(() => {
  const kw = applied.keyword.toLowerCase();
  return rows.value.filter((r) => {
    if (applied.status !== '' && applied.status !== null && r.status !== applied.status)
      return false;
    if (!kw)
      return true;
    return `${r.roomCode || ''}${r.roomName || ''}${r.location || ''}`.toLowerCase().includes(kw);
  });
});
const pagedRows = computed(() => {
  const start = (pagination.pageNum - 1) * pagination.pageSize;
  return filteredRows.value.slice(start, start + pagination.pageSize);
});

const loadData = async () => {
  loading.value = true;
  try {
    const res = await getOperationRoomAll();
    rows.value = (res.data || []);
  } catch (error) {
    console.error('加载手术间失败', error);
  } finally {
    loading.value = false;
  }
};

const editVisible = ref(false);
const editRow = ref(null);
const openEdit = (row) => {
  editRow.value = row;
  editVisible.value = true;
};

const toggleStatus = async (row) => {
  const nextStatus = row.status === 1 ? 0 : 1;
  try {
    await saveOperationRoom({
      id: row.id,
      roomCode: row.roomCode,
      roomName: row.roomName,
      location: row.location,
      sortOrder: row.sortOrder,
      status: nextStatus,
    });
    ElMessage.success(nextStatus === 1 ? '手术间已启用' : '手术间已停用');
    await loadData();
  } catch (error) {
    console.error('切换手术间状态失败', error);
  }
};

const removeRoom = async (row) => {
  try {
    await ElMessageBox.confirm(
        `确认删除手术间「${row.roomName}」（编码 ${row.roomCode}）？`,
        '删除手术间',
        {confirmButtonText: '确认删除', cancelButtonText: '改为停用', type: 'warning'}
    );
  } catch {
    return;
  }
  try {
    await deleteOperationRoom(row.id);
    ElMessage.success('手术间已删除');
    await loadData();
  } catch (error) {
    console.error('删除手术间失败', error);
  }
};

const equipmentVisible = ref(false);
const equipmentRoom = reactive({id: '', roomName: ''});
const openEquipment = (row) => {
  equipmentRoom.id = row.id;
  equipmentRoom.roomName = row.roomName;
  equipmentVisible.value = true;
};

onMounted(loadData);

// 操作列动作：按行给（同一页面不同状态/角色可用的动作数不同），内联/更多由 OpCell 按 3 个收口
const opActions = (row) => [
  {label: '装备清单', icon: Document, type: 'primary', show: hasPerm('ipd:surgery:roomEquipment'), on: () => openEquipment(row)},
  {label: '编辑', icon: Edit, type: 'primary', show: hasPerm('ipd:surgery:roomMaintain'), on: () => openEdit(row)},
  {label: row.status === 1 ? '停用' : '启用', icon: row.status === 1 ? CircleClose : CircleCheck, type: row.status === 1 ? 'warning' : 'success', show: hasPerm('ipd:surgery:roomMaintain'), on: () => toggleStatus(row)},
  {label: '删除', icon: Delete, show: hasPerm('ipd:surgery:roomMaintain'), on: () => removeRoom(row)},
];
</script>