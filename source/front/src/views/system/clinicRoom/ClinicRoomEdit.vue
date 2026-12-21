<template>
  <!-- 新增与编辑共用一张表单（后端同一个 upsert，row 为空走新增） -->
  <!-- append-to-body：从科室管理的诊室弹窗里再开这一层，不挂到 body 会被内层弹窗遮罩吃掉点击 -->
  <el-dialog v-model="visible" append-to-body :title="formData.id ? '编辑诊室' : '新增诊室'" width="600px">
    <el-form ref="formRef" :model="formData" :rules="rules" label-width="100px">
      <el-form-item label="诊室编号" prop="code">
        <!-- 编号是科室内部顺序号：A01、A02…，按科室已有房间往下接；可手改 -->
        <el-input v-model="formData.code" placeholder="自动生成，如 A01"/>
      </el-form-item>
      <el-form-item label="诊室名称" prop="name">
        <el-input v-model="formData.name" placeholder="请输入诊室名称"/>
      </el-form-item>
      <el-form-item label="地理位置" prop="location">
        <el-input v-model="formData.location" placeholder="如：门诊楼A座3层"/>
      </el-form-item>
      <el-form-item label="所属科室" prop="deptId">
        <!-- 预填当前科室，但允许改：历史上有诊室没挂科室、或挂错了，维护时就地纠正 -->
        <DeptTreeSelect v-model="formData.deptId" mode="ORG" scope="ALL" width="100%" placeholder="请选择科室"/>
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-radio-group v-model="formData.status">
          <el-radio :value="1">启用</el-radio>
          <el-radio :value="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="备注" prop="remark">
        <el-input v-model="formData.remark" :rows="3" placeholder="如：靠窗、配备B超机等" type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button v-perm="'org:clinicRoom:add'" :loading="submitLoading" type="primary" @click="handleSubmit">
        确定
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script lang="js" setup>
import {computed, reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {createClinicRoom, getClinicRoomDetail, getClinicRoomList, updateClinicRoom} from '@/api/system'
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 编辑传入当前行；为空表示新增
  row: {type: Object, default: null},
  // 新增时的默认所属科室（从科室管理进来带当前科室），只是预填，允许改
  defaultDeptId: {type: [String, Number], default: null},
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const submitLoading = ref(false)
const formRef = ref(null)
const formData = reactive({
  id: null,
  name: '',
  code: '',
  location: '',
  deptId: null,
  status: 1,
  remark: '',
})

const rules = {
  name: [
    {required: true, message: '请输入诊室名称', trigger: 'blur'},
  ],
  code: [
    {required: true, message: '请输入诊室编号', trigger: 'blur'},
  ],
  location: [
    {required: true, message: '请输入地理位置', trigger: 'blur'},
  ],
  deptId: [
    {required: true, message: '请选择所属科室', trigger: 'change'},
  ],
}

const resetForm = () => {
  formData.id = null
  formData.name = ''
  formData.code = ''
  formData.location = ''
  // 预填默认科室（从科室管理进来就是当前科室），仍可改选
  formData.deptId = props.defaultDeptId == null ? null : String(props.defaultDeptId)
  formData.status = 1
  formData.remark = ''
}

watch(visible, async (open) => {
  if (!open) return
  resetForm()
  if (!props.row) {
    // 新增：按当前科室已有房间接着编号（A01、A02…）
    formData.code = await nextCode(formData.deptId)
    return
  }
  try {
    const res = await getClinicRoomDetail(props.row.id)
    if (res.code === 200) {
      Object.assign(formData, res.data)
    }
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
})

/** 编号自动生成：取该科室已用过的 A## 最大号 +1（一诊室 A01、二诊室 A02…） */
const nextCode = async (deptId) => {
  if (!deptId)
    return '';
  try {
    const res = await getClinicRoomList({deptId, pageNum: 1, pageSize: 200});
    const list = res.data?.records || [];
    let max = 0;
    for (const r of list) {
      const m = /^A(\d{1,3})$/i.exec(String(r.code || '').trim());
      if (m)
        max = Math.max(max, Number(m[1]));
    }
    return `A${String(max + 1).padStart(2, '0')}`;
  } catch (error) {
    console.error('生成诊室编号失败:', error);
    return '';
  }
};

// 新增态换所属科室：编号跟着重算（已经手改过的非 A## 编号不动）
watch(() => formData.deptId, async (v) => {
  if (formData.id || !visible.value)
    return;
  if (formData.code && !/^A\d{1,3}$/i.test(formData.code))
    return;
  formData.code = await nextCode(v);
});

const handleSubmit = async () => {
  if (!formRef.value) return

  try {
    await formRef.value.validate()
  } catch {
    return
  }

  submitLoading.value = true
  try {
    let res
    if (formData.id) {
      res = await updateClinicRoom(formData)
    } else {
      res = await createClinicRoom(formData)
    }

    if (res.code === 200) {
      ElMessage.success(formData.id ? '修改成功' : '新增成功')
      visible.value = false
      emit('saved')
    } 
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    submitLoading.value = false
  }
}
</script>
