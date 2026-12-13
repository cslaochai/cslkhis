<template>
  <!-- 床旁结算：住院管理下的独立菜单页（sys_menu 29608），工作区本身自带顶栏与左右分栏 -->
  <div class="h-[var(--his-page-h)]">
    <BedsideSettlementWorkspace/>
  </div>
</template>

<script setup>
/**
 * 床旁结算页（住院管理 → 床旁结算）
 *
 * 从护士工作站的内部页签（el-radio-button）提为独立菜单：床旁结算是"出院结算"这件事，
 * 与医嘱执行、护理文书不是同一班工作流；护士要做得先切到护士工作站再点页签，多一步且难找。
 * 页面只做壳，业务全在 BedsideSettlementWorkspace（收费域 /charge/bedside，权限码 nur:bedside:settle）。
 */
import BedsideSettlementWorkspace from '@/components/his/BedsideSettlementWorkspace.vue';
</script>