<template>
  <!-- 医保基础配置：政策参数与目录对照都是低频维护的医保基础数据，
       一个是"钱怎么报"的规则，一个是"项目怎么对码"的映射，放在同一页签组里维护。 -->
  <div>
    <el-tabs v-if="tabs.length" v-model="activeTab">
      <el-tab-pane v-if="hasPerm('finance:insurancePolicy:list')" label="政策参数" name="policy" lazy>
        <InsurancePolicyView/>
      </el-tab-pane>
      <el-tab-pane v-if="hasPerm('finance:insuranceMapping:list')" label="目录对照" name="mapping" lazy>
        <InsuranceMappingView/>
      </el-tab-pane>
    </el-tabs>
    <el-empty v-else description="当前角色未配置医保配置页签权限，请联系管理员分配"/>
  </div>
</template>

<script setup>
import {computed, ref} from 'vue'
import {useRoute} from 'vue-router'
import {hasPerm, onPermsChange} from '@/lib/perm'
import InsurancePolicyView from '@/views/insurance-policy/InsurancePolicyView.vue'
import InsuranceMappingView from './InsuranceMappingView.vue'

const route = useRoute()
const TAB_PERM = {
  policy: 'finance:insurancePolicy:list',
  mapping: 'finance:insuranceMapping:list'
}
const tabs = computed(() => Object.keys(TAB_PERM).filter((t) => hasPerm(TAB_PERM[t])))
const init = route.query.tab
const activeTab = ref(tabs.value.includes(init) ? init : tabs.value[0] || 'policy')
onPermsChange(() => {
  if (tabs.value.length && !tabs.value.includes(activeTab.value)) activeTab.value = tabs.value[0]
})
</script>
