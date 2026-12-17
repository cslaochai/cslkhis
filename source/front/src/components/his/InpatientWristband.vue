<template>
  <el-dialog v-model="visible" append-to-body destroy-on-close title="住院腕带" width="760px">
    <div v-loading="loading" class="space-y-3">
      <div v-if="label" class="wb-preview">
        <div class="wristband-sheet">
          <div class="wb-left">
            <div class="wb-line1">
              <span class="wb-name">{{ label.patientName || '' }}</span>
              <span class="wb-dem">{{ genderText }} · {{ ageText }}</span>
            </div>
            <div class="wb-line2">
              <span class="wb-k">住院号</span>
              <span class="wb-v wb-mono">{{ label.admissionNo || '' }}</span>
              <span class="wb-k">床号</span>
              <span class="wb-v">{{ bedText }}</span>
            </div>
            <div class="wb-line2">
              <span class="wb-k">科室</span>
              <span class="wb-v">{{ wardText }}</span>
            </div>
            <div class="wb-line2">
              <span class="wb-k">血型</span>
              <span class="wb-v">{{ label.bloodType || '待查' }}</span>
              <span class="wb-k">过敏</span>
              <span class="wb-v wb-allergy">{{ label.allergyHistory || '无记录' }}</span>
            </div>
          </div>
          <div class="wb-right">
            <div v-if="barcodeHtml" v-html="barcodeHtml"></div>
            <div class="wb-no">{{ label.admissionNo || '' }}</div>
          </div>
        </div>
      </div>

      <el-alert v-if="label && label.printCount > 0" :closable="false" show-icon type="warning"
                :title="`该腕带已打印 ${label.printCount} 次，本次为补打，必须填写原因`"/>

      <el-form v-if="label && label.printCount > 0" label-width="90px">
        <el-form-item label="补打原因" required>
          <el-input v-model="printReason" maxlength="200" placeholder="如：腕带污损 / 字迹掉色 / 扣带损坏"
                    show-word-limit/>
        </el-form-item>
      </el-form>

      <p v-if="label && !canPrint" class="text-xs text-slate-400">
        腕带内容只读：出纸属于护理作业，需由病区护士（或护士长）在本人岗位下打印。
      </p>
    </div>

    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
      <el-button v-if="canPrint" :disabled="!label" :icon="Printer" :loading="printing" type="primary"
                 @click="doPrint">打印腕带
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue'
import {Printer} from '@element-plus/icons-vue'
import {ElMessage} from 'element-plus'
// 腕带归住院侧：入科后佩戴的身份标识，与急诊分诊的临时腕带是两件事
import {getWristband, printWristband} from '@/api/inpatient'
import {barcodeSvg} from '@/lib/barcode'
import {patientAgeText, patientGenderText} from '@/lib/patientGender'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  admissionId: {type: [String, Number], default: null},
  /** 是否允许出纸（护理岗）。false 时只做只读查看 */
  canPrint: {type: Boolean, default: true},
})
const emit = defineEmits(['update:modelValue'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const label = ref(null)
const loading = ref(false)
const printing = ref(false)
const printReason = ref('')

const genderText = computed(() => patientGenderText(label.value?.gender))
const ageText = computed(() => patientAgeText(label.value?.age))
const bedText = computed(() => label.value?.bedNo || '未分床')
// 「新生儿科 · 新生儿科一病区」这种重复前缀只留一份，腕带版面只有三行，不能浪费
const wardText = computed(() => {
  const dept = label.value?.deptName || ''
  const ward = label.value?.wardName || ''
  if (ward && dept && ward.startsWith(dept)) return ward
  return [dept, ward].filter(Boolean).join(' · ') || '—'
})
// 条码宽 62mm / 高 12mm：横向腕带右侧留白刚好放下，模块宽约 0.29mm，扫码枪能读
const barcodeHtml = computed(() => (label.value?.admissionNo ? barcodeSvg(label.value.admissionNo, 62, 12) : ''))

const load = async () => {
  label.value = null
  printReason.value = ''
  if (!props.admissionId) return
  loading.value = true
  try {
    const res = await getWristband(props.admissionId)
    label.value = res.data || null
  } catch (e) {
    console.error(e)
  } finally {
    loading.value = false
  }
}

watch(
    () => props.modelValue,
    (v) => {
      if (v) load()
    },
)

const PRINT_FRAME_ID = 'inpatient-wristband-print-frame'

const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
}[c]))

/**
 * 腕带成品 HTML：250mm × 30mm 单张热敏标签，尺寸全部用毫米内联。
 *
 * 为什么不再用 window.print() + 全局 @media print：
 * 弹框是 teleport 到 body 的，祖先上有 overflow/zoom，页面里还有别的表格与遮罩，
 * 靠 visibility 隐藏 + 固定定位把一个弹框内的 div 抠出来打，浏览器分页时经常只剩一片空白。
 * 现在改成写进隐藏 iframe 的独立文档，打印的就是这份文档本身，与当前页面布局彻底解耦。
 */
const buildPrintHtml = () => {
  const l = label.value || {}
  const dem = [genderText.value, ageText.value].filter(Boolean).join(' · ')
  return `<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8"/>
<title>腕带 ${esc(l.admissionNo || '')}</title>
<style>
  @page { size: 250mm 30mm; margin: 0; }
  * { box-sizing: border-box; }
  html, body { margin: 0; padding: 0; width: 250mm; height: 30mm; }
  body { font-family: "Microsoft YaHei", "SimHei", sans-serif; color: #000; background: #fff; }
  .sheet {
    width: 250mm; height: 30mm; padding: 2mm 3mm;
    display: flex; align-items: center; gap: 4mm;
    overflow: hidden;
  }
  .left { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 1.2mm; }
  .line1 { display: flex; align-items: baseline; gap: 3mm; }
  .name { font-size: 7mm; font-weight: 800; line-height: 1.05; white-space: nowrap; }
  .dem { font-size: 3mm; }
  .line2 { display: flex; align-items: baseline; gap: 1.6mm; font-size: 2.9mm; white-space: nowrap; overflow: hidden; }
  .k { color: #475569; }
  .v { font-weight: 700; }
  .mono { font-family: ui-monospace, Consolas, monospace; font-size: 4mm; letter-spacing: 0.3mm; }
  .allergy { color: #b91c1c; }
  .right { width: 64mm; flex: none; text-align: center; }
  .no { font-family: ui-monospace, Consolas, monospace; font-size: 2.8mm; letter-spacing: 0.4mm; font-weight: 700; }
  svg { display: block; margin: 0 auto; }
</style>
</head>
<body>
  <div class="sheet">
    <div class="left">
      <div class="line1"><span class="name">${esc(l.patientName)}</span><span class="dem">${esc(dem)}</span></div>
      <div class="line2"><span class="k">住院号</span><span class="v mono">${esc(l.admissionNo)}</span><span class="k">床号</span><span class="v">${esc(bedText.value)}</span></div>
      <div class="line2"><span class="k">科室</span><span class="v">${esc(wardText.value)}</span></div>
      <div class="line2"><span class="k">血型</span><span class="v">${esc(l.bloodType || '待查')}</span><span class="k">过敏</span><span class="v allergy">${esc(l.allergyHistory || '无记录')}</span></div>
    </div>
    <div class="right">
      ${barcodeHtml.value || ''}
      <div class="no">${esc(l.admissionNo)}</div>
    </div>
  </div>
</body>
</html>`
}

const removePrintFrame = () => {
  const frame = document.getElementById(PRINT_FRAME_ID)
  if (frame) frame.remove()
}

const printViaFrame = () => new Promise((resolve) => {
  removePrintFrame()
  const frame = document.createElement('iframe')
  frame.id = PRINT_FRAME_ID
  // 不能用 display:none：部分浏览器对不可见 iframe 不加载文档，打印出来仍是空白
  frame.setAttribute('aria-hidden', 'true')
  frame.style.cssText = 'position:fixed;left:-9999px;top:0;width:250mm;height:30mm;border:0;';
  document.body.appendChild(frame)
  const doc = frame.contentDocument || frame.contentWindow?.document
  if (!doc) {
    removePrintFrame()
    resolve(false)
    return
  }
  doc.open()
  doc.write(buildPrintHtml())
  doc.close()
  // 等文档树就绪再调打印；60s 兜底收回 iframe，避免用户取消打印后残留节点
  const done = () => {
    try {
      frame.contentWindow?.focus()
      frame.contentWindow?.print()
    } finally {
      window.setTimeout(removePrintFrame, 60000)
      resolve(true)
    }
  }
  if (doc.readyState === 'complete') window.setTimeout(done, 120)
  else frame.addEventListener('load', () => window.setTimeout(done, 120), {once: true})
})

const doPrint = async () => {
  if (!props.admissionId) return
  if (label.value?.printCount > 0 && !printReason.value.trim()) {
    ElMessage.warning('补打必须填写原因')
    return
  }
  printing.value = true
  try {
    const res = await printWristband({
      admissionId: props.admissionId,
      printReason: printReason.value.trim() || null,
      printerName: localStorage.getItem('his_label_printer') || null,
    })
    label.value = res.data || label.value
    // 先落台账再出纸：台账记的是「这一次真的打了」，不是「点了按钮」
    const ok = await printViaFrame()
    if (!ok) ElMessage.error('打印窗口未能打开，请检查浏览器弹窗/打印权限')
  } catch (e) {
    console.error(e)
  } finally {
    printing.value = false
  }
}
</script>

<style scoped>
.wb-preview {
  padding: 16px;
  background: #f8fafc;
  border: 1px dashed #cbd5e1;
  border-radius: 6px;
  overflow-x: auto;
}

/* 仅屏幕预览：250mm 实物约 945px，弹框装不下，按 0.62 缩小显示；出纸走独立 iframe，与此处缩放无关 */
.wristband-sheet {
  width: 250mm;
  height: 30mm;
  padding: 2mm 3mm;
  background: #fff;
  color: #000;
  box-sizing: border-box;
  overflow: hidden;
  zoom: 0.62;
  font-family: "Microsoft YaHei", "SimHei", sans-serif;
  display: flex;
  align-items: center;
  gap: 4mm;
  border: 0.3mm dashed #94a3b8;
}

.wb-left {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 1.2mm;
}

.wb-line1 {
  display: flex;
  align-items: baseline;
  gap: 3mm;
}

.wb-name {
  font-size: 7mm;
  font-weight: 800;
  line-height: 1.05;
  white-space: nowrap;
}

.wb-dem {
  font-size: 3mm;
}

.wb-line2 {
  display: flex;
  align-items: baseline;
  gap: 1.6mm;
  font-size: 2.9mm;
  white-space: nowrap;
  overflow: hidden;
}

.wb-k {
  color: #475569;
}

.wb-v {
  font-weight: 700;
}

.wb-mono {
  font-family: ui-monospace, Consolas, monospace;
  font-size: 4mm;
  letter-spacing: 0.3mm;
}

.wb-allergy {
  color: #b91c1c;
}

.wb-right {
  width: 64mm;
  text-align: center;
  flex: none;
}

.wb-no {
  font-family: ui-monospace, Consolas, monospace;
  font-size: 2.8mm;
  letter-spacing: 0.4mm;
  font-weight: 700;
}
</style>
