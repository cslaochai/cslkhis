<template>
  <!-- 详情弹框 -->
  <el-dialog v-model="visible" data-testid="order-detail-drawer" title="订单详情" top="4vh" width="760px">
    <template v-if="detail">
      <el-descriptions :column="2" border class="mb-4" size="small">
        <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="类型">{{ detail.bizTypeText }}</el-descriptions-item>
        <el-descriptions-item label="供应商">{{ detail.supplierName || '' }}</el-descriptions-item>
        <el-descriptions-item label="下单时间">{{ detail.orderTime }}</el-descriptions-item>
        <el-descriptions-item label="总额">{{ formatMoney(detail.totalAmount) }}</el-descriptions-item>
        <el-descriptions-item :label="equipment ? '验收状态' : '收货状态'">
          <el-tag :type="receiptTagType(detail)">{{ receiptText(detail) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="审批状态">
          <el-tag :type="approvalTagType(detail.approvalStatus)">{{ approvalText(detail.approvalStatus) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="创建人">{{ detail.createBy || '' }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ detail.remark || '' }}</el-descriptions-item>
      </el-descriptions>

      <!-- 药品明细 -->
      <el-table v-if="!equipment" :data="detail.items || []" border size="small">
        <el-table-column label="药品" min-width="140" prop="drugName" show-overflow-tooltip/>
        <el-table-column label="规格" prop="specification" width="110"/>
        <el-table-column label="批号" prop="batchNo" width="100"/>
        <el-table-column label="效期至" prop="expiryDate" width="100"/>
        <el-table-column align="right" label="数量" prop="quantity" width="70"/>
        <el-table-column align="right" label="单价" width="90">
          <template #default="{ row }">{{ formatMoney(row.unitPrice) }}</template>
        </el-table-column>
        <el-table-column align="right" label="金额" width="100">
          <template #default="{ row }">{{ formatMoney(row.amount) }}</template>
        </el-table-column>
      </el-table>

      <!-- 设备明细：按台管理，没有批号/效期，多出验收进度 -->
      <el-table v-else :data="detail.equipmentItems || []" border size="small">
        <el-table-column label="设备" min-width="140" prop="equipmentName" show-overflow-tooltip/>
        <el-table-column label="品牌/型号" min-width="120">
          <template #default="{ row }">{{ [row.brand, row.model].filter(Boolean).join(' / ') || '—' }}</template>
        </el-table-column>
        <el-table-column label="类别" width="100">
          <template #default="{ row }">{{ categoryText(row.category) }}</template>
        </el-table-column>
        <el-table-column align="center" label="台数" prop="quantity" width="70"/>
        <el-table-column align="center" label="已验收" prop="receivedQty" width="80"/>
        <el-table-column align="right" label="单价" width="100">
          <template #default="{ row }">{{ formatMoney(row.unitPrice) }}</template>
        </el-table-column>
        <el-table-column align="right" label="金额" width="110">
          <template #default="{ row }">{{ formatMoney(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="拟用科室" min-width="110" prop="deptName"/>
        <el-table-column label="保修" width="70">
          <template #default="{ row }">{{ row.warrantyMonths != null ? `${row.warrantyMonths} 月` : '—' }}</template>
        </el-table-column>
      </el-table>

      <!-- 审批流转：审批走工作流引擎，发起/待办/通过/驳回全部留痕，这里只读展示 -->
      <div v-if="history.length" class="mt-4">
        <div class="mb-2 text-sm font-medium">审批流转</div>
        <el-timeline>
          <el-timeline-item v-for="(h, i) in history" :key="i" :timestamp="h.createTime" placement="top">
            <div class="text-sm">
              {{ h.nodeName || '—' }} · {{ actionText(h.action) }}
              <span v-if="h.approverName" class="text-gray-500">（{{ h.approverName }}）</span>
            </div>
            <div v-if="h.message" class="text-xs text-gray-500">{{ h.message }}</div>
          </el-timeline-item>
        </el-timeline>
      </div>
    </template>
    <!-- 统一待办在这里塞「通过/驳回」，不必关掉详情回列表再点 -->
    <template v-if="$slots.actions" #footer>
      <slot name="actions"/>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 采购订单详情弹框 —— 从 views/pharmacy/PurchaseOrderView.vue 抽出（只读）
 *
 * 一张单只装一种类型：bizType=3 走设备明细（台数/验收进度/保修），其余走药品明细（批号/效期）。
 * 到货口径两条链：药品看入库单派生字段（inboundDone / inboundNo），设备看明细验收台数
 * （equipReceivedQty / equipTotalQty）。语义判定单点 lib/purchase.js。
 */
import { computed, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { getPurchaseOrderDetail } from '@/api/purchase';
import { flowByBusinessId, flowHistory } from '@/api/workflow';
import { dictLabelText, formatMoney } from '@/lib/utils';
import { approvalTagType, isEquipmentOrder, receiptTagType, receiptText } from '@/lib/purchase';

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  orderId: { type: [Number, String], default: null },
  approvalDict: { type: Array, default: () => [] },
  categoryDict: { type: Array, default: () => [] },
});
const emit = defineEmits(['update:modelValue']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const approvalText = (v) => dictLabelText(props.approvalDict, v);
const categoryText = (v) => {
  const hit = (props.categoryDict || []).find((d) => Number(d.dictValue) === Number(v));
  return hit ? hit.dictLabel : (v == null ? '' : `未知(${v})`);
};
const detail = ref(null);
const equipment = computed(() => isEquipmentOrder(detail.value));

// 审批流转历史：按业务单据ID找最新一轮实例，再取该实例的历史节点
const history = ref([]);
const ACTION_TEXT = {
  START: '发起', TASK: '生成待办', PASS: '通过', REJECT: '驳回',
  CANCELED: '终止', AUTO: '自动处理', APPROVED: '流程通过', REJECTED: '流程驳回',
};
const actionText = (a) => ACTION_TEXT[a] || a || '';

const loadHistory = async (orderId) => {
  history.value = [];
  try {
    const res = await flowByBusinessId(String(orderId));
    // 后端按创建时间倒序返回，第一条即最新一轮（改单重提会是新一轮实例）
    const instance = (res?.data || [])[0];
    if (!instance)
      return;
    const his = await flowHistory(instance.id);
    history.value = his?.data || [];
  } catch (e) {
    console.error('加载审批流转失败', e);
  }
};

const load = async (orderId) => {
  try {
    const res = await getPurchaseOrderDetail(orderId);
    if (res.code === 200 && res.data && typeof res.data === 'object') {
      detail.value = res.data;
      detail.value.bizTypeText = isEquipmentOrder(res.data) ? '设备采购' : '药品采购';
    } else if (res.code === 200) {
      ElMessage.warning('单据已不存在（可能已作废或已被清理）');
    }
  } catch (e) {
    console.error(e);
  }
};

watch(() => props.modelValue, (v) => {
  if (v && props.orderId) {
    load(props.orderId);
    loadHistory(props.orderId);
  }
});

defineExpose({ reload: () => props.orderId && load(props.orderId) });
</script>