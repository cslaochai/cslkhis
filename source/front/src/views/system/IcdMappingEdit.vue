<template>
  <el-dialog v-model="visible" :title="editing ? '修改医保对照' : '新增医保对照'" width="620px">
    <el-form label-width="110px">
      <el-form-item label="码类别">
        <el-radio-group v-model="form.srcKind" :disabled="editing || prefilled" @change="onKindChange">
          <el-radio :value="1">诊断 ICD-10</el-radio>
          <el-radio :value="2">手术操作 ICD-9-CM-3</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="临床码" required>
        <el-select
            v-model="form.srcCode"
            :disabled="editing || prefilled"
            :remote-method="searchSrc"
            class="!w-full"
            clearable
            data-testid="icdmap-form-src"
            filterable
            placeholder="输入编码或名称检索院内码表"
            remote
        >
          <el-option
              v-for="item in srcOptions"
              :key="item.code"
              :label="item.code + ' ' + item.name"
              :value="item.code"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="对照关系" required>
        <el-radio-group v-model="form.relation">
          <el-radio :value="1">一对一</el-radio>
          <el-radio :value="2">一对多</el-radio>
          <el-radio :value="3">无对应码</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="医保码" :required="form.relation !== 3">
        <el-select
            v-model="form.ybCode"
            :disabled="form.relation === 3"
            :remote-method="searchYb"
            class="!w-full"
            clearable
            data-testid="icdmap-form-yb"
            filterable
            placeholder="输入编码或名称检索医保版编码"
            remote
        >
          <el-option
              v-for="item in ybOptions"
              :key="item.code"
              :label="item.code + ' ' + item.name"
              :value="item.code"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" maxlength="500" placeholder="选填" show-word-limit type="textarea"/>
      </el-form-item>
    </el-form>
    <el-alert
        :closable="false"
        class="mt-2"
        show-icon
        title="只有「一对一」且已核对的对照才会被自动换码；一对多必须逐条录入选定结果。报盘前未解析出贯标码的整单会被拦下。"
        type="info"
    />
    <template #footer>
      <el-button :loading="saving" data-testid="icdmap-submit" type="primary" @click="submit">保存</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {searchIcd10, searchOperationIcd, upsertIcdMapping} from '@/api/system';

const props = defineProps({
  // v-model 控制显隐
  modelValue: {type: Boolean, default: false},
  // 当前编辑行：为空走新增
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});
const saving = ref(false);
/** 有 id 才是改已有对照；从「待维护」带过来的预填行没有 id，走新增 */
const editing = computed(() => !!(props.row && props.row.id));
/** 从「待维护」预填进来（无 id 但已带临床码）：码类别和临床码锁死，避免换类别把这条记录弄丢 */
const prefilled = computed(() => !editing.value && !!(props.row && props.row.srcCode));

const form = reactive({
  id: null,
  srcKind: 1,
  srcCode: '',
  ybCode: '',
  relation: 1,
  remark: '',
});

const srcOptions = ref([]);
const ybOptions = ref([]);

/** 码表查询：诊断走 ICD-10，手术走 ICD-9-CM-3，两者出参字段不同，这里归一成 code/name */
const queryCodes = async (kind, keyword) => {
  if (kind === 2) {
    const res = await searchOperationIcd(keyword, 50);
    return (res?.data || []).map((r) => ({code: r.opCode, name: r.opName}));
  }
  const res = await searchIcd10(keyword);
  return (res?.data || []).map((r) => ({code: r.icdCode, name: r.icdName}));
};
const searchSrc = async (keyword) => {
  try {
    srcOptions.value = await queryCodes(form.srcKind, keyword);
  } catch (e) {
    console.error(e);
  }
};
const searchYb = async (keyword) => {
  try {
    ybOptions.value = await queryCodes(form.srcKind, keyword);
  } catch (e) {
    console.error(e);
  }
};

const onKindChange = () => {
  form.srcCode = '';
  form.ybCode = '';
  srcOptions.value = [];
  ybOptions.value = [];
};

const reset = (row) => {
  form.id = row?.id || null;
  form.srcKind = row?.srcKind ?? 1;
  form.srcCode = row?.srcCode || '';
  form.ybCode = row?.ybCode || '';
  form.relation = row?.relation ?? 1;
  form.remark = row?.remark || '';
  srcOptions.value = form.srcCode ? [{code: form.srcCode, name: row?.srcName || ''}] : [];
  ybOptions.value = form.ybCode ? [{code: form.ybCode, name: row?.ybName || ''}] : [];
  // 预填行已经带码时不重复拉一轮下拉，否则会把刚设好的「码+名称」选项覆盖成空列表
  if (!editing.value && !form.srcCode) {
    searchSrc('');
  }
};
watch(visible, (open) => {
  if (open) {
    reset(props.row);
  }
});

const submit = async () => {
  if (!form.srcCode) {
    ElMessage.warning('请选择临床码');
    return;
  }
  if (form.relation !== 3 && !form.ybCode) {
    ElMessage.warning('请选择医保码，或把对照关系改为「无对应码」');
    return;
  }
  saving.value = true;
  try {
    await upsertIcdMapping({
      id: form.id || undefined,
      srcKind: form.srcKind,
      srcCode: form.srcCode,
      ybCode: form.relation === 3 ? undefined : form.ybCode,
      relation: form.relation,
      remark: form.remark || undefined,
    });
    ElMessage.success('已保存');
    visible.value = false;
    emit('saved');
  } catch (e) {
    // 错误已由全局拦截器统一提示
    console.error(e);
  } finally {
    saving.value = false;
  }
};
</script>
