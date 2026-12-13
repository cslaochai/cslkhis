<template>
  <el-dialog v-model="visible" :title="`体检报告 - ${detail?.patientName || ''}（${detail?.recordNo || ''}）`"
             data-testid="checkup-report-dialog" width="900px">
    <div v-if="detail" data-testid="checkup-report-panel">
      <!-- 报告头：受检人 + 套餐 + 报告归属 -->
      <div class="report-head mb-3">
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
          <span>报告时间：{{ detail.reportTime || '—' }}</span>
        </div>
      </div>

      <!-- 明细按项目类别分段：一般检查 → 检验 → 检查 -->
      <section v-for="group in groups" :key="group.title" class="mb-3">
        <div class="mb-1 flex items-center gap-2 text-sm font-semibold text-gray-800">
          <span>{{ group.title }}</span>
          <el-tag v-if="group.abnormal" size="small" type="danger">{{ group.abnormal }} 项异常</el-tag>
        </div>
        <el-table :data="group.items" :row-class-name="rowClass" border size="small">
          <el-table-column label="项目" min-width="160" prop="itemName"/>
          <el-table-column label="参考范围" prop="refStandard" show-overflow-tooltip width="170">
            <template #default="{ row }">{{ row.refStandard || '—' }}</template>
          </el-table-column>
          <el-table-column label="结果" min-width="180" prop="resultValue">
            <template #default="{ row }">
              <span :class="Number(row.abnormalFlag) === 1 ? 'result-abnormal' : ''">{{ row.resultValue || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column align="center" label="标志" width="80">
            <template #default="{ row }">
              <el-tag :type="flagTag(row.abnormalFlag)" size="small">{{ flagText(row.abnormalFlag) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="小结/建议" min-width="180" prop="summaryText">
            <template #default="{ row }">{{ row.summaryText || '—' }}</template>
          </el-table-column>
          <el-table-column label="医师" prop="checkerName" width="90">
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
      <el-button :disabled="!detail" :icon="Printer" type="primary" @click="printReport">打印报告</el-button>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 体检报告详情（只读）
 *
 * 行数据由父页面传入仅用于打开瞬间不闪白，正式数据以 getCheckupReport 为准；
 * 报告只在已出报告后可见（后端同口径拦截）。打印走独立窗口，不污染本页排版。
 */
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {Printer} from '@element-plus/icons-vue';
import {getCheckupReport} from '@/api/checkup';
import {dictLabelText} from '@/lib/utils';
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

const detail = ref(null);

/** 项目类别（1-检验 2-检查 3-一般检查），按临床阅读顺序：一般检查 → 检验 → 检查 */
const GROUP_ORDER = [3, 1, 2];
const GROUP_TITLE = {1: '检验', 2: '检查', 3: '一般检查'};
const FLAG_LABEL = {0: '正常', 1: '异常', 2: '待查'};

const flagText = (v) => FLAG_LABEL[v] ?? '';
const genderText = (v) => ({1: '男', 2: '女', 9: '未知'}[v] || '');

const groups = computed(() => {
  const results = detail.value?.results || [];
  return GROUP_ORDER
      .map((type) => {
        const items = results.filter((it) => Number(it.itemType) === type);
        return {
          title: GROUP_TITLE[type],
          items,
          abnormal: items.filter((it) => Number(it.abnormalFlag) === 1).length,
        };
      })
      .filter((g) => g.items.length > 0);
});

const rowClass = ({row}) => (Number(row.abnormalFlag) === 1 ? 'row-abnormal' : '');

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

const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
}[c]));

const printReport = () => {
  if (!detail.value) return;
  const rowsHtml = groups.value.map((g) => `
    <h3>${esc(g.title)}${g.abnormal ? `<span class="badge">${g.abnormal} 项异常</span>` : ''}</h3>
    <table>
      <thead><tr><th style="width:26%">项目</th><th style="width:20%">参考范围</th><th style="width:22%">结果</th>
      <th style="width:8%">标志</th><th style="width:16%">小结/建议</th><th style="width:8%">医师</th></tr></thead>
      <tbody>${g.items.map((it) => `<tr class="${Number(it.abnormalFlag) === 1 ? 'abn' : ''}">
        <td>${esc(it.itemName)}</td><td>${esc(it.refStandard || '—')}</td>
        <td class="val">${esc(it.resultValue || '—')}</td><td class="c">${esc(flagText(it.abnormalFlag))}</td>
        <td>${esc(it.summaryText || '—')}</td><td class="c">${esc(it.checkerName || '—')}</td></tr>`).join('')}
      </tbody>
    </table>`).join('');
  const html = `<!doctype html><html lang="zh-CN"><head><meta charset="utf-8">
    <title>体检报告 ${esc(detail.value.recordNo)}</title>
    <style>
      body{font-family:"Microsoft YaHei",sans-serif;color:#1f2937;margin:28px;}
      h1{font-size:20px;text-align:center;letter-spacing:2px;margin:0 0 6px;}
      .sub{text-align:center;font-size:12px;color:#6b7280;margin-bottom:16px;}
      .meta{font-size:13px;line-height:1.9;border-top:1px solid #d1d5db;border-bottom:1px solid #d1d5db;padding:8px 0;margin-bottom:14px;}
      .meta span{margin-right:22px;}
      h3{font-size:14px;margin:14px 0 6px;}
      .badge{color:#b91c1c;font-weight:400;font-size:12px;margin-left:8px;}
      table{width:100%;border-collapse:collapse;font-size:12px;}
      th,td{border:1px solid #d1d5db;padding:5px 6px;vertical-align:top;}
      th{background:#f3f4f6;text-align:left;font-weight:600;}
      .c{text-align:center;}
      .abn td{background:#fef2f2;}
      .abn .val{color:#b91c1c;font-weight:600;}
      .conclusion{margin-top:18px;border:1px solid #d1d5db;padding:10px 12px;font-size:13px;line-height:1.9;white-space:pre-wrap;}
      .sign{margin-top:22px;font-size:13px;text-align:right;line-height:2;}
    </style></head><body>
    <h1>体 检 报 告</h1>
    <div class="sub">本报告仅供临床参考，请结合病史与医师意见综合判断</div>
    <div class="meta">
      <span>姓名：${esc(detail.value.patientName)}</span>
      <span>性别：${esc(genderText(detail.value.gender))}</span>
      <span>年龄：${esc(detail.value.age ?? '—')}</span>
      <span>体检编号：${esc(detail.value.recordNo)}</span><br>
      <span>套餐：${esc(detail.value.packageName)}</span>
      <span>体检日期：${esc(detail.value.checkupDate || '—')}</span>
      <span>报告时间：${esc(detail.value.reportTime || '—')}</span>
    </div>
    ${rowsHtml}
    <div class="conclusion"><b>总检结论：</b><br>${esc(detail.value.conclusion || '—')}</div>
    <div class="sign">总检医师：${esc(detail.value.doctorName || '—')}</div>
    </body></html>`;
  const win = window.open('', '_blank', 'width=980,height=760');
  if (!win) {
    ElMessage.warning('打印窗口被浏览器拦截，请允许本站弹出窗口后重试');
    return;
  }
  win.document.write(html);
  win.document.close();
  win.focus();
  win.print();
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

.result-abnormal {
  color: var(--el-color-danger);
  font-weight: 600;
}

.conclusion-box {
  border: 1px solid var(--el-border-color);
  border-radius: 6px;
  padding: 10px 12px;
  background: #fafafa;
}

:deep(.row-abnormal td) {
  background: #fef2f2;
}
</style>