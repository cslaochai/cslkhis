<template>
  <!-- 急诊交班台账：责任过户凭证，读者是科主任/医务科/质控，不是当班医生。
       医生站只保留「交班」动作；这里只读、可翻时段、可看逐条明细。 -->
  <div class="h-full">
    <div class="mb-3 flex flex-wrap items-center gap-3">
      <el-radio-group v-model="handoverType" data-testid="qc-ho-type" size="small" @change="onSearch">
        <el-radio-button :value="'ALL'">全部</el-radio-button>
        <el-radio-button :value="'0'">班次交班</el-radio-button>
        <el-radio-button :value="'1'">班内过户</el-radio-button>
      </el-radio-group>
      <el-input v-model="keyword" class="!w-64" clearable placeholder="交班单号 / 交班人 / 接班人"
                data-testid="qc-ho-keyword" @keyup.enter="onSearch"/>
      <el-button :icon="Search" type="primary" data-testid="qc-ho-search" @click="onSearch">查询</el-button>
      <el-button :icon="Refresh" data-testid="qc-ho-refresh" @click="reload">刷新</el-button>
      <span class="text-xs text-slate-400">台账只增不改：交班一旦提交，谁交给谁、交了几人都是原始凭证</span>
    </div>

    <!-- 缺班对账：缺班在库里没有任何痕迹（没人点交班就不会有行），只能靠排班反推 -->
    <div v-if="missed.length" class="mb-3 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-700"
         data-testid="qc-ho-missed">
      <span class="font-medium">近 7 天有 {{ missed.length }} 个班次没有做班次交班：</span>
      <span v-for="m in missed.slice(0, 4)" :key="m.deptId + '-' + m.scheduleDate + '-' + m.shiftId" class="ml-2">
        {{ (m.scheduleDate || '').slice(5) }} {{ m.deptName || '' }} {{ m.shiftName || '班次' }} {{ m.startTime }}–{{ m.endTime }}（在岗 {{ m.onDutyCount }} 人）
      </span>
      <span v-if="missed.length > 4" class="ml-2">等</span>
      <el-button class="ml-2" link type="warning" @click="showMissed">明细</el-button>
    </div>

    <el-table v-loading="loading" :data="list" data-testid="qc-ho-ledger" max-height="560"
              style="width: 100%" @row-click="openDetail">
      <el-table-column label="交班单号" width="150">
        <template #default="{ row }">
          <span class="font-mono text-xs font-medium text-slate-700">{{ row.handoverNo }}</span>
        </template>
      </el-table-column>
      <el-table-column label="科室" width="120">
        <template #default="{ row }">
          <div class="text-xs text-slate-700">{{ row.deptName }}</div>
          <div v-if="row.shiftName" class="text-xs text-slate-400">{{ row.shiftName }}</div>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="96">
        <template #default="{ row }">
          <!-- 班次交班=制度性、一班一张；班内过户=事件性、随时可交。两者混看就会把 2~4 小时读成"交班节拍" -->
          <el-tag :type="row.handoverType === 0 ? 'primary' : 'info'" disable-transitions size="small">
            {{ row.handoverTypeText || '—' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="交班 → 接班" width="185">
        <template #default="{ row }">
          <div class="text-xs text-slate-700">{{ row.fromEmpName }} → {{ row.takeEmpName }}</div>
        </template>
      </el-table-column>
      <el-table-column label="本班时段" width="200">
        <template #default="{ row }">
          <!-- 两行：起点带日期、止点只留时刻（跨零点补日期）。单行满串 datetime 必被列宽切掉 -->
          <div class="text-xs text-slate-700">{{ periodEnds(row.periodBegin, row.periodEnd).begin }}</div>
          <div class="text-xs text-slate-500">→ {{ periodEnds(row.periodBegin, row.periodEnd).end }}</div>
        </template>
      </el-table-column>
      <el-table-column align="center" label="移交" width="80">
        <template #default="{ row }">
          <span class="text-sm font-bold text-slate-800">{{ row.pendingCount }}</span>
        </template>
      </el-table-column>
      <el-table-column label="构成" min-width="220">
        <template #default="{ row }">
          <span class="text-xs text-slate-500">
            待派单 {{ row.poolCount }} · 超时 {{ row.overdueCount }} · 在观 {{ row.observationCount }}
          </span>
          <span v-if="row.obsOverLimitCount > 0" class="ml-1 text-xs font-bold text-red-600">
            超上限 {{ row.obsOverLimitCount }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">
          <span class="text-xs text-slate-500">{{ row.remark || '' }}</span>
        </template>
      </el-table-column>
      <el-table-column fixed="right" label="操作" width="80">
        <template #default="{ row }">
          <el-button :icon="View" link type="primary" @click.stop="openDetail(row)">明细</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="mt-3 flex justify-end">
      <el-pagination
          v-model:current-page="page.pageNum"
          v-model:page-size="page.pageSize"
          :page-sizes="PAGE_SIZES"
          :total="page.total"
          layout="total, sizes, prev, pager, next"
          @size-change="load"
          @current-change="load"
      />
    </div>

    <EmergencyHandoverDetail v-model="detailVisible" :id="detailId"/>
  </div>
</template>

<script setup>
import {onMounted, ref} from 'vue';
import {Refresh, Search, View} from '@element-plus/icons-vue';
import {ElMessageBox} from 'element-plus';
import EmergencyHandoverDetail from '@/views/emergency/EmergencyHandoverDetail.vue';
import {getEmergencyHandoverListPage, getEmergencyHandoverMissedList} from '@/api/emergency';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {periodEnds} from '@/lib/utils';

const loading = ref(false);
const list = ref([]);
const keyword = ref('');
// 'ALL' 是不限的哨兵，发请求前再映射回「不传」（el-radio-button 的 value 不能是 null）
const handoverType = ref('ALL');
const missed = ref([]);
const page = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
const detailVisible = ref(false);
const detailId = ref('');

const load = async () => {
  loading.value = true;
  try {
    const params = {pageNum: page.value.pageNum, pageSize: page.value.pageSize};
    if (keyword.value) params.keyword = keyword.value;
    if (handoverType.value !== 'ALL') params.handoverType = Number(handoverType.value);
    const res = await getEmergencyHandoverListPage(params);
    list.value = res.data?.records || [];
    page.value.total = res.data?.total || 0;
  } catch (error) /* 错误已由全局拦截器统一提示 */ {
  } finally {
    loading.value = false;
  }
};

/** 缺班对账与台账分开取：台账是"交过的"，缺班是"该交没交的"，后者永远不在台账里 */
const loadMissed = async () => {
  try {
    const res = await getEmergencyHandoverMissedList(7);
    missed.value = (res.data || []).filter((m) => !m.submitted);
  } catch (error) /* 错误已由全局拦截器统一提示 */ {
    missed.value = [];
  }
};

const reload = () => {
  load();
  loadMissed();
};

const showMissed = () => {
  const lines = missed.value.map((m) => `${m.scheduleDate} ${m.deptName || ''} ${m.shiftName || '班次'} ${m.startTime}–${m.endTime}（在岗 ${m.onDutyCount} 人）`);
  ElMessageBox.alert(lines.join('\n'), '近 7 天未做班次交班的班次', {
    customStyle: {whiteSpace: 'pre-line'},
    confirmButtonText: '知道了',
  });
};

const onSearch = () => {
  page.value.pageNum = 1;
  load();
};

const openDetail = (row) => {
  detailId.value = row.id;
  detailVisible.value = true;
};

onMounted(reload);
</script>
