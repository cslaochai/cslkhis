<template>
  <div>
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-center justify-between mb-3">
        <div class="flex items-center gap-3">
          <h2 class="text-lg font-semibold text-slate-800">采购订单</h2>
          <!-- 一个入口、按类型切换：药品走药房口径，设备走设备科口径（权限也分开，见下方 hasPerm） -->
          <el-radio-group v-if="visibleTypes.length > 1" v-model="bizType" size="small" @change="onTypeChange">
            <el-radio-button v-for="t in visibleTypes" :key="t.value" :value="t.value">{{ t.label }}</el-radio-button>
          </el-radio-group>
        </div>
        <el-button :icon="Plus" data-testid="order-add-btn" type="primary"
                   v-perm="isEquipmentTab ? 'asset:equipment:add' : 'pharmacy:purchase:add'"
                   @click="openCreate">{{ isEquipmentTab ? '新建设备采购单' : '新建药品采购单' }}
        </el-button>
      </div>

      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="订单号">
          <el-input
              v-model="query.orderNo"
              clearable
              data-testid="order-no-filter"
              placeholder="订单号"
              style="width: 180px"
              @keyup.enter="query.pageNum = 1; loadList()"
          />
        </el-form-item>
        <el-form-item label="供应商">
          <el-select
              v-model="query.supplierId"
              :fit-input-width="false"
              clearable
              filterable
              placeholder="供应商"
              style="width: 200px"
          >
            <el-option v-for="s in supplierOptions" :key="s.supplierId" :label="s.supplierName" :value="s.supplierId"/>
          </el-select>
        </el-form-item>
        <el-form-item label="审批状态">
          <el-select v-model="query.approvalStatus" :fit-input-width="false" clearable placeholder="审批状态"
                     style="width: 130px">
            <el-option :value="0" label="待审批"/>
            <el-option :value="1" label="已通过"/>
            <el-option :value="2" label="已驳回"/>
          </el-select>
        </el-form-item>
        <el-form-item v-if="!isEquipmentTab" label="收货状态">
          <el-select v-model="query.inboundDone" :fit-input-width="false" clearable placeholder="收货状态"
                     style="width: 130px">
            <el-option :value="false" label="未入库"/>
            <el-option :value="true" label="已入库"/>
          </el-select>
        </el-form-item>
        <el-form-item label="日期范围">
          <el-date-picker
              v-model="query.dateRange"
              end-placeholder="下单结束"
              range-separator="至"
              start-placeholder="下单开始"
              style="width: 260px"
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
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-testid="order-table" stripe>
        <el-table-column label="订单号" prop="orderNo" width="150"/>
        <el-table-column :label="isEquipmentTab ? '设备（首行）' : '药品（首行）'" min-width="160"
                         prop="firstItemName" show-overflow-tooltip/>
        <el-table-column label="供应商" min-width="140" prop="supplierName" show-overflow-tooltip/>
        <el-table-column label="下单时间" prop="orderTime" width="160"/>
        <el-table-column align="right" label="金额" width="110">
          <template #default="{ row }">{{ formatMoney(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column align="center" :label="isEquipmentTab ? '台数' : '明细'" width="90">
          <template #default="{ row }">
            {{ isEquipmentTab ? `${row.equipTotalQty || 0} 台` : `${row.itemCount} 项 / ${row.totalQuantity}` }}
          </template>
        </el-table-column>
        <el-table-column align="center" label="审批" width="100">
          <template #default="{ row }">
            <!-- 审批动作不在本页：下单即发起工作流，审批人从「统一待办」处理 -->
            <el-tooltip :content="approvalHint" :disabled="Number(row.approvalStatus) !== 0" placement="top">
              <el-tag :type="approvalTagType(row.approvalStatus)">{{ approvalText(row.approvalStatus) }}</el-tag>
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column align="center" :label="isEquipmentTab ? '验收' : '收货'" width="110">
          <template #default="{ row }">
            <el-tag :type="receiptTagType(row)">{{ receiptText(row) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建人" prop="createBy" width="90"/>
        <el-table-column fixed="right" label="操作" width="400">
          <template #default="{ row }">
            <el-button :icon="View" link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-if="canEditAnyOrder(row)" :icon="Edit" link type="primary"
                       v-perm="isEquipmentTab ? 'asset:equipment:add' : 'pharmacy:purchase:edit'"
                       @click="openEdit(row)">编辑
            </el-button>
            <el-button :icon="CircleCheck" v-if="Number(row.approvalStatus) === 0" link type="primary"
                       v-perm="isEquipmentTab ? 'asset:equipment:add' : 'pharmacy:purchase:edit'"
                       @click="resubmit(row)">重新提交审批
            </el-button>
            <el-dropdown
                v-if="(canAcceptEquipment(row)) && hasPerm('asset:equipment:add')
                      || (!isEquipmentOrder(row) && canGenerateInbound(row)) && hasPerm('pharmacy:purchase:edit')
                      || (canDeleteOrder(row)) && hasPerm(deletePerm)"
                trigger="click">
              <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                <el-dropdown-item
                    :icon="CircleCheck"
                    v-if="(canAcceptEquipment(row)) && hasPerm('asset:equipment:add')"
                    @click="openAccept(row)"
                    divided
                >验收</el-dropdown-item>
                <el-dropdown-item
                    :icon="Box"
                    v-if="(!isEquipmentOrder(row) && canGenerateInbound(row)) && hasPerm('pharmacy:purchase:edit')"
                    @click="genInbound(row)"
                >生成入库单</el-dropdown-item>
                <el-dropdown-item
                    v-if="(canDeleteOrder(row)) && hasPerm(deletePerm)"
                    :icon="Delete"
                    @click="remove(row)"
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

    <!-- 新建/编辑弹窗：药品与设备两套明细结构，组件分开（单头共用） -->
    <PurchaseOrderEdit v-if="!isEquipmentTab" v-model="dialogVisible" :order-id="editingId"
                       :supplier-options="supplierOptions" @saved="loadList"/>
    <PurchaseOrderEquipmentEdit v-else v-model="dialogVisible" :category-dict="categoryDict"
                                :order-id="editingId" :supplier-options="supplierOptions" @saved="loadList"/>

    <!-- 设备验收：按序列号逐台建台账 -->
    <PurchaseOrderEquipmentAccept v-model="acceptVisible" :order="acceptOrder" @done="loadList"/>

    <!-- 详情抽屉 -->
    <PurchaseOrderDetail v-model="drawerVisible" :approval-dict="approvalDict" :category-dict="categoryDict"
                        :order-id="detailId"/>
  </div>
</template>

<script setup>
/**
 * 采购订单（G9）—— 供应链管理下的「一个入口、按类型切换」
 *
 * 药品与设备共用一张单头表（biz_purchase_order.biz_type 区分），明细分表：
 *   药品 → biz_purchase_order_detail（批号/生产日期/效期）
 *   设备 → biz_purchase_order_detail_equipment（类别/台数/序列号验收/保修）
 * 所以页面也是「一个菜单 + 类型页签」，而不是两套菜单两套页面。
 *
 * 到货口径两条链（各自的事实源，都不落订单表）：
 *   药品：inboundDone / inboundNo 由入库单派生（未入库 → 入库中 → 已入库）
 *   设备：equipReceivedQty / equipTotalQty 由明细已验收台数派生（待验收 → 部分验收 → 已验收）
 * 语义判定单点 lib/purchase.js。
 *
 * 权限分类型：药房看药品页签（pharmacy:purchase:*），设备科看设备页签（asset:equipment:*）；
 * 两个码都没有的用户页签不显示，避免点开就被 403 挡住。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Delete, Edit, Plus, Refresh, Search, View, Box, CircleCheck, MoreFilled, ArrowDown} from '@element-plus/icons-vue'
import {
  deletePurchaseOrder,
  generateInbound,
  getPurchaseOrderList,
  getSupplierSelectList,
  resubmitPurchaseApproval,
} from '@/api/purchase';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText, formatMoney} from '@/lib/utils';
import {
  approvalTagType,
  BIZ_TYPE,
  canAcceptEquipment,
  canDeleteOrder,
  canEditAnyOrder,
  canGenerateInbound,
  isEquipmentOrder,
  receiptTagType,
  receiptText,
} from '@/lib/purchase';
import {ensurePerms, hasPerm} from '@/lib/perm';
import {useRoute} from 'vue-router';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import PurchaseOrderEdit from './PurchaseOrderEdit.vue';
import PurchaseOrderEquipmentEdit from './PurchaseOrderEquipmentEdit.vue';
import PurchaseOrderEquipmentAccept from './PurchaseOrderEquipmentAccept.vue';
import PurchaseOrderDetail from './PurchaseOrderDetail.vue';

const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const route = useRoute();
const query = reactive({
  orderNo: '',
  supplierId: null,
  approvalStatus: null,
  inboundDone: null,
  dateRange: null,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const approvalDict = ref([]);
const approvalText = (v) => dictLabelText(approvalDict.value, v);
// 待审批的单据去「统一待办」处理：本页只读状态，不再提供通过/驳回按钮
const approvalHint = '下单即发起工作流：科主任审批，金额 5 万以上加院领导；审批人在「统一待办」处理。若待办里查不到这张单，点「重新提交审批」补发';
// 设备类别字典（设备新增/编辑弹窗用，随页面加载一次下传，不在子组件各拉一遍）
const categoryDict = ref([]);

// ==================== 类型页签 ====================
// 页签只为「有这一类采购职能的人」出现：给药房看药品、给设备科看设备。
// 入口本身由 list 权限控制（设备科也授了 pharmacy:purchase:list 才进得来），
// 若按 list 判页签，设备科会默认落在药品页签、一进来满屏别人的药品采购单。
const DRUG_WRITE_PERMS = ['pharmacy:purchase:add', 'pharmacy:purchase:edit', 'pharmacy:purchase:delete'];
const EQUIPMENT_WRITE_PERMS = ['asset:equipment:add', 'asset:equipment:maintain'];
const ALL_TYPES = [
  {value: BIZ_TYPE.DRUG, label: '药品采购', perms: DRUG_WRITE_PERMS},
  {value: BIZ_TYPE.EQUIPMENT, label: '设备采购', perms: EQUIPMENT_WRITE_PERMS},
];
const canWriteType = (t) => t.perms.some((p) => hasPerm(p));
// 一类写权限都没有的纯查看角色（系统管理员）给两个页签，否则只给本职那一类
const visibleTypes = computed(() => {
  const owned = ALL_TYPES.filter(canWriteType);
  return owned.length ? owned : ALL_TYPES;
});
const preferredType = () => (canWriteType(ALL_TYPES[0]) || !canWriteType(ALL_TYPES[1]) ? BIZ_TYPE.DRUG : BIZ_TYPE.EQUIPMENT);
// 初值留 null：权限集合还没到时 hasPerm 一律 false（fail-closed），据此算初值会把两侧都算成
// 「无写权限」，首屏会先按默认类型拉一次再跳。真正的类型在 onMounted 等 ensurePerms 之后定。
const bizType = ref(null);
const isEquipmentTab = computed(() => Number(bizType.value) === BIZ_TYPE.EQUIPMENT);
// 按钮权限也跟着页签走：药房用 pharmacy:purchase:*，设备科用 asset:equipment:add
const deletePerm = computed(() => (isEquipmentTab.value ? 'asset:equipment:add' : 'pharmacy:purchase:delete'));

const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(`${DICT_TYPE.PURCHASE_APPROVAL_STATUS},his_equipment_category`);
    const map = res?.data || {};
    approvalDict.value = map[DICT_TYPE.PURCHASE_APPROVAL_STATUS] || [];
    categoryDict.value = map.his_equipment_category || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};

// 供应商下拉（只含启用）：药品页签取经营范围含「药品」的，设备页签取「器械设备」的
const supplierOptions = ref([]);
const loadSuppliers = async () => {
  try {
    const res = await getSupplierSelectList(isEquipmentTab.value ? 2 : 1);
    if (res.code === 200)
      supplierOptions.value = res.data || [];
  } catch (e) {
    console.error('加载供应商下拉失败', e);
  }
};

const loadList = async () => {
  loading.value = true;
  try {
    const res = await getPurchaseOrderList({
      bizType: bizType.value,
      orderNo: query.orderNo?.trim() || undefined,
      supplierId: query.supplierId || undefined,
      approvalStatus: query.approvalStatus ?? undefined,
      inboundDone: query.inboundDone ?? undefined,
      dateStart: query.dateRange?.[0] || undefined,
      dateEnd: query.dateRange?.[1] || undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    });
    if (res.code === 200 && res.data) {
      rows.value = res.data.records || [];
      total.value = Number(res.data.total || 0);
    } else {
      ElMessage.error(res.message || '加载采购订单失败');
    }
  } catch (e) {
    console.error(e);
  } finally {
    loading.value = false;
  }
};

const onTypeChange = () => {
  query.pageNum = 1;
  query.supplierId = null;
  query.inboundDone = null;
  loadSuppliers();
  loadList();
};

const resetQuery = () => {
  query.orderNo = '';
  query.supplierId = null;
  query.approvalStatus = null;
  query.inboundDone = null;
  query.dateRange = null;
  query.pageNum = 1;
  loadList();
};

// ==================== 新建/编辑（子组件） ====================
const dialogVisible = ref(false);
const editingId = ref(null);
const openCreate = () => {
  editingId.value = null;
  dialogVisible.value = true;
};
const openEdit = (row) => {
  editingId.value = row.orderId;
  dialogVisible.value = true;
};

// ==================== 验收（设备） ====================
const acceptVisible = ref(false);
const acceptOrder = ref(null);
const openAccept = (row) => {
  acceptOrder.value = row;
  acceptVisible.value = true;
};

// ==================== 生成入库单 / 删除 ====================
const genInbound = async (row) => {
  try {
    await ElMessageBox.confirm(`将按订单 ${row.orderNo} 的明细生成入库单（生成后自动进「统一待办」给药师复核，审核通过再去「入库单」页点入库）。确认？`, '生成入库单', {
      type: 'info',
      confirmButtonText: '生成',
      cancelButtonText: '取消'
    });
  } catch {
    return;
  }
  try {
    const res = await generateInbound(row.orderId);
    if (res.code === 200) {
      ElMessage.success(`入库单 ${res.data?.inboundNo || ''} 已生成，已提交药事复核`);
      loadList();
    }
  } catch (e) {
    console.error(e);
  }
};

const remove = async (row) => {
  try {
    await ElMessageBox.confirm(`确定删除订单 ${row.orderNo}？`, '删除确认', {type: 'warning'});
  } catch {
    return;
  }
  try {
    const res = await deletePurchaseOrder(row.orderId);
    if (res.code === 200) {
      ElMessage.success('已删除');
      loadList();
    }
  } catch (e) {
    console.error(e);
  }
};

/**
 * 重新提交审批：给「待审批但统一待办里没有任务」的单据补发起一轮流程。
 * 典型来源是接工作流之前的历史待审单，以及流程实例被终止过的单——它们状态还是待审批，
 * 但没有任何待办，不补这一下永远卡在原地。
 */
const resubmit = async (row) => {
  try {
    await ElMessageBox.confirm(
        `将重新发起 ${row.orderNo} 的审批流程（科主任审批，超过 5 万再送院领导）。若该单已在审批中，之前这一轮的审批进度会作废。确认继续？`,
        '重新提交审批',
        {type: 'warning', confirmButtonText: '重新提交', cancelButtonText: '取消'});
  } catch {
    return;
  }
  try {
    const res = await resubmitPurchaseApproval(row.orderId);
    if (res.code === 200) {
      ElMessage.success('已重新提交，审批人可在「统一待办」处理');
      loadList();
    }
  } catch (e) {
    console.error(e);
  }
};

// ==================== 详情抽屉（子组件 PurchaseOrderDetail） ====================
const drawerVisible = ref(false);
const detailId = ref(null);
const openDetail = (row) => {
  detailId.value = row.orderId;
  drawerVisible.value = true;
};

onMounted(async () => {
  loadDicts();
  // 先等权限集合到手，再定页签类型、再拉列表：顺序反过来就会用错类型查一屏脏数据
  await ensurePerms();
  bizType.value = preferredType();
  loadSuppliers();
  loadList();
  // 从「统一待办」的流程任务跳过来时带 bizId：直接打开该单详情，审批人不用再搜单号
  const bizId = route.query.bizId ? String(route.query.bizId) : '';
  if (bizId) {
    detailId.value = bizId;
    drawerVisible.value = true;
  }
});
</script>
