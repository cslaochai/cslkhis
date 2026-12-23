<template>
  <el-dialog v-model="visible" :title="form.id ? '编辑词条' : '新增词条'" width="620px">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
      <el-form-item label="词条" prop="term">
        <el-input v-model="form.term" data-testid="qc-term-edit-term" placeholder="如 乳腺部分切除"/>
      </el-form-item>
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="词类型">
          <el-select v-model="form.termType" data-testid="qc-term-edit-type">
            <el-option v-for="t in TERM_TYPES" :key="t.value" :label="t.label" :value="t.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="性别限定">
          <el-select v-model="form.termGender" data-testid="qc-term-edit-gender">
            <el-option :value="0" label="通用"/>
            <el-option :value="1" label="男"/>
            <el-option :value="2" label="女"/>
          </el-select>
        </el-form-item>
        <el-form-item label="匹配方式">
          <el-select v-model="form.matchMode" data-testid="qc-term-edit-match">
            <el-option v-for="m in MATCH_MODES" :key="m.value" :label="m.label" :value="m.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :step="10" class="!w-32" controls-position="right"/>
        </el-form-item>
      </div>
      <el-form-item label="关系右值">
        <el-input v-model="form.targetTerm" data-testid="qc-term-edit-target" placeholder="可留空"/>
      </el-form-item>
      <el-form-item label="年龄区间">
        <div class="flex items-center gap-2">
          <el-input-number v-model="form.ageMin" :max="150" :min="0" class="!w-32" controls-position="right"
                           placeholder="下限"/>
          <span class="text-slate-400">~</span>
          <el-input-number v-model="form.ageMax" :max="150" :min="0" class="!w-32" controls-position="right"
                           placeholder="上限"/>
          <el-select v-model="form.ageUnit" class="!w-24" placeholder="单位">
            <el-option :value="1" label="岁"/>
            <el-option :value="2" label="月"/>
            <el-option :value="3" label="天"/>
          </el-select>
        </div>
      </el-form-item>
      <el-form-item label="状态">
        <el-radio-group v-model="form.status">
          <el-radio :value="1">启用</el-radio>
          <el-radio :value="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button v-perm="'ipd:qcRule:edit'" :loading="saving" data-testid="qc-term-edit-save" type="primary"
                 @click="save">保存
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 单个词条维护（新增 + 编辑同一 upsert，row 为空即新增）
 *
 * ruleCode 由外层词表弹框带下来：词条不能跨规则搬，规则归属在这里只读。
 */
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {upsertQcRuleTerm} from '@/api/qcRule';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
  ruleCode: {type: String, default: null}
});
const emit = defineEmits(['update:modelValue', 'saved']);
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
});

// 码值与后端枚举逐字一致：QcRuleTermTypeEnum / QcRuleMatchModeEnum / AgeUnitEnum
const TERM_TYPES = [
  {value: 'BODY_PART', label: '部位词'},
  {value: 'DIAG', label: '诊断词'},
  {value: 'ICD', label: '编码'},
  {value: 'DEPT', label: '科室'},
  {value: 'DRUG', label: '药品'},
  {value: 'ITEM', label: '项目'},
  {value: 'OPERATION', label: '手术'}
];
const MATCH_MODES = [
  {value: 1, label: '子串'},
  {value: 2, label: '前缀'},
  {value: 3, label: '精确'},
  {value: 4, label: '编码段'},
  {value: 5, label: '正则'}
];

const formRef = ref(null);
const saving = ref(false);
const form = ref({});
const rules = {term: [{required: true, message: '请输入词条', trigger: 'blur'}]};

watch(visible, (open) => {
  if (!open) return;
  form.value = props.row
      ? {
        id: props.row.id, ruleCode: props.row.ruleCode, term: props.row.term, termType: props.row.termType,
        termGender: props.row.termGender ?? 0, matchMode: props.row.matchMode ?? 1,
        targetTerm: props.row.targetTerm || '', ageMin: props.row.ageMin, ageMax: props.row.ageMax,
        ageUnit: props.row.ageUnit ?? 1, sortOrder: props.row.sortOrder ?? 0, status: props.row.status ?? 1,
        remark: props.row.remark || ''
      }
      : {
        id: null, ruleCode: props.ruleCode, term: '', termType: 'OPERATION', termGender: 0, matchMode: 1,
        targetTerm: '', ageMin: null, ageMax: null, ageUnit: 1, sortOrder: 0, status: 1, remark: ''
      };
});

const save = async () => {
  const ok = await formRef.value.validate().catch(() => false);
  if (!ok) return;
  saving.value = true;
  try {
    const res = await upsertQcRuleTerm({...form.value, ruleCode: props.ruleCode || form.value.ruleCode});
    if (res?.code === 200) {
      ElMessage.success('词条已保存');
      visible.value = false;
      emit('saved');
    }
  } finally {
    saving.value = false;
  }
};
</script>