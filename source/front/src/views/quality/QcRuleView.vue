<template>
  <div class="space-y-6">
    <el-card class="query-card" shadow="never">
      <div class="query-grid-wrap">
        <el-form class="query-grid" label-width="70px">
          <el-form-item label="关键词">
            <el-input v-model="query.keyword" clearable data-testid="qc-rule-keyword"
                      placeholder="规则编码 / 名称" @keyup.enter="doSearch"/>
          </el-form-item>
          <el-form-item label="分类">
            <el-select v-model="query.category" clearable data-testid="qc-rule-category" placeholder="全部">
              <el-option v-for="c in CATEGORY_ITEMS" :key="c.value" :label="c.label" :value="c.value"/>
            </el-select>
          </el-form-item>
          <el-form-item label="规则类型">
            <el-select v-model="query.ruleType" clearable data-testid="qc-rule-type" placeholder="全部">
              <el-option v-for="t in RULE_TYPE_ITEMS" :key="t.value" :label="t.label" :value="t.value"/>
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" clearable data-testid="qc-rule-status" placeholder="全部">
              <el-option label="启用" :value="1"/>
              <el-option label="停用" :value="0"/>
            </el-select>
          </el-form-item>
        </el-form>
        <div class="query-grid-ops flex items-start gap-2">
          <el-button v-perm="'ipd:qcRule:edit'" data-testid="qc-rule-add" type="primary" @click="openEdit()">
            新增规则
          </el-button>
          <el-button data-testid="qc-rule-search" type="primary" @click="doSearch">查询</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </div>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="page.records" data-fill-table data-testid="qc-rule-table"
                :height="tableMaxHeight">
        <el-table-column label="规则编码" prop="ruleCode" width="180"/>
        <el-table-column label="规则名称" min-width="220" prop="ruleName" show-overflow-tooltip/>
        <el-table-column label="分类" prop="categoryText" width="100"/>
        <el-table-column label="类型" prop="ruleTypeText" width="110"/>
        <el-table-column label="级别" width="90">
          <template #default="{ row }">
            <el-tag :type="SEVERITY_TAG[row.severity] || 'info'" size="small">{{ row.severityText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="触发环节" width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.stagesText || '全部环节' }}</template>
        </el-table-column>
        <el-table-column label="适用就诊" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.encounterScopeText || '不限' }}</template>
        </el-table-column>
        <el-table-column align="center" label="词条" prop="termCount" width="80"/>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="160">
          <template #default="{ row }">{{ fmtTime(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="180">
          <template #default="{ row }">
            <OpCell :actions="opActions(row)"/>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                     :page-sizes="PAGE_SIZES" :total="page.total" class="mt-3 justify-end"
                     data-testid="qc-rule-pagination" layout="total, sizes, prev, pager, next"
                     @current-change="loadPage" @size-change="onSizeChange"/>
    </el-card>

    <QcRuleEdit v-model="editDlg" :row="editRow" @saved="loadPage"/>
    <QcRuleTerms ref="termsRef" v-model="termDlg" :can-edit="canEdit" :rule="termRule" @saved="loadPage"
                 @term-edit="openTermEdit"/>
    <QcRuleTermEdit v-model="termEditDlg" :row="termEditRow" :rule-code="termRule?.ruleCode" @saved="onTermSaved"/>
  </div>
</template>

<script setup>
/**
 * 临床规则维护（术式与性别/适应证/年龄等开单侧拦截规则）
 *
 * 归口医务科：医务科管理员可编辑，病案质控员只读巡检（写权限由后端 @PreAuthorize 硬控，
 * 前端 v-perm 只是不摆按钮）。
 * 规则编码建档后不可改（各校验实现类按编码寻址），规则只停用不删除（删掉等于校验静默失效）。
 */
import {computed, onMounted, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import {hasPerm} from '@/lib/perm';
import OpCell from '@/components/his/OpCell.vue';
import QcRuleEdit from './QcRuleEdit.vue';
import QcRuleTerms from './QcRuleTerms.vue';
import QcRuleTermEdit from './QcRuleTermEdit.vue';
import {listQcRulePage, updateQcRuleStatus} from '@/api/qcRule';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

// 码值文案与后端枚举一致：QcRuleCategoryEnum / QcRuleTypeEnum / QcSeverityEnum
const CATEGORY_ITEMS = [
  {value: 1, label: '医疗类'},
  {value: 2, label: '管理类'},
  {value: 3, label: '政策类'}
];
const RULE_TYPE_ITEMS = [
  {value: 'GENDER', label: '性别限定'},
  {value: 'AGE', label: '年龄限定'},
  {value: 'DIAG_MATCH', label: '诊断适配'},
  {value: 'ITEM_EXCL', label: '项目互斥'},
  {value: 'INDICATION', label: '适应证限定'},
  {value: 'ALLERGY', label: '过敏用药'}
];
const SEVERITY_TAG = {3: 'danger', 2: 'warning', 1: 'info', 0: 'info'};

// 后端若未标 @JsonFormat 会输出 ISO（2026-12-16T00:00:00），这里统一按 "yyyy-MM-dd HH:mm" 呈现
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '—');

// 权限集合是异步到达的（fail-closed：未到即无权限），必须用 computed 跟随 permSet 重算，
// 写成 ref(hasPerm(...)) 会在集合到达前把操作列锁成空白且永不恢复
const canEdit = computed(() => hasPerm('ipd:qcRule:edit'));
const canView = computed(() => hasPerm('ipd:qcRule:list') || hasPerm('ipd:qcRule:edit'));

const query = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, keyword: '', category: null, ruleType: null, status: null});
const page = ref({records: [], total: 0});
const loading = ref(false);

const loadPage = async () => {
  loading.value = true;
  try {
    const res = await listQcRulePage(query.value);
    page.value = res?.data || {records: [], total: 0};
  } finally {
    loading.value = false;
  }
};
const doSearch = () => {
  query.value.pageNum = 1;
  loadPage();
};
const resetSearch = () => {
  query.value = {pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, keyword: '', category: null, ruleType: null, status: null};
  loadPage();
};
const onSizeChange = () => {
  query.value.pageNum = 1;
  loadPage();
};

const editDlg = ref(false);
const editRow = ref(null);
const openEdit = (row) => {
  editRow.value = row || null;
  editDlg.value = true;
};

const termDlg = ref(false);
const termRule = ref(null);
const openTerms = (row) => {
  termRule.value = row;
  termDlg.value = true;
};

// 词条弹框与词表弹框平级：词表内部不再套 dialog（嵌套 dialog 的关闭动画会卡在 leave 状态）
const termsRef = ref(null);
const termEditDlg = ref(false);
const termEditRow = ref(null);
const openTermEdit = (row) => {
  termEditRow.value = row || null;
  termEditDlg.value = true;
};
const onTermSaved = () => {
  termsRef.value?.reload();
  loadPage();
};

// 规则不提供删除：停用即下线，重新启用后原词表照旧生效
const toggleStatus = (row) => {
  const target = row.status === 1 ? 0 : 1;
  const action = target === 1 ? '启用' : '停用';
  const tip = target === 1
      ? `启用规则「${row.ruleName}」？启用后立即参与开单校验。`
      : `停用规则「${row.ruleName}」？停用后该规则不再拦截任何单据（历史命中记录保留）。`;
  ElMessageBox.confirm(tip, action + '规则', {type: 'warning'})
      .then(async () => {
        const res = await updateQcRuleStatus({id: row.id, status: target});
        if (res?.code === 200) {
          ElMessage.success(`已${action}`);
          loadPage();
        }
      }).catch(() => {
  });
};

// 只读角色（病案质控员）能看词表、不能改；编辑与启停只给医务科
const opActions = (row) => [
  {key: 'terms', label: '词表', type: 'primary', show: canView.value, on: () => openTerms(row)},
  {key: 'edit', label: '编辑', type: 'primary', show: canEdit.value, on: () => openEdit(row)},
  {
    key: 'status',
    label: row.status === 1 ? '停用' : '启用',
    type: row.status === 1 ? 'danger' : 'success',
    danger: row.status === 1,
    show: canEdit.value,
    on: () => toggleStatus(row)
  }
];

onMounted(loadPage);
</script>