<template>
  <!-- 医保结算：一条流程的四个环节放在同一页签组里，不再各占一条一级菜单。
       结算清单（生成/上传/回传）→ 出院前复核 → 账期对账 → 差异逐笔处理。
       页签可见性只用各页自己的业务码，授了某一环不等于授了全部。 -->
  <div>
    <el-tabs v-if="tabs.length" v-model="activeTab">
      <el-tab-pane v-if="hasPerm('finance:insurance:list')" label="结算清单" name="settlement" lazy>
        <InsuranceView/>
      </el-tab-pane>
      <el-tab-pane v-if="hasPerm('finance:complianceAudit:list')" label="出院前复核" name="audit" lazy>
        <ComplianceAuditView/>
      </el-tab-pane>
      <el-tab-pane v-if="hasPerm('finance:insuranceReconcile:list')" label="门诊日结" name="day" lazy>
        <InsuranceDaySettleView/>
      </el-tab-pane>
      <el-tab-pane v-if="hasPerm('finance:insuranceReconcile:list')" label="对账差异" name="diff" lazy>
        <InsuranceReconcileDiffView/>
      </el-tab-pane>
    </el-tabs>
    <el-empty v-else description="当前角色未配置医保结算页签权限，请联系管理员分配"/>
  </div>
</template>

<script setup>
import {computed, ref, watch} from 'vue'
import {useRoute} from 'vue-router'
import {hasPerm, onPermsChange} from '@/lib/perm'
import InsuranceView from './InsuranceView.vue'
import ComplianceAuditView from './ComplianceAuditView.vue'
import InsuranceReconcileDiffView from './InsuranceReconcileDiffView.vue'
import InsuranceDaySettleView from './InsuranceDaySettleView.vue'

const route = useRoute()
const TAB_PERM = {
  settlement: 'finance:insurance:list',
  audit: 'finance:complianceAudit:list',
  day: 'finance:insuranceReconcile:list',
  diff: 'finance:insuranceReconcile:list'
}
const tabs = computed(() => Object.keys(TAB_PERM).filter((t) => hasPerm(TAB_PERM[t])))
const init = route.query.tab
const activeTab = ref(tabs.value.includes(init) ? init : tabs.value[0] || 'settlement')
// 页内互跳（门诊日结 → 对账差异）只改 query 不换组件，activeTab 得跟着 query 走
watch(() => route.query.tab, (tab) => {
  if (tab && tabs.value.includes(tab)) activeTab.value = tab
})
onPermsChange(() => {
  if (tabs.value.length && !tabs.value.includes(activeTab.value)) activeTab.value = tabs.value[0]
})
</script>
