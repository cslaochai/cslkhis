<template>
  <el-dialog v-model="visible" destroy-on-close title="登记处置单" width="660px">
    <el-form label-width="92px" label-position="left" size="default">
      <el-form-item label="患者" required>
        <PatientSelect v-model="form.patientId" data-testid="open-patient" size="default"
                       @clear="form.registOptions = []; form.registId = null" @select="onPatientSelect"/>
      </el-form-item>
      <el-form-item label="本次就诊" required>
        <el-select v-model="form.registId" :disabled="!form.patientId" :fit-input-width="false" data-testid="open-regist"
                   filterable placeholder="选择就诊" style="width: 100%">
          <el-option v-for="r in form.registOptions" :key="r.id"
                     :label="`${r.visitDate} ${r.deptName} ${r.doctorName}（${r.registNo}）`" :value="r.id"/>
        </el-select>
      </el-form-item>
      <el-form-item label="治疗项目" required>
        <el-select v-model="form.treatmentItemId" :fit-input-width="false" :loading="itemLoading" data-testid="open-item"
                   filterable placeholder="选择项目" style="width: 100%">
          <el-option v-for="i in itemOptions" :key="i.itemId"
                     :label="`${i.itemName}（${i.itemCode}，${money(i.price)}/次，${i.catalogTypeText || '自费'}）`"
                     :value="i.itemId"/>
        </el-select>
        <div v-if="selectedItem && selectedItem.catalogType === 0" data-testid="open-self-pay-tip"
             class="text-xs text-red-500">该项目未纳入医保目录，本次费用患者自费
        </div>
      </el-form-item>
      <el-row :gutter="12">
        <el-col :span="12">
          <el-form-item label="开始日期" required>
            <span data-testid="open-start" style="display: contents">
              <el-date-picker v-model="form.startDate" style="width: 100%" type="date" value-format="YYYY-MM-DD"/>
            </span>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="间隔天数">
            <el-input-number v-model="form.intervalDays" :max="30" :min="1" controls-position="right"
                             style="width: 100%"/>
          </el-form-item>
        </el-col>
      </el-row>
      <el-row :gutter="12">
        <el-col :span="12">
          <el-form-item label="总次数" required>
            <el-input-number v-model="form.totalTimes" :max="60" :min="1" controls-position="right"
                             data-testid="open-times" style="width: 100%"/>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="处置部位" required>
            <el-input v-model="form.bodyPart" data-testid="open-body-part" maxlength="100"
                      placeholder="如：左小腿外侧"/>
          </el-form-item>
        </el-col>
      </el-row>
      <el-row :gutter="12">
        <el-col :span="12">
          <el-form-item label="临床诊断">
            <el-input v-model="form.diagnosis" data-testid="open-diagnosis" maxlength="200"
                      placeholder="如：术后切口感染"/>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="备注">
            <el-input v-model="form.remark" data-testid="open-remark" maxlength="200"
                      placeholder="如：隔日换药"/>
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
    <div class="mt-2 flex items-center gap-3 border-t border-gray-100 pt-3">
      <span class="text-sm text-gray-600" data-testid="open-plan">
        待缴费 {{ money(planAmount) }}（{{ form.totalTimes }} 次 × {{ money(priceOf(form.treatmentItemId)) }}）
      </span>
      <span class="text-xs text-gray-400">处置类一次一单：总次数填 1；只有理疗、康复这类疗程才按次数排期</span>
    </div>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button :loading="form.saving" data-testid="open-submit" type="primary" @click="submit">登记</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 门诊治疗室 · 登记处置单弹框（护士代录）
 *
 * 只用于「医生没在门诊医生站开单、科室口头嘱托」这一种情况。开单即生成待缴费账单，
 * 患者缴费后治疗台才能打卡；注射/输液/采血不在本室，项目下拉按 stationKind=7 收口。
 * 来源字段不在前端传：后端按「登录人是否就是接诊医生」现算（医生申请 / 治疗室代录）。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import PatientSelect from '@/components/his/PatientSelect.vue';
import request from '@/api/request';
import {getTreatmentItemSelectList, treatmentApplyUpsert} from '@/api/treatment';
import {STATION_KIND_TREATMENT, money, today} from '@/lib/treatment';

const props = defineProps({modelValue: Boolean});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = ref(props.modelValue);
watch(() => props.modelValue, (v) => { visible.value = v; if (v) loadItems(); });
watch(visible, (v) => {
  emit('update:modelValue', v);
  if (v) loadItems();
});

const form = reactive({
  patientId: null, registId: null, registOptions: [],
  treatmentItemId: null, bodyPart: '', diagnosis: '',
  totalTimes: 1, intervalDays: 1, startDate: today, remark: '', saving: false,
});
const itemOptions = ref([]);
const itemLoading = ref(false);

const loadItems = async () => {
  if (itemOptions.value.length) return;
  itemLoading.value = true;
  try {
    // 只出治疗室项目：注射/输液/采血各有自己的工位与计费口
    const res = await getTreatmentItemSelectList({limit: 200, stationKind: STATION_KIND_TREATMENT});
    if (res.code === 200) itemOptions.value = res.data || [];
  } catch (e) {
    console.error('加载治疗项目失败', e);
  } finally {
    itemLoading.value = false;
  }
};

const priceOf = (itemId) => {
  const hit = itemOptions.value.find((i) => String(i.itemId) === String(itemId));
  return hit ? Number(hit.price || 0) : 0;
};
const selectedItem = computed(() => itemOptions.value.find((i) => String(i.itemId) === String(form.treatmentItemId)) || null);
const planAmount = computed(() => (priceOf(form.treatmentItemId) * Number(form.totalTimes || 0)).toFixed(2));

const loadRegists = async (patientId) => {
  form.registOptions = [];
  form.registId = null;
  if (!patientId) return;
  try {
    const res = await request.get('/appoint/listPage', {params: {patientId, pageNum: 1, pageSize: 20}});
    if (res.code === 200) {
      // 已退号（regist_status=5）的就诊不能挂治疗，后端会拒，这里直接不给选
      form.registOptions = (res.data?.records || []).filter((r) => Number(r.registStatus) !== 5);
      if (!form.registOptions.length) {
        ElMessage.warning('该患者没有可开治疗的就诊记录（已退号的已过滤）');
      }
    }
  } catch (e) {
    console.error('加载就诊记录失败', e);
  }
};
const onPatientSelect = async (p) => await loadRegists(p?.id);

const submit = async () => {
  if (!form.registId) return ElMessage.warning('请先选择患者与本次就诊');
  if (!form.treatmentItemId) return ElMessage.warning('请选择治疗项目');
  if (!form.startDate) return ElMessage.warning('请选择疗程开始日期');
  if (!form.bodyPart.trim()) return ElMessage.warning('请填写处置部位（护士按部位执行）');
  form.saving = true;
  try {
    const res = await treatmentApplyUpsert({
      registId: form.registId,
      treatmentItemId: form.treatmentItemId,
      totalTimes: Number(form.totalTimes),
      intervalDays: Number(form.intervalDays),
      startDate: form.startDate,
      bodyPart: form.bodyPart.trim(),
      diagnosis: form.diagnosis.trim() || undefined,
      remark: form.remark.trim() || undefined,
    });
    if (res.code === 200) {
      ElMessage.success(res.message || '登记成功');
      visible.value = false;
      emit('saved');
    }
  } catch (e) {
    console.error('登记处置单失败', e);
  } finally {
    form.saving = false;
  }
};
</script>
