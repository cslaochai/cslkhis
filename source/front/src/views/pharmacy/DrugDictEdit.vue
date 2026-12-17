<template>
  <el-dialog
      v-model="visible"
      :title="drugId ? '编辑药品' : '新增药品'"
      data-testid="drugdict-edit-dialog"
      destroy-on-close
      width="860px"
  >
    <el-form v-loading="loading" :model="form" label-width="110px" class="grid grid-cols-2 gap-x-5">
      <el-form-item label="药品编码" required>
        <el-input v-model="form.drugCode" maxlength="32" placeholder="院内唯一编码"/>
      </el-form-item>
      <el-form-item label="药品名称" required>
        <el-input v-model="form.drugName" maxlength="200" placeholder="药品通用名称"/>
      </el-form-item>
      <el-form-item label="药品类型">
        <el-select v-model="form.drugType" :fit-input-width="false" style="width: 100%">
          <el-option v-for="o in drugTypeOptions" :key="o.value" :label="o.label" :value="o.value"/>
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-radio-group v-model="form.status">
          <el-radio :value="1">启用</el-radio>
          <el-radio :value="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="通用名">
        <el-input v-model="form.genericName" maxlength="200"/>
      </el-form-item>
      <el-form-item label="商品名">
        <el-input v-model="form.tradeName" maxlength="200"/>
      </el-form-item>
      <el-form-item label="规格">
        <el-input v-model="form.specification" maxlength="100" placeholder="如 0.25g×24片"/>
      </el-form-item>
      <el-form-item label="剂型">
        <el-input v-model="form.dosageForm" maxlength="50" placeholder="片剂/胶囊/注射剂等"/>
      </el-form-item>
      <el-form-item label="单位">
        <el-input v-model="form.unit" maxlength="20" placeholder="盒/瓶/支/片"/>
      </el-form-item>
      <el-form-item label="每单位克数">
        <el-input-number v-model="form.gramPerUnit" :min="0" :precision="3" controls-position="right" style="width: 100%"/>
      </el-form-item>
      <el-form-item label="生产厂家">
        <el-input v-model="form.manufacturer" maxlength="200"/>
      </el-form-item>
      <el-form-item label="批准文号">
        <el-input v-model="form.approvalNumber" maxlength="100"/>
      </el-form-item>
      <el-form-item label="条形码">
        <el-input v-model="form.barcode" maxlength="50"/>
      </el-form-item>
      <el-form-item label="药品分类">
        <el-input v-model="form.categoryName" maxlength="100"/>
      </el-form-item>
      <el-form-item label="零售价(元)">
        <el-input-number v-model="form.retailPrice" :min="0" :precision="2" controls-position="right" style="width: 100%"/>
      </el-form-item>
      <el-form-item label="单价(元)">
        <el-input-number v-model="form.price" :min="0" :precision="2" controls-position="right" style="width: 100%"/>
      </el-form-item>
      <el-form-item label="成本价(元)">
        <el-input-number v-model="form.costPrice" :min="0" :precision="2" controls-position="right" style="width: 100%"/>
      </el-form-item>
      <el-form-item label="有效期(月)">
        <el-input-number v-model="form.shelfLife" :min="0" :precision="0" controls-position="right" style="width: 100%"/>
      </el-form-item>
      <el-form-item label="医保药品">
        <el-radio-group v-model="form.isMedicalInsurance">
          <el-radio :value="1">是</el-radio>
          <el-radio :value="0">否</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="医保编码">
        <el-input v-model="form.medicalInsuranceCode" maxlength="50"/>
      </el-form-item>
      <el-form-item label="特殊管理">
        <el-select v-model="form.specialFlag" :fit-input-width="false" style="width: 100%">
          <el-option v-for="o in specialFlagOptions" :key="o.value" :label="o.label" :value="o.value"/>
        </el-select>
      </el-form-item>
      <el-form-item label="需皮试">
        <el-radio-group v-model="form.isSkinTest">
          <el-radio :value="1">是</el-radio>
          <el-radio :value="0">否</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="冷链药品">
        <el-radio-group v-model="form.isColdChain">
          <el-radio :value="1">是</el-radio>
          <el-radio :value="0">否</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="储存条件">
        <el-input v-model="form.storageCondition" maxlength="200" placeholder="常温/阴凉/冷藏(2-8℃)"/>
      </el-form-item>
      <el-form-item class="col-span-2" label="用法用量">
        <el-input v-model="form.usageDosage" :rows="2" type="textarea"/>
      </el-form-item>
      <el-form-item class="col-span-2" label="禁忌症">
        <el-input v-model="form.contraindication" :rows="2" type="textarea"/>
      </el-form-item>
      <el-form-item class="col-span-2" label="不良反应">
        <el-input v-model="form.adverseReaction" :rows="2" type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :loading="saving" data-testid="drugdict-save-btn" type="primary" @click="save">保存</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 药品字典新增/编辑（合并：drugId 为空=新增，有值=编辑按 getById 回显）。
 * 下拉字典（药品类型/特殊管理/启停用）由父页面加载后下传，避免两个子组件各拉一遍。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getDrugDictById, upsertDrugDict} from '@/api/pharmacy';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  drugId: {type: String, default: null},
  drugTypeDict: {type: Array, default: () => []},
  specialFlagDict: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({get: () => props.modelValue, set: (v) => emit('update:modelValue', v)});
const loading = ref(false);
const saving = ref(false);
const toOptions = (dict) => dict.map((d) => ({label: d.dictLabel, value: Number(d.dictValue)}));
const drugTypeOptions = computed(() => toOptions(props.drugTypeDict));
const specialFlagOptions = computed(() => toOptions(props.specialFlagDict));

const blank = () => ({
  id: null,
  drugCode: '',
  drugName: '',
  drugType: 1,
  genericName: '',
  tradeName: '',
  specification: '',
  dosageForm: '',
  unit: '',
  gramPerUnit: null,
  manufacturer: '',
  approvalNumber: '',
  barcode: '',
  categoryName: '',
  price: null,
  costPrice: null,
  retailPrice: null,
  isMedicalInsurance: 0,
  medicalInsuranceCode: '',
  storageCondition: '',
  shelfLife: null,
  isSkinTest: 0,
  isColdChain: 0,
  specialFlag: 0,
  contraindication: '',
  adverseReaction: '',
  usageDosage: '',
  status: 1,
});
const form = reactive(blank());

const fill = (d) => {
  const b = blank();
  Object.keys(b).forEach((k) => {
    const v = d?.[k];
    if (v !== undefined && v !== null) {
      form[k] = ['gramPerUnit', 'price', 'costPrice', 'retailPrice', 'shelfLife'].includes(k) ? Number(v) : v;
    } else {
      form[k] = b[k];
    }
  });
  form.id = d?.id ? String(d.id) : null;
  ['drugType', 'isMedicalInsurance', 'isSkinTest', 'isColdChain', 'specialFlag', 'status'].forEach((k) => {
    form[k] = form[k] === null || form[k] === undefined ? b[k] : Number(form[k]);
  });
};

watch(visible, async (open) => {
  if (!open) return;
  if (!props.drugId) {
    fill(null);
    return;
  }
  loading.value = true;
  try {
    const res = await getDrugDictById(props.drugId);
    fill(res.data || null);
  } catch (e) {
    console.error(e);
  } finally {
    loading.value = false;
  }
});

const trimOrUndef = (v) => (v !== undefined && v !== null && String(v).trim() !== '' ? String(v).trim() : undefined);

const save = async () => {
  if (!form.drugCode?.trim()) {
    ElMessage.warning('请填写药品编码');
    return;
  }
  if (!form.drugName?.trim()) {
    ElMessage.warning('请填写药品名称');
    return;
  }
  saving.value = true;
  try {
    await upsertDrugDict({
      id: form.id || undefined,
      drugCode: form.drugCode.trim(),
      drugName: form.drugName.trim(),
      drugType: form.drugType,
      genericName: trimOrUndef(form.genericName),
      tradeName: trimOrUndef(form.tradeName),
      specification: trimOrUndef(form.specification),
      dosageForm: trimOrUndef(form.dosageForm),
      unit: trimOrUndef(form.unit),
      gramPerUnit: form.gramPerUnit ?? undefined,
      manufacturer: trimOrUndef(form.manufacturer),
      approvalNumber: trimOrUndef(form.approvalNumber),
      barcode: trimOrUndef(form.barcode),
      categoryName: trimOrUndef(form.categoryName),
      price: form.price ?? undefined,
      costPrice: form.costPrice ?? undefined,
      retailPrice: form.retailPrice ?? undefined,
      isMedicalInsurance: form.isMedicalInsurance,
      medicalInsuranceCode: trimOrUndef(form.medicalInsuranceCode),
      storageCondition: trimOrUndef(form.storageCondition),
      shelfLife: form.shelfLife ?? undefined,
      isSkinTest: form.isSkinTest,
      isColdChain: form.isColdChain,
      specialFlag: form.specialFlag,
      contraindication: trimOrUndef(form.contraindication),
      adverseReaction: trimOrUndef(form.adverseReaction),
      usageDosage: trimOrUndef(form.usageDosage),
      status: form.status,
    });
    ElMessage.success(props.drugId ? '药品已更新' : '药品已创建');
    visible.value = false;
    emit('saved');
  } catch (e) {
    console.error(e);
  } finally {
    saving.value = false;
  }
};
</script>