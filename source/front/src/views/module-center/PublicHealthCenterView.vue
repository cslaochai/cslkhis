<template>
  <el-tabs v-model="active" class="module-tabs">
    <el-tab-pane v-if="hasPermission('emr:infectiousReport:list')" label="传染病报告卡" lazy name="infect">
      <InfectiousReportView/>
    </el-tab-pane>
    <el-tab-pane v-if="hasPermission('emr:publicHealth:list')" label="公卫上报" lazy name="health">
      <PublicHealthReportView/>
    </el-tab-pane>
  </el-tabs>
</template>

<script setup>
import {onMounted, ref} from 'vue';
import {useRoute} from 'vue-router';
import {hasPermission, loadPermissions} from '@/lib/permission';
import InfectiousReportView from '@/views/infectious-report/InfectiousReportView.vue';
import PublicHealthReportView from '@/views/public-health/PublicHealthReportView.vue';

// 原两个菜单：613 传染病报告卡、618 公卫上报。报卡本身就是公卫上报的一种。
const active = ref('infect');
const route = useRoute();

onMounted(async () => {
  await loadPermissions();
  // 门诊日志「去报卡」带 tab=infect 跳进来：报卡页没有独立菜单行，只能从这里落地
  const tab = route.query.tab;
  if (tab === 'health' || tab === 'infect') active.value = tab;
  if (!hasPermission('emr:infectiousReport:list') && hasPermission('emr:publicHealth:list')) {
    active.value = 'health';
  }
});
</script>
