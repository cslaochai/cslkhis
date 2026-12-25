<template>
  <!-- 门诊慢特病：患者备案与病种目录是同一条业务链的两端（目录定范围、备案按范围认定），
       合成一个页签组；目录的维护权归医务科，结算员只看到备案。 -->
  <div>
    <el-tabs v-if="tabs.length" v-model="activeTab">
      <el-tab-pane v-if="hasPerm('finance:insuranceChronic:list')" label="患者备案" name="record" lazy>
        <InsuranceChronicView/>
      </el-tab-pane>
      <el-tab-pane v-if="hasPerm('finance:chronicCatalog:list')" label="病种目录" name="catalog" lazy>
        <ChronicCatalogView/>
      </el-tab-pane>
    </el-tabs>
    <el-empty v-else description="当前角色未配置门诊慢特病页签权限，请联系管理员分配"/>
  </div>
</template>

<script setup>
import {computed, ref} from 'vue'
import {useRoute} from 'vue-router'
import {hasPerm, onPermsChange} from '@/lib/perm'
import InsuranceChronicView from './InsuranceChronicView.vue'
import ChronicCatalogView from './ChronicCatalogView.vue'

const route = useRoute()
const TAB_PERM = {
  record: 'finance:insuranceChronic:list',
  catalog: 'finance:chronicCatalog:list'
}
const tabs = computed(() => Object.keys(TAB_PERM).filter((t) => hasPerm(TAB_PERM[t])))
const init = route.query.tab
const activeTab = ref(tabs.value.includes(init) ? init : tabs.value[0] || 'record')
onPermsChange(() => {
  if (tabs.value.length && !tabs.value.includes(activeTab.value)) activeTab.value = tabs.value[0]
})
</script>
