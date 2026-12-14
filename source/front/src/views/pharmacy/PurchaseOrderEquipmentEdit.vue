<template>
  <!-- 新建/编辑设备采购单 -->
  <el-dialog
      v-model="visible"
      :title="orderId ? '编辑设备采购单' : '新建设备采购单'"
      data-testid="equipment-order-dialog"
      top="5vh"
      width="1080px"
  >
    <div class="flex gap-4 mb-3">
      <el-form-item class="flex-1 mb-0" label="供应商" label-width="80px" required>
        <el-select v-model="form.supplierId" :fit-input-width="false" filterable
                   placeholder="选择设备供应商（经营范围需含器械设备）" style="width: 100%">
          <el-option v-for="s in supplierOptions" :key="s.supplierId" :label="s.supplierName" :value="s.supplierId"/>
        </el-select>
      </el-form-item>
      <el-form-item class="mb-0" label="下单时间" label-width="80px">
        <el-date-picker v-model="form.orderTime" style="width: 200px" type="datetime"
                        value-format="YYYY-MM-DD HH:mm:ss"/>
      </el-form-item>
    </div>

    <el-table :data="items" border data-testid="equipment-item-table" size="small">
      <el-table-column label="设备名称" min-width="170">
        <template #default="{ row }">
          <el-input v-model="row.equipmentName" maxlength="200" placeholder="如 输液泵 / 物流机器人"/>
        </template>
      </el-table-column>
      <el-table-column label="品牌" width="110">
        <template #default="{ row }">
          <el-input v-model="row.brand" maxlength="100"/>
        </template>
      </el-table-column>
      <el-table-column label="型号" width="120">
        <template #default="{ row }">
          <el-input v-model="row.model" maxlength="100"/>
        </template>
      </el-table-column>
      <el-table-column label="类别" width="140">
        <template #default="{ row }">
          <el-select v-model="row.category" :fit-input-width="false" placeholder="类别" style="width: 100%">
            <el-option v-for="d in categoryDict" :key="d.dictValue" :label="d.dictLabel"
                       :value="Number(d.dictValue)"/>
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="台数" width="100">
        <template #default="{ row }">
          <el-input-number v-model="row.quantity" :min="1" :precision="0" controls-position="right"
                           style="width: 100%"/>
        </template>
      </el-table-column>
      <el-table-column label="单价" width="130">
        <template #default="{ row }">
          <el-input-number v-model="row.unitPrice" :min="0" :precision="2" controls-position="right"
                           style="width: 100%"/>
        </template>
      </el-table-column>
      <el-table-column align="right" label="小计（预估）" width="110">
        <template #default="{ row }">
          {{ formatMoney((Number(row.quantity) || 0) * (Number(row.unitPrice) || 0)) }}
        </template>
      </el-table-column>
      <el-table-column label="拟用科室" width="170">
        <template #default="{ row }">
          <DeptTreeSelect v-model="row.deptId" mode="ORG" scope="ALL" width="100%" @change="(id) => onDeptChange(row, id)"/>
        </template>
      </el-table-column>
      <el-table-column label="保修(月)" width="100">
        <template #default="{ row }">
          <el-input-number v-model="row.warrantyMonths" :min="0" :max="120" :precision="0"
                           controls-position="right" style="width: 100%"/>
        </template>
      </el-table-column>
      <el-table-column label="" width="56">
        <template #default="{ $index }">
          <el-button v-perm="'asset:equipment:add'" link type="danger" @click="items.splice($index, 1)">删</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="flex items-center justify-between mt-3">
      <el-button v-perm="'asset:equipment:add'" size="small" @click="items.push(emptyItem())">+ 加一行设备
      </el-button>
      <div class="text-sm text-slate-600">
        预估总额：<span class="font-semibold text-slate-800">¥{{ estimatedTotal }}</span>
        <span class="text-slate-400 ml-2">（以服务端重算为准）</span>
      </div>
    </div>

    <el-form-item class="mt-3 mb-0" label="备注" label-width="80px">
      <el-input v-model="form.remark" :rows="2" maxlength="500" type="textarea"/>
    </el-form-item>

    <template #footer>
      <el-button v-perm="'asset:equipment:add'" :loading="saving" type="primary" @click="save">保存</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 设备采购单 新建/编辑弹窗（row 为空走新增）
 *
 * 与药品采购弹窗并列而不合并：两边明细字段几乎不重叠（药品要药品目录/批号/效期，
 * 设备要类别/台数/拟用科室/保修），塞进一个表格会出现大半个表格恒为空的列。
 * 单头（供应商/下单时间/备注）是同一条链路，靠后端 biz_type=3 落到同一张表。
 *
 * 设备按台采购：数量是台数，验收时一台一个序列号（验收在列表行「验收」里做，不在这里）。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue';
import {getPurchaseOrderDetail, upsertEquipmentPurchaseOrder} from '@/api/purchase';
import {formatMoney} from '@/lib/utils';
import {flattenDeptTree, loadDeptTreeOptions} from '@/lib/deptOptions';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  orderId: {type: [Number, String], default: null},
  // 设备供应商下拉由父页按当前页签加载后下传（只含经营范围含 2-器械设备 的）
  supplierOptions: {type: Array, default: () => []},
  // 设备类别字典由父页加载一次下传
  categoryDict: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const saving = ref(false);
const form = reactive({supplierId: null, orderTime: '', remark: ''});
const items = ref([]);

const emptyItem = () => ({
  equipmentName: '',
  brand: '',
  model: '',
  category: null,
  quantity: 1,
  unitPrice: null,
  deptId: null,
  deptName: '',
  warrantyMonths: 12,
  remark: '',
});

const estimatedTotal = computed(() => (items.value || [])
    .reduce((s, i) => s + (Number(i.quantity) || 0) * (Number(i.unitPrice) || 0), 0)
    .toFixed(2));

// 科室 id → 名称：订单明细存科室名快照，避免跨模块联查
const deptNames = ref({});
const loadDeptNames = async () => {
  try {
    const tree = await loadDeptTreeOptions({mode: 'ORG', scope: 'ALL'});
    const map = {};
    flattenDeptTree(tree).forEach((d) => {
      map[d.id] = d.deptName;
    });
    deptNames.value = map;
  } catch (e) {
    console.error('加载科室清单失败', e);
  }
};
const onDeptChange = (row, deptId) => {
  row.deptName = deptId == null ? '' : (deptNames.value[deptId] || '');
};

const initCreate = () => {
  form.supplierId = null;
  form.orderTime = '';
  form.remark = '';
  items.value = [emptyItem()];
};

const initEdit = async (orderId) => {
  try {
    const res = await getPurchaseOrderDetail(orderId);
    if (res.code !== 200 || !res.data) {
      ElMessage.error(res.message || '加载订单详情失败');
      return;
    }
    const d = res.data;
    form.supplierId = d.supplierId;
    form.orderTime = d.orderTime || '';
    form.remark = d.remark || '';
    items.value = (d.equipmentItems || []).map((x) => ({
      equipmentName: x.equipmentName || '',
      brand: x.brand || '',
      model: x.model || '',
      category: x.category != null ? Number(x.category) : null,
      quantity: Number(x.quantity || 1),
      unitPrice: x.unitPrice != null ? Number(x.unitPrice) : null,
      deptId: x.deptId != null ? Number(x.deptId) : null,
      deptName: x.deptName || '',
      warrantyMonths: x.warrantyMonths != null ? Number(x.warrantyMonths) : null,
      remark: x.remark || '',
    }));
    if (!items.value.length)
      items.value = [emptyItem()];
  } catch (e) {
    console.error(e);
  }
};

const validateForm = () => {
  if (!form.supplierId)
    return '请选择供应商';
  const valid = items.value.filter((i) => i.equipmentName?.trim() && i.category != null
      && Number(i.quantity) > 0 && i.unitPrice !== null && Number(i.unitPrice) >= 0);
  if (!valid.length)
    return '至少要有一条完整明细（设备名称 + 类别 + 台数 + 单价）';
  if (valid.length !== items.value.length)
    return '存在未填完整的明细行，请删除或补全';
  const seen = new Set();
  for (const i of valid) {
    const key = `${i.equipmentName.trim()}|${(i.model || '').trim()}`;
    if (seen.has(key))
      return '同名称同型号的设备在一张单里只能出现一次';
    seen.add(key);
  }
  return null;
};

const save = async () => {
  const err = validateForm();
  if (err) {
    ElMessage.warning(err);
    return;
  }
  saving.value = true;
  try {
    const res = await upsertEquipmentPurchaseOrder({
      orderId: props.orderId || undefined,
      supplierId: form.supplierId,
      orderTime: form.orderTime || undefined,
      remark: form.remark.trim() || undefined,
      items: items.value.map((i) => ({
        equipmentName: i.equipmentName.trim(),
        brand: i.brand?.trim() || undefined,
        model: i.model?.trim() || undefined,
        category: i.category,
        quantity: Number(i.quantity),
        unitPrice: Number(i.unitPrice),
        deptId: i.deptId || undefined,
        deptName: i.deptName || undefined,
        warrantyMonths: i.warrantyMonths ?? undefined,
        remark: i.remark?.trim() || undefined,
      })),
    });
    if (res.code === 200) {
      ElMessage.success(props.orderId ? '订单已更新（审批状态回到待审批）' : '设备采购单已创建');
      visible.value = false;
      emit('saved');
    }
  } catch (e) {
    console.error(e);
  } finally {
    saving.value = false;
  }
};

watch(() => props.modelValue, async (v) => {
  if (!v) return;
  loadDeptNames();
  if (props.orderId)
    await initEdit(props.orderId);
  else
    initCreate();
});
</script>