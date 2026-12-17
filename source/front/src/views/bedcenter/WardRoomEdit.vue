<template>
  <el-dialog v-model="visible" :title="form.id ? '编辑房间' : '新增房间'" width="600px">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="88px" size="small">
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="房间号" prop="roomNo">
          <el-input v-model="form.roomNo" maxlength="16" placeholder="如 101"/>
        </el-form-item>
        <el-form-item label="房间类型" prop="roomType">
          <el-select v-model="form.roomType" class="!w-full">
            <el-option v-for="t in ROOM_TYPES" :key="t.value" :label="t.label" :value="t.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="房间名称">
          <el-input v-model="form.roomName" maxlength="64" placeholder="如 三人间（可不填）"/>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="form.sortNo" :min="1" :precision="0" :step="1" class="!w-full"
                           controls-position="right" placeholder="留空排到末尾"/>
        </el-form-item>
      </div>
      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" maxlength="500" show-word-limit type="textarea"/>
      </el-form-item>
      <div class="text-xs text-gray-500 leading-5">
        门牌上的责任医师 / 责任护士由房间内在院患者的管床关系自动汇总，此处不配人。
      </div>
    </el-form>
    <template #footer>
      <el-button :loading="submitting" type="primary" @click="submit">保存</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 病室编辑（新增与修改同一组件；表单态、校验、提交都在这里，父页面只控显隐）
 * 房间只承载空间属性；责任人属于患者，不在房间上存值。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {upsertWardRoom} from '@/api/wardRoom';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 所属病区（必传，父页面已选）
  wardId: {type: [String, Number], default: null},
  // 编辑行（空=新增）
  row: {type: Object, default: null},
});

const emit = defineEmits(['update:modelValue', 'saved']);

const ROOM_TYPES = [
  {value: 1, label: '单人间'},
  {value: 2, label: '双人间'},
  {value: 3, label: '三人间'},
  {value: 4, label: '四人间及以上'},
  {value: 5, label: '隔离间'},
];

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const formRef = ref();
const submitting = ref(false);

const emptyForm = () => ({
  id: null,
  wardId: props.wardId,
  roomNo: '',
  roomName: '',
  roomType: 3,
  sortNo: null,
  status: 1,
  remark: '',
});
const form = reactive(emptyForm());

const rules = {
  roomNo: [{required: true, message: '请填写房间号', trigger: 'blur'}],
  roomType: [{required: true, message: '请选择房间类型', trigger: 'change'}],
};

watch(visible, (v) => {
  if (!v) return;
  Object.assign(form, emptyForm());
  if (props.row) {
    Object.assign(form, {
      id: props.row.id,
      wardId: props.row.wardId ?? props.wardId,
      roomNo: props.row.roomNo || '',
      roomName: props.row.roomName || '',
      roomType: props.row.roomType ?? 3,
      sortNo: props.row.sortNo ?? null,
      status: props.row.status ?? 1,
      remark: props.row.remark || '',
    });
  }
  formRef.value?.clearValidate();
});

const submit = async () => {
  const ok = await formRef.value.validate().catch(() => false);
  if (!ok) return;
  submitting.value = true;
  try {
    await upsertWardRoom({
      id: form.id,
      wardId: form.wardId,
      roomNo: form.roomNo.trim(),
      roomName: form.roomName,
      roomType: form.roomType,
      sortNo: form.sortNo,
      status: form.status,
      remark: form.remark,
    });
    ElMessage.success('房间已保存');
    visible.value = false;
    emit('saved');
  } catch (e) {
    ElMessage.error(e?.message || '保存失败');
  } finally {
    submitting.value = false;
  }
};
</script>
