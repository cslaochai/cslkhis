<template>
  <!-- 套餐详情：只读展示（编辑走 CheckupPackageEdit，详情里不提供任何写操作） -->
  <el-dialog v-model="visible" :title="`体检套餐 — ${detail?.packageName || ''}`" width="860px">
    <div v-if="detail" v-loading="loading">
      <el-descriptions :column="3" border size="small">
        <el-descriptions-item label="套餐名称">{{ detail.packageName }}</el-descriptions-item>
        <el-descriptions-item label="适用性别">{{ genderText(detail.genderLimit) }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="Number(detail.status) === 1 ? 'success' : 'info'" size="small">
            {{ Number(detail.status) === 1 ? '启用' : '停用' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="审核状态">
          <el-tag :type="reviewTagType(detail.reviewStatus)" size="small">
            {{ detail.reviewStatusText || reviewText(detail.reviewStatus) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="提交审核">
          {{ detail.submitBy ? `${detail.submitBy} ${detail.submitTime || ''}` : '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="审批">
          {{ detail.approveBy ? `${detail.approveBy} ${detail.approveTime || ''}` : '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="项目原价合计(元)">{{ money(detail.listPrice) }}</el-descriptions-item>
        <el-descriptions-item label="套餐价(元)">{{ money(detail.price) }}</el-descriptions-item>
        <el-descriptions-item label="折扣率">{{ discountText(detail.discountRate) }}</el-descriptions-item>
        <el-descriptions-item label="最低折扣率">{{ floorText(detail.floorRate) }}</el-descriptions-item>
        <el-descriptions-item label="价格底线(元)">{{ money(detail.floorPrice) }}</el-descriptions-item>
        <el-descriptions-item label="项目数">{{ (detail.items || []).length }}</el-descriptions-item>
        <el-descriptions-item :span="3" label="说明">{{ detail.description || '' }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.approveOpinion" :span="3" label="审批意见">
          {{ detail.approveOpinion }}
        </el-descriptions-item>
        <el-descriptions-item :span="3" label="备注">{{ detail.remark || '' }}</el-descriptions-item>
      </el-descriptions>

      <!-- 原价是保存套餐时的快照，目录调价不回刷：实时比对后在此提示 -->
      <el-alert v-if="detail.priceOutdated" class="mt-3" :closable="false" show-icon type="warning"
                :title="`项目原价已过期：当前目录价合计 ￥${money(detail.currentListPrice)}，原价快照 ￥${money(detail.listPrice)}。编辑保存后明细金额与套餐价将按现行目录价重算，并回到草稿重新审批。`"/>

      <el-table :data="detail.items || []" border class="mt-3" max-height="360" size="small">
        <el-table-column label="项目名称" min-width="180" prop="itemName" show-overflow-tooltip/>
        <el-table-column label="项目编码" prop="itemCode" width="120"/>
        <el-table-column align="center" label="类型" width="80">
          <template #default="{ row }">{{ sourceLabel[Number(row.itemSource ?? row.itemType)] || '' }}</template>
        </el-table-column>
        <el-table-column label="参考范围" min-width="200" prop="refStandard" show-overflow-tooltip>
          <template #default="{ row }">{{ row.refStandard || '' }}</template>
        </el-table-column>
        <el-table-column align="right" label="单项金额(元)" width="110">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column align="right" label="目录现价(元)" width="110">
          <template #default="{ row }">
            <span :class="row.amountChanged ? 'text-red-500 font-medium' : ''">
              {{ row.currentAmount == null ? '已停用/删除' : money(row.currentAmount) }}
            </span>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <template #footer>
      <!-- 统一待办在这里塞「通过/驳回」，不必关掉详情回列表再点 -->
      <slot name="actions"/>
      <!-- 编辑入口：关掉详情弹框、就地打开编辑弹框（不跳页，不新开页签）。
           审批人用只读模式打开（readonly），不给编辑——改价是申请人的事，不是审批人的事。 -->
      <el-button v-if="!readonly && detail && Number(detail.reviewStatus) !== 1" v-perm="'checkup:package:add'" type="primary" @click="toEdit">编辑</el-button>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 体检套餐详情（只读）
 *
 * 按 id 自取 checkupPackage/getDetailById：列表行只用来「打开瞬间不闪白」，
 * 明细以接口返回为准（列表行的 items 是精简视图，价格底线等字段也可能缺）。
 * 详情弹框只读，编辑/停用仍走列表操作列（详情里不摆写按钮，避免两个入口状态不同步）。
 */
import {computed, ref, watch} from 'vue';
import {getCheckupPackage} from '@/api/checkup';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [Number, String], default: null},
  /** 只读（统一待办审批用）：不给「编辑」，审批人不改申请人的单 */
  readonly: {type: Boolean, default: false},
  // 列表当前行，过渡期防闪白
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'edit']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const loading = ref(false);
const detail = ref(null);

const sourceLabel = {1: '检验', 2: '检查', 3: '一般'};
const genderText = (v) => ({0: '不限', 1: '男', 2: '女'}[Number(v)] || '不限');
// 与列表页同口径：空值留空（不占位短横线），折扣率 100% 不打折时不显示
const money = (v) => (v == null || v === '' ? '' : Number(v).toFixed(2));
const discountText = (v) => {
  if (v == null || v === '') return '';
  const rate = Number(v);
  return rate >= 1 ? '' : `${(rate * 100).toFixed(0)}%`;
};
const floorText = (v) => (v == null || v === '' ? '' : `${(Number(v) * 100).toFixed(0)}%`);
// 审核状态：与后端 CheckupPackageReviewStatusEnum 对应（reviewStatusText 优先）
const reviewTagType = (v) => ({0: 'info', 1: 'warning', 2: 'success', 3: 'danger'}[Number(v)] || 'info');
const reviewText = (v) => ({0: '草稿', 1: '待审核', 2: '已生效', 3: '已驳回'}[Number(v)] || '');

// 编辑交给父页面：关详情 → 开编辑弹框（CheckupPackageEdit 自己按 id 回填全量明细）
const toEdit = () => {
  if (!detail.value) return;
  visible.value = false;
  emit('edit', detail.value);
};

watch(
  () => props.modelValue,
  async (v) => {
    if (!v) return;
    detail.value = props.row || null;
    loading.value = true;
    try {
      const res = await getCheckupPackage(props.id);
      if (res.code === 200) {
        detail.value = res.data;
      } else {
        visible.value = false;
      }
    } catch (e) {
      console.error(e);
      visible.value = false;
    } finally {
      loading.value = false;
    }
  }
);
</script>
