<template>
  <!-- ============ 出科弹框 ============ -->
  <el-dialog v-model="visible" :title="`出科登记 · ${outForm.patientName}`" data-testid="icu-out-dialog"
             width="560px">
    <el-form :model="outForm" label-width="100px">
      <el-form-item label="入科单号">
        <span class="text-sm text-slate-600">{{ outForm.stayNo }}</span>
      </el-form-item>
      <el-form-item label="出科时间" required>
        <el-date-picker v-model="outForm.outTime" :clearable="false" class="w-52" data-testid="icu-out-time"
                        type="datetime" value-format="YYYY-MM-DD HH:mm:ss"/>
      </el-form-item>
      <el-form-item label="转出去向" required>
        <el-select v-model="outForm.outDest" :fit-input-width="false" class="w-44" data-testid="icu-out-dest"
                   placeholder="选择去向" @change="handleOutDestChange">
          <el-option v-for="d in dicts.outDest" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
        </el-select>
      </el-form-item>
      <template v-if="needsWardBed">
        <el-form-item label="转入病区" required>
          <el-select v-model="outForm.toWardId" :fit-input-width="false" class="w-full" data-testid="icu-out-ward"
                     filterable placeholder="选择接收病区" @change="handleWardChange">
            <el-option v-for="w in wardOptions" :key="w.wardId" :label="`${w.wardName}（空闲 ${w.freeBeds ?? 0}）`"
                       :value="String(w.wardId)"/>
          </el-select>
        </el-form-item>
        <el-form-item label="转入床位" required>
          <el-select v-model="outForm.toBedId" :disabled="!outForm.toWardId" :fit-input-width="false" class="w-full"
                     data-testid="icu-out-bed" filterable placeholder="选择空闲床位">
            <el-option v-for="b in bedOptions" :key="b.bedId" :label="`${b.bedNo}床`" :value="String(b.bedId)"/>
          </el-select>
          <div v-if="outForm.toWardId && bedOptions.length === 0" class="mt-1 text-[11px] text-red-500">
            该病区当前没有空闲床位
          </div>
          <div class="mt-1 text-[11px] text-slate-400">出科即生效：自动生成 ICU 转出记录并占目标床，目标病区医生站/护士站同步显示</div>
        </el-form-item>
      </template>
      <el-form-item :required="outNeedsReason(outForm.outDest)" label="转归说明">
        <el-input v-model="outForm.outReason" :placeholder="outNeedsReason(outForm.outDest) ? '转院/死亡/自动离院必填' : '可空'" :rows="2"
                  data-testid="icu-out-reason"
                  type="textarea"/>
      </el-form-item>
      <el-form-item label="出科 GCS">
        <el-input v-model="outForm.outGcs" class="w-32" data-testid="icu-out-gcs" placeholder="3~15，可空"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :loading="outSaving" data-testid="icu-out-ok" type="primary" @click="saveOut">确认出科</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {outIcuStay} from '@/api/icu';
import {getInpatientBedList, getInpatientWardList} from '@/api/inpatient';
import {nowText, outNeedsReason} from '@/lib/icu';

const props = defineProps({
  // v-model 控制显隐
  modelValue: {type: Boolean, default: false},
  // 要出科的在科记录行（id/stayNo/patientName）
  row: {type: Object, default: null},
  // 列表也在用的字典由页面加载一次传下来
  dicts: {type: Object, required: true},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const outSaving = ref(false);
const outForm = reactive({
  id: null,
  stayNo: '',
  patientName: '',
  outTime: '',
  outDest: null,
  toWardId: '',
  toBedId: '',
  outReason: '',
  outGcs: null
});
// 去向为普通病房(1)/专科病房(2)时必须选接收病区床位，出科即转回病区
const needsWardBed = computed(() => outForm.outDest === 1 || outForm.outDest === 2);
const wardOptions = ref([]);
const bedOptions = ref([]);
const loadWards = async () => {
  try {
    const res = await getInpatientWardList();
    wardOptions.value = res?.data || [];
  } catch (e) {
    console.error(e);
  }
};
const handleWardChange = async (wardId) => {
  outForm.toBedId = '';
  bedOptions.value = [];
  if (!wardId)
    return;
  try {
    const res = await getInpatientBedList({wardId, bedStatus: 1});
    bedOptions.value = (res?.data || []).filter((b) => b.bedType !== 'ICU');
  } catch (e) {
    console.error(e);
  }
};
const handleOutDestChange = () => {
  if (!needsWardBed.value) {
    outForm.toWardId = '';
    outForm.toBedId = '';
    bedOptions.value = [];
  }
};
watch(() => props.modelValue, async (v) => {
  if (!v) return;
  const row = props.row;
  outForm.id = row.id;
  outForm.stayNo = row.stayNo;
  outForm.patientName = row.patientName;
  outForm.outTime = nowText();
  outForm.outDest = null;
  outForm.toWardId = '';
  outForm.toBedId = '';
  outForm.outReason = '';
  outForm.outGcs = null;
  bedOptions.value = [];
  if (wardOptions.value.length === 0)
    await loadWards();
});
const saveOut = async () => {
  if (!outForm.outTime)
    return ElMessage.warning('请选择出科时间');
  if (!outForm.outDest)
    return ElMessage.warning('请选择转出去向');
  if (needsWardBed.value && (!outForm.toWardId || !outForm.toBedId)) {
    return ElMessage.warning('去向为普通病房/专科病房时必须选择转入病区与床位');
  }
  if (outNeedsReason(outForm.outDest) && !outForm.outReason.trim()) {
    return ElMessage.warning('转院/死亡/自动离院必须填写转归说明');
  }
  outSaving.value = true;
  try {
    const res = await outIcuStay({
      id: outForm.id,
      outTime: outForm.outTime,
      outDest: outForm.outDest,
      toBedId: needsWardBed.value ? outForm.toBedId : undefined,
      outReason: outForm.outReason || undefined,
      outGcs: outForm.outGcs === '' || outForm.outGcs == null ? null : outForm.outGcs,
    });
    if (res.code === 200) {
      ElMessage.success(res.message || '已出科');
      visible.value = false;
      emit('saved');
    } 
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    outSaving.value = false;
  }
};
</script>
