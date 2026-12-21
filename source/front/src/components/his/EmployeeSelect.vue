<template>
  <el-select
      :clearable="clearable"
      :disabled="disabled"
      :fit-input-width="false"
      :loading="loading"
      :model-value="normalized"
      :no-data-text="query ? '未找到匹配的员工' : '输入姓名搜索全院员工'"
      :placeholder="placeholder"
      :remote-method="search"
      class="w-full"
      filterable
      remote
      reserve-keyword
      @update:model-value="onUpdate"
      @visible-change="onVisible"
  >
    <el-option v-for="o in options" :key="o.id" :label="o.label" :value="o.id"/>
    <!-- 已选值按主键回查到的「姓名（科室）」优先展示：el-option 的 label 改动不会刷新已选文案 -->
    <template #label="{ label, value }">
      <span>{{ labels.get(String(value)) || label || selectedLabel }}</span>
    </template>
  </el-select>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {getEmployeeDetail, getEmployeeList} from '@/api/system';

/**
 * 员工下拉（远程搜索）：全院名册 2400+ 人，一次拉全量灌进 el-option 会让所在页面
 * 每次重渲染都重建上千个 option 组件（实测主线程单次 150ms 以上，点一下树就白屏卡顿）。
 * 统一口径：输入关键字才查（后端 empName 模糊匹配），最多展示 50 条。
 * 与 components/his/DutyLogPanel.vue 的选人口径一致。
 */
const props = defineProps({
  modelValue: {type: [String, Number], default: null},
  // 当前值不在候选里时用它回显（离岗/非在册人员，靠详情出参里的姓名兜底）
  selectedLabel: {type: String, default: ''},
  disabled: {type: Boolean, default: false},
  clearable: {type: Boolean, default: true},
  placeholder: {type: String, default: '输入姓名搜索'},
});
const emit = defineEmits(['update:modelValue']);

const LIMIT = 50;
const options = ref([]);
const loading = ref(false);
const query = ref('');
// 输入竞态：只认最后一次请求的响应
let seq = 0;

const normalized = computed(() => (props.modelValue == null || props.modelValue === '' ? null : String(props.modelValue)));

const labelOf = (e) => {
  const name = e.empName || e.userName || '';
  // 职称是字典码值（401/105…），这里不翻译，改用科室区分同名；无科室时退工号
  const tail = e.deptName || e.empCode || '';
  return tail ? `${name}（${tail}）` : name;
};

// 主键 → 展示名缓存：同一个 id 只回查一次（切节点、开下拉都不重复打接口）
// reactive(Map) 才能让模板里的 labels.get() 跟着回查结果刷新
const labels = reactive(new Map());
const resolving = new Set();

/**
 * 按主键回查单个员工：库里存的就是主键，让接口只取这一条。
 * 已配的审核人可能在候选（在职启用）里查不到——离职、停用、外院人员都属正常，
 * 这时也必须显示「姓名（科室）」而不是裸主键。
 */
const resolveById = async (id) => {
  if (labels.has(id) || resolving.has(id))
    return;
  resolving.add(id);
  try {
    const res = await getEmployeeDetail(id);
    const emp = res?.data;
    if (!emp || String(emp.id) !== id)
      return;
    labels.set(id, labelOf(emp));
    const idx = options.value.findIndex(o => o.id === id);
    if (idx >= 0)
      options.value.splice(idx, 1, {id, label: labels.get(id)});
    else
      options.value = [...options.value, {id, label: labels.get(id)}];
  } catch (error) {
    console.error('按主键取员工失败:', error);
  } finally {
    resolving.delete(id);
  }
};

/** 已选人员必须在候选里，否则 el-select 直接露出 19 位雪花主键；放在末尾，不抢搜索结果的第一位 */
const ensureSelected = () => {
  const id = normalized.value;
  if (!id)
    return;
  if (!options.value.some(o => o.id === id))
    options.value = [...options.value, {id, label: labels.get(id) || props.selectedLabel || '未知人员'}];
  if (!labels.has(id))
    resolveById(id);
};

const search = async (keyword) => {
  const kw = (keyword || '').trim();
  query.value = kw;
  if (!kw) {
    options.value = [];
    ensureSelected();
    return;
  }
  const mine = ++seq;
  loading.value = true;
  try {
    // 只出在职且账号启用的候选；当前已配但已离职的人靠 ensureSelected 回查回显
    const res = await getEmployeeList({empName: kw, status: 1, employmentStatus: 1});
    if (mine !== seq)
      return;
    options.value = (res?.data || []).slice(0, LIMIT).map(e => ({id: String(e.id), label: labelOf(e)}));
    ensureSelected();
  } catch (error) {
    console.error('搜索员工失败:', error);
  } finally {
    if (mine === seq)
      loading.value = false;
  }
};

// 展开下拉但还没输入时，候选里只留当前已选的人
const onVisible = (open) => {
  if (open && !query.value)
    search('');
};

const onUpdate = v => emit('update:modelValue', v == null || v === '' ? null : String(v));

// 值变了就补进候选（并回查这个主键），声明顺序保证调用时依赖已初始化
watch([normalized, () => props.selectedLabel], ensureSelected, {immediate: true});
</script>
