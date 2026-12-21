<template>
  <!-- 临床科室发起器械包回收申请：一次送交可含多只包，可挂来源手术单（供应室据此知道是哪台手术用完的） -->
  <el-dialog v-model="visible" title="申请回收器械包" width="720px">
    <el-form ref="formRef" :model="form" label-width="100px">
      <el-form-item label="来源手术">
        <el-select v-model="form.sourceId" :fit-input-width="false" clearable filterable placeholder="可不选；选了供应室能看到患者与术式"
                   style="width: 380px" @change="onSourceChange">
          <el-option v-for="s in sourceOptions" :key="s.applyId"
                     :label="`${s.patientName || ''} ${s.plannedOperationName || ''}（${s.applyNo}）`"
                     :value="s.applyId">
            <span>{{ s.patientName }} {{ s.plannedOperationName }}</span>
            <span style="float: right; color: #909399; font-size: 12px">{{ s.applyNo }}</span>
          </el-option>
        </el-select>
        <div v-if="sourceHint" :class="sourceHint.warn ? 'cssd-source-warn' : 'cssd-source-tip'">{{ sourceHint.text }}</div>
      </el-form-item>

      <el-form-item label="器械包">
        <div class="cssd-pack-rows">
          <div v-for="(row, index) in form.packs" :key="index" class="cssd-pack-row">
            <span class="cssd-pack-index">{{ index + 1 }}</span>
            <el-select v-model="row.packName" :fit-input-width="false" allow-create clearable default-first-option
                       filterable placeholder="选常用器械包，或直接输入" style="width: 240px"
                       @change="(name) => onPackNameChange(index, name)">
              <el-option v-for="t in templateOptions" :key="t.id" :label="t.packName" :value="t.packName"/>
            </el-select>
            <el-select v-model="row.sterilizeMethod" :fit-input-width="false" placeholder="灭菌方式" style="width: 140px">
              <el-option v-for="d in methodDict" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
            </el-select>
            <el-button v-if="form.packs.length > 1" link type="danger" @click="removeRow(index)">删除</el-button>
          </div>
          <el-button link type="primary" @click="addRow">+ 再加一只包</el-button>
        </div>
      </el-form-item>

      <el-form-item label="送交科室">
        <DeptTreeSelect v-model="form.deptId" mode="LEAF" placeholder="默认当前科室" width="260px"
                        @change="onDeptChange"/>
      </el-form-item>
      <el-form-item label="交接备注">
        <el-input v-model="form.remark" :rows="2" maxlength="200" placeholder="如器械件数、污染情况、缺损" type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="submitting" @click="submit">提交申请</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
// 器械包回收申请：科室端唯一入口。提交后本批包落 0-待回收并通知供应室，供应室在「器械包追溯」页逐只回收确认。
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {cssdApply, cssdOperationSourceList, cssdTemplateSelectList} from '@/api/cssd';
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  methodDict: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const formRef = ref(null);
const templateOptions = ref([]);
const sourceOptions = ref([]);
const sourceHint = ref(null);
const submitting = ref(false);
const form = reactive({packs: [], sourceId: null, sourceNo: '', sourceDesc: '', deptId: null, deptName: '', remark: ''});

const emptyRow = () => ({packName: '', sterilizeMethod: null});

const loadTemplates = async () => {
  try {
    const res = await cssdTemplateSelectList();
    templateOptions.value = res?.data || [];
  } catch (e) {
    console.error('加载器械包模板失败', e);
  }
};

const loadSources = async () => {
  try {
    const res = await cssdOperationSourceList(7);
    sourceOptions.value = res?.data || [];
  } catch (e) {
    // 没有手术单权限或本科室近期无手术都是正常结果，不打扰操作者
    console.error('加载来源手术失败', e);
  }
};

// 选模板包名后带出模板默认灭菌方式
const onPackNameChange = (index, name) => {
  const t = templateOptions.value.find((x) => x.packName === name);
  if (t?.sterilizeMethod) form.packs[index].sterilizeMethod = Number(t.sterilizeMethod);
};

const addRow = () => form.packs.push(emptyRow());
const removeRow = (index) => form.packs.splice(index, 1);

// 选来源手术后提示清点结果：有差异的必须当场核对件数，这是回收交接最该看的一行字
const onSourceChange = (applyId) => {
  sourceHint.value = null;
  const s = sourceOptions.value.find((x) => x.applyId === applyId);
  if (!s) return;
  form.sourceNo = s.applyNo || '';
  form.sourceDesc = [s.patientName, s.plannedOperationName].filter(Boolean).join(' ');
  if (Number(s.discrepancyFlag) === 1) {
    sourceHint.value = {
      warn: true,
      text: `该手术器械清点存在差异：${s.countDiffNote || '未填说明'}，请先核对件数再送交`,
    };
  } else if (s.countStatus === null || s.countStatus === undefined) {
    sourceHint.value = {warn: true, text: '该手术尚未建立器械清点单，送交前请确认件数'};
  } else if (Number(s.countStatus) === 1) {
    sourceHint.value = {warn: false, text: '该手术三轮器械清点一致'};
  } else {
    sourceHint.value = {warn: false, text: '该手术清点流程尚未完成'};
  }
};

// DeptTreeSelect 自己加载科室树（选项 id 是字符串），这里只用本地缓存补科室名称快照
const onDeptChange = () => {
  form.deptName = localStorage.getItem('deptName') || '';
};

watch(visible, (open) => {
  if (!open) return;
  const deptId = localStorage.getItem('deptId');
  Object.assign(form, {
    packs: [emptyRow()], sourceId: null, sourceNo: '', sourceDesc: '',
    deptId: deptId || null, deptName: localStorage.getItem('deptName') || '', remark: '',
  });
  sourceHint.value = null;
  if (!templateOptions.value.length) loadTemplates();
  loadSources();
});

const submit = async () => {
  const packs = form.packs
    .filter((x) => (x.packName || '').trim())
    .map((x) => ({packName: x.packName.trim(), sterilizeMethod: x.sterilizeMethod}));
  if (!packs.length) {
    ElMessage.warning('至少填一只器械包');
    return;
  }
  const lackMethod = packs.findIndex((x) => !x.sterilizeMethod);
  if (lackMethod >= 0) {
    ElMessage.warning(`第 ${lackMethod + 1} 只包未选灭菌方式`);
    return;
  }
  submitting.value = true;
  try {
    const res = await cssdApply({
      packs,
      sourceType: form.sourceId ? 1 : undefined,
      sourceId: form.sourceId || undefined,
      sourceNo: form.sourceId ? form.sourceNo : undefined,
      sourceDesc: form.sourceId ? form.sourceDesc : undefined,
      deptId: form.deptId || undefined,
      deptName: form.deptName.trim() || undefined,
      remark: form.remark.trim() || undefined,
    });
    if (res.code === 200) {
      const data = res.data || {};
      if (data.todoSent === false) {
        ElMessage.warning(`已提交 ${data.packCount || packs.length} 只包，但供应室待办未送达，请电话通知供应室`);
      } else {
        ElMessage.success(`已提交 ${data.packCount || packs.length} 只包，供应室已收到待回收通知`);
      }
      visible.value = false;
      emit('saved');
    }
  } catch (e) {
    console.error('提交回收申请失败', e);
  } finally {
    submitting.value = false;
  }
};
</script>

<style scoped>
.cssd-pack-rows {
  width: 100%;
}

.cssd-pack-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.cssd-pack-index {
  width: 16px;
  color: #909399;
  font-size: 12px;
  text-align: right;
}

.cssd-source-tip {
  color: #67c23a;
  font-size: 12px;
  line-height: 18px;
}

.cssd-source-warn {
  color: #e6a23c;
  font-size: 12px;
  line-height: 18px;
}
</style>
