<template>
  <!--
    专项质控 = 医务科的专项质量工具，两件事：临床路径（模板/在径/不入径/变异）与单病种质控
    （指标/目录/病例）。急诊交班台账不是质控工具（是交接班核心制度的落实凭证），已独立成菜单
    /emergency-handover。

    页签只有一层：七个页签平铺在这里，样式与「系统管理 → 日志审计」完全一致（透明页签行 + 一条
    1px 分隔线，不再给页签行单独套白卡片）。子视图靠 only 只渲染自己那一段、自己的页签行藏掉，
    否则就是「页签套页签」两条下划线叠着。
  -->
  <el-tabs v-model="active" class="module-tabs" data-testid="sqc-tabs">
    <el-tab-pane v-if="can(PATH_ADD)" label="路径模板" lazy name="cp-templates">
      <ClinicalPathView only="templates"/>
    </el-tab-pane>
    <el-tab-pane v-if="can(PATH_EDIT)" label="在径管理" lazy name="cp-enroll">
      <ClinicalPathView only="enroll"/>
    </el-tab-pane>
    <el-tab-pane v-if="can(PATH_EDIT)" label="不入径登记" lazy name="cp-noenroll">
      <ClinicalPathView only="noenroll"/>
    </el-tab-pane>
    <el-tab-pane v-if="can(PATH_ADD)" label="变异分析" lazy name="cp-analysis">
      <ClinicalPathView only="analysis"/>
    </el-tab-pane>
    <el-tab-pane v-if="can(SD_LIST)" label="病种指标" lazy name="sd-metrics">
      <SingleDiseaseView only="metrics"/>
    </el-tab-pane>
    <el-tab-pane v-if="can(SD_LIST)" label="病种目录" lazy name="sd-diseases">
      <SingleDiseaseView only="diseases"/>
    </el-tab-pane>
    <el-tab-pane v-if="can(SD_LIST)" label="病例列表" lazy name="sd-cases">
      <SingleDiseaseView only="cases"/>
    </el-tab-pane>
  </el-tabs>
</template>

<script setup>
import {onMounted, ref, watch} from 'vue';
import {hasPermission, loadPermissions} from '@/lib/permission';
import ClinicalPathView from '@/views/clinical-path/ClinicalPathView.vue';
import SingleDiseaseView from '@/views/quality/SingleDiseaseView.vue';

// 页签权限口径与 sys_menu 按钮码一字不差：
//   路径模板 / 变异分析  = qc:clinicalPath:add（维护与分析岗：医务科、病案质控员、科主任）
//   在径管理 / 不入径登记 = qc:clinicalPath:edit（执行岗：医生、急诊医生、病案质控员、科主任）
//   病种指标 / 目录 / 病例 = qc:singleDisease:list（页面码本身）
const PATH_ADD = 'qc:clinicalPath:add';
const PATH_EDIT = 'qc:clinicalPath:edit';
const SD_LIST = 'qc:singleDisease:list';
const TABS = [
  {name: 'cp-templates', perm: PATH_ADD},
  {name: 'cp-enroll', perm: PATH_EDIT},
  {name: 'cp-noenroll', perm: PATH_EDIT},
  {name: 'cp-analysis', perm: PATH_ADD},
  {name: 'sd-metrics', perm: SD_LIST},
  {name: 'sd-diseases', perm: SD_LIST},
  {name: 'sd-cases', perm: SD_LIST},
];

const can = (code) => hasPermission(code);
const active = ref('cp-templates');
// 首屏落到第一个有权限的页签：医生进来直接是在径管理，不是点到一片空白
const firstVisible = () => TABS.find((t) => can(t.perm))?.name || 'cp-templates';

onMounted(async () => {
  await loadPermissions();
  active.value = firstVisible();
});
// 权限异步到达或切角色后，当前页签可能被收掉，落回第一个可见页签
watch([() => can(PATH_ADD), () => can(PATH_EDIT), () => can(SD_LIST)], () => {
  if (!TABS.some((t) => t.name === active.value && can(t.perm)))
    active.value = firstVisible();
});
</script>