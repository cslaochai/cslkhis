<template>
  <div class="flex h-full min-h-0 flex-col gap-3" data-testid="ward-room-view">
    <!-- 查询卡：房间是病区下的空间单元，必须选到病区 -->
    <el-card shadow="never">
      <div class="filter-bar">
        <DeptWardCascader v-model="wardPick" :ward-optional="false" placeholder="科室 / 病区"
                          width="300px" @change="onWardPick"/>
        <el-input v-model="query.keyword" class="!w-52" clearable placeholder="房间号 / 床号 / 患者"
                  @keyup.enter="loadRooms"/>
        <el-button :loading="loading" type="primary" plain @click="loadRooms">查询</el-button>
        <el-button v-perm="'ipd:bedRoom:edit'" :disabled="!query.wardId" :icon="Plus" type="primary"
                   @click="openRoomCreate">
          新增房间
        </el-button>
        <span v-if="query.wardId" class="ml-auto text-xs text-slate-400">
          {{ rooms.length }} 间病房 · {{ bedTotal }} 张床位（占用 {{ occupiedTotal }}）
        </span>
      </div>
    </el-card>

    <el-card shadow="never" class="flex min-h-0 flex-1 flex-col">
      <el-table v-loading="loading" :data="filteredRooms" border row-key="id" size="small" data-fill-table :height="tableMaxHeight">
        <el-table-column type="expand" width="36">
          <template #default="{ row }">
            <div class="px-4 py-2">
              <div class="mb-1 flex items-center gap-3">
                <span class="text-xs text-slate-500">{{ row.roomNo }} 房间床位</span>
                <el-button :icon="Plus" v-perm="'ipd:bedRoom:edit'" link size="small" type="primary"
                           @click="openBedCreate(row)">
                  加床
                </el-button>
                <span v-if="!row.beds.length" class="text-xs text-slate-400">该房间还没有床位</span>
              </div>
              <el-table v-if="row.beds.length" :data="row.beds" border size="small">
                <el-table-column label="床位号" prop="bedNo" width="100"/>
                <el-table-column label="床型" width="110">
                  <template #default="{ row: bed }">{{ bedTypeText(bed.bedType) }}</template>
                </el-table-column>
                <el-table-column label="状态" width="90">
                  <template #default="{ row: bed }">
                    <el-tag :type="bedStatusTag(bed.bedStatus)" effect="plain" size="small">
                      {{ bed.bedStatusText }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="患者" min-width="140">
                  <template #default="{ row: bed }">{{ bed.patientName || '—' }}</template>
                </el-table-column>
                <el-table-column label="备注" min-width="140" prop="remark" show-overflow-tooltip/>
                <el-table-column align="center" label="操作" width="140">
                  <template #default="{ row: bed }">
                    <el-button :icon="Edit" v-perm="'ipd:bedRoom:edit'" link size="small" type="primary"
                               @click.stop="openBedEdit(row, bed)">
                      编辑
                    </el-button>
                    <el-button :icon="Delete" v-perm="'ipd:bedRoom:edit'" link size="small" type="danger"
                               @click.stop="onDeleteBed(bed)">
                      删除
                    </el-button>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="房间号" prop="roomNo" width="100"/>
        <el-table-column label="房间名称" min-width="120">
          <template #default="{ row }">{{ row.roomName || '—' }}</template>
        </el-table-column>
        <el-table-column label="房间类型" prop="roomTypeText" width="110"/>
        <el-table-column label="责任医师" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.dutyDoctorText || '—' }}</template>
        </el-table-column>
        <el-table-column label="责任护士" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.dutyNurseText || '—' }}</template>
        </el-table-column>
        <el-table-column align="center" label="床位（占用/总）" width="130">
          <template #default="{ row }">
            <span :class="row.occupiedCount ? 'text-[#1269B5]' : 'text-slate-500'">
              {{ row.occupiedCount || 0 }} / {{ row.bedCount || 0 }}
            </span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="plain" size="small">
              {{ row.statusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column align="center" label="排序" prop="sortNo" width="70"/>
        <el-table-column align="center" label="操作" width="180">
          <template #default="{ row }">
            <el-button :icon="Plus" v-perm="'ipd:bedRoom:edit'" link size="small" type="primary"
                       @click.stop="openBedCreate(row)">
              加床
            </el-button>
            <el-button :icon="Edit" v-perm="'ipd:bedRoom:edit'" link size="small" type="primary"
                       @click.stop="openRoomEdit(row)">
              编辑
            </el-button>
            <el-button :icon="Delete" v-perm="'ipd:bedRoom:edit'" link size="small" type="danger"
                       @click.stop="onDeleteRoom(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <WardRoomEdit v-model="roomVisible" :row="roomRow" :ward-id="query.wardId" @saved="loadRooms"/>
    <WardBedEdit v-model="bedVisible" :room-id="bedRoomId" :rooms="rooms" :row="bedRow"
                 :ward-id="query.wardId" @saved="loadRooms"/>
  </div>
</template>

<script setup>
/**
 * 病区房间维护：病区 → 房间 → 床位。
 * 门牌上的责任医师/责任护士挂在房间上；患者每天由谁负责由管床关系与排班表达。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Delete, Edit, Plus} from '@element-plus/icons-vue';
import DeptWardCascader from '@/components/his/DeptWardCascader.vue';
import {getInpatientWardList} from '@/api/inpatient';
import {deleteWardBed, deleteWardRoom, getWardRoomList} from '@/api/wardRoom';
import WardRoomEdit from './WardRoomEdit.vue';
import WardBedEdit from './WardBedEdit.vue';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const query = reactive({wardId: null, keyword: ''});
/** 顶部科室/病区级联的绑定值（wardId 仍是查询口径） */
const wardPick = ref({deptId: null, wardId: null});
const rooms = ref([]);
const loading = ref(false);

const roomVisible = ref(false);
const roomRow = ref(null);
const bedVisible = ref(false);
const bedRow = ref(null);
const bedRoomId = ref(null);

// 床型文案对齐字典 his_bed_type；急诊另有抢救/留观床
const bedTypeText = (type) => ({normal: '普通', RESCUE: '抢救', OBSERVE: '留观', MONITOR: '监护', ICU: '重症 ICU', VIP: '特需 VIP'}[type] || type || '—');
const bedStatusTag = (s) => ({0: 'info', 1: 'success', 2: 'danger', 3: 'warning'}[s] || 'info');

const bedTotal = computed(() => rooms.value.reduce((sum, r) => sum + (r.bedCount || 0), 0));
const occupiedTotal = computed(() => rooms.value.reduce((sum, r) => sum + (r.occupiedCount || 0), 0));

const filteredRooms = computed(() => {
  const kw = (query.keyword || '').trim();
  if (!kw) return rooms.value;
  return rooms.value.filter((r) => {
    if ((r.roomNo || '').includes(kw) || (r.roomName || '').includes(kw)) return true;
    return (r.beds || []).some((b) => (b.bedNo || '').includes(kw) || (b.patientName || '').includes(kw));
  });
});

const loadWards = async () => {
  try {
    const res = await getInpatientWardList();
    const wards = res.data || [];
    if (!query.wardId && wards.length) {
      query.wardId = wards[0].wardId;
      wardPick.value = {wardId: wards[0].wardId, deptId: wards[0].deptId ?? null};
    }
  } catch (e) {
    console.error('[病区房间] 加载病区失败', e);
    ElMessage.error('加载病区失败');
  }
};

const loadRooms = async () => {
  if (!query.wardId) return;
  loading.value = true;
  try {
    const res = await getWardRoomList(query.wardId);
    rooms.value = res.data || [];
  } catch (e) {
    console.error('[病区房间] 加载房间失败', e);
    ElMessage.error(e?.message || '加载房间失败');
  } finally {
    loading.value = false;
  }
};

const onWardPick = (val) => {
  query.wardId = val?.wardId || null;
  wardPick.value = {wardId: query.wardId, deptId: val?.deptId ?? null};
  query.keyword = '';
  loadRooms();
};

const openRoomCreate = () => {
  roomRow.value = null;
  roomVisible.value = true;
};

const openRoomEdit = (row) => {
  roomRow.value = row;
  roomVisible.value = true;
};

const openBedCreate = (room) => {
  bedRow.value = null;
  bedRoomId.value = room.id;
  bedVisible.value = true;
};

const openBedEdit = (room, bed) => {
  bedRow.value = bed;
  bedRoomId.value = room.id;
  bedVisible.value = true;
};

const onDeleteRoom = async (row) => {
  try {
    await ElMessageBox.confirm(
        `删除房间「${row.roomNo}」？房间下还有 ${row.bedCount || 0} 张床位时不能删除。`, '确认删除', {type: 'warning'});
  } catch {
    return;
  }
  try {
    await deleteWardRoom(row.id);
    ElMessage.success('房间已删除');
    loadRooms();
  } catch (e) {
    ElMessage.error(e?.message || '删除失败');
  }
};

const onDeleteBed = async (bed) => {
  try {
    await ElMessageBox.confirm(`删除床位「${bed.bedNo}」？占用中的床位不能删除。`, '确认删除', {type: 'warning'});
  } catch {
    return;
  }
  try {
    await deleteWardBed(bed.bedId);
    ElMessage.success('床位已删除');
    loadRooms();
  } catch (e) {
    ElMessage.error(e?.message || '删除失败');
  }
};

onMounted(async () => {
  await loadWards();
  await loadRooms();
});
</script>
