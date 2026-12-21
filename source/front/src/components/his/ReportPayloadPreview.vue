<template>
  <el-dialog
      v-model="visible"
      destroy-on-close
      top="6vh"
      width="min(1180px, 95vw)"
      :title="dialogTitle"
  >
    <div v-loading="loading" class="report-preview-shell">
      <template v-if="preview">
        <!-- 目标方与口径：一眼看清这份报文该带到哪个系统、以什么方式送出去 -->
        <div class="report-preview-meta">
          <span class="report-preview-target">{{ preview.targetLabel }}</span>
          <span>单号 {{ freeText(preview.bizNo) }}</span>
          <span>上报方式 {{ freeText(preview.channelModeLabel) }}</span>
        </div>

        <!-- 缺失项：不阻断复制，但必须在抄录前看见 -->
        <el-alert
            v-if="preview.gaps && preview.gaps.length"
            class="mb-3"
            type="warning"
            :closable="false"
            show-icon
            title="抄录前请先补齐以下项"
        >
          <template #default>
            <ul class="report-preview-gaps">
              <li v-for="(gap, idx) in preview.gaps" :key="idx">{{ gap }}</li>
            </ul>
          </template>
        </el-alert>

        <div class="report-preview-body">
          <!-- 左：分段字段与明细表，按对方系统的录入顺序排 -->
          <div class="report-preview-fields">
            <table v-if="preview.head && preview.head.length" class="report-preview-table">
              <tbody>
              <tr v-for="(field, idx) in preview.head" :key="'h' + idx">
                <th>{{ field.label }}</th>
                <td>{{ freeText(field.value) }}</td>
              </tr>
              </tbody>
            </table>

            <div v-for="(section, sIdx) in preview.sections || []" :key="'s' + sIdx" class="report-preview-section">
              <h4>{{ section.name }}</h4>
              <table class="report-preview-table">
                <tbody>
                <tr v-for="(field, fIdx) in section.fields || []" :key="'f' + fIdx">
                  <th>{{ field.label }}</th>
                  <td>{{ freeText(field.value) }}</td>
                </tr>
                </tbody>
              </table>
            </div>

            <div v-for="(table, tIdx) in preview.tables || []" :key="'t' + tIdx" class="report-preview-section">
              <h4>{{ table.name }}</h4>
              <table class="report-preview-table report-preview-table--grid">
                <thead>
                <tr>
                  <th v-for="(col, cIdx) in table.columns || []" :key="'c' + cIdx">{{ col }}</th>
                </tr>
                </thead>
                <tbody>
                <tr v-for="(row, rIdx) in table.rows || []" :key="'r' + rIdx">
                  <td v-for="(cell, cIdx) in row" :key="'d' + cIdx">{{ freeText(cell) }}</td>
                </tr>
                </tbody>
              </table>
            </div>
          </div>

          <!-- 右：等宽全文，粘到对方系统里就是这一份；渲染与复制同源，不会不一致 -->
          <div class="report-preview-text">
            <div class="report-preview-text-head">
              <span>可复制文本</span>
              <button class="copy-btn" title="复制全文" @click="handleCopyAll">
                <CopyDocument class="h-3.5 w-3.5"/>
              </button>
            </div>
            <pre ref="plainTextRef" class="report-preview-pre">{{ plainText }}</pre>
          </div>
        </div>

        <p v-if="preview.submitHint" class="report-preview-hint">{{ preview.submitHint }}</p>
      </template>
      <el-empty v-else-if="!loading" description="暂无报文"/>
    </div>

    <template #footer>
      <el-button @click="close">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { CopyDocument } from '@element-plus/icons-vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  preview: { type: Object, default: null },
  loading: { type: Boolean, default: false },
})
const emit = defineEmits(['update:modelValue'])

const plainTextRef = ref(null)

const visible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val),
})

const dialogTitle = computed(() => props.preview?.title ? props.preview.title + ' · 报文' : '报文预览')

/** 空值统一摆长横线，避免表格里出现「undefined」 */
function freeText(value) {
  if (value === null || value === undefined) return '—'
  const text = String(value).trim()
  return text === '' ? '—' : text
}

/** 中文按两个字符宽计，等宽文本才能对上列 */
function textWidth(text) {
  return Array.from(text || '').reduce((width, ch) => width + (ch.charCodeAt(0) > 255 ? 2 : 1), 0)
}

function padRight(text, width) {
  const source = text || ''
  const fill = width - textWidth(source)
  return fill > 0 ? source + ' '.repeat(fill) : source
}

/**
 * 拼等宽全文：标题 → 目标方与单号 → 报文头 → 各分段 → 明细表 → 缺失项 → 录入提示。
 * 复制的是这里拼出来的文本，和右侧 <pre> 渲染的是同一份。
 */
const plainText = computed(() => {
  const data = props.preview
  if (!data) return ''
  const lines = []
  lines.push(freeText(data.title) + '（' + freeText(data.targetLabel) + '）')
  lines.push('单号：' + freeText(data.bizNo) + '    上报方式：' + freeText(data.channelModeLabel))
  lines.push('-'.repeat(64))

  const labelWidth = 18
  if (data.head?.length) {
    data.head.forEach((field) => lines.push(padRight(field.label, labelWidth) + freeText(field.value)))
    lines.push('')
  }

  ;(data.sections || []).forEach((section) => {
    lines.push('【' + freeText(section.name) + '】')
    ;(section.fields || []).forEach((field) => {
      lines.push('  ' + padRight(field.label, labelWidth) + freeText(field.value))
    })
    lines.push('')
  })

  ;(data.tables || []).forEach((table) => {
    lines.push('【' + freeText(table.name) + '】')
    const columns = table.columns || []
    const rows = (table.rows || []).map((row) => (row || []).map((cell) => freeText(cell)))
    if (columns.length) {
      // 每列取「表头 + 该列最长单元格」的宽度，中文按两格算
      const widths = columns.map((col, idx) => {
        const cellWidths = rows.map((row) => textWidth(row[idx] || ''))
        return Math.max(textWidth(freeText(col)), ...cellWidths, 1) + 2
      })
      lines.push('  ' + columns.map((col, idx) => padRight(freeText(col), widths[idx])).join(''))
      rows.forEach((row) => {
        lines.push('  ' + widths.map((width, idx) => padRight(row[idx] || '—', width)).join(''))
      })
    }
    lines.push('')
  })

  if (data.gaps?.length) {
    lines.push('【缺失项】')
    data.gaps.forEach((gap, idx) => lines.push('  ' + (idx + 1) + '. ' + gap))
    lines.push('')
  }
  if (data.submitHint) {
    lines.push('【录入提示】' + data.submitHint)
  }
  return lines.join('\n')
})

async function handleCopyAll() {
  const text = plainText.value
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制全文')
  } catch (err) {
    // 非 https / 无剪贴板权限时退回到选区复制，不能静默失败
    console.error('clipboard writeText failed', err)
    const node = plainTextRef.value
    if (!node) {
      ElMessage.error('复制失败，请手动选中文本复制')
      return
    }
    const range = document.createRange()
    range.selectNodeContents(node)
    const selection = window.getSelection()
    selection.removeAllRanges()
    selection.addRange(range)
    ElMessage.warning('已选中文本，请按 Ctrl+C 复制')
  }
}

function close() {
  visible.value = false
}
</script>

<style scoped>
.report-preview-shell {
  min-height: 320px;
}

.report-preview-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 16px;
  margin-bottom: 12px;
  font-size: 13px;
  color: #475569;
}

.report-preview-target {
  padding: 2px 8px;
  border-radius: 4px;
  background: #eff6ff;
  color: #1269b5;
  font-weight: 600;
}

.report-preview-gaps {
  margin: 4px 0 0;
  padding-left: 18px;
  line-height: 1.7;
}

.report-preview-body {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.report-preview-fields {
  flex: 1 1 auto;
  min-width: 0;
  max-height: 58vh;
  overflow-y: auto;
  padding-right: 4px;
}

.report-preview-text {
  flex: 0 0 400px;
  min-width: 0;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  background: #f8fafc;
}

.report-preview-text-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 10px;
  border-bottom: 1px solid #e2e8f0;
  font-size: 12px;
  color: #64748b;
}

.report-preview-pre {
  margin: 0;
  padding: 10px;
  max-height: 54vh;
  overflow: auto;
  font-family: Consolas, 'Courier New', monospace;
  font-size: 12px;
  line-height: 1.6;
  color: #1e293b;
  white-space: pre;
}

.report-preview-section + .report-preview-section {
  margin-top: 12px;
}

.report-preview-section h4 {
  margin: 0 0 4px;
  font-size: 13px;
  font-weight: 600;
  color: #0f172a;
}

.report-preview-table {
  width: 100%;
  border-collapse: collapse;
  table-layout: fixed;
  font-size: 13px;
}

.report-preview-table th {
  width: 150px;
  padding: 5px 8px;
  border: 1px solid #e2e8f0;
  background: #f8fafc;
  color: #475569;
  font-weight: 500;
  text-align: left;
  vertical-align: top;
}

.report-preview-table td {
  padding: 5px 8px;
  border: 1px solid #e2e8f0;
  color: #0f172a;
  word-break: break-all;
  white-space: pre-wrap;
}

.report-preview-table--grid th,
.report-preview-table--grid td {
  width: auto;
  text-align: left;
}

@media (max-width: 1024px) {
  .report-preview-body {
    flex-direction: column;
  }

  .report-preview-text {
    flex: 0 0 auto;
    width: 100%;
  }
}
</style>
