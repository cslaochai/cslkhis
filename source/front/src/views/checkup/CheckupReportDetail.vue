<template>
  <el-dialog v-model="visible" :close-on-click-modal="true" :title="`体检报告 - ${detail?.patientName || ''}（${detail?.recordNo || ''}）`"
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
          <span>体检日期：{{ detail.checkupDate || '' }}</span>
          <span>总检医师：{{ detail.doctorName || '—' }}</span>
          <span>报告时间：{{ fmtTime(detail.reportTime) || '—' }}</span>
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

      <!-- 总检结论 -->
      <section class="conclusion-box">
        <div class="mb-1 text-sm font-semibold text-gray-800">总检结论</div>
        <p class="whitespace-pre-wrap text-sm leading-6 text-gray-700">{{ detail.conclusion || '—' }}</p>
      </section>
    </div>
    <template #footer>
      <el-button :disabled="!detail" :icon="Printer" data-testid="checkup-print-preview-btn" type="primary"
                 @click="openPreview">打印预览
      </el-button>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>

  <!-- A4 打印预览：按报告单版式排版，点「打印」走浏览器打印 -->
  <el-dialog v-model="previewVisible" class="checkup-print-dialog" title="报告打印预览（A4）" top="3vh"
             width="min(900px, 96vw)">
    <div class="preview-scroll">
      <div id="checkup-print-sheet" class="a4-sheet">
        <div class="sheet-hospital">长沙市麓康医院</div>
        <h1 class="sheet-title">健康体检报告</h1>
        <div class="sheet-sub">体检编号：{{ detail?.recordNo }}　报告日期：{{ fmtTime(detail?.reportTime) || '—' }}</div>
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

        <template v-for="group in groups" :key="'p-' + group.key">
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
        </template>

        <!-- 异常项目与建议：真实报告单的「异常小结」，比逐行塞建议更易读 -->
        <div v-if="abnormalItems.length" class="sheet-advice">
          <b>异常项目与建议</b>
          <ul>
            <li v-for="it in abnormalItems" :key="'a-' + it.id">
              {{ it.groupName ? it.groupName + ' · ' : '' }}{{ it.itemName }}：{{ it.resultValue }}{{ it.unit || '' }}
              （参考 {{ refText(it) }}）<template v-if="it.summaryText">；{{ it.summaryText }}</template>
            </li>
          </ul>
        </div>

        <div class="sheet-conclusion">
          <b>总检结论</b>
          <p>{{ detail?.conclusion || '—' }}</p>
        </div>
        <div class="sheet-sign">
          <span>总检医师：{{ detail?.doctorName || '—' }}</span>
          <span>报告时间：{{ fmtTime(detail?.reportTime) || '—' }}</span>
        </div>
        <div class="sheet-note">本报告仅反映本次体检所查项目，仅供临床参考；如有异常请到相应专科复诊。</div>
      </div>
    </div>
    <template #footer>
      <el-button :icon="Printer" type="primary" @click="doPrint">打印</el-button>
      <el-button @click="previewVisible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 体检报告详情（只读）+ A4 打印预览
 *
 * 行数据由父页面传入仅用于打开瞬间不闪白，正式数据以 getCheckupReport 为准；
 * 报告只在已出报告后可见（后端同口径拦截）。明细按 groupName 分组合展示（血常规 15 项、
 * 肝功能九项 9 项…），组内为单项结果；打印走页内 A4 预览，@media print 只输出 #checkup-print-sheet。
 */
import {computed, ref, watch} from 'vue';
import {Printer} from '@element-plus/icons-vue';
import {getCheckupReport} from '@/api/checkup';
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

const previewVisible = ref(false);
const detail = ref(null);

/** 项目类别（1-检验 2-检查 3-一般检查），按临床阅读顺序：一般检查 → 检验 → 检查 */
const TYPE_ORDER = [3, 1, 2];
const FLAG_LABEL = {0: '正常', 1: '异常', 2: '待查'};

const flagText = (v) => FLAG_LABEL[v] ?? '';
const genderText = (v) => ({1: '男', 2: '女', 9: '未知'}[v] || '');
// 后端 LocalDateTime 直出 ISO，报告头只展示到分钟
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '');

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
      if (!v) {
        previewVisible.value = false;
        return;
      }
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

const openPreview = () => {
  if (!detail.value) return;
  previewVisible.value = true;
};

const doPrint = () => window.print();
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

/* 弹框内容随报告自然撑高，滚动交给整页（不在框里再套一层纵向滚动条） */
.report-scroll {
  padding-right: 4px;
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

<!-- 打印预览与打印样式：非 scoped，@media print 需要命中 body 下的 dialog teleport 节点 -->
<style>
/* 报告弹框：body 不设 max-height，长报告由浏览器整页滚动，框内不再出现纵向滚动条 */
.checkup-report-dialog {
  margin-bottom: 4vh;
  /* EP 默认 overflow:hidden 会让弹框自己成为滚动容器，吸底页脚失效；放开后由外层 overlay 滚动 */
  overflow: visible;
}

.checkup-report-dialog .el-dialog__body {
  max-height: none;
  overflow: visible;
}

/* 长报告滚到中段时，打印/关闭仍留手边（页脚吸在外层滚动区底部） */
.checkup-report-dialog .el-dialog__footer,
.checkup-print-dialog .el-dialog__footer {
  position: sticky;
  bottom: 0;
  z-index: 2;
  background: #fff;
  border-top: 1px solid var(--el-border-color-lighter);
}

.checkup-print-dialog .el-dialog__body {
  padding-top: 8px;
}

.preview-scroll {
  overflow: visible;
  background: #f3f4f6;
  padding: 12px;
  display: flex;
  justify-content: center;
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

.sheet-conclusion p {
  margin: 3px 0 0;
  white-space: pre-wrap;
}

.sheet-sign {
  display: flex;
  justify-content: space-between;
  margin-top: 12px;
  font-size: 12px;
}

.sheet-note {
  margin-top: 8px;
  font-size: 10px;
  color: #6b7280;
}

/* 打印只输出 A4 报告单，其余（含弹框遮罩、按钮）全部隐藏 */
@media print {
  body * {
    visibility: hidden;
  }

  #checkup-print-sheet,
  #checkup-print-sheet * {
    visibility: visible;
  }

  #checkup-print-sheet {
    position: absolute;
    left: 0;
    top: 0;
    width: 210mm;
    min-height: auto;
    padding: 10mm 12mm;
    box-shadow: none;
  }

  .preview-scroll {
    max-height: none;
    overflow: visible;
    background: #fff;
    padding: 0;
  }

  @page {
    size: A4;
    margin: 0;
  }
}
</style>