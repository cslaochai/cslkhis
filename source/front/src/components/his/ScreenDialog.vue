<template>
  <el-dialog
      v-model="screenDialog.visible"
      :title="screenDialog.title"
      :class="['screen-dialog', isDark ? 'is-dark' : 'is-light']"
      width="min(1720px, 96vw)"
      top="2vh"
      append-to-body
      destroy-on-close
      modal-class="screen-dialog-modal"
      :show-close="true"
  >
    <div class="screen-dialog-body">
      <component :is="screenComponent" v-if="screenComponent"/>
      <el-empty v-else description="该大屏页面未注册组件，请检查菜单配置"/>
    </div>
  </el-dialog>
</template>

<script setup>
import {computed, defineAsyncComponent} from 'vue';
import {screenDialog} from '@/lib/screenDialog';

// 菜单里存的是 component 字符串（如 board/WardBoardView），与 router 里的写法同源。
// glob 用根绝对路径（/src/views/…）而不是相对路径：相对 key 会随本文件位置变化，
// 换成绝对前缀后菜单里配什么就查什么，加一块屏不需要再改前端。
const modules = import.meta.glob('/src/views/**/*.vue');

const screenComponent = computed(() => {
  const path = screenDialog.component;
  if (!path) {
    return null;
  }
  const loader = modules[`/src/views/${path}.vue`];
  if (!loader) {
    console.warn('大屏组件未找到：', path, '可用前缀示例', Object.keys(modules).slice(0, 3));
    return null;
  }
  return defineAsyncComponent(loader);
});

/** 墙屏（board/ 下）本身是深色皮肤，弹框边框跟着深色走；IoT 类页面是浅色，边框用浅色 */
const isDark = computed(() => String(screenDialog.component || '').startsWith('board/'));
</script>

<style>
/* 居中弹框，不是抽屉也不是整屏：四周留白让人一眼看出「这是浮在当前页面上的」
   —— 护士看完关掉，底下还是刚才那条医嘱/床位页。
   弹框外壳统一走系统的浅色（白标题栏 + 白底），大屏内容自己带深/浅皮肤：
   壳跟着系统走、内容跟着屏走，就不会出现「黑盒子浮在白页面上」。 */
.screen-dialog {
  border-radius: 12px;
  overflow: hidden;
  background: #fff;
  box-shadow: 0 18px 48px -12px rgba(15, 23, 42, .38), 0 0 0 1px rgba(148, 163, 184, .22);
}

.screen-dialog .el-dialog__header {
  margin: 0;
  padding: 10px 16px;
  display: flex;
  align-items: center;
  background: #fff;
  border-bottom: 1px solid #E5E7EB;
}

.screen-dialog .el-dialog__title {
  font-size: 14px;
  font-weight: 600;
  line-height: 20px;
  color: #111827;
}

.screen-dialog .el-dialog__headerbtn {
  top: 6px;
  right: 8px;
}

/* 公屏类弹框统一走「大弹框」：离满屏只留 2vh 上边距和 2vh 下边距，
   墙屏一张 30 床的病区能一屏铺完，不用在小窗里翻页。 */
.screen-dialog .el-dialog__body {
  padding: 0;
  height: calc(96vh - 52px);
  overflow: auto;
  background: #fff;
}

.screen-dialog-body {
  min-height: 100%;
}

/* 深色屏（病区护理、门诊候诊、急诊、手术室公告）：白壳里嵌一块深色画布。
   画布用一层极缓的上下渐变（顶 #0E2337 → 底 #091623），面板统一 #0F2539，
   靠同一蓝族的亮度差分层次，不用径向光晕，避免「头亮、中亮、底黑」的拼接感。 */
.screen-dialog.is-dark .el-dialog__body {
  background: #0B253D;
}

.screen-dialog.is-dark .board {
  min-height: 100%;
  background: linear-gradient(180deg, #14486F 0%, #0F3355 55%, #0B253D 100%);
}

/* 深色底的滚动条也得是深色，默认白色轨道在暗屏上像一道裂缝 */
.screen-dialog.is-dark .el-dialog__body::-webkit-scrollbar {
  width: 8px;
}

.screen-dialog.is-dark .el-dialog__body::-webkit-scrollbar-track {
  background: #0A1726;
}

.screen-dialog.is-dark .el-dialog__body::-webkit-scrollbar-thumb {
  background: #24405C;
  border-radius: 4px;
}

/* 浅色页（IoT 监护/冷链/设备/资产/告警、取药叫号）：内容本身白底，直接铺满白壳 */
.screen-dialog.is-light .el-dialog__body {
  background: #F8FAFC;
}

.screen-dialog.is-light .min-h-screen {
  min-height: 100%;
}

/* 遮罩用深藏青而不是中性黑：白底页面被压成「暗蓝灰」，
   和深色画布同族，不会出现一块灰蒙蒙的底衬。 */
.screen-dialog-modal {
  background-color: rgba(6, 18, 34, 0.72);
}
</style>
