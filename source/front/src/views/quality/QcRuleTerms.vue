<template>
  <el-dialog v-model="visible" :title="`规则词表 · ${rule?.ruleName || ''}`" width="1000px">
    <div class="mb-3 flex items-start justify-between gap-3">
      <p class="text-xs leading-5 text-slate-500">
        编码 {{ rule?.ruleCode }}｜命中口径由词条决定：性别限定看「词 + 性别」，适应证看「词 + 关系右值」，
        年龄看「词 + 年龄区间」。保存即生效。
      </p>
      <el-button v-perm="'ipd:qcRule:edit'" data-testid="qc-term-add" type="primary" @click="openEdit()">
        新增词条
      </el-button>
    </div>

    <el-table v-loading="loading" :data="page.records" data-testid="qc-term-table" max-height="420">
      <el-table-column label="词" min-width="150" prop="term" show-overflow-tooltip/>
      <el-table-column label="词类型" prop="termTypeText" width="100"/>
      <el-table-column label="性别" prop="termGenderText" width="80"/>
      <el-table-column label="匹配方式" prop="matchModeText" width="90"/>
      <el-table-column label="关系右值" min-width="140" prop="targetTerm">
        <template #default="{ row }">{{ row.targetTerm || '—' }}</template>
      </el-table-column>
      <el-table-column label="年龄区间" width="110">
        <template #default="{ row }">
          <span v-if="row.ageMin != null || row.ageMax != null">
            {{ row.ageMin ?? '不限' }} ~ {{ row.ageMax ?? '不限' }}{{ row.ageUnitText || '' }}
          </span>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column align="center" label="排序" prop="sortOrder" width="70"/>
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="140" prop="remark" show-overflow-tooltip/>
      <el-table-column fixed="right" label="操作" width="120">
        <template #default="{ row }">
          <OpCell :actions="termActions(row)"/>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="PAGE_SIZES" :total="page.total" class="mt-3 justify-end"
                   data-testid="qc-term-pagination" layout="total, sizes, prev, pager, next"
                   @current-change="loadPage" @size-change="onSizeChange"/>
  </el-dialog>
</template>

<script setup>
/**
 * 规则词表维护（挂在规则列表的「词表」动作上）
 *
 * 词条是规则的命中素材：同一规则下「词 + 关系右值」唯一，词条不许跨规则搬（不同规则的
 * 匹配语义不同）。词表可以逻辑删除，跟规则主档「只停用不删除」不是同一档事。
 */
import {computed, ref, watch} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {hasPerm} from '@/lib/perm';
import OpCell from '@/components/his/OpCell.vue';
import {deleteQcRuleTerm, listQcRuleTermPage} from '@/api/qcRule';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  rule: {type: Object, default: null},
  canEdit: {type: Boolean, default: false}
});
// term-edit：把"编辑某个词条"交给父页面开平级弹框。词条弹框不能套在本弹框里——
// Element Plus 嵌套 dialog + append-to-body 时关闭动画会停在 leave 状态，弹框关不掉。
const emit = defineEmits(['update:modelValue', 'saved', 'term-edit']);
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
});

const query = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, keyword: '', termType: null, status: null});
const page = ref({records: [], total: 0});
const loading = ref(false);

const loadPage = async () => {
  if (!props.rule?.ruleCode) return;
  loading.value = true;
  try {
    const res = await listQcRuleTermPage({...query.value, ruleCode: props.rule.ruleCode});
    page.value = res?.data || {records: [], total: 0};
  } finally {
    loading.value = false;
  }
};
const onSizeChange = () => {
  query.value.pageNum = 1;
  loadPage();
};

watch(visible, (open) => {
  if (!open) return;
  query.value = {pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, keyword: '', termType: null, status: null};
  loadPage();
});

const openEdit = (row) => {
  emit('term-edit', row || null);
};

const doDelete = (row) => {
  ElMessageBox.confirm(`删除词条「${row.term}」？删掉后该词不再参与本规则命中。`, '删除词条', {type: 'warning'})
      .then(async () => {
        const res = await deleteQcRuleTerm(row.id);
        if (res?.code === 200) {
          ElMessage.success('已删除');
          loadPage();
          emit('saved');
        }
      }).catch(() => {
  });
};

const termActions = (row) => [
  {key: 'edit', label: '编辑', type: 'primary', show: props.canEdit || hasPerm('ipd:qcRule:edit'), on: () => openEdit(row)},
  {key: 'del', label: '删除', type: 'danger', danger: true, show: props.canEdit || hasPerm('ipd:qcRule:edit'), on: () => doDelete(row)}
];

// 词条保存后由父页面回调刷新（详情/词表两处共用一条刷新入口）
defineExpose({reload: loadPage});
</script>