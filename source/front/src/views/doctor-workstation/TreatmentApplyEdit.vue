<template>
  <el-dialog v-model="visible" destroy-on-close title="开处置单（门诊治疗室）" width="520px">
    <el-form label-width="88px">
      <el-form-item label="患者">
        <span class="text-sm text-slate-700">{{ patientName || '—' }}
          <span v-if="patientNo" class="text-xs text-slate-400">/ {{ patientNo }}</span>
        </span>
      </el-form-item>
      <el-form-item label="治疗项目" required>
        <el-select v-model="form.treatmentItemId" :loading="loading" filterable
                   placeholder="搜索治疗项目（换药 / 拆线 / 雾化 / 导尿…）" style="width: 100%">
          <el-option v-for="i in items" :key="i.itemId" :label="`${i.itemName}（${i.itemCode}，${money(i.price)}/次，${i.catalogTypeText || '自费'}）`"
                     :value="i.itemId"/>
        </el-select>
        <div v-if="selectedItem && selectedItem.catalogType === 0" data-testid="apply-self-pay-tip"
             class="mt-1 text-xs text-red-500">该项目未纳入医保目录，本次费用患者自费</div>
      </el-form-item>
      <el-form-item label="处置部位" required>
        <el-input v-model="form.bodyPart" maxlength="100"
                  placeholder="如：左小腿外侧、腹壁切口、右前臂（护士按这里做）"/>
      </el-form-item>
      <el-form-item label="临床诊断">
        <el-input v-model="form.diagnosis" maxlength="200" placeholder="默认带本次诊断，可改"/>
      </el-form-item>
      <el-form-item label="开始日期" required>
        <el-date-picker v-model="form.startDate" style="width: 100%" type="date" value-format="YYYY-MM-DD"/>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" maxlength="200" placeholder="如：隔日换药，观察切口"/>
      </el-form-item>
    </el-form>
    <div class="rounded bg-slate-50 px-3 py-2 text-xs leading-5 text-slate-500">
      处置类一次一单（本弹框固定开 1 次）。换药、拆线按创面大小选「小/中/大」档，单价不同。
      开单即生成待缴费账单，患者到收费窗口或自助机缴费后，治疗室才能接单执行；退费请到收费窗口，不要在这里重开一张。
    </div>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button :loading="saving" type="primary" @click="submit">开单</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 门诊医生站 · 开处置单（治疗申请）弹框。
 *
 * 只做「一次一单」：门诊处置（换药/拆线/雾化/导尿）真实医院是按次开单、按次收费、做一次核销一次；
 * 理疗/康复那种疗程卡不在这个入口，别在这里塞次数。
 *
 * 提交后落 biz_treatment_apply（pay_status=0 待缴费，source 由后端按"登录人是否就是接诊医生"现算），
 * 每个排期行同时生成长度为 1 的 L1 记账行，患者在收费窗口就能看到这笔待缴费。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getTreatmentItemSelectList, treatmentApplyUpsert} from '@/api/treatment';
import {STATION_KIND_TREATMENT, money, today} from '@/lib/treatment';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  registId: {type: [String, Number], default: null},
  patientName: {type: String, default: ''},
  patientNo: {type: String, default: ''},
  /** 本次就诊诊断，打开弹框时预填到「临床诊断」 */
  defaultDiagnosis: {type: String, default: ''},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const items = ref([]);
const loading = ref(false);
const saving = ref(false);
const form = reactive({treatmentItemId: null, bodyPart: '', diagnosis: '', startDate: today, remark: ''});
const selectedItem = computed(() => items.value.find((i) => String(i.itemId) === String(form.treatmentItemId)) || null);

const loadItems = async () => {
  loading.value = true;
  try {
    // stationKind=7：只出治疗室项目。注射/输液/采血各有工位与计费口，混进来就记到错的执行地
    const res = await getTreatmentItemSelectList({keyword: undefined, limit: 200, stationKind: STATION_KIND_TREATMENT});
    if (res.code === 200)
      items.value = res.data || [];
  } catch (e) {
    console.error('加载治疗项目失败', e);
  } finally {
    loading.value = false;
  }
};

watch(() => props.modelValue, (open) => {
  if (open) {
    form.treatmentItemId = null;
    form.bodyPart = '';
    form.diagnosis = props.defaultDiagnosis || '';
    form.startDate = today;
    form.remark = '';
    loadItems();
  }
});

const submit = async () => {
  if (!props.registId)
    return ElMessage.warning('当前没有就诊记录，无法开处置单');
  if (!form.treatmentItemId)
    return ElMessage.warning('请选择治疗项目');
  if (!form.bodyPart.trim())
    return ElMessage.warning('请填写处置部位（护士按部位执行）');
  if (!form.startDate)
    return ElMessage.warning('请选择开始日期');
  saving.value = true;
  try {
    const res = await treatmentApplyUpsert({
      registId: props.registId,
      treatmentItemId: form.treatmentItemId,
      totalTimes: 1,
      intervalDays: 1,
      startDate: form.startDate,
      bodyPart: form.bodyPart.trim(),
      diagnosis: form.diagnosis.trim() || undefined,
      remark: form.remark.trim() || undefined,
      // 来源由后端按"登录人是否就是接诊医生"现算，前端不传
    });
    if (res.code === 200) {
      ElMessage.success(res.message || '已开单，请提醒患者缴费');
      visible.value = false;
      emit('saved');
    }
  } catch (e) {
    console.error('开处置单失败', e);
  } finally {
    saving.value = false;
  }
};
</script>