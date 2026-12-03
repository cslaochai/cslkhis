<template>
  <div class="min-h-screen bg-slate-50">
    <!-- 全局叫车浮窗：有 iot:robotDispatch:apply 的岗位常驻右下角，一键发起配送 -->
    <RobotCallFloat/>
    <!-- 顶部 Header（包含 logo、企业名、面包屑、搜索等） -->
    <Header/>
    <!-- 下方区域 -->
    <!-- 高度取自 --his-header-h，与 style.css 里 --his-page-h 的扣减口径同源 -->
    <div class="flex" style="height: calc(100vh - var(--his-header-h));">
      <!-- 左侧导航栏（伸缩状态在 lib/sidebarState，Header 按钮与侧栏底部箭头共用） -->
      <Sidebar/>
      <!-- 右侧主内容 -->
      <div
          :class="sidebarCollapsed ? 'ml-16' : 'ml-64'"
          class="flex-1 overflow-auto transition-all duration-300"
      >
        <main class="p-3">
          <MsgDeeplinkBar/>
          <router-view/>
        </main>
      </div>
    </div>
    <!-- 大屏类菜单（sys_menu.open_type=2）在这里以全屏弹框打开，不切路由 -->
    <ScreenDialog/>
  </div>
</template>

<script setup>
import Sidebar from './Sidebar.vue';
import Header from './Header.vue';
import MsgDeeplinkBar from './MsgDeeplinkBar.vue';
import RobotCallFloat from './RobotCallFloat.vue';
import ScreenDialog from './ScreenDialog.vue';
import {sidebarCollapsed} from '@/lib/sidebarState';
</script>
