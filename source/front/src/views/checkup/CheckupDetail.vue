<template>
  <!-- 结果明细弹窗 -->
  <el-dialog v-model="visible" :title="`结果明细 - ${detail?.patientName || ''}（${detail?.recordNo || ''}）`"
             top="4vh" width="860px">
    <div v-if="detail" class="detail-scroll" data-testid="checkup-result-panel">
      <p class="text-sm text-gray-500 mb-2">
        状态：
        <el-tag :type="statusTag(detail.recordStatus)" size="small">{{ statusText(detail.recordStatus) }}</el-tag>
        <span class="ml-3">套餐：{{ detail.packageName }}（¥{{ detail.totalAmount }}）</span>
      </p>
      <el-table :data="detail.results || []" border size="small">
        <el-table-column label="组合 / 项目" min-width="190">
          <template #default="{ row }">
            <div class="text-xs text-gray-500">{{ row.groupName || '—' }}</div>
            <div>{{ row.itemName }}</div>
          </template>
        </el-table-column>
        <el-table-column label="参考范围" width="180">
          <template #default="{ row }">
            {{ row.refStandard || '—' }}<span v-if="row.unit" class="text-gray-400">（{{ row.unit }}）</span>
          </template>
        </el-table-column>
        <el-table-column label="结果值" min-width="170">
          <template #default="{ row }">
            <el-input v-model="row.resultValue" :data-testid="`checkup-result-input-${row.id}`" :disabled="!canEdit"
                      size="small"/>
          </template>
        </el-table-column>
        <el-table-column label="标志" width="100">
          <template #default="{ row }">
            <el-select v-model="row.abnormalFlag" :disabled="!canEdit" :fit-input-width="false"
                       size="small">
              <el-option v-for="d in flagDict" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="小结" min-width="140">
          <template #default="{ row }">
            <el-input v-model="row.summaryText" :disabled="!canEdit" size="small"/>
          </template>
        </el-table-column>
        <el-table-column label="医师" width="90">
          <template #default="{ row }">
            <el-input v-model="row.checkerName" :disabled="!canEdit" size="small"/>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="80">
          <template #default="{ row }">
            <el-button v-if="detail.recordStatus !== 4" v-perm="'checkup:result:save'" link size="small"
                       type="primary"
                       @click="saveOne(row)">保存
            </el-button>
            <el-tag v-else :type="flagTag(row.abnormalFlag)" size="small">{{ flagText(row.abnormalFlag) }}</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <template #footer>
      <el-button v-if="detail?.recordStatus === 3 && canConclude" v-perm="'checkup:record:conclude'"
                 data-testid="checkup-conclude-btn" type="primary"
                 @click="emit('conclude', detail)">总检出报告
      </el-button>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 体检结果明细（按 id 自取数；结果录入逐行保存后原地刷新明细）
 * 行数据由父页面传入仅用于「打开瞬间不闪白」，正式数据以 getCheckupRecord 为准。
 * 「总检出报告」按钮把当前明细抛给父页面去开总检弹框（与行操作列的总检共用一个入口）。
 */
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {checkupResultSave, getCheckupRecord} from '@/api/checkup';
import {dictLabelText} from '@/lib/utils';
import {checkupFlagTag as flagTag, checkupStatusTag as statusTag} from '@/lib/checkup';
import {hasPerm} from '@/lib/perm';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [Number, String], default: null},
  row: {type: Object, default: null},
  statusDict: {type: Array, default: () => []},
  flagDict: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'conclude']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const statusText = (v) => dictLabelText(props.statusDict, v);
const flagText = (v) => dictLabelText(props.flagDict, v);

const detail = ref(null);

/** 结果录入权：无此权限（系统管理员、院领导、前台等）弹窗一律只读 */
const canEdit = computed(() => props.modelValue && detail.value?.recordStatus !== 4 && hasPerm('checkup:result:save'));
/** 总检入口：临床结论只认 checkup:record:conclude */
const canConclude = computed(() => hasPerm('checkup:record:conclude'));

watch(
  () => props.modelValue,
  async (v) => {
    if (!v) return;
    detail.value = props.row || null;
    try {
      const res = await getCheckupRecord(props.id);
      detail.value = res?.data || null;
    } catch (e) {
      
      visible.value = false;
    }
  }
);

const saveOne = async (row) => {
  if (!row.resultValue || !String(row.resultValue).trim())
    return ElMessage.warning('请填写结果值');
  try {
    await checkupResultSave({
      resultId: row.id, resultValue: row.resultValue, abnormalFlag: row.abnormalFlag ?? 0,
      summaryText: row.summaryText, checkerName: row.checkerName,
    });
    ElMessage.success('结果已保存');
    const res = await getCheckupRecord(detail.value.id);
    detail.value = res?.data;
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
</script>

<style scoped>
/* 结果明细在弹框内滚动：滚动条挂在弹框上，页面本身不滚 */
.detail-scroll {
  /* 顶距 4vh + 标题 + 页脚要压在一屏内，遮罩层才不会被撑出第二条滚动条 */
  max-height: calc(92vh - 170px);
  overflow-y: auto;
  padding-right: 6px;
}

.detail-scroll::-webkit-scrollbar {
  width: 8px;
}

.detail-scroll::-webkit-scrollbar-thumb {
  background: #cbd5e1;
  border-radius: 4px;
}

.detail-scroll::-webkit-scrollbar-track {
  background: transparent;
}
</style>

