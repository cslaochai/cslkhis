import {nextTick, onMounted, onUnmounted, ref} from 'vue'

const BOTTOM_GAP = 12 /* 外层布局下内边距（main p-3） */
const CARD_GAP = 12 /* 查询卡与表格卡间距 mb-3 */
const CARD_BORDER = 2 /* 表格卡上下边框 */
const MIN_HEIGHT = 240

/**
 * 列表页表格撑满剩余视口高度。
 *
 * 三种用法：
 * 1) 标准两卡式列表页（参照 views/system/user/UserView.vue）：默认模式。
 *    模板给查询卡绑 ref="queryCardRef"、给分页容器绑 ref="footerRef"，表格绑 :height="tableMaxHeight"。
 * 2) 单卡/自定义布局：useTableMaxHeight({anchor: 'table'})，模板给主表格绑 ref="tableRef"，
 *    表格绑 :height="tableMaxHeight"。
 * 3) 多页签/多表格（同一时刻只有一个主表格可见）：useTableMaxHeight({anchor: 'auto'})，
 *    在主表格上加 data-fill-table 与 :height="tableMaxHeight"。
 *
 * 高度 = 视口高 - 表格顶偏移 - 表格下方固定占位（分页/内边距）- 底部留白，
 * 这样无论数据几行，表格卡都能撑到窗口底部，不再留一片空白。
 */
export function useTableMaxHeight(options = {}) {
  const queryCardRef = ref(null)
  const footerRef = ref(null)
  const tableRef = ref(null)
  const tableMaxHeight = ref(480)
  let raf = 0
  let observer = null

  const visible = (el) => {
    if (!el) return false
    if (typeof el.getBoundingClientRect !== 'function') return false
    const rect = el.getBoundingClientRect()
    return rect.width > 0 && rect.height > 0
  }

  /* 表格下方占位 = 兄弟区块（分页/后面的卡片）+ 各级祖先的底部内边距/边框/外边距。
     不依赖页面根节点的当前高度，根节点已固定 h-full 时也不会把空白当占位。 */
  const measureBelow = (tableEl) => {
    const main = document.querySelector('main')
    let overhead = 0
    let node = tableEl
    while (node && node !== main && node !== document.body) {
      for (let sib = node.nextElementSibling; sib; sib = sib.nextElementSibling) {
        const rect = sib.getBoundingClientRect()
        if (rect.width <= 0 || rect.height <= 0) continue
        const cs = getComputedStyle(sib)
        if (cs.position === 'absolute' || cs.position === 'fixed') continue
        overhead += rect.height + (parseFloat(cs.marginTop) || 0) + (parseFloat(cs.marginBottom) || 0)
      }
      const cs = getComputedStyle(node)
      overhead += (parseFloat(cs.paddingBottom) || 0)
          + (parseFloat(cs.borderBottomWidth) || 0) + (parseFloat(cs.marginBottom) || 0)
      node = node.parentElement
    }
    return Math.max(0, overhead)
  }

  const calcFromTable = (tableEl) => {
    const tableRect = tableEl.getBoundingClientRect()
    const overhead = measureBelow(tableEl)
    tableMaxHeight.value = Math.max(MIN_HEIGHT, Math.floor(window.innerHeight - tableRect.top - overhead - BOTTOM_GAP))
  }

  const calc = () => {
    let queryEl = null
    if (options.anchor === 'auto') {
      const tableEl = [...document.querySelectorAll('main [data-fill-table]')].find(visible)
      if (!tableEl) return
      calcFromTable(tableEl)
      return
    }
    if (options.anchor === 'table') {
      const tableEl = tableRef.value?.$el || tableRef.value
      if (!visible(tableEl)) return
      calcFromTable(tableEl)
      return
    }
    queryEl = queryCardRef.value?.$el
    if (!queryEl) return
    const queryRect = queryEl.getBoundingClientRect()
    const chrome = queryRect.height
        + CARD_GAP + (footerRef.value?.offsetHeight || 0) + CARD_BORDER
    tableMaxHeight.value = Math.max(MIN_HEIGHT, Math.floor(window.innerHeight - queryRect.top - BOTTOM_GAP - chrome))
  }

  const scheduleCalc = () => {
    if (raf) cancelAnimationFrame(raf)
    raf = requestAnimationFrame(calc)
  }

  onMounted(async () => {
    await nextTick()
    calc()
    window.addEventListener('resize', scheduleCalc)
    // 页签切换（display）、提示条/统计区异步渲染都会改变表格上方高度，跟着重算
    observer = new MutationObserver(scheduleCalc)
    const main = document.querySelector('main') || document.body
    observer.observe(main, {childList: true, subtree: true, attributes: true, attributeFilter: ['style', 'class']})
  })

  onUnmounted(() => {
    if (raf) cancelAnimationFrame(raf)
    if (observer) observer.disconnect()
    window.removeEventListener('resize', scheduleCalc)
  })

  return {queryCardRef, footerRef, tableRef, tableMaxHeight}
}