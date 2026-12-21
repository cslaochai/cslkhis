<template>
  <!-- 诊室维护弹窗：全量诊室档案（含所属科室列），从科室管理页进来时新增默认归属当前科室 -->
  <el-dialog v-model="visible" append-to-body :title="`诊室维护${deptName ? ' · ' + deptName : ''}`" top="5vh" width="1120px">
    <div class="mb-3 flex flex-wrap items-center justify-between gap-3">
      <div class="flex flex-wrap items-center gap-2">
        <el-input v-model="query.name" clearable placeholder="诊室名称" style="width: 170px" @keyup.enter="handleSearch"/>
        <div class="flex items-center gap-1">
          <span class="whitespace-nowrap text-xs text-slate-500">所属科室</span>
          <DeptTreeSelect v-model="query.deptId" mode="ORG" placeholder="全部" scope="ALL" width="220px"
                          @change="handleSearch"/>
        </div>
        <el-select v-model="query.status" clearable placeholder="状态" style="width: 110px" @change="handleSearch">
          <el-option :value="1" label="启用"/>
          <el-option :value="0" label="停用"/>
        </el-select>
        <el-button @click="handleSearch">搜索</el-button>
        <el-button link @click="handleReset">重置</el-button>
      </div>
      <el-button v-perm="'org:clinicRoom:add'" type="primary" @click="handleAdd">新增诊室</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" max-height="56vh" size="small" stripe @selection-change="onSelectionChange">
      <el-table-column :selectable="canSelect" type="selection" width="42"/>
      <el-table-column label="所属科室" min-width="170">
        <template #default="{ row }">
          <el-tag v-if="deptNameOf(row.deptId)" effect="plain" size="small" type="info">
            {{ deptNameOf(row.deptId) }}
          </el-tag>
          <el-tag v-else effect="plain" size="small" type="danger">未绑定科室</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="诊室编号" prop="code" width="140"/>
      <el-table-column label="诊室名称" min-width="160" prop="name"/>
      <el-table-column label="地理位置" min-width="170" prop="location"/>
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="plain" size="small">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="140" prop="remark"/>
      <el-table-column fixed="right" label="操作" width="110">
        <template #default="{ row }">
          <el-button v-perm="'org:clinicRoom:add'" link size="small" type="primary" @click="handleEdit(row)">编辑</el-button>
          <el-button v-perm="'org:clinicRoom:delete'" link size="small" type="danger" @click="handleDelete(row)">
            删除
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="mt-3 flex justify-end">
      <el-pagination
          v-model:current-page="pagination.pageNum"
          v-model:page-size="pagination.pageSize"
          :page-sizes="PAGE_SIZES"
          :total="pagination.total"
          background
          layout="total, sizes, prev, pager, next"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
      />
    </div>

    <ClinicRoomEdit v-model="editVisible" :default-dept-id="deptId" :row="editRow" @saved="handleSaved"/>

    <template #footer>
      <div class="flex items-center justify-end">
        <div class="flex items-center gap-2">
          <!-- 只有勾到未绑定诊室才可点：这一步是把诊室挂到当前科室，不是编辑诊室本身 -->
          <el-button v-perm="'org:clinicRoom:add'" :disabled="!selectedRows.length" type="primary"
                     @click="bindSelected">
            建立关联{{ selectedRows.length ? `（${selectedRows.length}）` : '' }}
          </el-button>
          <el-button @click="visible = false">关闭</el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 诊室维护弹窗（原「诊室管理」页整体搬进弹窗，菜单 802 已删）。
 * 入口：科室管理 → 诊室页签 → 维护诊室。
 *
 * 列表是**全量诊室档案**，不是当前科室那一份：所属科室单独成列，未挂科室的标红，
 * 这样「这个诊室到底绑没绑科室、绑在哪」一眼可见（科室页只看得到自己名下那几间，
 * 想核对就必须能横向看）。新增默认归属当前科室，但仍可改（历史脏数据要能顺手纠正）。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {deleteClinicRoom, getClinicRoomList, updateClinicRoom} from '@/api/system';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {flattenDeptTree, loadDeptTreeOptions} from '@/lib/deptOptions';
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue';
import ClinicRoomEdit from '@/views/system/clinicRoom/ClinicRoomEdit.vue';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 当前科室：新增诊室的默认归属，也是「只看本科室」的筛选值
  deptId: {type: [String, Number], default: null},
  deptName: {type: String, default: ''},
});
const emit = defineEmits(['update:modelValue', 'changed']);

const visible = computed({
  get: () => props.modelValue,
  set: v => emit('update:modelValue', v),
});

const loading = ref(false);
const rows = ref([]);
const query = reactive({name: '', deptId: null, status: null});
const pagination = reactive({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});

const editVisible = ref(false);
const editRow = ref(null);

/** 科室主键 → 名称：出参只有 deptId，名称在列表里按科室字典回填（101 个科室，一次取全） */
const deptMap = ref(new Map());
const loadDeptMap = async () => {
  try {
    const tree = await loadDeptTreeOptions({scope: 'ALL', mode: 'ORG'});
    const map = new Map();
    for (const d of flattenDeptTree(tree))
      map.set(String(d.id), d.deptName);
    deptMap.value = map;
  } catch (error) {
    console.error('加载科室字典失败:', error);
  }
};
const deptNameOf = (id) => (id == null ? '' : (deptMap.value.get(String(id)) || ''));

/** 未绑定科室 = dept_id 为空 / 0（列默认值） / 指向的科室已不存在 */
const isUnbound = row => !row.deptId || String(row.deptId) === '0' || !deptMap.value.has(String(row.deptId));
/** 只有没挂科室的诊室能勾选：已归属某科室的，改归属属于科室之间的调拨，不在这一屏顺手改 */
const canSelect = row => isUnbound(row);

const selectedRows = ref([]);
const onSelectionChange = (list) => {
  selectedRows.value = list;
};

/** 勾一批未绑定诊室，一次性建立与当前科室的关联（逐条 upsert，走同一份权限码） */
const bindSelected = async () => {
  if (!props.deptId || !selectedRows.value.length)
    return;
  const targets = [...selectedRows.value];
  let ok = 0;
  for (const row of targets) {
    try {
      const res = await updateClinicRoom({
        id: row.id,
        name: row.name,
        code: row.code,
        location: row.location,
        remark: row.remark,
        status: row.status,
        deptId: String(props.deptId),
      });
      if (res.code === 200)
        ok += 1;
    } catch (error) {
      console.error('归入科室失败:', row.id, error);
    }
  }
  ElMessage.success(`已建立关联 ${ok} 间`);
  selectedRows.value = [];
  await loadData();
  emit('changed');
};

const loadData = async () => {
  loading.value = true;
  try {
    const res = await getClinicRoomList({
      name: query.name || undefined,
      deptId: query.deptId || undefined,
      status: query.status,
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
    });
    if (res.code === 200) {
      rows.value = res.data?.records || [];
      pagination.total = res.data?.total || 0;
    }
  } catch (error) {
    console.error('加载诊室列表失败:', error);
  } finally {
    loading.value = false;
  }
};

watch(visible, async (open) => {
  if (!open)
    return;
  // 打开即全量：先看全院诊室挂在哪，再决定要不要筛
  query.name = '';
  query.deptId = null;
  query.status = null;
  pagination.pageNum = 1;
  pagination.pageSize = DEFAULT_PAGE_SIZE;
  if (!deptMap.value.size)
    await loadDeptMap();
  loadData();
});

const handleSearch = () => {
  pagination.pageNum = 1;
  loadData();
};

const handleReset = () => {
  query.name = '';
  query.deptId = null;
  query.status = null;
  handleSearch();
};

const handleSizeChange = (v) => {
  pagination.pageSize = v;
  pagination.pageNum = 1;
  loadData();
};

const handleCurrentChange = (v) => {
  pagination.pageNum = v;
  loadData();
};

const handleAdd = () => {
  editRow.value = null;
  editVisible.value = true;
};

const handleEdit = (row) => {
  editRow.value = row;
  editVisible.value = true;
};

/** 增改成功后：本弹窗重取，并通知科室页刷新诊室页签的列表与间数 */
const handleSaved = async () => {
  await loadData();
  emit('changed');
};

const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm(`确定要删除诊室「${row.name}」吗？`, '删除确认', {type: 'warning'});
  } catch (error) {
    return;
  }
  try {
    const res = await deleteClinicRoom(row.id);
    if (res.code === 200) {
      ElMessage.success('删除成功');
      // 删掉当前页最后一行时回退一页，避免停在空页
      if (rows.value.length === 1 && pagination.pageNum > 1)
        pagination.pageNum -= 1;
      await loadData();
      emit('changed');
    }
  } catch (error) {
    console.error('删除诊室失败:', error);
  }
};
</script>
