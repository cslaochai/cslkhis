<template>
  <el-dialog v-model="visible" :close-on-click-modal="true"
             :title="`体检报告 - ${detail?.patientName || ''}（${detail?.recordNo || ''}）`"
             class="checkup-report-dialog" data-testid="checkup-report-dialog" top="4vh" width="min(1180px, 94vw)">
    <div v-if="detail" class="report-scroll" data-testid="checkup-report-panel">
      <!-- 报告头：受检人 + 套餐 + 报告归属 -->
      <div class="report-head">
        <div class="flex flex-wrap items-baseline gap-x-6 gap-y-1">
          <span class="report-name">{{ detail.patientName }}</span>
          <span class="text-sm text-gray-600">
            {{ genderText(detail.gender) }}<span v-if="detail.age != null"> · {{ detail.age }} 岁</span>
          </span>
          <span class="text-sm text-gray-600">体检编号：{{ detail.recordNo }}</span>
        </div>
        <div class="mt-1 flex flex-wrap gap-x-6 gap-y-1 text-sm text-gray-600">
          <span>套餐：{{ detail.packageName }}</span>
          <span>体检日期：{{ fmtDate(detail.checkupDate) || '' }}</span>
          <span>报告编号：{{ detail.reportNo || '—' }}</span>
          <span>总检医师：{{ detail.writeBy || detail.doctorName || '—' }}</span>
          <span>终审医生：{{ detail.auditBy || '—' }}</span>
        </div>
      </div>

      <!-- 明细按组合分段：一般检查 → 检验（血常规、肝功能九项…）→ 检查 -->
      <section v-for="group in groups" :key="group.key" class="report-group">
        <div class="group-title">
          <span>{{ group.title }}</span>
          <span class="text-xs font-normal text-gray-500">{{ group.items.length }} 项</span>
          <el-tag v-if="group.abnormal" size="small" type="danger">{{ group.abnormal }} 项异常</el-tag>
        </div>
        <el-table :data="group.items" :row-class-name="rowClass" border size="small" class="report-table">
          <el-table-column label="项目" min-width="200">
            <template #default="{ row }">{{ row.itemName }}</template>
          </el-table-column>
          <el-table-column label="结果" min-width="120">
            <template #default="{ row }">
              <span :class="Number(row.abnormalFlag) === 1 ? 'result-abnormal' : ''">{{ row.resultValue || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="单位" width="86">
            <template #default="{ row }">{{ row.unit || '—' }}</template>
          </el-table-column>
          <el-table-column label="参考范围" min-width="150">
            <template #default="{ row }">{{ refText(row) }}</template>
          </el-table-column>
          <el-table-column align="center" label="标志" width="72">
            <template #default="{ row }">
              <el-tag :type="flagTag(row.abnormalFlag)" size="small">{{ flagText(row.abnormalFlag) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="小结/建议" min-width="200" prop="summaryText">
            <template #default="{ row }">{{ row.summaryText || '—' }}</template>
          </el-table-column>
          <el-table-column label="医师" width="84">
            <template #default="{ row }">{{ row.checkerName || '—' }}</template>
          </el-table-column>
        </el-table>
      </section>

      <!-- 总检结论：异常项数按明细现算，医生结论原文不动 -->
      <section class="conclusion-box">
        <div class="mb-1 flex items-center gap-2">
          <span class="text-sm font-semibold text-gray-800">总检结论</span>
          <el-tag :type="abnormalItems.length ? 'danger' : 'success'" effect="plain" size="small"
                  data-testid="checkup-abnormal-stat">
            受检 {{ totalItems }} 项 · 异常 {{ abnormalItems.length }} 项
          </el-tag>
        </div>
        <p class="whitespace-pre-wrap text-sm leading-6 text-gray-700">{{ detail.conclusion || '—' }}</p>
        <template v-if="detail.suggestion">
          <div class="mb-1 mt-3 text-sm font-semibold text-gray-800">健康建议</div>
          <p class="whitespace-pre-wrap text-sm leading-6 text-gray-700">{{ detail.suggestion }}</p>
        </template>
        <p v-if="detail.infectiousSummary" class="mt-2 text-sm text-amber-700">{{ detail.infectiousSummary }}</p>
      </section>
    </div>
    <template #footer>
      <el-button :disabled="!detail" :icon="Printer" :loading="printing" data-testid="checkup-print-btn" type="primary"
                 @click="doPrint">打印
      </el-button>
      <el-button :disabled="!detail" :icon="Download" :loading="downloading" data-testid="checkup-download-btn"
                 @click="doDownload">下载 PDF
      </el-button>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>

  <!-- 打印版式（离屏）：点「打印」时先按 A4 分页，随后直接调浏览器打印，另存为 PDF 由浏览器完成 -->
  <Teleport to="body">
    <div id="checkup-print-stage" class="print-stage" aria-hidden="true">
      <!-- 量高源版式：与输出同宽同字号，离屏不可见，只用于算分页 -->
      <div id="checkup-print-measure" ref="measureRef" class="a4-sheet measure">
      <div class="sheet-block sheet-head">
        <div class="sheet-hospital">长沙市麓康医院</div>
        <h1 class="sheet-title">健康体检报告</h1>
        <div class="sheet-sub">体检编号：{{ detail?.recordNo }}　报告日期：{{ fmtDate(detail?.reportTime) || '—' }}</div>
        <table class="sheet-meta">
          <tbody>
          <tr>
            <td>姓名：{{ detail?.patientName }}</td>
            <td>性别：{{ genderText(detail?.gender) }}</td>
            <td>年龄：{{ detail?.age != null ? detail.age + ' 岁' : '—' }}</td>
          </tr>
          <tr>
            <td colspan="2">体检套餐：{{ detail?.packageName }}</td>
            <td>体检日期：{{ detail?.checkupDate || '—' }}</td>
          </tr>
          </tbody>
        </table>
      </div>

      <div v-for="group in groups" :key="'p-' + group.key" class="sheet-block">
        <div class="sheet-group">{{ group.title }}<span v-if="group.abnormal">（{{ group.abnormal }} 项异常）</span></div>
        <!-- 一般检查/检查类：结论是一段描述，按「项目：所见」整行排版，比塞表格更接近真实报告单 -->
        <template v-if="isNarrative(group)">
          <div v-for="it in group.items" :key="'p-' + it.id" class="sheet-line"
               :class="{ abn: Number(it.abnormalFlag) === 1 }">
            <span class="lbl" v-if="it.itemName !== group.title">{{ it.itemName }}：</span>{{ it.resultValue || '—' }}
          </div>
        </template>
        <table v-else class="sheet-table">
          <thead>
          <tr>
            <th style="width:34%">项目</th>
            <th style="width:16%">结果</th>
            <th style="width:12%">单位</th>
            <th style="width:26%">参考范围</th>
            <th class="c" style="width:12%">提示</th>
          </tr>
          </thead>
          <tbody>
          <tr v-for="it in group.items" :key="'p-' + it.id" :class="{ abn: Number(it.abnormalFlag) === 1 }">
            <td>{{ it.itemName }}</td>
            <td class="val">{{ it.resultValue || '—' }}</td>
            <td>{{ it.unit || '—' }}</td>
            <td>{{ refText(it) }}</td>
            <td class="c">{{ printFlag(it) }}</td>
          </tr>
          </tbody>
        </table>
      </div>

      <!-- 异常项目与建议：真实报告单的「异常小结」，比逐行塞建议更易读 -->
      <div v-if="abnormalItems.length" class="sheet-block sheet-advice">
        <b>异常项目与建议（共 {{ abnormalItems.length }} 项）</b>
        <ul>
          <li v-for="it in abnormalItems" :key="'a-' + it.id">
            {{ it.groupName ? it.groupName + ' · ' : '' }}{{ it.itemName }}：{{ it.resultValue }}{{ it.unit || '' }}
            （参考 {{ refText(it) }}）<template v-if="it.summaryText">；{{ it.summaryText }}</template>
          </li>
        </ul>
      </div>

      <div class="sheet-block sheet-conclusion">
        <b>总检结论</b>
        <div class="sheet-stat">本次受检 {{ totalItems }} 项，检出异常 {{ abnormalItems.length }} 项</div>
        <p>{{ detail?.conclusion || '—' }}</p>
      </div>
      <div class="sheet-block sheet-sign">
        <span class="sign-person">
          总检医师：{{ detail?.writeBy || detail?.doctorName || '—' }}
          <img v-if="detail?.writeBySignImage" class="doctor-sign" :src="detail.writeBySignImage" alt="总检医师签名" />
        </span>
        <span class="sign-person">
          终审医生：{{ detail?.auditBy || '—' }}
          <img v-if="detail?.auditBySignImage" class="doctor-sign" :src="detail.auditBySignImage" alt="终审医生签名" />
        </span>
        <span class="sign-time">签发时间：{{ fmtDate(detail?.issueTime || detail?.reportTime) || '—' }}</span>
        <img class="seal-stamp" src="/seal/checkup_seal.png" alt="体检中心专用章" />
      </div>
      <div class="sheet-block sheet-note">本报告仅反映本次体检所查项目，仅供临床参考；如有异常请到相应专科复诊。</div>
      </div>

      <!-- 输出容器：分页后的多张 A4 纸由 JS 灌入 -->
      <div id="checkup-print-pages" ref="pagesHost" class="print-pages"></div>
    </div>
  </Teleport>
</template>

<script setup>
/**
 * 体检报告详情（只读）
 *
 * 行数据由父页面传入仅用于打开瞬间不闪白，正式数据以 getCheckupReport 为准；
 * 报告只在已出报告后可见（后端同口径拦截）。明细按 groupName 分组合展示（血常规 15 项、
 * 肝功能九项 9 项…）。打印/下载走签发时生成的归档 PDF（分册、含公章与数字签名）；
 * 未签发报告只能本地 A4 预览打印，页脚标注「未签发预览版」。
 */
import {computed, nextTick, ref, watch} from 'vue';
import {Download, Printer} from '@element-plus/icons-vue'
import {ElMessage} from 'element-plus';
import {fetchCheckupReportPdf, getCheckupReport} from '@/api/checkup';
import {checkupFlagTag as flagTag} from '@/lib/checkup';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [Number, String], default: null},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const printing = ref(false);
const downloading = ref(false);
const detail = ref(null);

/** 项目类别（1-检验 2-检查 3-一般检查），按临床阅读顺序：一般检查 → 检验 → 检查 */
const TYPE_ORDER = [3, 1, 2];
const FLAG_LABEL = {0: '正常', 1: '异常', 2: '待查'};

const flagText = (v) => FLAG_LABEL[v] ?? '';
const genderText = (v) => ({1: '男', 2: '女', 9: '未知'}[v] || '');
// 后端日期/时间直出文本，报告头与落款只展示到年月日，不带时分秒
const fmtDate = (v) => (v ? String(v).replace('T', ' ').slice(0, 10) : '');

/**
 * 分组合：同一 groupName 归一段，段序按 项目类别（一般→检验→检查）+ 组内首次出现顺序。
 * 老数据没有 groupName 时退化为按单项名分组（一组一项），不影响阅读。
 */
const groups = computed(() => {
  const results = detail.value?.results || [];
  const out = [];
  const index = new Map();
  for (const type of TYPE_ORDER) {
    for (const it of results.filter((r) => Number(r.itemType) === type)) {
      const key = `${type}|${it.groupName || it.itemName}`;
      let group = index.get(key);
      if (!group) {
        group = {key, title: it.groupName || it.itemName, items: [], abnormal: 0};
        index.set(key, group);
        out.push(group);
      }
      group.items.push(it);
    }
  }
  for (const g of out) g.abnormal = g.items.filter((it) => Number(it.abnormalFlag) === 1).length;
  return out;
});

const rowClass = ({row}) => (Number(row.abnormalFlag) === 1 ? 'row-abnormal' : '');

/** 一般检查（3）/检查（2）单条即一段描述，打印版按整行文字排版 */
const isNarrative = (group) => group.items.length === 1 && [2, 3].includes(Number(group.items[0].itemType));

/** 打印版「异常项目与建议」汇总：只列异常项，带上建议 */
const abnormalItems = computed(() => (detail.value?.results || []).filter((it) => Number(it.abnormalFlag) === 1));

/** 受检项数：报告统计只认明细，不读医生结论里的数字（结论是自由文本，可能过时） */
const totalItems = computed(() => (detail.value?.results || []).length);

/** 从参考范围文本解析上下限（兼容「男120-160/女110-150」「<5」「>2」） */
const rangeOf = (ref) => {
  if (!ref) return null;
  let s = String(ref).trim();
  if (s.includes('男') && s.includes('女')) {
    const m = s.match(/男([\d.]+-[\d.]+).*?女([\d.]+-[\d.]+)/);
    if (m) s = Number(detail.value?.gender) === 2 ? m[2] : m[1];
  }
  s = s.replace(/（.*?）/g, '').replace(/\/HP/g, '');
  let m = s.match(/^([\d.]+)\s*[-~]\s*([\d.]+)/);
  if (m) return {lo: Number(m[1]), hi: Number(m[2])};
  m = s.match(/^<\s*([\d.]+)/);
  if (m) return {lo: null, hi: Number(m[1])};
  m = s.match(/^>\s*([\d.]+)/);
  if (m) return {lo: Number(m[1]), hi: null};
  return null;
};

/** 参考范围展示：男女分列时只显示当前性别的区间 */
const refText = (it) => {
  let s = String(it.refStandard || '');
  if (!s) return '—';
  if (s.includes('男') && s.includes('女')) {
    const m = s.match(/男([\d.]+-[\d.]+).*?女([\d.]+-[\d.]+)/);
    if (m) s = Number(detail.value?.gender) === 2 ? m[2] : m[1];
  }
  return s;
};

/** 打印版提示列：异常项给升降箭头（真实报告单惯例），非异常照常显示 */
const printFlag = (it) => {
  if (Number(it.abnormalFlag) !== 1) return flagText(it.abnormalFlag);
  const v = Number.parseFloat(it.resultValue);
  const r = rangeOf(it.refStandard);
  if (!Number.isFinite(v) || !r) return '异常';
  if (r.hi != null && v > r.hi) return '↑';
  if (r.lo != null && v < r.lo) return '↓';
  return '异常';
};

watch(
    () => props.modelValue,
    async (v) => {
      if (!v) return;
      detail.value = props.row || null;
      try {
        const res = await getCheckupReport(props.id);
        detail.value = res?.data || null;
      } catch (e) {
        console.error('加载体检报告失败', e);
        visible.value = false;
      }
    }
);

/* ============ A4 分页 ============ */

const pagesHost = ref(null);
const measureRef = ref(null);

const MM = 96 / 25.4;
const PAGE_H = 297 * MM;
const PAD_TOP = 14 * MM;
const PAD_BOTTOM = 12 * MM;
/** 页脚（第 X 页 / 共 Y 页）预留高度 */
const FOOT_H = 26;
/** 单页可放内容高度：A4 高 − 上下页边距 − 页码 */
const CONTENT_H = PAGE_H - PAD_TOP - PAD_BOTTOM - FOOT_H;

const newPage = () => {
  const el = document.createElement('div');
  el.className = 'a4-sheet print-page';
  return {el, used: 0};
};

// 用 offsetHeight 量高：弹框有 scale 入场动画，getBoundingClientRect 会把动画缩放算进去导致量矮
const pxHeight = (el) => el.offsetHeight;

/**
 * 表格块拆页：一个组（表）放不下时按行拆，续页重复「组名（续）+ 表头」，
 * 保证不会出现行被切断、跨页没有表头的情况。
 * state.page 是可变引用，换页必须改 state，不能只改外层局部变量（否则续段还会塞回上一页）。
 */
const splitTableBlock = (block, table, state, pushPage) => {
  const titleEl = block.querySelector('.sheet-group');
  const thead = table.querySelector('thead');
  const rows = Array.from(table.querySelectorAll('tbody tr'));
  const titleH = titleEl ? pxHeight(titleEl) : 0;
  const theadH = thead ? pxHeight(thead) : 0;
  const rowHs = rows.map(pxHeight);
  let i = 0;
  let continued = false;

  while (i < rows.length) {
    // 当前页剩余放不下「组名 + 表头 + 一行」时换页
    if (state.page.used > 0 && CONTENT_H - state.page.used < titleH + theadH + rowHs[i] + 4) {
      pushPage();
      continued = true;
    }
    const seg = document.createElement('div');
    seg.className = block.className;
    if (titleEl) {
      const title = titleEl.cloneNode(true);
      if (continued) title.textContent = `${title.textContent}（续）`;
      seg.appendChild(title);
    }
    const nextTable = table.cloneNode(false);
    if (thead) nextTable.appendChild(thead.cloneNode(true));
    const tbody = document.createElement('tbody');
    let segH = titleH + theadH;
    while (i < rows.length) {
      const rh = rowHs[i];
      if (tbody.children.length && segH + rh > CONTENT_H - state.page.used + 0.5) break;
      tbody.appendChild(rows[i].cloneNode(true));
      segH += rh;
      i += 1;
    }
    // 单行就比整页高时也要落一行，避免死循环
    if (!tbody.children.length) {
      tbody.appendChild(rows[i].cloneNode(true));
      segH += rowHs[i];
      i += 1;
    }
    nextTable.appendChild(tbody);
    seg.appendChild(nextTable);
    state.page.el.appendChild(seg);
    state.page.used += segH;
    if (i < rows.length) {
      pushPage();
      continued = true;
    }
  }
};

/**
 * 分页入口：量高版式（measureRef）与输出同宽同字号，先量每块实高，再按 A4 可用高度装箱。
 */
const paginate = () => {
  const src = measureRef.value;
  const host = pagesHost.value;
  if (!src || !host || !detail.value) return;

  host.innerHTML = '';
  const pages = [];
  const state = {page: newPage()};
  pages.push(state.page);
  const pushPage = () => {
    state.page = newPage();
    pages.push(state.page);
  };

  const head = src.querySelector('.sheet-head');
  if (head) {
    state.page.el.appendChild(head.cloneNode(true));
    state.page.used += pxHeight(head);
  }

  const blocks = Array.from(src.children)
      .filter((el) => el.classList.contains('sheet-block') && !el.classList.contains('sheet-head'));

  for (const block of blocks) {
    const bh = pxHeight(block);
    if (state.page.used + bh <= CONTENT_H) {
      state.page.el.appendChild(block.cloneNode(true));
      state.page.used += bh;
      continue;
    }
    const table = block.querySelector('.sheet-table');
    if (!table) {
      // 段落类整块换页，不拆
      pushPage();
      state.page.el.appendChild(block.cloneNode(true));
      state.page.used = bh;
      continue;
    }
    splitTableBlock(block, table, state, pushPage);
  }

  pages.forEach((p, idx) => {
    const foot = document.createElement('div');
    foot.className = 'sheet-foot';
    const suffix = Number(detail.value?.reportStatus) === 2 ? '' : '　（未签发预览版，不作正式报告）';
    foot.textContent = `第 ${idx + 1} 页 / 共 ${pages.length} 页${suffix}`;
    p.el.appendChild(foot);
  });

  host.append(...pages.map((p) => p.el));
};

/** 等容器内的图片（印章、医师签名）加载完，避免打印出来缺章 */
const waitImages = async (root) => {
  if (!root) return;
  const imgs = Array.from(root.querySelectorAll('img'));
  await Promise.all(imgs.map((img) => (img.complete
      ? Promise.resolve()
      : new Promise((resolve) => {
        img.onload = resolve;
        img.onerror = resolve;
      }))));
};

/**
 * 未签发报告（草稿/待审核）没有归档 PDF，只能本地按 A4 排一版做预览打印，
 * 页脚已标注「非正式报告」，签发后打印改走归档文件。
 */
const printDraft = async () => {
  if (!detail.value || printing.value) return;
  printing.value = true;
  try {
    await nextTick();
    paginate();
    await waitImages(pagesHost.value);
    // 让浏览器完成一次排版，避免首张纸空白
    await new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(resolve)));
    window.print();
  } catch (e) {
    console.error('打印体检报告预览失败', e);
  } finally {
    printing.value = false;
  }
};

/** 当前报告的登记 ID：详情取记录 ID，取不到退回父页传入的 id */
const currentRecordId = () => detail.value?.id || detail.value?.recordId || props.id;

const saveBlob = (blob, fileName) => {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = fileName;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
};

/**
 * 打印：已签发报告直接取归档 PDF（签发时生成，含体检中心公章与数字签名）交给浏览器阅读器，
 * 打印与「另存为」都由浏览器自带功能完成，前端不再重绘版式。
 */
const doPrint = async () => {
  if (!detail.value || printing.value) return;
  if (Number(detail.value.reportStatus) !== 2) {
    ElMessage.warning('报告尚未签发，当前为预览版打印，正式报告请签发后打印');
    await printDraft();
    return;
  }
  printing.value = true;
  // 先同步占住窗口：await 之后再 window.open 会被浏览器当弹窗拦掉
  const tab = window.open('about:blank', '_blank');
  try {
    const {blob, fileName} = await fetchCheckupReportPdf(currentRecordId());
    if (tab) {
      const url = URL.createObjectURL(blob);
      tab.location.href = url;
      // 阅读器仍在使用该 URL，延后回收
      setTimeout(() => URL.revokeObjectURL(url), 120000);
    } else {
      saveBlob(blob, fileName);
      ElMessage.info('浏览器拦截了新窗口，已改为直接下载 PDF');
    }
  } catch (e) {
    if (tab) tab.close();
    console.error('打开归档体检报告 PDF 失败', e);
    ElMessage.error(e?.message || '报告 PDF 打开失败');
  } finally {
    printing.value = false;
  }
};

/** 下载 PDF：直接落本地文件（与打印同源，都是已签发的归档报告） */
const doDownload = async () => {
  if (!detail.value || downloading.value) return;
  if (Number(detail.value.reportStatus) !== 2) {
    ElMessage.warning('报告尚未签发，暂不能导出正式 PDF');
    return;
  }
  downloading.value = true;
  try {
    const {blob, fileName} = await fetchCheckupReportPdf(currentRecordId());
    saveBlob(blob, fileName);
  } catch (e) {
    console.error('下载体检报告 PDF 失败', e);
    ElMessage.error(e?.message || '报告 PDF 下载失败');
  } finally {
    downloading.value = false;
  }
};
</script>

<style scoped>
.report-head {
  border-bottom: 1px solid var(--el-border-color-lighter);
  padding-bottom: 10px;
}

.report-name {
  font-size: 18px;
  font-weight: 600;
}

/* 报告内容在弹框内滚动：滚动条挂在弹框右侧，页面本身不滚 */
.report-scroll {
  /* 弹框高 = 4vh 顶距 + 标题 + 内容 + 页脚，留出边距后不超出视口 */
  max-height: calc(93vh - 130px);
  overflow-y: auto;
  padding-right: 6px;
}

.report-scroll::-webkit-scrollbar {
  width: 8px;
}

.report-scroll::-webkit-scrollbar-thumb {
  background: #cbd5e1;
  border-radius: 4px;
}

.report-scroll::-webkit-scrollbar-track {
  background: transparent;
}

.report-group {
  margin-top: 14px;
}

.group-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
  font-size: 13px;
  font-weight: 600;
  color: #1f2937;
}

.result-abnormal {
  color: var(--el-color-danger);
  font-weight: 600;
}

.conclusion-box {
  margin-top: 14px;
  border: 1px solid var(--el-border-color);
  border-radius: 6px;
  padding: 10px 12px;
  background: #fafafa;
}

:deep(.row-abnormal td) {
  background: #fef2f2;
}
</style>

<!-- 打印版式样式：非 scoped，@media print 需要命中 body 下 teleport 出来的离屏容器 -->
<style>
/* 报告弹框：高度由内容上限收住，滚动发生在弹框内容区，页面保持锁定不滚 */
.checkup-report-dialog {
  /* 顶距 4vh + 标题 + 内容上限 + 页脚要压在一屏内，遮罩层才不会被撑出第二条滚动条 */
  margin-bottom: 0;
}

/* 离屏打印舞台：屏幕上看不见，打印时由 @media print 复位到纸面 */
.print-stage {
  position: fixed;
  left: -10000px;
  top: 0;
  width: 210mm;
  pointer-events: none;
}

.print-pages {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.print-pages .a4-sheet {
  margin: 0;
}

.a4-sheet {
  width: 210mm;
  min-height: 297mm;
  box-sizing: border-box;
  padding: 14mm 14mm 12mm;
  background: #fff;
  color: #111827;
  font-family: "Microsoft YaHei", "PingFang SC", sans-serif;
  font-size: 12px;
  line-height: 1.6;
  box-shadow: 0 2px 12px rgba(0, 0, 0, .12);
  -webkit-print-color-adjust: exact;
  print-color-adjust: exact;
}

/* 输出页：高度锁死 297mm，超出部分由分页算法控制，不靠浏览器硬切 */
.a4-sheet.print-page {
  position: relative;
  height: 297mm;
  min-height: 297mm;
  overflow: hidden;
}

.print-page + .print-page {
  margin-top: 16px;
}

/* 分页单元格：flow-root 让内部 margin 计入自身高度，量高才准 */
.sheet-block {
  display: flow-root;
}

/* 页脚：页码固定在每张纸底部 */
.sheet-foot {
  position: absolute;
  left: 14mm;
  right: 14mm;
  bottom: 6mm;
  font-size: 10px;
  color: #6b7280;
  text-align: center;
}

/* 量高源版式：离屏但保留布局，不参与弹框排版 */
.a4-sheet.measure {
  position: fixed;
  left: -10000px;
  top: 0;
  min-height: 0;
  height: auto;
  box-shadow: none;
  visibility: hidden;
  z-index: -1;
}

.sheet-hospital {
  font-size: 13px;
  letter-spacing: 2px;
  color: #374151;
}

.sheet-title {
  margin: 2px 0 4px;
  font-size: 22px;
  letter-spacing: 6px;
  text-align: center;
  font-weight: 700;
}

.sheet-sub {
  text-align: center;
  font-size: 11px;
  color: #6b7280;
  margin-bottom: 8px;
}

.sheet-meta {
  width: 100%;
  border-collapse: collapse;
  margin-bottom: 8px;
  font-size: 12px;
}

.sheet-meta td {
  border: 1px solid #d1d5db;
  padding: 4px 6px;
}

.sheet-group {
  margin: 8px 0 3px;
  font-weight: 700;
  font-size: 12px;
}

.sheet-table {
  width: 100%;
  border-collapse: collapse;
  table-layout: fixed;
  font-size: 11px;
  margin-bottom: 2px;
}

.sheet-table th,
.sheet-table td {
  border: 1px solid #d1d5db;
  padding: 3px 5px;
  vertical-align: middle;
  word-break: break-word;
  overflow-wrap: anywhere;
}

.sheet-table tr {
  break-inside: avoid;
}

.sheet-table th {
  background: #f3f4f6;
  font-weight: 600;
  text-align: left;
}

.sheet-table .c {
  text-align: center;
}

.sheet-table .abn td {
  background: #fef2f2;
}

.sheet-table .abn .val {
  color: #b91c1c;
  font-weight: 700;
}

/* 一般检查/检查：整行文字，不塞窄表格 */
.sheet-line {
  border: 1px solid #d1d5db;
  border-top: none;
  padding: 4px 6px;
  font-size: 11px;
  break-inside: avoid;
}

.sheet-group + .sheet-line {
  border-top: 1px solid #d1d5db;
}

.sheet-line .lbl {
  font-weight: 600;
}

.sheet-line.abn {
  background: #fef2f2;
  color: #b91c1c;
}

/* 异常项目与建议 */
.sheet-advice {
  margin-top: 10px;
  border: 1px solid #d1d5db;
  padding: 6px 8px;
  font-size: 11px;
  break-inside: avoid;
}

.sheet-advice ul {
  margin: 4px 0 0;
  padding-left: 18px;
}

.sheet-advice li {
  margin-bottom: 2px;
  line-height: 1.5;
}

.sheet-conclusion {
  margin-top: 10px;
  border: 1px solid #d1d5db;
  padding: 6px 8px;
}

/* 结论统计行：异常项数按明细现算，与医生结论原文并列 */
.sheet-stat {
  margin-top: 3px;
  color: #6b7280;
  font-size: 11px;
}

.sheet-conclusion p {
  margin: 3px 0 0;
  white-space: pre-wrap;
}

.sheet-sign {
  position: relative;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-top: 12px;
  font-size: 12px;
  min-height: 34mm;
}

.sign-person {
  display: inline-flex;
  align-items: center;
}

.doctor-sign {
  width: 15mm;
  height: auto;
  margin-left: 2mm;
  object-fit: contain;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 3px;
  padding: 1px 3px;
}

.sign-time {
  position: relative;
  z-index: 1;
}

.seal-stamp {
  position: absolute;
  right: 4mm;
  top: -1mm;
  width: 30mm;
  height: 30mm;
  object-fit: contain;
}

.sheet-note {
  margin-top: 8px;
  font-size: 10px;
  color: #6b7280;
}

/* 打印只输出分页后的 A4 纸张：每张纸一页，按页强制分页，不再由浏览器硬切 */
@media print {
  /* 整个应用移出排版只留打印舞台：仅 visibility:hidden 时页面宽度仍占位，
     浏览器会按「内容比纸宽」把 A4 整页缩成小字（实测 12px 印成 6pt） */
  body > *:not(#checkup-print-stage) {
    display: none !important;
  }

  html,
  body {
    margin: 0;
    padding: 0;
    background: #fff;
  }

  #checkup-print-stage {
    position: static;
    width: auto;
    pointer-events: auto;
  }

  /* 量高版式只在屏幕上量，打印不输出 */
  #checkup-print-measure {
    display: none !important;
  }

  #checkup-print-pages {
    width: 210mm;
    margin: 0;
  }

  .print-page {
    margin: 0 !important;
    box-shadow: none;
    page-break-after: always;
    break-after: page;
  }

  .print-page:last-child {
    page-break-after: auto;
    break-after: auto;
  }

  @page {
    size: A4;
    margin: 0;
  }
}
</style>