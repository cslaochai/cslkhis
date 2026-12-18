<template>
  <div>
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <!-- 两个页签是两种「看法」，不是两套数据：设备管理看全台账，共享池管理只看 rentable=1 的子集 -->
      <el-tabs v-model="activeTab" class="equipment-tabs" @tab-change="onTabChange">
        <el-tab-pane label="设备管理" name="all"/>
        <el-tab-pane label="共享池管理" name="pool"/>
      </el-tabs>
      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="关键字">
            <el-input v-model="query.keyword" clearable placeholder="设备编码/名称/型号/序列号/科室" style="width: 220px"
                      @keyup.enter="query.pageNum = 1; loadList()"/>
          </el-form-item>
          <el-form-item label="设备类别">
            <el-select v-model="query.category" :fit-input-width="false" clearable placeholder="设备类别"
                       style="width: 150px">
              <el-option v-for="d in categoryDict" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" :fit-input-width="false" clearable placeholder="状态"
                       style="width: 110px">
              <el-option v-for="d in statusDict" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
          </el-form-item>
          <el-form-item v-if="activeTab === 'all'" label="共享池">
            <el-select v-model="query.rentable" :fit-input-width="false" clearable placeholder="不限"
                       style="width: 100px">
              <el-option label="是" :value="1"/>
              <el-option label="否" :value="0"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" type="primary" @click="query.pageNum = 1; loadList()">查询</el-button>
            <el-button :icon="Refresh" @click="reset">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="flex shrink-0 items-start gap-2">
          <el-button v-perm="'asset:equipment:add'" :icon="Plus" plain type="primary" @click="openEdit(null)">
            新增设备
          </el-button>
        </div>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-testid="equipment-table"
                stripe>
        <el-table-column label="资产编号" prop="equipmentCode" width="120"/>
        <el-table-column label="设备名称" min-width="140" prop="equipmentName" show-overflow-tooltip/>
        <el-table-column label="型号" prop="model" show-overflow-tooltip width="100"/>
        <el-table-column label="序列号" prop="serialNo" show-overflow-tooltip width="140">
          <template #default="{ row }">
            <span v-if="row.serialNo">{{ row.serialNo }}</span>
            <span v-else class="text-gray-400">—</span>
          </template>
        </el-table-column>
        <el-table-column label="厂商" prop="supplierName" show-overflow-tooltip width="130">
          <template #default="{ row }">
            <span v-if="row.supplierName">{{ row.supplierName }}</span>
            <span v-else class="text-gray-400">—</span>
          </template>
        </el-table-column>
        <el-table-column label="使用科室" prop="deptName" width="90"/>
        <el-table-column label="类别" prop="category" width="100">
          <template #default="{ row }">{{ categoryText(row.category) }}</template>
        </el-table-column>
        <el-table-column align="right" label="原值(元)" prop="purchasePrice" width="90">
          <template #default="{ row }">{{
              row.purchasePrice != null ? Number(row.purchasePrice).toLocaleString() : ''
            }}
          </template>
        </el-table-column>
        <el-table-column label="最近维保" width="100">
          <template #default="{ row }">{{ fmtDate(row.lastMaintainDate) }}</template>
        </el-table-column>
        <el-table-column label="下次维保" width="100">
          <template #default="{ row }">
            <span :class="{ 'text-red-500 font-bold': row.nextMaintainDate && row.nextMaintainDate < today }">
              {{ fmtDate(row.nextMaintainDate) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="计量有效期至" width="110">
          <template #default="{ row }">
            <span v-if="row.meteringValidUntil" :class="{ 'text-red-500 font-bold': meteringExpired(row) }">
              {{ fmtDate(row.meteringValidUntil) }}{{ meteringExpired(row) ? '（过期）' : '' }}
            </span>
            <span v-else class="text-gray-400">—</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="状态" prop="status" width="80">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column align="center" label="共享池" width="80">
          <template #default="{ row }">
            <span v-if="isRobot(row)" class="text-[11px] text-slate-400">不参与</span>
            <template v-else>
              <!-- 入池/出池改的是资产本身（sys_equipment.rentable），按「新增/编辑设备」的写码收，
                   不用共享调配页的 manage（那是目录维护，管理员持有会让他在台账页也能改） -->
              <el-button v-perm="'asset:equipment:add'" link size="small"
                         :type="row.rentable ? 'danger' : 'primary'" @click="toggleRentable(row)">
                {{ row.rentable ? '移出' : '加入' }}
              </el-button>
              <span v-if="row.rentable" class="text-[11px] text-green-600">共享</span>
            </template>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="300">
          <template #default="{ row }">
            <el-button :icon="Edit" v-perm="'asset:equipment:add'" link type="primary" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button :icon="Number(row.status) === 1 ? CircleClose : CircleCheck" v-perm="'asset:equipment:add'" link
                       :type="Number(row.status) === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ Number(row.status) === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button :icon="Plus" v-perm="'asset:equipment:maintain'" link type="primary" @click="openMaintain(row)">
              维保登记
            </el-button>
            <el-dropdown v-if="(hasPerm('asset:equipment:add') || hasPerm('asset:equipment:maintain'))" trigger="click">
              <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                <el-dropdown-item v-if="hasPerm('asset:equipment:add')"
                    :icon="Plus"
                    @click="openMetering(row)"
                    divided
                >计量登记</el-dropdown-item>
                <el-dropdown-item v-if="hasPerm('asset:equipment:maintain')"
                    :icon="Document"
                    @click="openDetail(row)"
                >记录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
      </el-table>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination v-model:current-page="query.pageNum" :page-size="query.pageSize" :total="total"
                       layout="total, prev, pager, next" @current-change="loadList"/>
      </div>
    </el-card>

    <!-- 新增/编辑设备档案 -->
    <EquipmentEdit v-model="editVisible" :row="editRow" :category-dict="categoryDict" :status-dict="statusDict"
                   @saved="onSaved"/>

    <!-- 维保登记 -->
    <EquipmentMaintainAdd v-model="maintainVisible" :maintain-type-dict="maintainTypeDict" :row="maintainRow"
                          @saved="onSaved"/>

    <!-- 计量登记 -->
    <EquipmentMeteringAdd v-model="meteringVisible" :metering-type-dict="meteringTypeDict" :row="meteringRow"
                          @saved="onSaved"/>

    <!-- 记录详情 -->
    <EquipmentRecordsDetail v-model="detailVisible" :id="detailId" :maintain-type-dict="maintainTypeDict"
                            :metering-type-dict="meteringTypeDict" @saved="loadList"/>
  </div>
</template>

<script setup>
/**
 * 设备管理（G22，菜单 902）—— 设备科的资产台账，一页只做一件事。
 *
 * 台账 = sys_equipment：本页管设备档案（新增/编辑/停用）+ 维保/计量 + 共享池入池/出池：
 * - 设备编码 = 资产编号，建档后不可改；8-物流设备（机器人）的编码同时是物联网接入编号
 * - 维保登记成功回写档案「最近维保日期」，下次维保日期 = 最近维保 + 维保周期（前端只展示，计算在后端 VO）
 * - 计量（强检/校准）有效期至过期即台账亮红
 * - 维保/计量记录录错可删（后端会按剩余记录重算最近维保日期）
 * - 本页不展示机器人实时接入状态（在线/电量/任务），那是监控大屏的事，台账页不放实时列
 * - 「共享池」列是入池开关：加入 = 允许被临床共享借用，移出 = 停止出借；这是设备科的动作
 *
 * 不放在本页的三件事（2026-11-28 拆分）：
 * - 设备借用申请/审批/发放/验收 → 物资设备 · 设备共享调配（设备科调配台）；临床发起走护士工作站
 * - 机器人叫车 → 顶栏入口（RobotCallEntry），不再占本页 Tab
 * - 机器人车队监控（在线/电量/载重/任务状态）→ 物联网设备监控大屏；改派台不再从本页进入
 *
 * 页签（2026-11-28 拆两个）：设备管理 = 全台账（含入池/出池开关）；共享池管理 = rentable=1 的子集，
 * 只做巡检和「移出」——同一份 query/表格，切页签只改 rentable 过滤，不另造一套数据。
 */
import {onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Plus, Refresh, Search, Document, CircleClose, CircleCheck, Edit, MoreFilled, ArrowDown} from '@element-plus/icons-vue'
import {equipmentListPage, updateEquipmentRentable, updateEquipmentStatus} from '@/api/equipment';
import EquipmentEdit from './EquipmentEdit.vue';
import EquipmentMaintainAdd from './EquipmentMaintainAdd.vue';
import EquipmentMeteringAdd from './EquipmentMeteringAdd.vue';
import EquipmentRecordsDetail from './EquipmentRecordsDetail.vue';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {fmtDate} from '@/lib/equipment';
import {DEFAULT_PAGE_SIZE} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import {hasPerm} from '@/lib/perm';

// ---------------- 字典 ----------------
const statusDict = ref([]);
const categoryDict = ref([]);
const maintainTypeDict = ref([]);
const meteringTypeDict = ref([]);
const statusText = (v) => dictLabelText(statusDict.value, v);
const categoryText = (v) => dictLabelText(categoryDict.value, v);
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(`${DICT_TYPE.EQUIP_MAINTAIN_TYPE},${DICT_TYPE.EQUIP_METERING_TYPE},${DICT_TYPE.EQUIP_METERING_RESULT}`);
    maintainTypeDict.value = res?.data?.[DICT_TYPE.EQUIP_MAINTAIN_TYPE] || [];
    meteringTypeDict.value = res?.data?.[DICT_TYPE.EQUIP_METERING_TYPE] || [];
    // 设备类别/状态是 49 号铺底的老字典，不在 G22 段，单独取
    const res2 = await getDictDataMapList('his_equipment_category,his_equipment_status');
    categoryDict.value = res2?.data?.['his_equipment_category'] || [];
    statusDict.value = res2?.data?.['his_equipment_status'] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};
// ---------------- 台账列表 ----------------
const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const query = reactive({
  keyword: '', category: null, status: null, rentable: null,
  pageNum: 1, pageSize: DEFAULT_PAGE_SIZE,
});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const loadList = async () => {
  loading.value = true;
  try {
    const res = await equipmentListPage({
      keyword: query.keyword.trim() || undefined,
      category: query.category ?? undefined,
      status: query.status ?? undefined,
      rentable: query.rentable ?? undefined,
      pageNum: query.pageNum, pageSize: query.pageSize,
    });
    if (res.code === 200) {
      rows.value = res.data?.records || [];
      total.value = Number(res.data?.total || 0);
    }
  } catch (e) {
    console.error(e);
  } finally {
    loading.value = false;
  }
};
const activeTab = ref('all');
const reset = () => {
  Object.assign(query, {
    keyword: '', category: null, status: null,
    // 共享池页签下「重置」只清条件，不能顺手把 rentable 放开成全台账
    rentable: activeTab.value === 'pool' ? 1 : null,
    pageNum: 1,
  });
  loadList();
};

// ---------------- 页签 ----------------
// 两个页签共用一份 query/表格：切「共享池管理」= 固定 rentable=1，切回「设备管理」= 放开过滤
const onTabChange = () => {
  query.rentable = activeTab.value === 'pool' ? 1 : null;
  query.pageNum = 1;
  loadList();
};
const statusTag = (v) => ({1: 'success', 2: 'info', 3: 'warning', 4: 'danger'}[v] || 'info');

// ---------------- 物流设备标识 ----------------
// 8-物流设备（机器人）不进共享池，本页只按类别识别，不再拉车队实时状态：
// 在线/电量/任务状态只在监控大屏看，台账页只回答「这台资产归谁、值多少、维保到没到」
const LOGISTICS_CATEGORY = 8;
const isRobot = (row) => Number(row.category) === LOGISTICS_CATEGORY;

// ---------------- 新增 / 编辑 / 停用 ----------------
const editVisible = ref(false);
const editRow = ref(null);
const openEdit = (row) => {
  editRow.value = row;
  editVisible.value = true;
};

const onSaved = async () => {
  await loadList();
};

const toggleStatus = async (row) => {
  const target = Number(row.status) === 1 ? 2 : 1;
  const robotTip = isRobot(row) ? '，停用后不再参与机器人派单' : '';
  try {
    await ElMessageBox.confirm(
        target === 2
            ? `停用「${row.equipmentName}」？${robotTip}`
            : `启用「${row.equipmentName}」？`,
        target === 2 ? '停用设备' : '启用设备',
        {confirmButtonText: target === 2 ? '停用' : '启用', cancelButtonText: '取消',
          type: target === 2 ? 'warning' : 'info'},
    );
  } catch (e) {
    return;
  }
  try {
    await updateEquipmentStatus({id: row.id, status: target});
    ElMessage.success(target === 2 ? '设备已停用' : '设备已启用');
    await onSaved();
  } catch (e) {
    console.error('变更设备状态失败', e);
  }
};

const toggleRentable = async (row) => {
  const target = row.rentable ? 0 : 1;
  try {
    await ElMessageBox.confirm(
        target ? `将「${row.equipmentName}」加入设备共享池？` : `将「${row.equipmentName}」移出设备共享池？`,
        target ? '加入共享池' : '移出共享池',
        {confirmButtonText: target ? '加入' : '移出', cancelButtonText: '取消',
          type: target ? 'info' : 'warning'},
    );
  } catch (e) {
    return;
  }
  try {
    await updateEquipmentRentable({id: row.id, rentable: target});
    ElMessage.success(target ? '已加入共享池' : '已移出共享池');
    await loadList();
  } catch (e) {
    console.error('维护共享池失败', e);
    ElMessage.error(e?.response?.data?.message || '共享池维护失败');
  }
};
// ---------------- 维保 / 计量登记 ----------------
const maintainVisible = ref(false);
const maintainRow = ref(null);
const openMaintain = (row) => {
  maintainRow.value = row;
  maintainVisible.value = true;
};
const meteringVisible = ref(false);
const meteringRow = ref(null);
const openMetering = (row) => {
  meteringRow.value = row;
  meteringVisible.value = true;
};
// ---------------- 详情（最近维保/计量） ----------------
const detailVisible = ref(false);
const detailId = ref(null);
const openDetail = (row) => {
  detailId.value = row.id;
  detailVisible.value = true;
};
const meteringExpired = (row) => row.meteringExpired;
// 本地时区当日（勿用 toISOString —— UTC+8 零点前会取到昨天）
const today = (() => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
})();
onMounted(() => {
  loadDicts();
  loadList();
});
</script>

<style scoped>
/* 页签收在查询卡里：只用它的头部，内容区空着（数据由下方表格卡承载） */
.equipment-tabs :deep(.el-tabs__header) {
  margin: 0 0 12px;
}

.equipment-tabs :deep(.el-tabs__nav-wrap::after) {
  height: 1px;
}
</style>
