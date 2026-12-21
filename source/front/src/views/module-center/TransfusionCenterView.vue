<template>
  <!-- 未判定前什么都不渲染：不能让「还没拿到权限」在界面上表现成「你没有权限」 -->
  <div v-if="!permissionsResolved"/>
  <div v-else-if="visibleTabs.length === 0" class="rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800"
       data-testid="module-no-perm">
    当前岗位未开通输血系统权限（输血管理 / 血库管理）。
    请管理员在「系统管理 → 角色管理 → 菜单权限」里为本岗位勾选对应模块。
  </div>
  <!-- 只开通一个模块时直接给页面，不套一条只有一个页签的页签条 -->
  <template v-else-if="visibleTabs.length === 1">
    <TransfusionView v-if="visibleTabs[0] === 'transfusion'"/>
    <BloodBankView v-else/>
  </template>
  <el-tabs v-else v-model="active">
    <el-tab-pane v-if="hasPermission('medtech:transfusion:list')" label="输血管理" lazy name="transfusion">
      <TransfusionView/>
    </el-tab-pane>
    <el-tab-pane v-if="hasPermission('medtech:bloodBank:list')" label="血库管理" lazy name="bloodBank">
      <BloodBankView/>
    </el-tab-pane>
  </el-tabs>
</template>

<script setup>
import {computed, onMounted, ref} from 'vue';
import {hasPermission, loadPermissions, permissionsResolved} from '@/lib/permission';
import TransfusionView from '@/views/transfusion/TransfusionView.vue';
import BloodBankView from '@/views/bloodbank/BloodBankView.vue';

// 原 2 个并列菜单（406 输血管理 + 411 血库管理）合并为一套输血系统，血库作为「库存」tab。
// 厂商口径：输血系统含血库（入出库/发血/报废/配血）。权限码沿用原菜单。
const active = ref('transfusion');

const order = ['transfusion', 'bloodBank'];
const permOf = {
  transfusion: 'medtech:transfusion:list',
  bloodBank: 'medtech:bloodBank:list',
};
const visibleTabs = computed(() => order.filter((k) => hasPermission(permOf[k])));

onMounted(async () => {
  await loadPermissions();
  if (!hasPermission(permOf.transfusion)) {
    const first = order.find(k => hasPermission(permOf[k]));
    if (first) active.value = first;
  }
});
</script>
