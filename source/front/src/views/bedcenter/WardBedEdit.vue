<template>
  <el-dialog v-model="visible" :title="form.bedId ? '编辑床位' : '新增床位'" width="560px">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="84px" size="small">
      <el-form-item label="所属房间" prop="roomId">
        <el-select v-model="form.roomId" class="!w-full" filterable placeholder="选择房间">
          <el-option v-for="r in rooms" :key="r.id" :label="roomLabel(r)" :value="r.id"/>
        </el-select>
      </el-form-item>
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="床位号">
          <el-input v-model="form.bedNo" maxlength="16" placeholder="留空自动生成"/>
        </el-form-item>
        <el-form-item label="床型">
          <el-select v-model="form.bedType" class="!w-full">
            <el-option label="普通" value="normal"/>
            <el-option label="抢救" value="RESCUE"/>
            <el-option label="留观" value="OBSERVE"/>
            <el-option label="重症 ICU" value="ICU"/>
            <el-option label="特需 VIP" value="VIP"/>
          </el-select>
        </el-form-item>
      </div>
      <el-form-item label="床位状态">
        <el-radio-group v-model="form.bedStatus" :disabled="occupied">
          <el-radio v-for="s in statusOptions" :key="s.value" :value="s.value">{{ s.label }}</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" maxlength="500" show-word-limit type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :loading="submitting" type="primary" @click="submit">保存</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 床位编辑（挂在房间下）。床号留空由后端按「房间号-床序」生成；
 * 「占用」是入院分床的业务事实，手工只在维修/空闲/锁定之间切。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {upsertWardBed} from '@/api/wardRoom';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  wardId: {type: [String, Number], default: null},
  // 默认房间（点行内「加床」时带出）
  roomId: {type: [String, Number], default: null},
  // 同病区房间清单（换房间用）
  rooms: {type: Array, default: () => []},
  // 编辑行（空=新增）
  row: {type: Object, default: null},
});

const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const formRef = ref();
const submitting = ref(false);

const emptyForm = () => ({
  bedId: null,
  wardId: props.wardId,
  roomId: props.roomId,
  bedNo: '',
  bedType: 'normal',
  bedStatus: 1,
  remark: '',
});
const form = reactive(emptyForm());

const occupied = computed(() => Number(form.bedStatus) === 2);

/** 已占用的床位不允许再选「占用」以外的切换路径，其余三态可选 */
const statusOptions = computed(() => {
  const all = [
    {value: 1, label: '空闲'},
    {value: 0, label: '维修'},
    {value: 3, label: '锁定'},
    {value: 2, label: '占用'},
  ];
  return occupied.value ? all : all.filter((s) => s.value !== 2);
});

const rules = {
  roomId: [{required: true, message: '请选择房间', trigger: 'change'}],
};

const roomLabel = (r) => `${r.roomNo}${r.roomName ? ` ${r.roomName}` : ''}`;

watch(visible, (v) => {
  if (!v) return;
  Object.assign(form, emptyForm());
  if (props.row) {
    Object.assign(form, {
      bedId: props.row.bedId,
      wardId: props.wardId,
      roomId: props.row.roomId ?? props.roomId,
      bedNo: props.row.bedNo || '',
      bedType: props.row.bedType || 'normal',
      bedStatus: props.row.bedStatus ?? 1,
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
    await upsertWardBed({
      bedId: form.bedId,
      wardId: form.wardId,
      roomId: form.roomId,
      bedNo: form.bedNo ? form.bedNo.trim() : null,
      bedType: form.bedType,
      bedStatus: form.bedStatus,
      remark: form.remark,
    });
    ElMessage.success('床位已保存');
    visible.value = false;
    emit('saved');
  } catch (e) {
    ElMessage.error(e?.message || '保存失败');
  } finally {
    submitting.value = false;
  }
};
</script>
