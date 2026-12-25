<template>
  <div>
    <el-tabs v-if="tabs.length" v-model="activeTab">
      <el-tab-pane v-if="hasPerm('finance:insuranceChronic:list')" label="待遇审核" name="audit" lazy>
        <InsuranceChronicAuditView/>
      </el-tab-pane>
      <el-tab-pane v-if="hasPerm('finance:insuranceChronic:list')" label="备案台账" name="record" lazy>
        <InsuranceChronicView/>
      </el-tab-pane>
      <el-tab-pane v-if="hasPerm('finance:chronicCatalog:list')" label="病种目录" name="catalog" lazy>
        <ChronicCatalogView/>
      </el-tab-pane>
    </el-tabs>
    <el-empty v-else description="当前角色未配置门诊慢特病页签权限"/>
  </div>
</template>

<script setup>
import {computed, ref} from 'vue'
import {useRoute} from 'vue-router'
import {hasPerm, onPermsChange} from '@/lib/perm'
import InsuranceChronicAuditView from './InsuranceChronicAuditView.vue'
import InsuranceChronicView from './InsuranceChronicView.vue'
import ChronicCatalogView from './ChronicCatalogView.vue'

const route = useRoute()
const TAB_PERM = {
  audit: 'finance:insuranceChronic:list',
  record: 'finance:insuranceChronic:list',
  catalog: 'finance:chronicCatalog:list'
}
const tabs = computed(() => Object.keys(TAB_PERM).filter((t) => hasPerm(TAB_PERM[t])))
const init = route.query.tab
const activeTab = ref(tabs.value.includes(init) ? init : tabs.value[0] || 'audit')
onPermsChange(() => {
  if (tabs.value.length && !tabs.value.includes(activeTab.value)) activeTab.value = tabs.value[0]
})
</script>
