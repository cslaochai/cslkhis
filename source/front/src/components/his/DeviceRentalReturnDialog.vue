<template>
  <el-dialog v-model="visible" append-to-body destroy-on-close title="归还设备" top="10vh" width="760px">
    <div class="mb-3 rounded border border-slate-200 bg-slate-50 px-3 py-2 text-[13px]">
      <span class="font-medium text-slate-800">{{ preset.patientName || '' }}</span>
      <span class="ml-2 text-gray-500">{{ preset.bedNo ? preset.bedNo + ' 床' : '' }} · {{ preset.wardName || '' }}</span>
      <span class="ml-2 text-gray-400">· 归还后设备科验收，验收即解绑回共享池</span>
    </div>

    <el-form label-width="96px" label-position="right">
      <el-form-item label="归还原因">
        <el-input v-model="reason" maxlength="100" placeholder="例：治疗结束，床旁设备归还"/>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border empty-text="该患者当前没有在用的借用设备" size="small">
      <el-table-column label="设备" min-width="196">
        <template #default="{ row }">
          <span v-for="(it, i) in (row.items || [])" :key="it.id" class="text-[13px]">
            <span v-if="i" class="text-gray-300"> / </span>{{ it.equipmentName }}
            <span class="ml-1 text-[12px] text-gray-400">{{ it.deviceNo || '' }}</span>
          </span>
        </template>
      </el-table-column>
      <el-table-column label="单号" prop="orderNo" width="152"/>
      <el-table-column label="发放时间" width="116">
        <template #default="{ row }">{{ fmt(row.issueTime) }}</template>
      </el-table-column>
      <el-table-column label="预计归还" width="116">
        <template #default="{ row }">{{ fmt(row.expectReturnTime) }}</template>
      </el-table-column>
      <el-table-column align="center" label="操作" width="70">
        <template #default="{ row }">
          <el-button :loading="busyId === row.id" link type="primary" @click="doReturn(row)">归还</el-button>
        </template>
      </el-table-column>
    </el-table>

    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 临床侧「归还设备」弹框。
 *
 * 入口在住院护士执行站患者条：护士拔掉床旁泵就还，不必等设备科来收。
 * 只列该患者「使用中」的借用单（待验收以后的已经还过，不重复处理）。
 *
 * 归还 = POST /iot/deviceRental/return（单据进待验收、设备暂时仍绑着），
 * 设备科在设备租借页验收才解绑回共享池；到点未还的单由后端定时任务自动走完这两步。
 */
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {deviceRentalInUseByAdmission, deviceRentalReturn} from '@/api/deviceRental';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  /** 由调用方带入：admissionId/patientName/bedNo/wardName */
  preset: {type: Object, default: () => ({})},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const rows = ref([]);
const loading = ref(false);
const busyId = ref(null);
const reason = ref('');

/** 后端 LocalDateTime 出参是 ISO（2026-12-18T11:32:00）：去掉 T 再截到分 */
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(5, 16) : '—');

const load = async () => {
  if (!props.preset.admissionId) {
    rows.value = [];
    return;
  }
  loading.value = true;
  try {
    const res = await deviceRentalInUseByAdmission(String(props.preset.admissionId));
    rows.value = res.data || [];
  } catch (e) {
    console.error('查询在用设备失败', e);
    rows.value = [];
    ElMessage.error(e?.response?.data?.message || e?.message || '在用设备查询失败');
  } finally {
    loading.value = false;
  }
};

const doReturn = async (row) => {
  if (!reason.value.trim()) {
    ElMessage.warning('请填归还原因（设备科按原因登记回收）');
    return;
  }
  busyId.value = row.id;
  try {
    await deviceRentalReturn({id: row.id, reason: reason.value.trim()});
    ElMessage.success(`已申请归还 ${row.orderNo}，设备科验收后回共享池`);
    rows.value = rows.value.filter(r => r.id !== row.id);
    emit('saved');
  } catch (e) {
    console.error('申请归还失败', e);
    ElMessage.error(e?.response?.data?.message || e?.message || '归还失败');
  } finally {
    busyId.value = null;
  }
};

watch(() => props.modelValue, (v) => {
  if (v) {
    reason.value = '治疗结束，床旁设备归还';
    load();
  }
});
</script>
