<template>
  <el-dialog v-model="visible" :title="form.id ? '编辑规则' : '新增规则'" width="720px">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
      <el-form-item label="规则编码" prop="ruleCode">
        <el-input v-model="form.ruleCode" :disabled="!!form.id" data-testid="qc-rule-edit-code"
                  placeholder="如 QC-GENDER-OP-001"/>
        <p v-if="form.id" class="mt-1 text-xs text-slate-500">编码是校验程序的寻址键，建档后不可修改。</p>
      </el-form-item>
      <el-form-item label="规则名称" prop="ruleName">
        <el-input v-model="form.ruleName" data-testid="qc-rule-edit-name" placeholder="如 性别与手术操作矛盾"/>
      </el-form-item>
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="分类">
          <el-select v-model="form.category" data-testid="qc-rule-edit-category">
            <el-option v-for="c in CATEGORY_ITEMS" :key="c.value" :label="c.label" :value="c.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="规则类型">
          <el-select v-model="form.ruleType" data-testid="qc-rule-edit-type">
            <el-option v-for="t in RULE_TYPE_ITEMS" :key="t.value" :label="t.label" :value="t.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="否决级别">
          <el-select v-model="form.severity" data-testid="qc-rule-edit-severity">
            <el-option v-for="s in SEVERITY_ITEMS" :key="s.value" :label="s.label" :value="s.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :step="10" controls-position="right"/>
        </el-form-item>
      </div>
      <el-form-item label="触发环节">
        <el-checkbox-group v-model="stagesArr" data-testid="qc-rule-edit-stages">
          <el-checkbox :value="1">事前开单</el-checkbox>
          <el-checkbox :value="2">事中执行</el-checkbox>
          <el-checkbox :value="3">事后结算</el-checkbox>
        </el-checkbox-group>
      </el-form-item>
      <el-form-item label="适用就诊">
        <el-checkbox-group v-model="encounterArr" data-testid="qc-rule-edit-encounter">
          <el-checkbox :value="1">门诊</el-checkbox>
          <el-checkbox :value="2">住院</el-checkbox>
          <el-checkbox :value="3">急诊</el-checkbox>
        </el-checkbox-group>
      </el-form-item>
      <el-form-item label="排除科室">
        <DeptTreeSelect v-model="deptArr" mode="LEAF" multiple scope="ALL" width="100%" placeholder="不排除则留空"/>
      </el-form-item>
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="生效日期">
          <el-date-picker v-model="form.effectiveFrom" placeholder="不限" type="date" value-format="YYYY-MM-DD"/>
        </el-form-item>
        <el-form-item label="失效日期">
          <el-date-picker v-model="form.effectiveTo" placeholder="不限" type="date" value-format="YYYY-MM-DD"/>
        </el-form-item>
      </div>
      <el-form-item label="评价标准">
        <el-input v-model="form.standard" :rows="2" type="textarea" placeholder="规则依据（制度条款/指南出处）"/>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" type="textarea"/>
      </el-form-item>
      <el-form-item label="状态">
        <el-radio-group v-model="form.status">
          <el-radio :value="1">启用</el-radio>
          <el-radio :value="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button v-perm="'ipd:qcRule:edit'" :loading="saving" data-testid="qc-rule-edit-save" type="primary"
                 @click="save">保存
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 规则主档维护（新增 + 编辑同一 upsert，row 为空即新增）
 *
 * 编辑态先取详情回填：列表行不带 createBy/terms，日期也只保证当天口径，
 * 详情是唯一完整的来源。
 */
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue';
import {getQcRuleDetail, upsertQcRule} from '@/api/qcRule';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null}
});
const emit = defineEmits(['update:modelValue', 'saved']);
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
});

// 码值与后端枚举逐字一致：QcRuleCategoryEnum / QcRuleTypeEnum / QcSeverityEnum
const CATEGORY_ITEMS = [
  {value: 1, label: '医疗类'},
  {value: 2, label: '管理类'},
  {value: 3, label: '政策类'}
];
const RULE_TYPE_ITEMS = [
  {value: 'GENDER', label: '性别限定'},
  {value: 'AGE', label: '年龄限定'},
  {value: 'DIAG_MATCH', label: '诊断适配'},
  {value: 'ITEM_EXCL', label: '项目互斥'},
  {value: 'INDICATION', label: '适应证限定'},
  {value: 'ALLERGY', label: '过敏用药'}
];
const SEVERITY_ITEMS = [
  {value: 3, label: '否决（拦住不放行）'},
  {value: 2, label: '重要'},
  {value: 1, label: '提示'},
  {value: 0, label: '无'}
];

const formRef = ref(null);
const saving = ref(false);
const form = ref({});
const stagesArr = ref([]);
const encounterArr = ref([]);
const deptArr = ref([]);

const rules = {
  ruleCode: [{required: true, message: '请输入规则编码', trigger: 'blur'},
    {pattern: /^[A-Z0-9][A-Z0-9-]*$/, message: '只能大写字母、数字与短横线', trigger: 'blur'}],
  ruleName: [{required: true, message: '请输入规则名称', trigger: 'blur'}]
};

const splitCodes = (s) => (s || '').split(',').map(v => v.trim()).filter(Boolean).map(Number).filter(v => !Number.isNaN(v));

watch(visible, async (open) => {
  if (!open) return;
  if (!props.row?.id) {
    form.value = {
      id: null, ruleCode: '', ruleName: '', category: 1, ruleType: 'GENDER', severity: 3,
      excludeDeptIds: '', effectiveFrom: null, effectiveTo: null, standard: '', sortOrder: 0,
      status: 1, remark: ''
    };
    stagesArr.value = [1];
    encounterArr.value = [];
    deptArr.value = [];
    return;
  }
  const res = await getQcRuleDetail(props.row.id);
  const d = res?.data || {...props.row};
  form.value = {
    id: d.id, ruleCode: d.ruleCode, ruleName: d.ruleName, category: d.category ?? 1,
    ruleType: d.ruleType, severity: d.severity ?? 3, excludeDeptIds: d.excludeDeptIds || '',
    effectiveFrom: d.effectiveFrom || null, effectiveTo: d.effectiveTo || null,
    standard: d.standard || '', sortOrder: d.sortOrder ?? 0, status: d.status ?? 1, remark: d.remark || ''
  };
  stagesArr.value = splitCodes(d.stages);
  encounterArr.value = splitCodes(d.encounterScope);
  deptArr.value = splitCodes(d.excludeDeptIds);
});

const save = async () => {
  const ok = await formRef.value.validate().catch(() => false);
  if (!ok) return;
  saving.value = true;
  try {
    const payload = {
      ...form.value,
      stages: stagesArr.value.slice().sort((a, b) => a - b).join(','),
      encounterScope: encounterArr.value.slice().sort((a, b) => a - b).join(','),
      excludeDeptIds: deptArr.value.join(',')
    };
    const res = await upsertQcRule(payload);
    if (res?.code === 200) {
      ElMessage.success('规则已保存，即时生效');
      visible.value = false;
      emit('saved');
    }
  } finally {
    saving.value = false;
  }
};
</script>