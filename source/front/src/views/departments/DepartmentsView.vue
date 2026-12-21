<template>
  <div class="flex h-[calc(100vh-120px)] gap-3">
    <!-- 左侧：组织架构树（机构 → 管理片区 → 科室 → 病区/单元） -->
    <div class="flex w-[340px] shrink-0 flex-col rounded-lg border border-gray-200 bg-white">
      <div class="flex items-center justify-between border-b border-gray-100 py-2 pl-3 pr-2">
        <span class="text-sm font-medium text-slate-700">组织架构</span>
        <div class="flex items-center">
          <el-button v-perm="'org:dept:add'" :icon="Plus" link size="small" type="primary" @click="handleAddRoot">
            新增
          </el-button>
          <el-dropdown trigger="click" @command="handleCommand">
            <el-button :icon="ArrowDown" link size="small"/>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="expand">展开全部</el-dropdown-item>
                <el-dropdown-item command="collapse">收缩全部</el-dropdown-item>
                <el-dropdown-item command="refresh" divided>刷新</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>

      <div class="flex flex-col gap-2 px-3 py-2">
        <el-input
            v-model="keyword"
            clearable
            placeholder="科室名称 / 编码"
            size="small"
            @clear="handleFilter"
            @input="handleFilter"
        >
          <template #prefix>
            <el-icon>
              <Search/>
            </el-icon>
          </template>
        </el-input>
        <div class="flex gap-2">
          <el-select v-model="nodeTypeFilter" :fit-input-width="false" class="flex-1" clearable placeholder="节点类型"
                     size="small">
            <el-option v-for="n in DEPT_NODE_TYPE_OPTIONS" :key="n.value" :label="n.label" :value="n.value"/>
          </el-select>
          <el-select v-model="deptTypeFilter" :fit-input-width="false" class="flex-1" clearable placeholder="科室类型"
                     size="small">
            <el-option v-for="d in deptTypeOptions" :key="d.dictValue" :label="d.dictLabel"
                       :value="String(d.dictValue)"/>
          </el-select>
        </div>
      </div>

      <div v-loading="treeLoading" class="min-h-0 flex-1 overflow-auto px-2 pb-2">
        <el-tree
            ref="treeRef"
            :data="visibleTree"
            :default-expanded-keys="defaultExpandedKeys"
            :expand-on-click-node="false"
            :filter-node-method="filterNode"
            :indent="12"
            :props="{ label: 'deptName', children: 'children' }"
            highlight-current
            node-key="id"
            @node-click="handleNodeClick"
            @node-collapse="handleCollapse"
            @node-expand="handleExpand"
        >
          <template #default="{ data }">
            <div class="flex min-w-0 flex-1 items-center gap-1 pr-1 group">
              <span class="truncate text-sm" :class="data.status === 0 ? 'text-slate-400' : 'text-slate-700'">
                {{ data.deptName }}
              </span>
              <el-tag v-if="data.nodeType === '1'" effect="plain" size="small" type="warning">片区</el-tag>
              <span v-if="data.status === 0" class="shrink-0 text-xs text-slate-400">停用</span>
              <span class="ml-auto hidden shrink-0 items-center group-hover:flex">
                <el-button
                    v-perm="'org:dept:add'"
                    :icon="Plus"
                    link
                    size="small"
                    title="新增下级科室"
                    type="primary"
                    @click.stop="handleAddChild(data)"
                />
                <el-button
                    v-if="canDelete(data)"
                    v-perm="'org:dept:delete'"
                    :icon="Delete"
                    link
                    size="small"
                    title="删除"
                    type="danger"
                    @click.stop="handleDelete(data)"
                />
              </span>
            </div>
          </template>
        </el-tree>
        <el-empty v-if="!treeLoading && !visibleTree.length" :image-size="56"
                  :description="hasFilter ? '无匹配科室' : '暂无科室'"/>
      </div>
    </div>

    <!-- 右侧：选中节点的详情/维护表单（新增与修改同一份表单，保存即落库） -->
    <div class="flex min-w-0 flex-1 flex-col rounded-lg border border-gray-200 bg-white">
      <DepartmentsEdit
          v-if="formVisible"
          :dept-id="selectedId"
          :dept-tree="deptTree"
          :dept-type-options="deptTypeOptions"
          :parent-id="newParentId"
          @dirty-change="dirty = $event"
          @saved="handleSaved"
      />
      <el-empty v-else class="mt-24" :image-size="80" description="从左侧选择科室查看或维护"/>
    </div>
  </div>
</template>

<script setup>
import {computed, nextTick, onMounted, ref, watch} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {ArrowDown, Delete, Plus, Search} from '@element-plus/icons-vue';
import {deleteDepartment, getDepartmentTree, getDictDataMapList} from '@/api/system';
import {DEPT_NODE_TYPE_OPTIONS} from '@/lib/deptNodeType';
import DepartmentsEdit from './DepartmentsEdit.vue';

const treeRef = ref(null);
const treeLoading = ref(false);
const deptTree = ref([]);
// 展开状态单独记账：树刷新后按这份集合复位，否则「刷新一次就全收起来」
const expandedKeys = ref(new Set());
const keyword = ref('');
const nodeTypeFilter = ref(null);
const deptTypeFilter = ref(null);

const selectedId = ref(null);
// 新增时的上级科室（'0' = 顶级）；与 selectedId 互斥，两者都空才是「未选择」
const newParentId = ref(null);
const dirty = ref(false);
const formVisible = computed(() => !!selectedId.value || newParentId.value !== null);

// 科室类型的唯一口径是字典 his_dept_type（禁止在本页硬编码，见 views/departments 历史坑）
const deptTypeOptions = ref([]);

/** 排序号是维护项，后端 tree() 未排序，这里按 sortOrder 逐层排（同序号按 id 稳定） */
const sortTree = (nodes) => (nodes || [])
    .slice()
    .sort((a, b) => (a.sortOrder ?? 0) - (b.sortOrder ?? 0) || String(a.id).localeCompare(String(b.id)))
    .map(n => ({...n, children: sortTree(n.children)}));

/** 是否有任一筛选在生效（决定空态文案） */
const hasFilter = computed(() => !!(keyword.value || nodeTypeFilter.value || deptTypeFilter.value));

/** 节点类型 / 科室类型筛选：命中节点 + 其祖先链保留，其余剪掉（祖先只作分组展示） */
const visibleTree = computed(() => {
  const nodeType = nodeTypeFilter.value;
  const deptType = deptTypeFilter.value;
  if (!nodeType && !deptType)
    return deptTree.value;
  const matchNode = n => !nodeType || String(n.nodeType ?? '') === nodeType;
  // dept_type 是逗号分隔的多值列，命中任一即算
  const matchDept = n => !deptType
      || String(n.deptType || '').split(',').map(t => t.trim()).includes(deptType);
  const prune = (nodes) => (nodes || [])
      .map((n) => {
        const children = prune(n.children);
        if ((matchNode(n) && matchDept(n)) || children.length)
          return {...n, children};
        return null;
      })
      .filter(Boolean);
  return prune(deptTree.value);
});
const defaultExpandedKeys = computed(() => (deptTree.value || []).map(n => String(n.id)));

const collectKeys = (nodes) => {
  const keys = [];
  (nodes || []).forEach((n) => {
    keys.push(String(n.id));
    if (n.children?.length)
      keys.push(...collectKeys(n.children));
  });
  return keys;
};

/** 树刷新后把每个节点的展开态对齐到 expandedKeys（el-tree 的 default-expanded-keys 只在首次生效） */
const applyExpanded = async () => {
  await nextTick();
  const tree = treeRef.value;
  if (!tree)
    return;
  collectKeys(deptTree.value).forEach((key) => {
    const node = tree.getNode(key);
    if (node)
      node.expanded = expandedKeys.value.has(key);
  });
};

const loadTree = async () => {
  treeLoading.value = true;
  try {
    const res = await getDepartmentTree();
    if (res.code === 200) {
      deptTree.value = sortTree(res.data || []);
      // 首次进来把一级节点展开；已记录过展开态的沿用记录
      if (!expandedKeys.value.size)
        deptTree.value.forEach(n => expandedKeys.value.add(String(n.id)));
      await applyExpanded();
    }
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
  } finally {
    treeLoading.value = false;
  }
};

const loadDeptTypeDict = async () => {
  try {
    const res = await getDictDataMapList('his_dept_type');
    deptTypeOptions.value = res.data?.['his_dept_type'] || [];
  } catch (error) {
    console.error('加载科室类型字典失败:', error);
  }
};

onMounted(() => {
  loadTree();
  loadDeptTypeDict();
});

const handleFilter = () => {
  treeRef.value?.filter(keyword.value);
};
// 两类筛选变了都要重新应用展开态（数据被剪枝后节点是新建的）
watch([nodeTypeFilter, deptTypeFilter], () => applyExpanded());

const filterNode = (value, data) => {
  if (!value)
    return true;
  return (data.deptName || '').includes(value) || (data.deptCode || '').includes(value);
};

const handleExpand = (data) => expandedKeys.value.add(String(data.id));
const handleCollapse = (data) => expandedKeys.value.delete(String(data.id));

/** 切节点/新增前拦一道未保存修改，避免把编辑内容静默弄丢 */
const confirmLeave = async () => {
  if (!dirty.value)
    return true;
  try {
    await ElMessageBox.confirm('当前科室有未保存的修改，离开后将丢失，是否继续？', '未保存提示', {
      type: 'warning',
      confirmButtonText: '放弃修改',
      cancelButtonText: '继续编辑',
    });
    return true;
  } catch (error) {
    return false;
  }
};

const handleNodeClick = async (data) => {
  if (String(data.id) === String(selectedId.value) && newParentId.value === null)
    return;
  if (!await confirmLeave())
    return;
  newParentId.value = null;
  selectedId.value = String(data.id);
  dirty.value = false;
};

const handleAddRoot = async () => {
  if (!await confirmLeave())
    return;
  selectedId.value = null;
  newParentId.value = '0';
  dirty.value = false;
  await nextTick();
  treeRef.value?.setCurrentKey(null);
};

const handleAddChild = async (data) => {
  if (!await confirmLeave())
    return;
  selectedId.value = null;
  newParentId.value = String(data.id);
  dirty.value = false;
  await nextTick();
  treeRef.value?.setCurrentKey(null);
  expandedKeys.value.add(String(data.id));
  await applyExpanded();
};

/** 顶级部门（编码 1001）与有下级的节点不许删，与后端 delete 的拦截口径一致 */
const canDelete = (data) => !data.children?.length && data.deptCode !== '1001';

const handleDelete = async (data) => {
  if (!canDelete(data)) {
    ElMessage.warning(data.deptCode === '1001' ? '顶级科室不允许删除' : '该科室下有子科室，不能删除');
    return;
  }
  try {
    await ElMessageBox.confirm(`确定要删除科室「${data.deptName}」吗？`, '删除确认', {type: 'warning'});
  } catch (error) {
    return;
  }
  try {
    const res = await deleteDepartment(data.id);
    if (res.code === 200) {
      ElMessage.success('删除成功');
      if (String(data.id) === String(selectedId.value)) {
        selectedId.value = null;
        newParentId.value = null;
        dirty.value = false;
      }
      await loadTree();
    }
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
  }
};

/**
 * 新增成功后定位到新节点：dept/departmentUpsert 只回消息不回主键，
 * 所以按「同一上级下同名、id 最大」认领（雪花 id 单调递增，最大即最新）。
 */
const findNewNodeId = (nodes, parentId, deptName) => {
  let hit = null;
  const walk = (list) => (list || []).forEach((n) => {
    if (String(n.parentId ?? '0') === String(parentId) && n.deptName === deptName) {
      if (!hit || BigInt(n.id) > BigInt(hit))
        hit = n.id;
    }
    walk(n.children);
  });
  walk(nodes);
  return hit;
};

const handleSaved = async ({id, isNew, parentId, deptName}) => {
  dirty.value = false;
  await loadTree();
  let target = id;
  if (isNew)
    target = findNewNodeId(deptTree.value, parentId, deptName);
  // 新节点认领失败时退回父节点，至少让操作者看到新行的落点
  const fallbackParent = parentId == null || String(parentId) === '0' ? null : String(parentId);
  selectedId.value = target ? String(target) : fallbackParent;
  newParentId.value = null;
  await nextTick();
  treeRef.value?.setCurrentKey(selectedId.value);
};

const handleCommand = async (command) => {
  if (command === 'expand') {
    expandedKeys.value = new Set(collectKeys(deptTree.value));
    await applyExpanded();
    return;
  }
  if (command === 'collapse') {
    expandedKeys.value = new Set();
    await applyExpanded();
    return;
  }
  if (command === 'refresh') {
    if (!await confirmLeave())
      return;
    selectedId.value = null;
    newParentId.value = null;
    dirty.value = false;
    keyword.value = '';
    await loadTree();
  }
};
</script>

<style scoped>
:deep(.el-tree) {
  --el-tree-node-content-height: 28px;
}

:deep(.el-tree-node__content) {
  border-radius: 4px;
}

:deep(.el-tree-node__content:hover) {
  background-color: #f5f7fa;
}

:deep(.el-tree-node.is-current > .el-tree-node__content) {
  background-color: #ecf5ff;
}
</style>
