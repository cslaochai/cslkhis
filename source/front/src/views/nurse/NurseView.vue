<template>
  <div class="space-y-4">
    <el-radio-group v-model="view" class="shrink-0">
      <el-radio-button value="order">
        <el-icon class="mr-1">
          <FirstAidKit/>
        </el-icon>
        医嘱执行
      </el-radio-button>
      <el-radio-button value="nursing">
        <el-icon class="mr-1">
          <EditPen/>
        </el-icon>
        护理文书
      </el-radio-button>
      <el-radio-button value="bedmap">
        <el-icon class="mr-1">
          <Grid/>
        </el-icon>
        床位图
      </el-radio-button>
      <el-radio-button value="handover">
        <el-icon class="mr-1">
          <ChatDotRound/>
        </el-icon>
        交接班摘要
      </el-radio-button>
      <!-- 床旁结算已整体下线（600）：病区不做结算与收款，护士只在「在院患者」看只读日清单 -->
      <!-- 消毒供应：科室发起器械包回收申请 / 签收 / 医废登记，按 asset:cssd:apply 收口 -->
      <el-radio-button v-if="hasPerm('asset:cssd:apply')" value="cssd">
        <el-icon class="mr-1">
          <Box/>
        </el-icon>
        消毒供应
      </el-radio-button>
    </el-radio-group>
    <InpatientOrderWorkspace v-if="view === 'order'" mode="nurse"/>
    <NursingRecordWorkspace v-else-if="view === 'nursing'"/>
    <BedMapWorkspace v-else-if="view === 'bedmap'"/>
    <CssdWorkspace v-else-if="view === 'cssd'"/>
    <NursingHandoverWorkspace v-else/>
  </div>
</template>

<script setup>
/**
 * 护士工作站（住院医嘱执行站 + 护理文书）
 *
 * 这一页原来是个硬编码空壳：36 个在管患者、18 条待执行医嘱全是写死的演示数据，
 * 「执行医嘱」按下去什么也不会发生。P1 把它换成真实的医嘱执行站，P2 再加护理文书。
 *
 * 这几个视图共用一个页面：护士的实际工作就是「先看病区全貌、再核对医嘱、最后做护理记录」，
 * 拆成多个菜单反而要在页面之间来回切患者。床位图是那个「病区全貌」。
 * 床旁结算不在病区做（600 已下线）：护士只负责出示每日费用清单（在院患者行内「日清单」，只读），
 * 出院结算与收款统一走「收费与结算/住院结算、收费结算窗口」。
 *
 * 重要：切换用 el-radio-button **不是 el-tabs** —— 医嘱工作区本身是 el-tabs，
 * 外层再用 el-tabs 就会有两层 tab 项，查询「当前激活的页签」会取到外层的那个，
 * 自动化验证与"默认落在待校对页签"这个口径都会被外层抢走。
 */
import {ref} from 'vue';
import {Box, ChatDotRound, EditPen, FirstAidKit, Grid} from '@element-plus/icons-vue';
import InpatientOrderWorkspace from '@/components/his/InpatientOrderWorkspace.vue';
import NursingRecordWorkspace from '@/components/his/NursingRecordWorkspace.vue';
import BedMapWorkspace from '@/components/his/BedMapWorkspace.vue';
import NursingHandoverWorkspace from '@/components/his/NursingHandoverWorkspace.vue';
import CssdWorkspace from '@/views/nurse/CssdWorkspace.vue';
import {hasPerm} from '@/lib/perm';

const view = ref('order');
</script>
