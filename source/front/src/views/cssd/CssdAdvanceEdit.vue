<template>
  <el-dialog
    v-model="visible"
    :title="`流转 — ${d.packName || form.packName || form.packNo}`"
    width="900px"
    top="4vh"
    class="cssd-adv-dialog">
    <div v-loading="detailLoading">
      <!-- 一、包档案：整只包的身份与去向。流转的人靠它判断这包该不该往下推 -->
      <div class="cssd-adv-sec-title">
        <span>包档案</span>
        <el-tag :type="cssdStatusTag(d.status)" size="small">{{ d.statusText || '—' }}</el-tag>
      </div>
      <el-descriptions :column="3" border size="small" class="cssd-adv-desc">
        <el-descriptions-item label="条码">{{ form.packNo }}</el-descriptions-item>
        <el-descriptions-item label="包名">{{ d.packName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="归属科室">{{ d.deptName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="灭菌方式">{{ d.sterilizeMethodText || '—' }}</el-descriptions-item>
        <el-descriptions-item label="包内器械">
          <span v-if="d.items && d.items.length">{{ d.items.length }} 项 / {{ d.itemQty }} 件</span>
          <span v-else class="text-slate-400">未维护清单</span>
        </el-descriptions-item>
        <el-descriptions-item label="本环节">
          <span class="text-slate-500">{{ d.statusText || '—' }}</span>
          <span class="mx-1 text-slate-400">→</span>
          <el-tag type="primary" size="small">{{ form.nextNodeName || '—' }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="灭菌锅次 / 批次">
          <span v-if="d.sterilizerNo">{{ d.sterilizerNo }} / {{ d.batchNo || '—' }}</span>
          <span v-else class="text-slate-400">未入灭菌</span>
        </el-descriptions-item>
        <el-descriptions-item label="回收批次">
          <span v-if="d.applyGroupNo">{{ d.applyGroupNo }}</span>
          <span v-else class="text-slate-400">—</span>
          <span v-if="d.applyQty" class="ml-2 text-xs text-slate-400">同批 {{ d.applyQty }} 只</span>
        </el-descriptions-item>
        <el-descriptions-item label="最近流转">{{ d.lastNodeTime || '—' }}</el-descriptions-item>
        <el-descriptions-item label="来源" :span="3">{{ sourceText }}</el-descriptions-item>
        <el-descriptions-item v-if="d.diffNote" label="交接差异" :span="3">
          <span class="text-rose-600">{{ d.diffNote }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="送交" :span="d.signBy ? 2 : 3">
          {{ d.applyBy || '直收' }}
          <span class="ml-2 text-slate-400">{{ d.applyTime || '' }}</span>
        </el-descriptions-item>
        <el-descriptions-item v-if="d.signBy" label="签收">
          {{ d.signBy }}
          <span class="ml-2 text-slate-400">{{ d.signTime || '' }}</span>
        </el-descriptions-item>
      </el-descriptions>

      <!-- 二、包内器械：回收清点、配包核对都要对着这张单点数 -->
      <div class="cssd-adv-sec-title mt-4">
        <span>包内器械</span>
        <span class="text-xs font-normal text-slate-400">
          {{ d.items && d.items.length ? `${d.items.length} 项 / 共 ${d.itemQty} 件` : '模板未维护清单' }}
        </span>
      </div>
      <div v-if="d.items && d.items.length" class="cssd-adv-items">
        <div v-for="it in d.items" :key="it.id" class="cssd-adv-item">
          <span class="cssd-adv-item-name">{{ it.itemName }}</span>
          <span v-if="it.spec" class="cssd-adv-item-spec">{{ it.spec }}</span>
          <span class="cssd-adv-item-qty">×{{ it.quantity }}{{ it.unit || '件' }}</span>
        </div>
      </div>
      <div v-else class="cssd-adv-empty">包名为历史快照，未匹配到模板器械清单；清点以实物为准。</div>

      <!-- 三、已走节点：判断能不能往下推的依据，比如灭菌前后、是否曾因不合格退回 -->
      <div class="cssd-adv-sec-title mt-4">
        <span>已走节点</span>
        <span class="text-xs font-normal text-slate-400">{{ traces.length }} 个</span>
      </div>
      <div class="cssd-adv-trace">
        <div v-for="t in traces" :key="t.id" class="cssd-adv-node">
          <span class="cssd-adv-node-name" :class="{ 'is-ng': t.result === 2 }">{{ t.nodeTypeText }}</span>
          <span class="cssd-adv-node-time">{{ fmtTime(t.nodeTime) }}</span>
          <span class="cssd-adv-node-op">{{ t.operatorName }}</span>
          <span v-if="t.sterilizerNo" class="cssd-adv-node-no">{{ t.sterilizerNo }}</span>
          <span v-if="t.result === 2" class="text-xs text-rose-600">不合格</span>
          <el-tooltip v-if="t.remark" :content="t.remark" placement="top">
            <span class="cssd-adv-node-remark">{{ t.remark }}</span>
          </el-tooltip>
        </div>
        <div v-if="!traces.length" class="text-xs text-slate-400">尚未产生流转节点</div>
      </div>

      <!-- 四、本环节：只填这一步真正要写进追溯链的东西 -->
      <div class="cssd-adv-sec-title mt-4">
        <span>本环节</span>
        <span class="text-xs font-normal text-slate-400">推进到「{{ form.nextNodeName || '—' }}」</span>
      </div>
      <div class="cssd-adv-form">
        <el-form label-width="96px">
          <el-form-item label="操作人">
            <el-input v-model="form.operatorName" placeholder="不填默认当前登录人" style="width: 240px"/>
          </el-form-item>
          <template v-if="form.nextNodeName.startsWith('灭菌')">
            <el-form-item label="灭菌方式" required>
              <el-select v-model="form.sterilizeMethod" placeholder="选灭菌方式" style="width: 240px">
                <el-option v-for="d in methodDict" :key="d.dictValue" :label="d.dictLabel"
                           :value="Number(d.dictValue)"/>
              </el-select>
            </el-form-item>
            <el-form-item label="灭菌锅次" required>
              <el-select
                v-model="form.sterilizerNo"
                allow-create
                clearable
                default-first-option
                filterable
                placeholder="选灭菌器，也可手填锅次"
                style="width: 240px">
                <el-option
                  v-for="dev in sterilizers"
                  :key="dev.deviceNo"
                  :label="`${dev.deviceName}（${dev.deviceNo}）`"
                  :value="dev.deviceNo"/>
              </el-select>
              <span class="ml-2 text-xs text-slate-400">设备报生物监测阳性时按锅次锁定批次</span>
            </el-form-item>
            <el-form-item label="批次号" required>
              <el-input v-model="form.batchNo" style="width: 240px"/>
            </el-form-item>
          </template>
          <template v-if="form.nextNodeName.startsWith('储存')">
            <el-form-item label="节点结果" required>
              <el-radio-group v-model="form.result">
                <el-radio :value="1">合格，入待发放</el-radio>
                <el-radio :value="2">不合格，退回清洗</el-radio>
              </el-radio-group>
            </el-form-item>
          </template>
          <el-form-item label="备注">
            <el-input v-model="form.remark" :rows="2" type="textarea" placeholder="本环节实际处置"/>
          </el-form-item>
        </el-form>
      </div>
    </div>
    <template #footer>
      <el-button v-perm="'asset:cssd:edit'" type="primary" :loading="saving" @click="submitAdvance">确认流转</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {cssdAdvance, getCssdDetail} from '@/api/cssd';
import {iotDeviceSelectList} from '@/api/iot';
import {cssdStatusTag, fmtTime} from '@/lib/cssd';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 目标器械包行（列表「流转」按钮传入，状态决定下一节点）
  row: {type: Object, default: null},
  // 灭菌方式字典：灭菌方式由供应室在本节点确定（申请端不选）
  methodDict: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const form = reactive({
  packId: null, packNo: '', packName: '', nextNodeName: '',
  operatorName: '', sterilizeMethod: null, sterilizerNo: '', batchNo: '', result: 1, remark: '',
});
// 状态 → 下一节点名
const NEXT_NODE = {1: '清洗', 2: '打包', 3: '灭菌', 4: '储存（灭菌完成入储存）', 5: '发放'};

const detail = ref(null);
const detailLoading = ref(false);
const saving = ref(false);
const d = computed(() => detail.value || {});
const traces = computed(() => d.value.traces || []);
// 来源行：手术来源展示患者与术式，供应室直收标明无来源
const sourceText = computed(() => {
  const v = d.value;
  if (!v.sourceType || v.sourceType === 2) return '供应室直收';
  const no = v.sourceNo ? `（${v.sourceNo}）` : '';
  if (v.sourceDesc) return `${v.sourceDesc}${no}`;
  return no ? `手术单${no}` : '手术来源';
});

// 灭菌器设备清单：锅次填设备编号才能和设备遥测对账
const sterilizers = ref([]);
const loadSterilizers = async () => {
  if (sterilizers.value.length) return;
  try {
    const res = await iotDeviceSelectList({deviceType: 'sterilizer'});
    if (res.code === 200) sterilizers.value = res.data || [];
  } catch (e) {
    // 设备台账拉不到不阻断流转，锅次仍可手填
    console.error(e);
  }
};

const loadDetail = async () => {
  detailLoading.value = true;
  try {
    const res = await getCssdDetail(form.packId);
    if (res.code === 200) detail.value = res.data;
  } catch (e) {
    console.error('器械包详情加载失败', e);
  } finally {
    detailLoading.value = false;
  }
};

watch(visible, (open) => {
  if (!open) return;
  const row = props.row || {};
  Object.assign(form, {
    // id 是 19 位雪花，出参为字符串；这里绝不能 Number() —— JS 只有 53 位精度，
    // 转数字末位就被改写，后端报「器械包不存在（id=2135332355022307300）」。
    packId: row.id, packNo: row.packNo, packName: row.packName,
    nextNodeName: NEXT_NODE[row.status] || '',
    operatorName: '', sterilizeMethod: null, sterilizerNo: '', batchNo: '', result: 1, remark: '',
  });
  detail.value = null;
  loadDetail();
  if (form.nextNodeName.startsWith('灭菌')) loadSterilizers();
});

const submitAdvance = async () => {
  if (form.nextNodeName.startsWith('灭菌') && (!form.sterilizerNo.trim() || !form.batchNo.trim())) {
    ElMessage.warning('推进到灭菌节点必须填灭菌锅次与批次号');
    return;
  }
  if (form.nextNodeName.startsWith('灭菌') && !form.sterilizeMethod) {
    ElMessage.warning('推进到灭菌节点必须选灭菌方式');
    return;
  }
  saving.value = true;
  try {
    const res = await cssdAdvance({
      packId: form.packId,
      operatorName: form.operatorName || undefined,
      sterilizeMethod: form.sterilizeMethod || undefined,
      sterilizerNo: form.sterilizerNo.trim() || undefined,
      batchNo: form.batchNo.trim() || undefined,
      result: form.result,
      remark: form.remark || undefined,
    });
    if (res.code === 200) {
      ElMessage.success('流转成功');
      visible.value = false;
      emit('saved');
    }
  } catch (e) {
    console.error(e);
  } finally {
    saving.value = false;
  }
};
</script>

<style scoped>
.cssd-adv-sec-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
  font-size: 13px;
  font-weight: 600;
  color: #303133;
}

/* 标签列宽固定，三列才对齐；否则「灭菌方式」「包内器械」按内容撑开，整块看着东倒西歪 */
.cssd-adv-desc :deep(.el-descriptions__label) {
  width: 96px;
  white-space: nowrap;
  color: #606266;
}

.cssd-adv-items {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 8px;
  max-height: 108px;
  overflow-y: auto;
  padding: 8px 10px;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  background: #fafafa;
}

.cssd-adv-item {
  display: inline-flex;
  align-items: baseline;
  gap: 4px;
  padding: 2px 8px;
  border-radius: 12px;
  background: #fff;
  border: 1px solid #e4e7ed;
  font-size: 12px;
  line-height: 18px;
}

.cssd-adv-item-name {
  color: #303133;
}

.cssd-adv-item-spec {
  color: #909399;
}

.cssd-adv-item-qty {
  color: #1269b5;
  font-weight: 500;
}

.cssd-adv-empty {
  padding: 10px 12px;
  border: 1px dashed #dcdfe6;
  border-radius: 4px;
  font-size: 12px;
  color: #909399;
}

.cssd-adv-trace {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 8px;
  max-height: 132px;
  overflow-y: auto;
  padding: 8px 10px;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  background: #fafafa;
}

.cssd-adv-node {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 2px 8px;
  border-radius: 12px;
  background: #fff;
  border: 1px solid #e4e7ed;
  font-size: 12px;
  line-height: 18px;
}

.cssd-adv-node-name {
  color: #1269b5;
  font-weight: 500;
}

.cssd-adv-node-name.is-ng {
  color: #e11d48;
}

.cssd-adv-node-time,
.cssd-adv-node-no {
  color: #909399;
}

.cssd-adv-node-op {
  color: #606266;
}

.cssd-adv-node-remark {
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #909399;
}

.cssd-adv-form {
  margin-top: 16px;
  padding: 14px 16px 2px;
  border-radius: 4px;
  background: #f7f9fc;
  border: 1px solid #ebeef5;
}
</style>
