<template>
  <div class="flex h-full min-h-0 flex-col">
    <!-- 头部：层级路径 + 名称/编码/状态，右侧落保存 -->
    <div class="flex items-start justify-between gap-3 border-b border-gray-100 px-4 py-3">
      <div class="min-w-0">
        <div class="truncate text-xs text-slate-400">{{ pathText }}</div>
        <div class="mt-0.5 flex items-center gap-2">
          <span class="truncate text-sm font-medium text-slate-800">{{ isNew ? '新增科室' : form.deptName }}</span>
          <el-tag v-if="form.deptCode" effect="plain" size="small">{{ form.deptCode }}</el-tag>
          <el-tag v-if="!isNew" :type="form.status === 1 ? 'success' : 'info'" size="small">
            {{ form.status === 1 ? '正常' : '停用' }}
          </el-tag>
        </div>
      </div>
      <div class="flex shrink-0 items-center gap-2">
        <el-button v-if="dirty" @click="handleRevert">撤销</el-button>
        <el-button v-perm="'org:dept:add'" :disabled="!dirty" :loading="saving" type="primary" @click="handleSubmit">
          保存
        </el-button>
      </div>
    </div>

    <!-- 页签沿用「系统管理 → 日志审计」那套 el-tabs 默认 line 型（选中蓝字 + 2px 下划线），全站同一种页签面孔 -->
    <div v-loading="loading" class="flex min-h-0 flex-1 flex-col">
      <el-tabs v-model="activeTab" class="dept-tabs" :class="{ 'no-header': !hasRoomTab }">
        <el-tab-pane label="基本信息" name="base">
          <el-form v-if="ready" ref="formRef" class="dept-pane" :model="form" :rules="rules" label-width="96px">
        <div class="grid grid-cols-2 gap-x-6">
          <el-form-item label="上级科室">
            <el-tree-select
                v-model="form.parentId"
                :data="parentTree"
                :disabled="form.deptCode === '1001'"
                :props="{ label: 'deptName', value: 'id', children: 'children' }"
                :render-after-expand="false"
                check-strictly
                class="w-full"
                clearable
                node-key="id"
                placeholder="不选则为顶级科室"
            />
          </el-form-item>

          <el-form-item label="科室名称" prop="deptName">
            <el-input v-model="form.deptName" placeholder="如：心血管内科" @change="form.deptName = (form.deptName || '').trim()"/>
          </el-form-item>

          <el-form-item label="科室编码">
            <el-input :model-value="form.deptCode" disabled placeholder="保存后按上级编码自动生成"/>
          </el-form-item>

          <el-form-item label="节点类型" prop="nodeType">
            <el-select v-model="form.nodeType" :fit-input-width="false" class="w-full" placeholder="请选择节点类型"
                       @change="handleNodeTypeChange">
              <el-option v-for="n in DEPT_NODE_TYPE_OPTIONS" :key="n.value" :label="n.label" :value="n.value"/>
            </el-select>
          </el-form-item>

          <!-- 服务范围与节点类型正交：片区/机构/行政后勤没有门诊/住院/急诊之分 -->
          <el-form-item label="科室类型" prop="deptType">
            <el-select
                v-model="form.deptType"
                :disabled="!serviceScopeEnabled"
                :fit-input-width="false"
                :placeholder="serviceScopeEnabled ? '可多选' : '该节点类型不设服务范围'"
                class="w-full"
                multiple
            >
              <el-option v-for="d in deptTypeOptions" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
          </el-form-item>

          <el-form-item label="状态">
            <el-radio-group v-model="form.status">
              <el-radio :value="1">正常</el-radio>
              <el-radio :value="0">停用</el-radio>
            </el-radio-group>
          </el-form-item>

          <el-form-item label="排序号">
            <el-input-number v-model="form.sortOrder" :min="0" class="w-full" controls-position="right"/>
          </el-form-item>

          <el-form-item label="位置">
            <el-input v-model="form.location" placeholder="如：门诊楼A座3层"/>
          </el-form-item>

          <el-form-item label="联系电话">
            <el-input v-model="form.contactPhone" placeholder="如：0731-8888xxxx"/>
          </el-form-item>

          <el-form-item label="科室负责人">
            <EmployeeSelect v-model="form.deptLeaderId"
                            :selected-label="personnelNames[String(form.deptLeaderId)]" placeholder="输入姓名搜索"/>
          </el-form-item>

          <!-- 门诊/排班审核只认本科室（BizClinicSourceServiceImpl / StaffScheduleServiceImpl 严格等值匹配，
               不向上继承）：片区/机构/行政后勤上配了等于死数据，存量片区也确实全为空 -->
          <el-form-item label="门诊审核人">
            <EmployeeSelect v-if="serviceScopeEnabled" v-model="form.outpatientAuditorId"
                            :selected-label="personnelNames[String(form.outpatientAuditorId)]"
                            placeholder="未指定则停诊无人可审"/>
            <p v-else class="my-0 text-xs leading-5 text-slate-400">
              按科室生效，片区/机构不设
            </p>
          </el-form-item>

          <el-form-item label="排班审核人">
            <EmployeeSelect v-if="serviceScopeEnabled" v-model="form.scheduleAuditorId"
                            :selected-label="personnelNames[String(form.scheduleAuditorId)]"
                            placeholder="未指定则排班提交无人可审"/>
            <p v-else class="my-0 text-xs leading-5 text-slate-400">
              按科室生效，片区/机构不设
            </p>
          </el-form-item>

          <!-- 护理排班三级链的审核权在片区（大科）节点，末级科室不再单独指定 -->
          <el-form-item label="护理审核人">
            <EmployeeSelect v-if="isNursingAreaNode" v-model="form.nursingAuditorId"
                            :selected-label="personnelNames[String(form.nursingAuditorId)]" placeholder="输入姓名搜索"/>
            <p v-else class="my-0 text-xs leading-5 text-slate-400">
              末级科室不单独配置，由所属片区统一指定
            </p>
          </el-form-item>
        </div>

        <el-form-item label="科室简介">
          <el-input v-model="form.deptDesc" :rows="3" placeholder="科室简介" type="textarea"/>
        </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- 诊室是科室自己的物理房间，就挂在科室下面看；维护动作在弹窗内完成，不再跳去另一个页面 -->
        <el-tab-pane label="诊室" name="rooms">
          <div v-if="ready" class="dept-pane gap-2">
            <div class="flex shrink-0 items-center justify-between">
              <span class="text-sm text-slate-500">共 {{ rooms.length }} 间</span>
              <!-- 看诊室是只读动作，进得来科室管理就能看；新增/建立关联/删除在弹窗内按按钮码收口 -->
              <el-button size="small" type="primary" @click="roomsDialog = true">
                维护诊室
              </el-button>
            </div>
            <el-table v-loading="roomsLoading" :data="rooms" class="min-h-0 flex-1" empty-text="该科室未建诊室"
                      height="100%" size="small">
              <el-table-column label="诊室名称" min-width="180" prop="name"/>
              <el-table-column label="地理位置" min-width="180" prop="location"/>
              <el-table-column label="诊室编号" min-width="160" prop="code"/>
              <el-table-column label="状态" width="80">
                <template #default="{ row }">
                  <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="plain" size="small">
                    {{ row.status === 1 ? '启用' : '停用' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="备注" min-width="160" prop="remark"/>
            </el-table>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 维护诊室：本科室的诊室列表与增删改都在这个弹窗里，不走路由 -->
    <DepartmentsRooms
        v-if="form.id"
        v-model="roomsDialog"
        :dept-id="form.id"
        :dept-name="form.deptName"
        @changed="loadRooms"
    />
  </div>
</template>

<script setup>
import {computed, nextTick, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {createDepartment, getClinicRoomList, getDepartmentDetail, updateDepartment} from '@/api/system';
import {deptTypeToArray} from '@/lib/deptType';
import {DEPT_NODE_TYPE_OPTIONS, hasServiceScope} from '@/lib/deptNodeType';
import EmployeeSelect from '@/components/his/EmployeeSelect.vue';
import DepartmentsRooms from './DepartmentsRooms.vue';

/**
 * 科室维护面板：右侧常驻表单，新增与修改同一份（deptId 为空即新增，parentId 定上级）。
 * 不再用弹框：树上的选中节点与表单是同一个对象，点节点即看，改动即存。
 */
const props = defineProps({
  // 要维护的科室；为空表示新增
  deptId: {type: [String, Number], default: null},
  // 新增时的上级科室 id，'0' = 顶级
  parentId: {type: [String, Number], default: null},
  deptTree: {type: Array, default: () => []},
  // 科室类型的唯一口径是字典 his_dept_type，由页面加载一次下传
  deptTypeOptions: {type: Array, default: () => []},
});
const emit = defineEmits(['saved', 'dirty-change']);

const formRef = ref(null);
const loading = ref(false);
const saving = ref(false);
const ready = ref(false);
// 载入时/保存后的内容指纹，用来判断「有没有真的改过」（保存钮无修改时置灰）
const snapshot = ref('');
// 最近一次从服务端载入的原值：撤销就是把它整条填回来，不重新请求
const loaded = ref(null);

const form = reactive({
  id: null,
  deptCode: '',
  deptName: '',
  // 0-医疗机构 1-管理片区 2-临床科室 3-医技科室 4-药剂科室 5-行政后勤 6-医疗辅助 7-其他
  nodeType: '2',
  deptType: [],
  parentId: '0',
  sortOrder: 0,
  location: '',
  contactPhone: '',
  deptLeaderId: null,
  outpatientAuditorId: null,
  nursingAuditorId: null,
  scheduleAuditorId: null,
  deptDesc: '',
  status: 1,
});

const isNew = computed(() => !form.id);

/** 固定字段顺序的指纹：判断脏数据只认业务字段，id/编码这类回填项不参与 */
const serialize = () => JSON.stringify([
  form.deptName,
  form.nodeType,
  form.deptType,
  form.parentId,
  form.sortOrder,
  form.location,
  form.contactPhone,
  form.deptLeaderId,
  form.outpatientAuditorId,
  form.nursingAuditorId,
  form.scheduleAuditorId,
  form.deptDesc,
  form.status,
].map(v => (v == null ? '' : String(v))));

const dirty = computed(() => ready.value && serialize() !== snapshot.value);
watch(dirty, v => emit('dirty-change', v));

const serviceScopeEnabled = computed(() => hasServiceScope(form.nodeType));

/** 页签：基本信息 / 诊室。诊室只存在于已保存的业务科室上（新增态、片区/机构没有房间可看） */
const activeTab = ref('base');
const hasRoomTab = computed(() => !!form.id && serviceScopeEnabled.value);
watch(hasRoomTab, (v) => {
  if (!v)
    activeTab.value = 'base';
});
const rules = computed(() => ({
  deptName: [{required: true, message: '请输入科室名称', trigger: 'blur'}],
  nodeType: [{required: true, message: '请选择节点类型', trigger: 'change'}],
  // 必填只在业务节点上要求：切换节点类型会清空数组，rules 跟着节点类型走
  deptType: serviceScopeEnabled.value
      ? [{required: true, message: '请选择科室类型', trigger: 'change'}]
      : [],
}));

const handleNodeTypeChange = () => {
  if (!serviceScopeEnabled.value)
    form.deptType = [];
};

/** 被别的科室当父节点的 id 集合（护理片区/大科），判定口径与后端「审核人只配在有下级的节点」一致 */
const areaDeptIds = computed(() => {
  const ids = new Set();
  const walk = (nodes) => (nodes || []).forEach((n) => {
    const kids = (n.children || []).filter(c => c && c.id !== undefined && c.id !== null);
    if (kids.length)
      ids.add(String(n.id));
    walk(kids);
  });
  walk(props.deptTree);
  return ids;
});
const isNursingAreaNode = computed(() => form.nodeType === '1'
    || (!!form.id && areaDeptIds.value.has(String(form.id))));

/** 上级候选：把自己与自己的子孙剪掉，避免选成环（成环后 buildDeptTree 会静默丢掉整棵子树） */
const parentTree = computed(() => {
  const selfId = form.id ? String(form.id) : null;
  const prune = (nodes) => (nodes || [])
      .filter(n => !selfId || String(n.id) !== selfId)
      .map(n => ({...n, children: prune(n.children)}));
  return prune(props.deptTree);
});

const trailTo = (nodes, id, trail = []) => {
  for (const n of nodes || []) {
    const next = [...trail, n];
    if (String(n.id) === String(id))
      return next;
    const hit = trailTo(n.children, id, next);
    if (hit)
      return hit;
  }
  return null;
};
const pathText = computed(() => {
  if (isNew.value) {
    const parentTrail = form.parentId == null || String(form.parentId) === '0'
        ? []
        : (trailTo(props.deptTree, form.parentId) || []);
    return parentTrail.length
        ? [...parentTrail.map(n => n.deptName), '新增下级科室'].join(' / ')
        : '新增顶级科室';
  }
  const trail = trailTo(props.deptTree, form.id) || [];
  return trail.map(n => n.deptName).join(' / ') || '—';
});

/**
 * 已配人员的姓名（详情出参的 deptLeaderName / xxxAuditorName 冗余列）。
 * 四个下拉都是远程搜索（components/his/EmployeeSelect.vue），候选里查不到的人靠它回显，
 * 否则下拉框直接漏出 19 位主键。
 */
const personnelNames = ref({});

/**
 * 本科室的诊室（sys_clinic_room.dept_id）。
 * 一个科室 0–8 间，属「一次性抓全量」不是分页查询，不发 count；切节点用序号丢弃过期响应。
 */
const rooms = ref([]);
const roomsLoading = ref(false);
let roomsSeq = 0;

const loadRooms = async () => {
  const seq = ++roomsSeq;
  // 片区/机构/行政后勤名下不落诊室（诊室属末级业务科室），也不为未保存的新增态发请求
  if (!form.id || !serviceScopeEnabled.value) {
    rooms.value = [];
    roomsLoading.value = false;
    return;
  }
  roomsLoading.value = true;
  try {
    const res = await getClinicRoomList({deptId: form.id, pageNum: 1, pageSize: 200});
    if (seq !== roomsSeq)
      return;
    rooms.value = res.code === 200 ? (res.data?.records || []) : [];
  } catch (error) {
    console.error('加载科室诊室失败:', error);
    if (seq === roomsSeq)
      rooms.value = [];
  } finally {
    if (seq === roomsSeq)
      roomsLoading.value = false;
  }
};

/** 维护诊室：开弹窗就地维护（不再跳 /system/clinicRoom 那个页面，该路由与页面一并下线） */
const roomsDialog = ref(false);

const resetForm = () => {
  form.id = null;
  form.deptCode = '';
  form.deptName = '';
  form.nodeType = '2';
  form.deptType = [];
  // 顶级在表单里用 null 表达（下拉清空即顶级），提交前统一还原成 0
  form.parentId = props.parentId == null || String(props.parentId) === '0' ? null : String(props.parentId);
  form.sortOrder = 0;
  form.location = '';
  form.contactPhone = '';
  form.deptLeaderId = null;
  form.outpatientAuditorId = null;
  form.nursingAuditorId = null;
  form.scheduleAuditorId = null;
  form.deptDesc = '';
  form.status = 1;
  personnelNames.value = {};
};

const fillFrom = (data) => {
  form.id = data.id;
  form.deptCode = data.deptCode || '';
  form.deptName = data.deptName || '';
  // 存量行没有节点类型时按临床科室回显，保存后即回填
  form.nodeType = data.nodeType == null || data.nodeType === '' ? '2' : String(data.nodeType);
  // 片区/机构/行政后勤本不设服务范围：存量行上残留的码值不展示（下拉里会露出裸码值），保存时按空串落库
  form.deptType = hasServiceScope(form.nodeType) ? deptTypeToArray(data.deptType) : [];
  form.parentId = data.parentId == null || String(data.parentId) === '0' ? null : String(data.parentId);
  form.sortOrder = data.sortOrder ?? 0;
  form.location = data.location || '';
  form.contactPhone = data.contactPhone || '';
  form.deptLeaderId = data.deptLeaderId == null ? null : String(data.deptLeaderId);
  // 门诊/排班审核人只对业务科室有效：存量非业务节点上若残留 id 不展示（否则会当成真实审批权），保存时按 null 落库
  form.outpatientAuditorId = serviceScopeEnabled.value && data.outpatientAuditorId != null
      ? String(data.outpatientAuditorId) : null;
  form.nursingAuditorId = data.nursingAuditorId == null ? null : String(data.nursingAuditorId);
  form.scheduleAuditorId = serviceScopeEnabled.value && data.scheduleAuditorId != null
      ? String(data.scheduleAuditorId) : null;
  // 人员姓名回填：员工下拉里查不到该 id（离岗/非员工册）时用它兜底展示；被上面置空的字段不再进名单
  personnelNames.value = {
    ...(form.deptLeaderId != null ? {[form.deptLeaderId]: data.deptLeaderName} : {}),
    ...(form.outpatientAuditorId != null ? {[form.outpatientAuditorId]: data.outpatientAuditorName} : {}),
    ...(form.nursingAuditorId != null ? {[form.nursingAuditorId]: data.nursingAuditorName} : {}),
    ...(form.scheduleAuditorId != null ? {[form.scheduleAuditorId]: data.scheduleAuditorName} : {}),
  };
  form.deptDesc = data.deptDesc || '';
  form.status = data.status ?? 1;
};

const init = async () => {
  // 首屏之后不再卸载表单：切节点只是回填值，重建整张表单（含四个选人控件）会让主线程明显卡顿
  formRef.value?.clearValidate();
  loaded.value = null;
  if (props.deptId) {
    loading.value = true;
    let ok = false;
    try {
      const res = await getDepartmentDetail(props.deptId);
      if (res.code === 200 && res.data) {
        loaded.value = res.data;
        fillFrom(res.data);
        ok = true;
      }
    } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    } finally {
      loading.value = false;
    }
    // 取数失败不复用上一个节点内容（否则可能把 A 节点改的东西存到 B 上）
    if (!ok) {
      ready.value = false;
      return;
    }
  } else {
    resetForm();
  }
  // 诊室列表跟着节点走，不阻塞表单渲染
  loadRooms();
  if (!ready.value) {
    await nextTick();
    ready.value = true;
  }
  await nextTick();
  formRef.value?.clearValidate();
  snapshot.value = serialize();
};

/** 撤销：回到本次载入的原值（新增态则回到空白初值），不发请求 */
const handleRevert = async () => {
  if (loaded.value)
    fillFrom(loaded.value);
  else
    resetForm();
  await nextTick();
  formRef.value?.clearValidate();
};

watch(() => [props.deptId, props.parentId], init, {immediate: true});

const handleSubmit = async () => {
  if (!formRef.value)
    return;
  try {
    await formRef.value.validate();
  } catch (error) {
    return;
  }
  saving.value = true;
  try {
    const wasNew = isNew.value;
    // 只送 DTO 认的字段：出参里的 nodeTypeText/各姓名冗余列不回传，未知属性一律不拼
    const payload = {
      id: form.id,
      deptCode: form.deptCode,
      deptName: (form.deptName || '').trim(),
      nodeType: form.nodeType,
      // 非业务节点（片区/机构/行政）一律不带服务范围，与后端拦截同口径
      deptType: serviceScopeEnabled.value ? form.deptType.join(',') : '',
      parentId: form.parentId == null || form.parentId === '' ? '0' : form.parentId,
      sortOrder: form.sortOrder,
      location: form.location,
      contactPhone: form.contactPhone,
      deptLeaderId: form.deptLeaderId,
      // 门诊/排班审核按科室等值匹配，不向上继承：非业务节点一律不写，避免在片区上留死数据
      outpatientAuditorId: serviceScopeEnabled.value ? form.outpatientAuditorId : null,
      nursingAuditorId: isNursingAreaNode.value ? form.nursingAuditorId : null,
      scheduleAuditorId: serviceScopeEnabled.value ? form.scheduleAuditorId : null,
      deptDesc: form.deptDesc,
      status: form.status,
    };
    const res = wasNew ? await createDepartment(payload) : await updateDepartment(payload);
    if (res.code === 200) {
      ElMessage.success(wasNew ? '新增成功' : '修改成功');
      // 先落快照：父组件随后切到新节点时会重载表单，避免中间态被当成未保存
      snapshot.value = serialize();
      emit('saved', {
        id: form.id,
        isNew: wasNew,
        parentId: payload.parentId,
        deptName: payload.deptName,
      });
    }
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
  } finally {
    saving.value = false;
  }
};
</script>

<style scoped>
/* 页签沿用日志审计的 el-tabs 默认 line 型，只做两件事：撑满右栏高度、无诊室页签时收掉页签行 */
.dept-tabs {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  min-height: 0;
}

.dept-tabs :deep(.el-tabs__header) {
  flex: 0 0 auto;
  margin: 0;
  padding: 0 16px;
}

.dept-tabs :deep(.el-tabs__content) {
  flex: 1 1 auto;
  min-height: 0;
}

.dept-tabs :deep(.el-tab-pane) {
  height: 100%;
}

/* 新增态 / 片区 / 机构没有诊室可看：不留一条只有「基本信息」的页签行 */
.dept-tabs.no-header :deep(.el-tabs__header) {
  display: none;
}

.dept-pane {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  padding: 12px 16px 16px;
  overflow: auto;
}
</style>
