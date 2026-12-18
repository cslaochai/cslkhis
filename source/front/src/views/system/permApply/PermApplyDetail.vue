<template>
  <!-- 详情只读：行点击/详情按钮打开，点遮罩可关 -->
  <el-dialog v-model="visible" title="权限申请详情" width="560px">
    <el-descriptions v-loading="loading" :column="1" border size="small">
      <el-descriptions-item label="申请单号">{{ detail.applyNo || '—' }}</el-descriptions-item>
      <el-descriptions-item label="状态">{{ detail.statusLabel || '—' }}</el-descriptions-item>
      <el-descriptions-item label="被授权员工">{{ detail.employeeName || '—' }}</el-descriptions-item>
      <el-descriptions-item label="授权岗位">
        {{ detail.deptName || '—' }} / {{ detail.roleName || '—' }}
      </el-descriptions-item>
      <el-descriptions-item label="有效期">
        {{ detail.validFrom || '—' }} 至 {{ detail.validUntil || '—' }}
      </el-descriptions-item>
      <el-descriptions-item label="申请理由">{{ detail.reason || '—' }}</el-descriptions-item>
      <el-descriptions-item label="申请人">
        {{ detail.createBy || '—' }} · {{ detail.createTime || '—' }}
      </el-descriptions-item>
      <el-descriptions-item label="审批人">
        {{ detail.approverName || '—' }} · {{ detail.approveTime || '—' }}
      </el-descriptions-item>
      <el-descriptions-item label="审批意见">{{ detail.approveRemark || '—' }}</el-descriptions-item>
      <el-descriptions-item label="回收时间">{{ detail.recycleTime || '—' }}</el-descriptions-item>
    </el-descriptions>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script lang="js" setup>
import {computed, ref, watch} from 'vue'
import {getPermApplyDetail} from '@/api/permApply'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [String, Number], default: null},
})
const emit = defineEmits(['update:modelValue'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const loading = ref(false)
const detail = ref({})

watch(visible, async (open) => {
  if (!open || !props.id) return
  loading.value = true
  detail.value = {}
  try {
    const res = await getPermApplyDetail(props.id)
    if (res.code === 200) {
      detail.value = res.data || {}
    }
  } catch (error) {
    console.error('加载申请单详情失败', error)
  } finally {
    loading.value = false
  }
})
</script>