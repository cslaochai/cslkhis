<template>
  <!-- 手术间装备清单（WS/T 835 配置档位）：一行 = 这间房按标准应配的一个品目 -->
  <el-dialog v-model="visible" :title="`装备清单 · ${roomName || '手术间'}`" top="6vh" width="920px">
    <div class="mb-3 flex items-start justify-between gap-3">
      <div class="text-[12px] leading-5 text-slate-500">
        按 <b>WS/T 835—2024《手术室医学装备配置标准》</b> 建：A 档各级医院应配、B 档三级增配、C 档选配，应配数量取标准第 6 章。
        <br/>「实有台账」填这间房在册那一台的设备编码，<b>留空即标记配置缺口</b>（清单管「应配」，台账管「实有」）。
      </div>
      <div class="flex shrink-0 items-center gap-2">
        <el-button size="small" @click="fillStandard">载入 A 档标配</el-button>
        <el-button v-perm="'ipd:surgery:add'" :icon="Plus" size="small" type="primary" @click="addRow">加一项</el-button>
      </div>
    </div>

    <div class="mb-2 flex items-center gap-4 text-[12px] text-slate-500">
      <span>共 <b class="text-slate-900">{{ rows.length }}</b> 项</span>
      <span>已建档 <b class="text-emerald-600">{{ boundCount }}</b></span>
      <span>缺口 <b :class="gapCount ? 'text-amber-600' : 'text-slate-400'">{{ gapCount }}</b></span>
    </div>

    <el-table v-loading="loading" :data="rows" data-testid="room-equipment-table" max-height="420" size="small">
      <el-table-column align="center" label="编号" width="70">
        <template #default="{ row }">
          <el-input v-model.number="row.itemNo" :disabled="!editable" placeholder="—" size="small"/>
        </template>
      </el-table-column>
      <el-table-column label="装备品目" min-width="210">
        <template #default="{ row }">
          <el-select
              v-model="row.itemName"
              :disabled="!editable"
              allow-create
              class="w-full"
              default-first-option
              filterable
              size="small"
              @change="(v) => onPickItem(row, v)"
          >
            <el-option v-for="c in CATALOG" :key="c.itemName" :label="c.itemName" :value="c.itemName"/>
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="档位" width="140">
        <template #default="{ row }">
          <el-select v-model="row.tier" :disabled="!editable" size="small">
            <el-option v-for="t in TIERS" :key="t.value" :label="t.label" :value="t.value"/>
          </el-select>
        </template>
      </el-table-column>
      <el-table-column align="center" label="应配" width="100">
        <template #default="{ row }">
          <el-input-number v-model="row.requiredQty" :disabled="!editable" :max="99" :min="0" controls-position="right"
                           size="small" style="width: 84px"/>
        </template>
      </el-table-column>
      <el-table-column label="实有台账编码" width="150">
        <template #default="{ row }">
          <el-input v-model="row.equipmentCode" :disabled="!editable" maxlength="32" placeholder="如 EQ093"
                    size="small"/>
        </template>
      </el-table-column>
      <el-table-column align="center" label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="hasCode(row) ? 'success' : 'warning'" size="small">
            {{ hasCode(row) ? '已建档' : '缺口' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column align="center" label="操作" width="70">
        <template #default="{ $index }">
          <el-button v-perm="'ipd:surgery:add'" :disabled="!editable" link size="small" type="danger"
                     @click="removeRow($index)">删除
          </el-button>
        </template>
      </el-table-column>
      <template #empty>
        <div class="py-4 text-[12px] text-slate-400">这间房还没有装备清单（点「载入 A 档标配」从标准起建）</div>
      </template>
    </el-table>

    <template #footer>
      <div class="flex items-center justify-between">
        <span class="text-[12px] text-slate-400">
          {{ editable ? '清单是「应配」，保存后整份替换这间房原有清单' : '没有编辑权限（ipd:surgery:add），当前只读' }}
        </span>
        <div class="flex gap-2">
          <el-button @click="visible = false">关闭</el-button>
          <el-button v-perm="'ipd:surgery:add'" :disabled="!editable" :loading="saving" type="primary" @click="save">
            保存
          </el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {Plus} from '@element-plus/icons-vue';
import {getRoomEquipmentList, saveRoomEquipmentBatch} from '@/api/inpatientOperation';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  roomId: {type: [String, Number], default: ''},
  roomName: {type: String, default: ''},
  editable: {type: Boolean, default: true},
});

const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const TIERS = [
  {value: 1, label: 'A-基础必配'},
  {value: 2, label: 'B-三级增配'},
  {value: 3, label: 'C-选配'},
];

/**
 * WS/T 835—2024 附录 A 常用品目（编号取表 A.1）。
 * 只作为录入建议与「载入 A 档标配」的底稿，不是权威目录：医院可按 5.3.3 条款自建标准未列出的品目，品目框可自由填写。
 */
const CATALOG = [
  {itemNo: 1, itemName: '医用氧气终端', itemGroup: '手术间内基础装备', tier: 1, requiredQty: 2},
  {itemNo: 2, itemName: '手术无影灯', itemGroup: '手术间内基础装备', tier: 1, requiredQty: 1},
  {itemNo: 3, itemName: '手术台', itemGroup: '手术间内基础装备', tier: 1, requiredQty: 1},
  {itemNo: 5, itemName: '医用电动吸引器械', itemGroup: '手术间内基础装备', tier: 1, requiredQty: 1},
  {itemNo: 6, itemName: '医用车', itemGroup: '手术间内基础装备', tier: 1, requiredQty: 1},
  {itemNo: 10, itemName: '吊桥吊塔', itemGroup: '手术间内基础装备', tier: 2, requiredQty: 1},
  {itemNo: 13, itemName: '麻醉机', itemGroup: '基础麻醉装备', tier: 1, requiredQty: 1},
  {itemNo: 14, itemName: '病人监护设备', itemGroup: '基础麻醉装备', tier: 1, requiredQty: 1},
  {itemNo: 15, itemName: '氧气吸入器', itemGroup: '基础麻醉装备', tier: 1, requiredQty: 1},
  {itemNo: 16, itemName: '气管插管用喉镜', itemGroup: '基础麻醉装备', tier: 1, requiredQty: 1},
  {itemNo: 17, itemName: '注射泵', itemGroup: '基础麻醉装备', tier: 1, requiredQty: 2},
  {itemNo: 19, itemName: '输液泵', itemGroup: '基础麻醉装备', tier: 2, requiredQty: 1},
  {itemNo: 20, itemName: '中央监护系统', itemGroup: '基础麻醉装备', tier: 2, requiredQty: 1},
  {itemNo: 26, itemName: '手术辅助照明灯', itemGroup: '手术辅助装备', tier: 2, requiredQty: 1},
  {itemNo: 27, itemName: '高频手术设备', itemGroup: '手术辅助装备', tier: 2, requiredQty: 1},
  {itemNo: 28, itemName: '医用清洗器', itemGroup: '手术辅助装备', tier: 2, requiredQty: 1},
  {itemNo: 33, itemName: '消毒灭菌设备', itemGroup: '手术辅助装备', tier: 3, requiredQty: 1},
  {itemNo: 35, itemName: '手术显微镜', itemGroup: '手术辅助装备', tier: 3, requiredQty: 1},
  {itemNo: 54, itemName: '超声回波多普勒成像设备', itemGroup: '麻醉辅助装备', tier: 2, requiredQty: 1},
  {itemNo: 61, itemName: '体外除颤设备', itemGroup: '麻醉辅助装备', tier: 1, requiredQty: 1},
  {itemNo: 62, itemName: '气管插管用喉镜(带视频显示)', itemGroup: '麻醉辅助装备', tier: 1, requiredQty: 1},
];

const rows = ref([]);
const loading = ref(false);
const saving = ref(false);

const hasCode = (row) => !!(row.equipmentCode || '').trim();
const boundCount = computed(() => rows.value.filter(hasCode).length);
const gapCount = computed(() => rows.value.length - boundCount.value);

const load = async () => {
  if (!props.roomId) {
    rows.value = [];
    return;
  }
  loading.value = true;
  try {
    const res = await getRoomEquipmentList(props.roomId);
    rows.value = (res.data || []).map((r) => ({
      itemNo: r.itemNo ?? null,
      itemName: r.itemName || '',
      itemGroup: r.itemGroup || null,
      tier: r.tier ?? 1,
      requiredQty: r.requiredQty ?? 1,
      equipmentCode: r.equipmentCode || '',
      remark: r.remark || null,
    }));
  } catch (error) {
    console.error('加载手术间装备清单失败', error);
  } finally {
    loading.value = false;
  }
};

watch([visible, () => props.roomId], ([open]) => {
  if (open) load();
}, {immediate: true});

const addRow = () => {
  rows.value.push({
    itemNo: null,
    itemName: '',
    itemGroup: null,
    tier: 1,
    requiredQty: 1,
    equipmentCode: '',
    remark: null,
  });
  if (!editable.value) return;
};

/** 从品目下拉选中（或手输同名）时带出标准编号/品类/档位/应配数量 */
const onPickItem = (row, name) => {
  const hit = CATALOG.find((c) => c.itemName === name);
  if (!hit) return;
  row.itemNo = hit.itemNo;
  row.itemGroup = hit.itemGroup;
  row.tier = hit.tier;
  row.requiredQty = hit.requiredQty;
};

/** 载入 A 档标配：只补清单里没有的品目，不覆盖已有行（已有行可能已填了实有编码） */
const fillStandard = () => {
  const exists = new Set(rows.value.map((r) => (r.itemName || '').trim()));
  CATALOG.filter((c) => c.tier === 1).forEach((c) => {
    if (exists.has(c.itemName)) return;
    rows.value.push({
      itemNo: c.itemNo,
      itemName: c.itemName,
      itemGroup: c.itemGroup,
      tier: c.tier,
      requiredQty: c.requiredQty,
      equipmentCode: '',
      remark: null,
    });
  });
};

const removeRow = (index) => {
  rows.value.splice(index, 1);
};

/** 编号框允许留空：空串转 null，避免 Jackson 把 '' 反序列化失败 */
const toIntOrNull = (v) => {
  if (v === '' || v === null || v === undefined) return null;
  const n = Number(v);
  return Number.isInteger(n) && n > 0 ? n : null;
};

const save = async () => {
  if (!rows.value.length) {
    ElMessage.warning('清单为空，至少保留一项');
    return;
  }
  const blank = rows.value.find((r) => !(r.itemName || '').trim());
  if (blank) {
    ElMessage.warning('有品目名称为空的行，补齐或删掉后再保存');
    return;
  }
  const badQty = rows.value.find((r) => r.requiredQty === null || r.requiredQty === undefined || r.requiredQty === '');
  if (badQty) {
    ElMessage.warning(`「${badQty.itemName}」的应配数量没填，补齐后再保存`);
    return;
  }
  saving.value = true;
  try {
    await saveRoomEquipmentBatch({
      roomId: props.roomId,
      items: rows.value.map((r) => ({
        // 编号框允许留空：空串转 null，避免 Jackson 把 '' 反序列化失败
        itemNo: toIntOrNull(r.itemNo),
        itemName: (r.itemName || '').trim(),
        itemGroup: r.itemGroup || null,
        tier: r.tier,
        requiredQty: r.requiredQty,
        equipmentCode: (r.equipmentCode || '').trim() || null,
        remark: r.remark || null,
      })),
    });
    ElMessage.success('装备清单已保存');
    emit('saved');
    visible.value = false;
  } catch (error) {
    console.error('保存手术间装备清单失败', error);
  } finally {
    saving.value = false;
  }
};
</script>
