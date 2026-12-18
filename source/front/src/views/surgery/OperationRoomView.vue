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
          <el-button v-perm="'ipd:surgery:add'" :icon="Plus" type="primary" @click="openEdit(null)">新增手术间</el-button>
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
            <el-button :icon="Document" link type="primary" @click="openEquipment(row)">装备清单</el-button>
            <el-button :icon="Edit" v-perm="'ipd:surgery:add'" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button :icon="row.status === 1 ? CircleClose : CircleCheck"
                v-perm="'ipd:surgery:add'"
                :type="row.status === 1 ? 'warning' : 'success'"
                link
                @click="toggleStatus(row)"
            >
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-dropdown v-if="hasPerm('ipd:surgery:delete')" trigger="click">
              <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                <el-dropdown-item v-if="hasPerm('ipd:surgery:delete')"
                    :icon="Delete"
                    @click="removeRoom(row)"
                    divided
                ><span style="color: var(--el-color-danger)">删除</span></el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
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
import {Plus, Refresh, Search, Delete, CircleClose, CircleCheck, Edit, Document, MoreFilled, ArrowDown} from '@element-plus/icons-vue'
import {deleteOperationRoom, getOperationRoomAll, saveOperationRoom} from '@/api/inpatientOperation';
import {hasPerm} from '@/lib/perm';
import {PAGE_SIZES} from '@/lib/pagination';
import OperationRoomEdit from './OperationRoomEdit.vue';
import OperationRoomEquipment from './OperationRoomEquipment.vue';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const text = (v) => (v === null || v === undefined || v === '' ? '' : String(v));

// 装备清单弹框的读写态跟「维护手术间」同一枚码，避免只读角色点进可编辑表单
const canEdit = computed(() => hasPerm('ipd:surgery:add'));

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
        `手术间「${row.roomName}」将被删除（编码 ${row.roomCode} 可重建）。历史手术单用的是名称快照，不受影响；只是暂时不用请改「停用」。`,
        '删除手术间',
        {confirmButtonText: '确认删除', cancelButtonText: '改用停用', type: 'warning'}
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
</script>