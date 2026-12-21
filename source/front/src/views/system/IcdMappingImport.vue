<template>
  <el-dialog v-model="visible" title="批量导入医保对照" width="680px">
    <el-form label-width="110px">
      <el-form-item label="码类别" required>
        <el-radio-group v-model="form.srcKind" :disabled="importing || !!parsed">
          <el-radio :value="1">诊断 ICD-10</el-radio>
          <el-radio :value="2">手术操作 ICD-9-CM-3</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="对照文件">
        <el-upload
            :auto-upload="false"
            :limit="1"
            :on-change="onFileChange"
            :on-remove="onFileRemove"
            accept=".csv,.txt,.tsv"
            data-testid="icdmap-import-file"
        >
          <el-button data-testid="icdmap-import-pick" plain type="primary">选择 CSV 文件</el-button>
          <template #tip>
            <div class="text-xs text-slate-500 leading-5">
              每行「临床码,医保码[,关系]」，逗号或制表符分隔，可带表头。关系：1-一对一（默认）2-一对多 3-无对应码。
              导入即视为已核对，核对人记当前登录人。
            </div>
          </template>
        </el-upload>
      </el-form-item>
      <el-form-item v-if="parsed" label="文件概览">
        <div class="text-sm leading-6">
          共 <span class="font-medium">{{ parsed.lines }}</span> 行数据，
          预览前 {{ parsed.preview.length }} 行：
          <div class="mt-1 rounded bg-slate-50 px-2 py-1 font-mono text-xs text-slate-600">
            <div v-for="(line, idx) in parsed.preview" :key="idx">{{ line }}</div>
          </div>
        </div>
      </el-form-item>
      <el-form-item v-if="result" label="导入结果">
        <div class="text-sm leading-6">
          新增 <span class="font-medium text-emerald-600">{{ result.inserted }}</span> 条，
          更新 <span class="font-medium text-blue-600">{{ result.updated }}</span> 条，
          跳过 {{ result.skipped }} 条，
          码表查不到 {{ result.unknownCount }} 条。
          <div v-if="result.unknownCodes?.length" class="mt-1 text-xs text-amber-600">
            码表查不到（需先在「诊断 ICD-10 / 手术 ICD-9-CM-3」页签补码）：{{ result.unknownCodes.join('、') }}
          </div>
          <div v-if="result.badLines?.length" class="mt-1 text-xs text-amber-600">
            {{ result.badLines.join('；') }}
          </div>
        </div>
      </el-form-item>
    </el-form>
    <el-alert
        :closable="false"
        class="mt-2"
        show-icon
        title="导入只补/改对照，不删已有对照；同一临床码同一医保码重复导入按覆盖处理。"
        type="info"
    />
    <template #footer>
      <el-button :disabled="!parsed || !!result" :loading="importing" data-testid="icdmap-import-submit" type="primary"
                 @click="submit">
        开始导入
      </el-button>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {importIcdMapping} from '@/api/system';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 从当前视图带过来的码类别，省一次选择
  srcKind: {type: Number, default: 1},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});
const form = reactive({srcKind: 1, content: ''});
const parsed = ref(null);
const result = ref(null);
const importing = ref(false);

const reset = () => {
  form.srcKind = props.srcKind || 1;
  form.content = '';
  parsed.value = null;
  result.value = null;
};
watch(visible, (open) => {
  if (open) {
    reset();
  }
});

/** 前端只读文本、只做行数预览；码表是否存在、重复与否全部由后端判定 */
const onFileChange = async (file) => {
  const text = await file.raw.text();
  form.content = text;
  const lines = text.split(/\r?\n/).map((l) => l.trim()).filter(Boolean);
  parsed.value = {lines: lines.length, preview: lines.slice(0, 5)};
  result.value = null;
};
const onFileRemove = () => {
  form.content = '';
  parsed.value = null;
  result.value = null;
};

const submit = async () => {
  if (!form.content) {
    ElMessage.warning('请先选择对照文件');
    return;
  }
  importing.value = true;
  try {
    const res = await importIcdMapping({srcKind: form.srcKind, content: form.content});
    result.value = res?.data || null;
    ElMessage.success(res?.message || '导入完成');
    emit('saved');
  } catch (e) {
    // 错误已由全局拦截器统一提示
    console.error(e);
  } finally {
    importing.value = false;
  }
};
</script>
