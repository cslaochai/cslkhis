<template>
  <!-- 建立清点单 -->
  <el-dialog v-model="visible" data-testid="g15-count-create-dialog" title="建立手术器械清点单"
             width="760px" append-to-body>
    <el-form label-width="120px">
      <el-form-item label="手术申请单" required>
        <el-select v-model="form.applyId" class="!w-full" data-testid="g15-count-create-apply" filterable
                   placeholder="选择手术申请单">
          <el-option v-for="a in applies" :key="a.id" :label="applyLabel(a)" :value="String(a.id)"/>
        </el-select>
      </el-form-item>
      <el-form-item label="洗手护士">
        <el-select v-model="form.instrumentNurseId" class="!w-full" clearable filterable
                   placeholder="器械护士">
          <el-option v-for="e in employees" :key="e.id" :label="staffOptionLabel(e.empName, e.deptName)" :value="String(e.id)"/>
        </el-select>
      </el-form-item>
      <el-form-item label="巡回护士">
        <el-select v-model="form.circulateNurseId" class="!w-full" clearable filterable
                   placeholder="巡回护士">
          <el-option v-for="e in employees" :key="e.id" :label="staffOptionLabel(e.empName, e.deptName)" :value="String(e.id)"/>
        </el-select>
      </el-form-item>
      <el-form-item label="器械包">
        <el-select v-model="selectedTemplateIds" class="!w-full" data-testid="g15-count-pack" filterable
                   multiple placeholder="选择本次使用的无菌器械包（消毒供应中心模板，选包带出清点清单）"
                   @change="onTemplatesChange">
          <el-option v-for="t in templates" :key="t.id" :label="t.packName" :value="String(t.id)"/>
        </el-select>
      </el-form-item>
      <el-form-item label="清点清单">
        <div class="w-full">
          <el-table :data="items" border data-testid="g15-count-items" size="small" style="width: 100%">
            <el-table-column label="类别" width="100">
              <template #default="{ row }">
                <el-select v-model="row.itemCategory" size="small">
                  <el-option v-for="c in CATEGORY_OPTIONS" :key="c.value" :label="c.label" :value="c.value"/>
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="名称" min-width="160">
              <template #default="{ row }">
                <el-input v-model="row.itemName" size="small"/>
              </template>
            </el-table-column>
            <el-table-column label="规格" min-width="120">
              <template #default="{ row }">
                <el-input v-model="row.spec" size="small"/>
              </template>
            </el-table-column>
            <el-table-column label="基数" width="110">
              <template #default="{ row }">
                <el-input-number v-model="row.beforeQty" :min="0" controls-position="right" size="small"/>
              </template>
            </el-table-column>
            <el-table-column label="" width="60">
              <template #default="{ $index }">
                <el-button link type="danger" @click="items.splice($index, 1)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="mt-1 flex items-center justify-between">
            <span class="text-[12px] text-slate-400">{{ items.length }} 项</span>
            <el-button link type="primary" @click="addRow">添加一行</el-button>
          </div>
        </div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button v-perm="'ipd:operationCount:add'" :loading="submitting" data-testid="g15-count-create-submit"
                 type="primary" @click="submit">建立
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {createOperationCount} from '@/api/operationCount';
import {cssdTemplateSelectList, getCssdTemplateDetail} from '@/api/cssd';
import {applyLabel} from '@/lib/operationCount';
import {staffOptionLabel} from '@/lib/staffLabel';

const CATEGORY_OPTIONS = [
  {value: 1, label: '器械'},
  {value: 2, label: '敷料'},
  {value: 3, label: '缝针'},
  {value: 4, label: '刀片'},
  {value: 5, label: '其他'},
];

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 申请单/员工候选由父页面统一加载（页面顶部筛选也在用同一份数据）
  applies: {type: Array, default: () => []},
  employees: {type: Array, default: () => []},
  // 父页面当前选中的申请单：打开时默认选它（与拆分前行为一致）
  presetApplyId: {type: String, default: ''},
});
const emit = defineEmits(['update:modelValue', 'saved']);
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const submitting = ref(false);
const templates = ref([]);
const selectedTemplateIds = ref([]);
const items = ref([]);
const form = reactive({
  applyId: '',
  instrumentNurseId: '',
  circulateNurseId: '',
});

/** 按名称粗分器械与敷料/缝针/刀片：模板本身不带清点类别，护士可在行内改 */
const guessCategory = (name) => {
  const n = String(name || '');
  if (/刀片/.test(n)) return 4;
  if (/纱|敷料|纱垫|棉球|棉签|绷带/.test(n)) return 2;
  if (/钳|镊|剪|钩|器|拉钩|撑开/.test(n)) return 1;
  if (/针|缝线|丝线/.test(n)) return 3;
  return 1;
};
const addRow = () => {
  items.value.push({itemCategory: 1, itemName: '', spec: '', beforeQty: 1});
};

const onTemplatesChange = async (ids) => {
  // 选包/换包：清单从器械包模板带出（合并多个包，同名同规格合并基数）
  const merged = [];
  const indexOf = (name, spec) => merged.findIndex((r) => r.itemName === name && (r.spec || '') === (spec || ''));
  for (const id of ids || []) {
    try {
      const res = await getCssdTemplateDetail(id);
      const detail = res.data || {};
      for (const it of detail.items || []) {
        const name = String(it.itemName || '').trim();
        if (!name) continue;
        const spec = it.spec || '';
        const qty = Number(it.quantity || 0);
        const hit = indexOf(name, spec);
        if (hit >= 0) {
          merged[hit].beforeQty += qty;
        } else {
          merged.push({itemCategory: guessCategory(name), itemName: name, spec, beforeQty: qty});
        }
      }
    } catch (e) /* 错误已由全局拦截器统一提示 */ {
    }
  }
  // 保留护士手工加的行（不在模板里的行）
  const manual = items.value.filter((r) => !r._fromTemplate);
  items.value = [...merged.map((r) => ({...r, _fromTemplate: true})), ...manual];
};

watch(visible, async (v) => {
  if (!v)
    return;
  form.applyId = props.presetApplyId || '';
  selectedTemplateIds.value = [];
  items.value = [];
  try {
    const res = await cssdTemplateSelectList();
    templates.value = res.data || [];
  } catch (e) /* 错误已由全局拦截器统一提示 */ {
  }
  syncNursesFromApply();
});

// 洗手/巡回护士默认带出排台时该台手术指派的人员
const syncNursesFromApply = () => {
  const a = props.applies.find((x) => String(x.id) === String(form.applyId));
  form.instrumentNurseId = a?.scrubNurseId ? String(a.scrubNurseId) : '';
  form.circulateNurseId = a?.circulatingNurseId ? String(a.circulatingNurseId) : '';
};
watch(() => form.applyId, () => {
  if (visible.value) syncNursesFromApply();
});

const submit = async () => {
  if (!form.applyId) {
    ElMessage.warning('请选择手术申请单');
    return;
  }
  const payloadItems = items.value
      .filter((r) => String(r.itemName || '').trim() !== '')
      .map((r) => ({
        itemCategory: Number(r.itemCategory || 1),
        itemName: String(r.itemName).trim(),
        spec: r.spec || undefined,
        beforeQty: Number(r.beforeQty || 0),
      }));
  if (!payloadItems.length) {
    ElMessage.warning('清点清单不能为空：先选器械包带出清单');
    return;
  }
  submitting.value = true;
  try {
    const res = await createOperationCount({
      applyId: form.applyId,
      instrumentNurseId: form.instrumentNurseId || undefined,
      circulateNurseId: form.circulateNurseId || undefined,
      items: payloadItems,
    });
    ElMessage.success(`清点单已建立：${res.data || ''}`);
    visible.value = false;
    // 把新建的申请单 id 带回给父页面：切过去并加载清点单
    emit('saved', form.applyId);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    submitting.value = false;
  }
};
</script>