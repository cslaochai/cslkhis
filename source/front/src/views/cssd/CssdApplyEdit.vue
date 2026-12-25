<template>
  <!-- 临床科室发起器械包回收申请：护士只报「哪些包、各几只」，灭菌方式与锅次批次由供应室在灭菌环节定 -->
  <el-dialog v-model="visible" title="申请回收器械包" width="680px">
    <el-form ref="formRef" :model="form" label-width="90px">
      <el-form-item label="来源手术">
        <el-select v-model="form.sourceId" :fit-input-width="false" clearable filterable placeholder="选填"
                   style="width: 380px" @change="onSourceChange">
          <el-option v-for="s in sourceOptions" :key="s.applyId"
                     :label="`${s.patientName || ''} ${s.plannedOperationName || ''}（${s.applyNo}）`"
                     :value="s.applyId">
            <span>{{ s.patientName }} {{ s.plannedOperationName }}</span>
            <span style="float: right; color: #909399; font-size: 12px">{{ s.applyNo }}</span>
          </el-option>
        </el-select>
        <div v-if="sourceWarn" class="cssd-source-warn">{{ sourceWarn }}</div>
      </el-form-item>

      <el-form-item label="器械包">
        <div class="cssd-pack-block">
          <el-table :data="form.packs" border size="small">
            <el-table-column align="center" label="序号" type="index" width="56"/>
            <el-table-column label="器械包">
              <template #default="{ row }">
                <el-select v-model="row.packName" :fit-input-width="false" allow-create clearable
                           default-first-option filterable placeholder="选常用器械包，或直接输入"
                           style="width: 100%">
                  <el-option v-for="t in templateOptions" :key="t.id" :label="t.packName" :value="t.packName"/>
                </el-select>
              </template>
            </el-table-column>
            <el-table-column align="center" label="数量" width="130">
              <template #default="{ row }">
                <el-input-number v-model="row.qty" :max="20" :min="1" controls-position="right" size="small"
                                 style="width: 100px"/>
              </template>
            </el-table-column>
            <el-table-column align="center" width="70">
              <template #default="{ $index }">
                <el-button :disabled="form.packs.length <= 1" link type="danger" @click="removeRow($index)">删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-button class="cssd-add-row" link type="primary" @click="addRow">新增一行</el-button>
        </div>
      </el-form-item>

      <el-form-item label="送交科室">
        <span class="cssd-dept">{{ form.deptName || '—' }}</span>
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
// 送交科室取当前岗位科室（后端同样按登录科室收口），不开放选择；灭菌方式留空，由供应室推进到灭菌节点时确定。
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {cssdApply, cssdOperationSourceList, cssdTemplateSelectList} from '@/api/cssd';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const formRef = ref(null);
const templateOptions = ref([]);
const sourceOptions = ref([]);
const sourceWarn = ref('');
const submitting = ref(false);
const form = reactive({packs: [], sourceId: null, sourceNo: '', sourceDesc: '', deptName: '', remark: ''});

const emptyRow = () => ({packName: '', qty: 1});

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

const addRow = () => form.packs.push(emptyRow());
const removeRow = (index) => form.packs.splice(index, 1);

// 挂了来源手术就当场提示清点差异：有差异必须核对件数再送交
const onSourceChange = (applyId) => {
  sourceWarn.value = '';
  const s = sourceOptions.value.find((x) => x.applyId === applyId);
  if (!s) return;
  form.sourceNo = s.applyNo || '';
  form.sourceDesc = [s.patientName, s.plannedOperationName].filter(Boolean).join(' ');
  if (Number(s.discrepancyFlag) === 1) {
    sourceWarn.value = `该手术器械清点存在差异：${s.countDiffNote || '未填说明'}，请先核对件数再送交`;
  } else if (s.countStatus === null || s.countStatus === undefined) {
    sourceWarn.value = '该手术尚未建立器械清点单，送交前请确认件数';
  }
};

watch(visible, (open) => {
  if (!open) return;
  Object.assign(form, {
    packs: [emptyRow()], sourceId: null, sourceNo: '', sourceDesc: '',
    deptName: localStorage.getItem('deptName') || '', remark: '',
  });
  sourceWarn.value = '';
  if (!templateOptions.value.length) loadTemplates();
  loadSources();
});

const submit = async () => {
  // 一只包一条条码：数量按行展开成多只包，同一行包名共用
  const packs = [];
  for (const row of form.packs) {
    const name = (row.packName || '').trim();
    if (!name) continue;
    const qty = Math.min(Math.max(Number(row.qty) || 1, 1), 20);
    for (let i = 0; i < qty; i++) packs.push({packName: name});
  }
  if (!packs.length) {
    ElMessage.warning('至少填一只器械包');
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
.cssd-pack-block {
  width: 100%;
}

.cssd-add-row {
  margin-top: 6px;
}

.cssd-dept {
  font-size: 13px;
  color: #303133;
}

.cssd-source-warn {
  color: #e6a23c;
  font-size: 12px;
  line-height: 18px;
}
</style>
