<template>
  <el-dialog v-model="visible" destroy-on-close title="换床" width="520px">
    <el-form label-width="100px">
      <el-form-item label="病区">
        <el-input :model-value="transferForm.wardName" disabled/>
      </el-form-item>
      <el-form-item label="目标床位" required>
        <el-select v-model="transferForm.newBedId" class="!w-full" placeholder="本区空闲床位">
          <el-option v-for="b in transferBeds" :key="b.bedId" :label="b.bedNo" :value="b.bedId"/>
        </el-select>
        <p v-if="!transferBeds.length" class="mt-1 text-xs text-rose-500">该病区没有其他空闲床位</p>
      </el-form-item>
      <el-form-item label="换床原因">
        <el-input v-model="transferForm.reason" maxlength="100" placeholder="如 病情变化需调至监护床位"
                  show-word-limit/>
      </el-form-item>
    </el-form>
    <div class="rounded-lg bg-slate-50 p-3 text-xs text-slate-500">
      只能在同一科室内部换床；跨科室属于「转科」，走转科流程并需要重新确定主管医师。
      <span class="text-amber-600">
        目标床位若属于另一个医疗组（包床配置），会先弹一次差异确认：确认后床位与主管医师/责任护士一起转到该组，
        这种换床必须填写原因。
      </span>
    </div>
    <template #footer>
      <el-button v-perm="'ipd:inpatient:edit'" :loading="transferLoading" type="primary" @click="submitTransfer">
        确认换床
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {getInpatientBedList, transferInpatientBed} from '@/api/inpatient';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 当前住院列表行：取 admissionId / wardId / wardName / bedId
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

/**
 * 跨医疗组换床的二次确认业务码（与后端 InpatientTransferConst.TEAM_CONFIRM_CODE 一致）。
 * 服务端已经算清「换到哪个组、会改谁」，先把差异讲给操作员，同意后带 changeTeam=true 重发。
 */
const TEAM_CONFIRM_CODE = 409;

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const transferLoading = ref(false);
const transferBeds = ref([]);
const transferForm = reactive({admissionId: '', newBedId: null, reason: '', wardName: ''});

watch(visible, async (open) => {
  if (!open)
    return;
  const row = props.row || {};
  transferForm.admissionId = row.admissionId;
  transferForm.newBedId = null;
  transferForm.reason = '';
  transferForm.wardName = row.wardName || '';
  transferBeds.value = [];
  try {
    const res = await getInpatientBedList({wardId: row.wardId, bedStatus: 1});
    // 后端规则：只能同科室换床，且不能换到原床位，这里先把原床位剔掉
    transferBeds.value = (res.data || []).filter((b) => String(b.bedId) !== String(row.bedId));
  } catch { /* 忽略 */
  }
});

// 静默发起：错误由本弹框按业务码分别处理（409 要弹确认，其余直接提示），不留全局 toast 叠两层
const submit = (changeTeam) => transferInpatientBed({...transferForm, changeTeam}, {silent: true});

const done = (message) => {
  ElMessage.success(message);
  visible.value = false;
  emit('saved');
};

const submitTransfer = async () => {
  if (!transferForm.newBedId) {
    ElMessage.warning('请选择目标床位');
    return;
  }
  transferLoading.value = true;
  try {
    await submit(false);
    done('换床成功');
  } catch (e) {
    if (e?.code === TEAM_CONFIRM_CODE) {
      transferLoading.value = false;
      const confirmed = await ElMessageBox.confirm(e.message, '跨医疗组换床', {
        type: 'warning',
        confirmButtonText: '确认换床并转组',
        cancelButtonText: '取消',
      }).then(() => true).catch(() => false);
      if (!confirmed)
        return;
      transferLoading.value = true;
      try {
        await submit(true);
        done('换床完成，主管医师与责任护士已按新组重建');
      } catch (err) {
        ElMessage.error(err?.message || '换床失败');
      }
      return;
    }
    // 单床不可用、跨科、缺原因这些业务拒绝：后端 message 已经是给人看的原话
    console.error(e);
    ElMessage.error(e?.message || '换床失败');
  } finally {
    transferLoading.value = false;
  }
};
</script>
