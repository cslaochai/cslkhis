<template>
  <!-- DRG/DIP：入组模拟、结算测算、权重费率是同一套付费方式的不同环节（参数 → 入组 → 结算预判），
       合成一个页签组；直接挂四个业务页，不再套一层分组壳。
       DRG 与 DIP 是互斥付费方式，不是先后两步，页签并存只是让同一角色按本统筹区切换查看。 -->
  <div>
    <el-tabs v-if="tabs.length" v-model="activeTab">
      <el-tab-pane v-if="hasPerm('report:drg:list')" label="DRG 入组模拟" name="drg" lazy>
        <DrgSimView/>
      </el-tab-pane>
      <el-tab-pane v-if="hasPerm('report:dip:list')" label="DIP 入组模拟" name="dip" lazy>
        <DipSimView/>
      </el-tab-pane>
      <el-tab-pane v-if="hasPerm('medpay:settle:list')" label="医保结算测算" name="settle" lazy>
        <MedpaySettleView/>
      </el-tab-pane>
      <el-tab-pane v-if="hasPerm('report:drgWeight:list')" label="权重与费率" name="weight" lazy>
        <DrgWeightView/>
      </el-tab-pane>
    </el-tabs>
    <el-empty v-else description="当前角色未配置 DRG/DIP 页签权限，请联系管理员分配"/>
  </div>
</template>

<script setup>
import {computed, ref} from 'vue'
import {useRoute} from 'vue-router'
import {hasPerm, onPermsChange} from '@/lib/perm'
import DrgSimView from './DrgSimView.vue'
import DipSimView from './DipSimView.vue'
import MedpaySettleView from './MedpaySettleView.vue'
import DrgWeightView from './DrgWeightView.vue'

const route = useRoute()
const TAB_PERM = {
  drg: 'report:drg:list',
  dip: 'report:dip:list',
  settle: 'medpay:settle:list',
  weight: 'report:drgWeight:list'
}
const tabs = computed(() => Object.keys(TAB_PERM).filter((t) => hasPerm(TAB_PERM[t])))
const init = route.query.tab
const activeTab = ref(tabs.value.includes(init) ? init : tabs.value[0] || 'drg')
onPermsChange(() => {
  if (tabs.value.length && !tabs.value.includes(activeTab.value)) activeTab.value = tabs.value[0]
})
</script>
