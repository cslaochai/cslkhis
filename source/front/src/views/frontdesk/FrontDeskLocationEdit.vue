<template>
  <el-dialog
      :model-value="modelValue"
      :title="row?.id ? '修改位置指引' : '新增位置指引'"
      width="620px"
      @update:model-value="(v) => emit('update:modelValue', v)"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
      <el-form-item label="地点名称" prop="locationName">
        <el-input v-model="form.locationName" maxlength="100" placeholder="如：医学影像科（CT/磁共振）"/>
      </el-form-item>
      <el-form-item label="位置类别" prop="locationType">
        <el-select v-model="form.locationType" class="!w-full" placeholder="选择类别">
          <el-option v-for="t in LOCATION_TYPES" :key="t.value" :label="t.label" :value="t.value"/>
        </el-select>
      </el-form-item>
      <el-form-item label="速查别名">
        <el-input v-model="form.locationAlias" maxlength="200" placeholder="逗号分隔，如：CT,放射,影像"/>
      </el-form-item>
      <div class="grid grid-cols-3 gap-x-3">
        <el-form-item label="楼栋">
          <el-input v-model="form.building" maxlength="50" placeholder="门诊楼"/>
        </el-form-item>
        <el-form-item label="楼层">
          <el-input v-model="form.floor" maxlength="20" placeholder="2F"/>
        </el-form-item>
        <el-form-item label="房间号">
          <el-input v-model="form.roomNo" maxlength="50" placeholder="201-203"/>
        </el-form-item>
      </div>
      <el-form-item label="路线指引">
        <el-input v-model="form.routeTip" :rows="2" maxlength="500" placeholder="从门诊大厅怎么走"
                  show-word-limit type="textarea"/>
      </el-form-item>
      <el-form-item label="服务时间">
        <el-input v-model="form.serviceTime" maxlength="100" placeholder="08:00-12:00 14:30-17:30"/>
      </el-form-item>
      <div class="grid grid-cols-2 gap-x-3">
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="form.sortNo" :min="0" :max="9999" class="!w-full"/>
        </el-form-item>
      </div>
      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" maxlength="500" placeholder="选填" show-word-limit
                  type="textarea"/>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button :loading="saving" type="primary" @click="submit">保存</el-button>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {saveLocation} from '@/api/frontdesk';

const LOCATION_TYPES = [
  {value: 1, label: '临床科室'},
  {value: 2, label: '检查/检验'},
  {value: 3, label: '收费/服务窗口'},
  {value: 4, label: '药房'},
  {value: 5, label: '病区'},
  {value: 6, label: '其他'},
];

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const formRef = ref();
const saving = ref(false);
const form = reactive({});

const rules = {
  locationName: [{required: true, message: '请填写地点名称', trigger: 'blur'}],
  locationType: [{required: true, message: '请选择位置类别', trigger: 'change'}],
};

const reset = () => {
  const r = props.row || {};
  Object.assign(form, {
    id: r.id || undefined,
    locationName: r.locationName || '',
    locationAlias: r.locationAlias || '',
    locationType: r.locationType || 1,
    building: r.building || '',
    floor: r.floor || '',
    roomNo: r.roomNo || '',
    routeTip: r.routeTip || '',
    serviceTime: r.serviceTime || '',
    status: r.status ?? 1,
    sortNo: r.sortNo ?? 0,
    remark: r.remark || '',
  });
  formRef.value?.clearValidate();
};

watch(() => props.modelValue, (v) => {
  if (v) reset();
});

const submit = async () => {
  await formRef.value.validate();
  saving.value = true;
  try {
    const res = await saveLocation({
      id: form.id,
      locationName: form.locationName.trim(),
      locationAlias: form.locationAlias || undefined,
      locationType: form.locationType,
      building: form.building || undefined,
      floor: form.floor || undefined,
      roomNo: form.roomNo || undefined,
      routeTip: form.routeTip || undefined,
      serviceTime: form.serviceTime || undefined,
      status: form.status,
      sortNo: form.sortNo,
      remark: form.remark || undefined,
    });
    ElMessage.success(res.message || '保存成功');
    emit('update:modelValue', false);
    emit('saved');
  } catch { /* 错误已由全局拦截器提示 */ } finally {
    saving.value = false;
  }
};
</script>
