import {reactive} from 'vue';

/**
 * 大屏类菜单的「弹框打开」状态。
 *
 * 为什么要有这一层：侧栏点「监控大屏 → 某块屏」时不应该把整个工作区切走（护士在护士站
 * 顺手看一眼墙屏，看完还要回到刚才在办的医嘱/床位），所以这类菜单只在当前页面上盖一层
 * 全屏弹框，关掉就回到原页面，路由不变。
 *
 * 判定依据来自菜单行本身（sys_menu.open_type=2），不hardcode 屏清单：
 * 前端 MenuVO 带 openType 与 component，点击时按这两个字段决定跳路由还是开弹框。
 */
export const screenDialog = reactive({
  visible: false,
  title: '',
  component: '',
  /** 打开时所在菜单的路由，仅用于弹框副标题展示，不参与跳转 */
  href: '',
});

export function openScreenDialog({title, component, href = ''}) {
  if (!component) {
    return;
  }
  screenDialog.title = title || '';
  screenDialog.component = component;
  screenDialog.href = href;
  screenDialog.visible = true;
}

export function closeScreenDialog() {
  screenDialog.visible = false;
  // 组件卸载交给 destroy-on-close，这里只把标识清掉，避免下次打开残留上一个组件
  screenDialog.component = '';
}
