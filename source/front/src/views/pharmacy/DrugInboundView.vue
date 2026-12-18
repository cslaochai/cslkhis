<template>
  <div>
    <!-- 页头 -->
    <div class="mb-3 flex items-center justify-between">
      <h2 class="text-lg font-semibold text-slate-800">药品入库单</h2>
      <span class="text-sm text-slate-400">入库单由采购订单页生成；生成后自动进「统一待办」给药师复核，审核通过才能点「入库」增加库存</span>
    </div>

    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="入库单号">
          <el-input
              v-model="query.inboundNo"
              clearable
              data-testid="inbound-no-filter"
              placeholder="入库单号"
              style="width: 170px"
              @keyup.enter="query.pageNum = 1; loadList()"
          />
        </el-form-item>
        <el-form-item label="采购订单号">
          <el-input
              v-model="query.purchaseOrderNo"
              clearable
              placeholder="采购订单号"
              style="width: 170px"
              @keyup.enter="query.pageNum = 1; loadList()"
          />
        </el-form-item>
        <el-form-item label="入库类型">
          <el-select v-model="query.inboundType" :fit-input-width="false" clearable placeholder="全部"
                     style="width: 130px">
            <el-option :value="1" label="采购入库"/>
            <el-option :value="2" label="退货入库"/>
            <el-option :value="3" label="盘盈入库"/>
            <el-option :value="4" label="其他入库"/>
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.inboundStatus" :fit-input-width="false" clearable placeholder="全部"
                     style="width: 120px">
            <el-option :value="1" label="待审核"/>
            <el-option :value="2" label="已审核"/>
            <el-option :value="3" label="已入库"/>
            <el-option :value="4" label="已取消"/>
          </el-select>
        </el-form-item>
        <el-form-item label="日期范围">
          <el-date-picker
              v-model="query.dateRange"
              end-placeholder="结束"
              range-separator="至"
              start-placeholder="开始"
              style="width: 250px"
              type="daterange"
              value-format="YYYY-MM-DD"
          />
        </el-form-item>
        <el-form-item>
          <el-button :icon="Search" type="primary" @click="query.pageNum = 1; loadList()">查询</el-button>
          <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-testid="inbound-table" stripe>
        <el-table-column label="入库单号" prop="inboundNo" width="150"/>
        <el-table-column align="center" label="类型" width="100">
          <template #default="{ row }">{{ typeText(row.inboundType) }}</template>
        </el-table-column>
        <el-table-column label="供应商" min-width="150" prop="supplier" show-overflow-tooltip/>
        <el-table-column label="采购订单号" prop="purchaseOrderNo" width="150">
          <template #default="{ row }">{{ row.purchaseOrderNo || '' }}</template>
        </el-table-column>
        <el-table-column label="创建时间" prop="createTime" width="160"/>
        <el-table-column align="right" label="数量合计" width="90">
          <template #default="{ row }">{{ row.totalQuantity }}</template>
        </el-table-column>
        <el-table-column align="right" label="金额合计" width="110">
          <template #default="{ row }">{{ formatMoney(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column align="center" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="inboundStatusTagType(row.inboundStatus)">{{ statusText(row.inboundStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="320">
          <template #default="{ row }">
            <el-button :icon="View" link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button :icon="RefreshRight" v-if="canResubmitInbound(row)" v-perm="'pharmacy:inbound:edit'" link
                       type="primary" @click="doResubmit(row)">重新提交审批
            </el-button>
            <el-button :icon="Box" v-if="canStockIn(row)" v-perm="'pharmacy:inbound:edit'" data-testid="inbound-stockin-btn" link
                       type="warning" @click="doStockIn(row)">入库
            </el-button>
            <el-dropdown
                v-if="(canCancelInbound(row)) && hasPerm('pharmacy:inbound:delete')
                      || (canDeleteInbound(row)) && hasPerm('pharmacy:inbound:delete')"
                trigger="click">
              <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                <el-dropdown-item
                    :icon="CircleClose"
                    v-if="(canCancelInbound(row)) && hasPerm('pharmacy:inbound:delete')"
                    @click="doCancel(row)"
                    divided
                >取消</el-dropdown-item>
                <el-dropdown-item
                    :icon="Delete"
                    v-if="(canDeleteInbound(row)) && hasPerm('pharmacy:inbound:delete')"
                    @click="doDelete(row)"
                ><span style="color: var(--el-color-danger)">删除</span></el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
      </el-table>

      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination
            v-model:current-page="query.pageNum"
            v-model:page-size="query.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="total"
            layout="total, prev, pager, next, sizes"
            @current-change="loadList"
            @size-change="query.pageNum = 1; loadList()"
        />
      </div>
    </el-card>

    <!-- 详情抽屉 -->
    <DrugInboundDetail
        v-model="drawerVisible"
        :id="detailId"
        :type-dict="typeDict"
        :status-dict="statusDict" />
  </div>
</template>

<script setup>
/**
 * 药品入库单（G9）
 *
 * 状态机：1待审核 → 2已审核 → 3已入库；1/2 可取消（4已取消）。
 * **审核不在本页**：入库单生成即发起「药品入库审核」流程，药事复核在「统一待办」处理，
 * 通过后单据自动变 2-已审核；驳回则落 4-已取消（原因「审批驳回：…」），可点「重新提交审批」重开一轮。
 * **只有「入库」这一步动库存**：按明细「药品+批号」建/加批次并写库存流水（来源 drugInbound+单号）；
 * 生成入库单本身不动库存。已入库的不可取消/删除 —— 冲销走退货入库。
 *
 * 入库类型/状态文案走字典（his_drug_inbound_type / his_inbound_status）；
 * 明细状态无字典，单点 lib/purchase.js detailStatusText —— 未知码值一律「未知(n)」。
 */
import {onMounted, reactive, ref} from 'vue';
import {useRoute} from 'vue-router';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Refresh, RefreshRight, Search, View, Delete, CircleClose, Box, MoreFilled, ArrowDown} from '@element-plus/icons-vue'
import {
  cancelInbound,
  deleteInbound,
  getInboundList,
  resubmitInboundApproval,
  stockInInbound,
} from '@/api/purchase';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText, formatMoney} from '@/lib/utils';
import {
  canCancelInbound,
  canDeleteInbound,
  canResubmitInbound,
  canStockIn,
  inboundStatusTagType,
} from '@/lib/purchase';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import DrugInboundDetail from './DrugInboundDetail.vue';
import {hasPerm} from '@/lib/perm';

const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const query = reactive({
  inboundNo: '',
  purchaseOrderNo: '',
  inboundType: null,
  inboundStatus: null,
  dateRange: null,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const statusDict = ref([]);
const typeDict = ref([]);
const statusText = (v) => dictLabelText(statusDict.value, v);
const typeText = (v) => dictLabelText(typeDict.value, v);
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(`${DICT_TYPE.INBOUND_STATUS},${DICT_TYPE.DRUG_INBOUND_TYPE}`);
    statusDict.value = res?.data?.[DICT_TYPE.INBOUND_STATUS] || [];
    typeDict.value = res?.data?.[DICT_TYPE.DRUG_INBOUND_TYPE] || [];
  } catch (e) {
    console.error('加载入库字典失败', e);
  }
};
const loadList = async () => {
  loading.value = true;
  try {
    const res = await getInboundList({
      inboundNo: query.inboundNo?.trim() || undefined,
      purchaseOrderNo: query.purchaseOrderNo?.trim() || undefined,
      inboundType: query.inboundType ?? undefined,
      inboundStatus: query.inboundStatus ?? undefined,
      dateStart: query.dateRange?.[0] || undefined,
      dateEnd: query.dateRange?.[1] || undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    });
    if (res.code === 200 && res.data) {
      rows.value = res.data.records || [];
      total.value = Number(res.data.total || 0);
    } else {
      ElMessage.error(res.message || '加载入库单失败');
    }
  } catch (e) {
    
    console.error(e);
  } finally {
    loading.value = false;
  }
};
const resetQuery = () => {
  query.inboundNo = '';
  query.purchaseOrderNo = '';
  query.inboundType = null;
  query.inboundStatus = null;
  query.dateRange = null;
  query.pageNum = 1;
  loadList();
};
// ==================== 操作 ====================
const doResubmit = async (row) => {
  try {
    await ElMessageBox.confirm(
        `重新提交会重开一轮入库审核（${row.inboundNo}），之前那次审批进度作废，审批人需在「统一待办」重新处理。确认提交？`,
        '重新提交审批', {type: 'warning'});
  } catch {
    return;
  }
  try {
    const res = await resubmitInboundApproval(row.id);
    if (res.code === 200) {
      ElMessage.success('已重新提交，等待审批');
      loadList();
    }
  } catch (e) {
    console.error(e);
  }
};
const doStockIn = async (row) => {
  try {
    await ElMessageBox.confirm(`入库将按明细「药品+批号」增加库存批次并写库存流水，入库后不可取消。确认入库 ${row.inboundNo}？`, '入库确认', {
      type: 'warning',
      confirmButtonText: '确认入库'
    });
  } catch {
    return;
  }
  try {
    const res = await stockInInbound(row.id);
    if (res.code === 200) {
      ElMessage.success('已入库，库存批次已更新');
      loadList();
    } 
  } catch (e) {
    console.error(e);
  }
};
const doCancel = async (row) => {
  let reason = '';
  try {
    const r = await ElMessageBox.prompt('取消必须填写原因', `取消入库单 ${row.inboundNo}`, {
      confirmButtonText: '确认取消',
      cancelButtonText: '返回',
      inputPlaceholder: '取消原因（必填）',
      inputValidator: (v) => (v && v.trim() ? true : '取消原因不能为空'),
    });
    reason = r.value.trim();
  } catch {
    return;
  }
  try {
    const res = await cancelInbound({inboundId: row.id, cancelReason: reason});
    if (res.code === 200) {
      ElMessage.success('已取消');
      loadList();
    } 
  } catch (e) {
    console.error(e);
  }
};
const doDelete = async (row) => {
  try {
    await ElMessageBox.confirm(`确定删除入库单 ${row.inboundNo}？`, '删除确认', {type: 'warning'});
  } catch {
    return;
  }
  try {
    const res = await deleteInbound(row.id);
    if (res.code === 200) {
      ElMessage.success('已删除');
      loadList();
    } 
  } catch (e) {
    console.error(e);
  }
};
// ==================== 详情抽屉 ====================
const drawerVisible = ref(false);
const detailId = ref(null);
const openDetail = (row) => {
  detailId.value = row.id;
  drawerVisible.value = true;
};
// 从「统一待办」点「单据」跳过来：?from=flow&bizType=DRUG_INBOUND&bizId=xxx，直接开详情
const route = useRoute();
const openFromFlow = () => {
  const bizId = route.query.bizId;
  if (!bizId) {
    return;
  }
  detailId.value = String(bizId);
  drawerVisible.value = true;
};
onMounted(() => {
  loadDicts().then(openFromFlow);
  loadList();
});
</script>
