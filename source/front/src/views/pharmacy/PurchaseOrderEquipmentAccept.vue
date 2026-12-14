<template>
  <!-- 设备验收：一台序列号 = 一台设备台账 -->
  <el-dialog v-model="visible" data-testid="equipment-accept-dialog" title="设备验收（按序列号建台账）" top="6vh"
             width="900px">
    <div class="mb-3 text-xs text-slate-500">
      订单 <span class="font-medium text-slate-700">{{ order?.orderNo }}</span>
      · 验收后自动为每台设备建设备台账（一机一号），物流机器人同步进物联网接入台账；设备不进入库单、不进库存批次。
    </div>

    <el-table :data="rows" border size="small">
      <el-table-column label="设备" min-width="150" prop="equipmentName" show-overflow-tooltip/>
      <el-table-column label="型号" prop="model" width="120"/>
      <el-table-column align="center" label="采购台数" prop="quantity" width="90"/>
      <el-table-column align="center" label="已验收" prop="receivedQty" width="80"/>
      <el-table-column align="center" label="剩余" width="70">
        <template #default="{ row }">{{ Number(row.quantity || 0) - Number(row.receivedQty || 0) }}</template>
      </el-table-column>
      <el-table-column label="本次验收序列号（一行一个；也可逗号分隔）" min-width="280">
        <template #default="{ row }">
          <el-input v-model="row.serialText" :disabled="Number(row.receivedQty || 0) >= Number(row.quantity || 0)"
                    :rows="2" placeholder="如 SN20261214001" type="textarea"/>
          <div class="mt-1 text-xs" :class="serialCount(row) > remain(row) ? 'text-red-500' : 'text-slate-400'">
            本次 {{ serialCount(row) }} 台 / 剩余 {{ remain(row) }} 台
          </div>
        </template>
      </el-table-column>
    </el-table>

    <template #footer>
      <el-button v-perm="'asset:equipment:add'" :loading="saving" type="primary" @click="submit">确认验收</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 设备验收弹窗：按序列号逐台建设备台账
 *
 * 为什么不是「填个数量点确认」：设备是一机一号的实物资产，台账必须能对到那一台机器（维修、报废、计量都按序列号走）。
 * 分批到货支持：每行可以只填本次到的那几台，剩余台数留在单上，验收进度由 received_qty / quantity 派生。
 */
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {acceptEquipment, getPurchaseOrderDetail} from '@/api/purchase';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  order: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'done']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const rows = ref([]);
const saving = ref(false);

const remain = (row) => Math.max(0, Number(row.quantity || 0) - Number(row.receivedQty || 0));
const serialCount = (row) => splitSerials(row.serialText).length;

/** 序列号支持换行/英文逗号/中文逗号/空格分隔 */
function splitSerials(text) {
  return String(text || '')
      .split(/[\n,，;；\s]+/)
      .map((s) => s.trim())
      .filter(Boolean);
}

const load = async (orderId) => {
  try {
    const res = await getPurchaseOrderDetail(orderId);
    if (res.code !== 200 || !res.data) {
      ElMessage.error(res.message || '加载订单明细失败');
      return;
    }
    rows.value = (res.data.equipmentItems || []).map((x) => ({
      detailId: x.id,
      equipmentName: x.equipmentName,
      model: x.model,
      quantity: Number(x.quantity || 0),
      receivedQty: Number(x.receivedQty || 0),
      serialText: '',
    }));
  } catch (e) {
    console.error(e);
  }
};

const submit = async () => {
  const items = rows.value
      .map((r) => ({detailId: r.detailId, serialNos: splitSerials(r.serialText)}))
      .filter((i) => i.serialNos.length > 0);
  if (!items.length) {
    ElMessage.warning('请至少录入一台设备的序列号');
    return;
  }
  for (const r of rows.value) {
    if (serialCount(r) > remain(r)) {
      ElMessage.warning(`「${r.equipmentName}」本次录入超过剩余台数`);
      return;
    }
  }
  // 跨行的序列号也不能重复（同一台机器贴两个号会凭空多出一台账）
  const all = items.flatMap((i) => i.serialNos);
  if (new Set(all).size !== all.length) {
    ElMessage.warning('序列号有重复，请检查');
    return;
  }
  saving.value = true;
  try {
    const res = await acceptEquipment({orderId: props.order?.orderId, items});
    if (res.code === 200) {
      ElMessage.success(`验收完成，已建 ${res.data || 0} 台设备台账`);
      visible.value = false;
      emit('done');
    }
  } catch (e) {
    console.error(e);
  } finally {
    saving.value = false;
  }
};

watch(() => props.modelValue, (v) => {
  if (v && props.order?.orderId)
    load(props.order.orderId);
});
</script>