<template>
  <el-dialog v-model="visible" destroy-on-close title="发起调价单" width="480px">
    <div class="space-y-4">
      <div class="rounded-lg border border-slate-200 p-3 text-sm">
        <div class="flex items-center gap-2">
          <el-icon class="text-slate-400">
            <Tickets/>
          </el-icon>
          <span class="font-medium text-slate-800">{{ form.itemName || '' }}</span>
          <span class="font-mono text-xs text-slate-400">{{ form.itemCode }}</span>
        </div>
        <div class="mt-2 text-slate-500">
          类型：{{ itemTypes.find(t => t.key === form.itemType)?.label || form.itemType }}
          <span class="ml-3">当前价：<span class="font-semibold text-slate-700">¥{{
              formatMoney(form.oldPrice)
            }}</span></span>
        </div>
      </div>
      <el-form label-width="84px">
        <el-form-item label="新价格" required>
          <el-input-number v-model="form.newPrice" :min="0" :precision="2" :step="1" class="!w-full"/>
        </el-form-item>
        <el-form-item label="依据文号" required>
          <el-input v-model="form.basisDoc" maxlength="200" placeholder="如 第七批集采中选价 / 湘医保发〔2026〕XX 号"/>
        </el-form-item>
        <el-form-item label="调价原因" required>
          <el-input v-model="form.reason" :rows="3" placeholder="如：执行省级药品集中采购新价" type="textarea"/>
        </el-form-item>
      </el-form>
      <p class="rounded-lg bg-amber-50 p-3 text-xs text-amber-700">
        提交后生成调价单，按调整幅度自动进入审批（≤5% 物价科负责人复核、≤15% 分管副院长、更高上价格管理委员会）。审批通过才回写执行价，驳回或撤回都不动价格。
      </p>
    </div>
    <template #footer>
      <el-button v-perm="'finance:price:edit'" :loading="submitting" type="primary" @click="submit">提交调价单</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 价表调价 → 发起直接调价单（提交后按幅度进入审批，审批通过才生效）
 *
 * 原行只从列表带入（itemType/itemId/原价）；依据文号与原因都进单据，
 * 不再有任何「一改就生效」的路径。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {Tickets} from '@element-plus/icons-vue';
import {changePrice} from '@/api/price';
import {formatMoney} from '@/lib/utils';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  /** 价表行 */
  row: {type: Object, default: null},
  /** 5 类价表（页签与调价历史同源，由页面传下） */
  itemTypes: {type: Array, default: () => []},
  /** 当前页签类型（行上没有 itemType 时的兜底，与页面 activeTab 同源） */
  defaultItemType: {type: String, default: ''},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const submitting = ref(false);
const form = reactive({
  itemType: '',
  itemId: '',
  itemCode: '',
  itemName: '',
  oldPrice: 0,
  newPrice: 0,
  basisDoc: '',
  reason: '',
});

function fillFromRow(row) {
  form.itemType = row.itemType || props.defaultItemType;
  form.itemId = row.itemId;
  form.itemCode = row.itemCode || '';
  form.itemName = row.itemName || '';
  form.oldPrice = Number(row.price ?? 0);
  form.newPrice = Number(row.price ?? 0);
  form.basisDoc = '';
  form.reason = '';
}

async function submit() {
  if (!form.basisDoc.trim()) {
    ElMessage.warning('依据文号必填（没有政策依据的调价不予受理）');
    return;
  }
  if (!form.reason.trim()) {
    ElMessage.warning('调价原因必填（进调价留痕）');
    return;
  }
  if (form.newPrice === null || Number(form.newPrice) < 0) {
    ElMessage.warning('请填写正确的新价格');
    return;
  }
  submitting.value = true;
  try {
    await changePrice({
      itemType: form.itemType,
      itemId: form.itemId,
      newPrice: Number(form.newPrice),
      basisDoc: form.basisDoc.trim(),
      reason: form.reason.trim(),
    });
    ElMessage.success('调价单已生成，审批通过后执行价才会变更（见「调价审批」页签）');
    visible.value = false;
    emit('saved');
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    submitting.value = false;
  }
}

watch(() => props.modelValue, (v) => {
  if (v && props.row) fillFromRow(props.row);
});
</script>
