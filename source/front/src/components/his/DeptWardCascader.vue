<template>
  <!--
    科室三级级联：一级系统 / 二级科室 / 三级病区。
    数据来自现有科室树 + 病区清单，不新增后端接口；只列「有床位的科室」，没有床的行政/医技科室不出现。
    值以 {deptId, wardId} 出，wardId=0 表示跨病区（wardOptional=true 时才有这个选项）。
  -->
  <el-cascader
      v-model="path"
      :disabled="disabled"
      :options="options"
      :placeholder="placeholder"
      :props="cascaderProps"
      :show-all-levels="true"
      :style="{ width }"
      clearable
      filterable
      separator=" / "
      @change="onChange"
  />
</template>

<script setup>
/**
 * 科室 / 病区三级级联选择。
 *
 * <p>为什么不用树形下拉：树里的一级（系统）、二级（科室）在业务上都是"管理片区/分组"，
 * 只有三级可选，看起来就像"全是三级科室"，选完也不知道自己在哪个系统下。
 * 级联把 一级 / 二级 / 三级 摆成三列，输入框回显完整路径（内科系统 / 呼吸内科 / 呼吸内科一病区），
 * 跨病区收治则在三级列提供「跨病区」一项。
 */
import {onMounted, ref, watch} from 'vue';
import {loadDeptTreeOptions} from '@/lib/deptOptions';
import {getInpatientWardList} from '@/api/inpatient';

const props = defineProps({
  /** { deptId, wardId }；wardId 为 0 表示跨病区 */
  modelValue: {type: Object, default: () => ({deptId: null, wardId: null})},
  /** true 时三级列出现「跨病区（不指定）」；床位图/队列筛选这类必须落到具体病区的场景传 false */
  wardOptional: {type: Boolean, default: true},
  /** CURRENT-按当前人授权 / ALL-全量 */
  scope: {type: String, default: 'ALL'},
  placeholder: {type: String, default: '科室 / 病区'},
  width: {type: String, default: '100%'},
  disabled: {type: Boolean, default: false},
});
const emit = defineEmits(['update:modelValue', 'change']);

const options = ref([]);
const path = ref([]);
/** deptId → 一级系统 id，回显时用来补全路径 */
const deptParent = ref(new Map());
/** wardId → deptId，回显时定位病区 */
const wardDept = ref(new Map());

const cascaderProps = {value: 'id', label: 'label', children: 'children', disabled: 'disabled', emitPath: true};

const buildOptions = (tree, wards) => {
  const wardByDept = new Map();
  for (const w of wards) {
    const key = String(w.deptId ?? '');
    if (!wardByDept.has(key)) wardByDept.set(key, []);
    wardByDept.get(key).push(w);
  }
  // 单根（医院）时跳过根，让一级就是「系统」，避免回显出现「长沙麓康医院 / ...」
  const top = tree.length === 1 && (tree[0].nodeType === 0 || tree[0].nodeType === '0')
      ? (tree[0].children || [])
      : tree;

  const out = [];
  for (const sys of top) {
    const depts = [];
    for (const d of sys.children || []) {
      const list = wardByDept.get(String(d.id)) || [];
      if (!list.length) continue;
      deptParent.value.set(String(d.id), String(sys.id));
      const children = list.map((w) => {
        wardDept.value.set(String(w.wardId), String(d.id));
        return {id: `w:${w.wardId}`, label: w.wardName};
      });
      if (props.wardOptional) children.push({id: `x:${d.id}`, label: '跨病区（不指定）'});
      depts.push({id: `d:${d.id}`, label: d.deptName, children});
    }
    if (depts.length) out.push({id: `s:${sys.id}`, label: sys.deptName, children: depts});
  }
  return out;
};

const resolvePath = (val) => {
  const wid = val?.wardId != null ? String(val.wardId) : '';
  let deptId = val?.deptId != null ? String(val.deptId) : '';
  // 只给了病区（如新增医疗组时带出当前病区）时，从病区反查科室，保证能回显
  if (!deptId && wid && wid !== '0' && wardDept.value.has(wid)) deptId = wardDept.value.get(wid);
  if (!deptId) return [];
  const sysId = deptParent.value.get(deptId);
  if (!sysId) return [];
  const third = wid && wid !== '0' && wardDept.value.has(wid) ? `w:${wid}` : (props.wardOptional ? `x:${deptId}` : '');
  return third ? [`s:${sysId}`, `d:${deptId}`, third] : [`s:${sysId}`, `d:${deptId}`];
};

const load = async () => {
  try {
    const [tree, wardsRes] = await Promise.all([
      loadDeptTreeOptions({scope: props.scope, mode: 'TREE'}),
      getInpatientWardList(),
    ]);
    deptParent.value = new Map();
    wardDept.value = new Map();
    options.value = buildOptions(tree || [], wardsRes?.data || []);
    path.value = resolvePath(props.modelValue);
  } catch (e) {
    console.error('[科室级联] 加载失败', e);
    options.value = [];
  }
};

const onChange = (val) => {
  const arr = Array.isArray(val) ? val : (val ? [val] : []);
  const deptSeg = arr.find((x) => String(x).startsWith('d:'));
  const last = arr.length ? String(arr[arr.length - 1]) : '';
  const deptId = deptSeg ? deptSeg.slice(2) : null;
  let wardId = null;
  if (last.startsWith('w:')) wardId = last.slice(2);
  else if (last.startsWith('x:')) wardId = 0;
  const next = {deptId, wardId};
  emit('update:modelValue', next);
  emit('change', next);
  path.value = arr;
};

watch(() => props.modelValue, (v) => {
  const next = resolvePath(v);
  if (next.join('|') !== path.value.join('|')) path.value = next;
}, {deep: true});

onMounted(load);
</script>
