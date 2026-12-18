<template>
  <div v-loading="loading">
    <!-- 统计卡片 -->
    <div class="mb-3 grid grid-cols-2 gap-4 sm:grid-cols-4">
      <div v-for="item in [
        { label: '待处理', value: statusCounts.pending, color: 'text-slate-600', bg: 'bg-slate-50' },
        { label: '检验中', value: statusCounts.processing, color: 'text-amber-600', bg: 'bg-amber-50' },
        { label: '待审核', value: statusCounts.completed, color: 'text-blue-600', bg: 'bg-blue-50' },
        { label: '已发布', value: statusCounts.published, color: 'text-emerald-600', bg: 'bg-emerald-50' },
      ]" :key="item.label" class="rounded-lg border border-slate-200 bg-white p-4 text-center shadow-sm">
        <p :class="['text-2xl font-bold', item.color]">{{ item.value }}</p>
        <p class="mt-1 text-xs text-slate-500">{{ item.label }}</p>
      </div>
    </div>

    <!-- 查询卡 -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="searchTerm" :prefix-icon="Search" class="!w-64" placeholder="搜索患者/项目/医生..."
                    @keyup.enter="handleSearch"/>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="statusFilter" class="!w-32" placeholder="状态">
            <el-option label="全部状态" value="all"/>
            <el-option v-for="s in ['已登记','已采样','已接收','检验中','已出结果','已审核']" :key="s" :label="s"
                       :value="s"/>
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 表格卡 -->
    <el-card class="table-card" shadow="never">
      <el-table :data="filtered" :height="tableMaxHeight" stripe style="width: 100%">
        <el-table-column label="记录号" prop="recordNo" width="200"/>
        <el-table-column label="患者" prop="patientName" width="150"/>
        <el-table-column align="center" label="性别/年龄" width="200">
          <template #default="{ row }">
            <span class="text-xs text-slate-600">{{ patientGenderText(row.gender) }} {{
                row.age
              }}岁</span>
          </template>
        </el-table-column>
        <el-table-column label="检验项目" min-width="120" prop="itemName"/>
        <el-table-column label="标本" width="80">
          <template #default="{ row }">
            <span class="text-xs">{{ row.specimenType }}</span>
          </template>
        </el-table-column>
        <el-table-column label="申请科室" prop="deptName" width="150"/>
        <el-table-column label="申请医生" prop="doctorName" width="150"/>
        <el-table-column label="申请时间" prop="orderTime" width="200"/>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" effect="plain" size="small">
              {{ row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column align="center" label="签名" width="120">
          <template #default="{ row }">
            <div class="flex flex-col items-center gap-0.5 text-xs leading-5">
              <span :class="row.reportSignId ? 'text-emerald-600' : 'text-slate-400'">
                报告{{ row.reportSignId ? '已签' : '未签' }}
              </span>
              <span :class="row.auditSignId ? 'text-emerald-600' : 'text-amber-600'">
                审核{{ row.auditSignId ? '已签' : '未签' }}
              </span>
            </div>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="200">
          <template #default="{ row }">
            <el-button :icon="View" link type="primary" @click="handleViewDetail(row)">详情
            </el-button>
            <el-button :icon="CircleCheck"
                v-if="row.statusCode === 1"
                v-perm="'medtech:laboratoryWorkstation:edit'"
                link type="info"
                @click="handleReceiveSpecimen(row)">
              接收标本
            </el-button>
            <el-button :icon="EditPen"
                v-if="row.statusCode === 2 || row.statusCode === 3"
                v-perm="'medtech:laboratoryWorkstation:edit'"
                link type="warning"
                @click="handleResultEntry(row)">录入
            </el-button>
            <el-dropdown
                v-if="(row.statusCode === 4 || row.statusCode === 5) && hasPerm('medtech:laboratoryWorkstation:audit')"
                trigger="click">
              <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                <el-dropdown-item
                    :icon="CircleCheck"
                    v-if="(row.statusCode === 4 || row.statusCode === 5) && hasPerm('medtech:laboratoryWorkstation:audit')"
                    @click="handleAudit(row)"
                    divided
                >审核</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination
            v-model:current-page="pagination.pageNum"
            v-model:page-size="pagination.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="pagination.total"
            layout="total, sizes, prev, pager, next, jumper"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 详情对话框 -->
    <LaboratoryDetail v-model="showDetailDialog" :order="selectedOrder" @saved="loadData"/>

    <!-- 结果录入对话框 -->
    <el-dialog v-model="showResultDialog" destroy-on-close title="检验结果录入" width="700px">
      <template v-if="selectedOrder">
        <div class="space-y-4">
          <div class="rounded-lg bg-slate-50 p-3 text-sm">
            <span class="text-slate-500">患者：</span>
            <span class="font-medium">{{ selectedOrder.patientName }}</span>
            <span class="mx-2 text-slate-300">|</span>
            <span class="text-slate-500">项目：</span>
            <span class="font-medium">{{ selectedOrder.itemName }}</span>
          </div>

          <div class="flex items-center justify-between">
            <label class="text-sm font-medium text-slate-700">检验结果明细</label>
            <span class="text-xs text-slate-400">请根据检验结果填写各指标值</span>
          </div>
          <div class="space-y-3">
            <div v-for="(item, index) in laboratoryResultForm" :key="index"
                 class="rounded-lg border border-slate-200 p-3">
              <div class="mb-2 flex items-center gap-2">
                <span class="text-sm font-medium text-slate-700">{{ item.laboratoryItemName }}</span>
                <span class="text-xs text-slate-400">({{ item.laboratoryItemCode }})</span>
              </div>
              <div class="grid grid-cols-3 gap-3">
                <div>
                  <label class="mb-1 block text-xs text-slate-500">结果值 <span class="text-red-500">*</span></label>
                  <el-input v-model="item.resultValue" placeholder="结果值" size="small"/>
                </div>
                <div>
                  <label class="mb-1 block text-xs text-slate-500">单位</label>
                  <el-input v-model="item.resultUnit" disabled placeholder="单位" size="small"/>
                </div>
                <div>
                  <label class="mb-1 block text-xs text-slate-500">参考范围</label>
                  <el-input v-model="item.referenceRange" disabled placeholder="参考范围" size="small"/>
                </div>
              </div>
              <div class="mt-2 flex items-center gap-3">
                <el-select v-model="item.abnormalFlag" class="!w-40" clearable placeholder="异常标志" size="small">
                  <el-option :value="FLAG_AUTO_JUDGE" label="由系统自动判定"/>
                  <el-option :value="0" label="正常"/>
                  <el-option :value="1" label="偏高"/>
                  <el-option :value="2" label="偏低"/>
                  <el-option :value="3" label="异常"/>
                </el-select>
                <el-input v-model="item.abnormalDesc" class="flex-1" placeholder="异常描述（可选）" size="small"/>
              </div>
              <p class="mt-1 text-[11px] text-slate-400">
                结果提交后系统会按参考区间自动判定并覆盖这里的取值；
                只有参考区间无法解析等判不出来的情况，才用得上人工指定。
              </p>
            </div>
          </div>

          <!-- 检验结论和建议 -->
          <div class="space-y-3 border-t pt-3">
            <div>
              <label class="mb-1 block text-sm font-medium text-slate-700">检验结论/诊断</label>
              <el-input v-model="laboratoryDiagnosis" :rows="2" placeholder="请根据检验结果给出结论，如：各项指标均在正常范围内"
                        type="textarea"/>
            </div>
            <div>
              <label class="mb-1 block text-sm font-medium text-slate-700">建议</label>
              <el-input v-model="laboratorySuggestions" :rows="2" placeholder="请填写建议，如：建议复查、注意饮食等"
                        type="textarea"/>
            </div>
          </div>
        </div>
      </template>
      <template #footer>
        <el-button v-perm="'medtech:laboratoryWorkstation:edit'" type="primary" @click="handleSubmitResult">提交结果
        </el-button>
        <el-button @click="showResultDialog = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 审核对话框 -->
    <el-dialog v-model="showAuditDialog" destroy-on-close title="审核检验报告" width="700px">
      <template v-if="selectedOrder">
        <div class="space-y-4">
          <!-- 患者信息 -->
          <div class="rounded-lg bg-slate-50 p-4">
            <h4 class="mb-2 text-sm font-bold text-slate-700">患者信息</h4>
            <div class="grid grid-cols-3 gap-3 text-sm">
              <div><span class="text-slate-500">患者：</span><span class="font-medium">{{
                  selectedOrder.patientName
                }}</span></div>
              <div><span class="text-slate-500">记录号：</span><span class="font-medium">{{
                  selectedOrder.recordNo
                }}</span></div>
              <div><span class="text-slate-500">申请科室：</span><span class="font-medium">{{
                  selectedOrder.deptName
                }}</span></div>
              <div><span class="text-slate-500">检验项目：</span><span class="font-medium">{{
                  selectedOrder.itemName
                }}</span></div>
              <div><span class="text-slate-500">申请医生：</span><span class="font-medium">{{
                  selectedOrder.doctorName
                }}</span></div>
              <div><span class="text-slate-500">标本类型：</span><span class="font-medium">{{
                  selectedOrder.specimenType
                }}</span></div>
              <div><span class="text-slate-500">报告医师：</span><span class="font-medium">{{
                  selectedOrder.reportBy || selectedOrder.executeBy || '—'
                }}</span></div>
            </div>
          </div>

          <!-- 检验结果 -->
          <div v-if="selectedOrder.results?.length" class="rounded-lg border border-slate-200 p-4">
            <h4 class="mb-3 text-sm font-bold text-slate-700">检验结果明细</h4>
            <el-table :data="selectedOrder.results" border max-height="300" size="small">
              <el-table-column label="项目名称" min-width="120" prop="laboratoryItemName"/>
              <el-table-column label="结果" prop="resultValue" width="100"/>
              <el-table-column label="单位" prop="resultUnit" width="80"/>
              <el-table-column label="参考范围" prop="referenceRange" width="100"/>
              <el-table-column align="center" label="状态" width="90">
                <template #default="{ row }">
                  <el-tag :type="abnormalTagType(row)" effect="plain" size="small">
                    {{ abnormalText(row) }}
                  </el-tag>
                </template>
              </el-table-column>
            </el-table>
          </div>

          <!-- 审核意见 -->
          <div class="rounded-lg border border-slate-200 p-4">
            <h4 class="mb-2 text-sm font-bold text-slate-700">审核意见</h4>
            <el-input v-model="auditRemark" :rows="3" placeholder="请输入审核意见（可选）..." type="textarea"/>
          </div>

          <!-- 审核者签名：引用员工档案预维护的签名笔迹（后端审核时自动落库） -->
          <div class="rounded-lg border border-slate-200 p-4">
            <h4 class="mb-2 text-sm font-bold text-slate-700">审核者签名</h4>
            <div v-if="auditSignLoading" class="text-xs text-slate-400">正在加载当前登录人的签名笔迹…</div>
            <div v-else-if="auditSignImage" class="flex items-center gap-3">
              <img :src="auditSignImage" alt="审核者签名笔迹" class="h-12 rounded border border-slate-200 bg-slate-100"/>
              <span class="text-xs text-slate-500">将引用当前登录人（员工档案）预维护的签名笔迹完成审核</span>
            </div>
            <div v-else class="text-xs text-amber-600">
              当前登录人在员工档案未维护签名笔迹，本次审核仅完成电子证书签名（无笔迹落款）
            </div>
          </div>
        </div>
      </template>
      <template #footer>
        <el-button v-perm="'medtech:laboratoryWorkstation:audit'" type="primary" @click="handleSubmitAudit">
          <el-icon class="mr-0.5">
            <Check/>
          </el-icon>
          确认审核通过
        </el-button>
        <el-button @click="showAuditDialog = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 软签二次确认：录入结果与审核各落一次签名，由签名人本人输入 PIN -->
    <SignPinDialog ref="pinDialogRef" v-model="pinDialogVisible"/>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from 'vue';
import {Check, Search, View, CircleCheck, EditPen, MoreFilled, ArrowDown} from '@element-plus/icons-vue'
import {ElMessage, ElMessageBox} from 'element-plus';
import {
  auditLaboratory,
  getLaboratoryDetail,
  getLaboratoryRecordListPage,
  inputLabResult,
  receiveSpecimen
} from '@/api/medicaltech';
import {patientGenderText} from '@/lib/patientGender';
import {getEmployeeCurrent} from '@/api/system';
import {abnormalTagType, abnormalText} from '@/lib/lab';
import {getLaboratoryItemDetailList} from '@/api/system';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import LaboratoryDetail from './LaboratoryDetail.vue';
import SignPinDialog from '@/components/his/SignPinDialog.vue';
import {hasPerm} from '@/lib/perm';

const searchTerm = ref('');
const statusFilter = ref('all');
const selectedOrder = ref(null);
const showDetailDialog = ref(false);
const showResultDialog = ref(false);
const showAuditDialog = ref(false);
const auditRemark = ref('');
// 当前登录医师档案预维护的签名笔迹（审核弹框预览用）
const auditSignImage = ref('');
// 当前登录医师姓名：提交审核前先拦「自己审自己」，省掉一次无意义的 PIN 输入（后端还有同一道闸）
const currentEmpName = ref('');
const auditSignLoading = ref(false);
// 软签二次确认：PIN 由签名人本人输入，服务端校验通过才解密私钥
const pinDialogRef = ref(null);
const pinDialogVisible = ref(false);
const loading = ref(false);
const orders = ref([]);
const pagination = ref({
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
  total: 0,
});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const laboratoryResultForm = ref([]);
const laboratoryDiagnosis = ref('');
const laboratorySuggestions = ref('');
const statusMap = {
  1: '已登记',
  2: '已采样',
  3: '已接收',
  4: '检验中',
  5: '已出结果',
  6: '已审核',
  7: '已发布',
};
const statusTagType = (status) => {
  if (status.includes('已审核') || status.includes('已发布'))
    return 'success';
  if (status.includes('检验中'))
    return 'warning';
  if (status.includes('已取消'))
    return 'danger';
  return 'info';
};
/**
 * 「交给系统自动判定」在表单里用 -1 表达，提交前映射回 null（库里 null 才是未判定）。
 * 不能直接绑 null：el-option 的 value 必填且类型不含 null，绑了会报 Invalid prop。
 */
const FLAG_AUTO_JUDGE = -1;
const filtered = computed(() => orders.value.filter((o) => {
  const matchSearch = !searchTerm.value ||
      o.patientName?.includes(searchTerm.value) ||
      o.itemName?.includes(searchTerm.value) ||
      o.doctorName?.includes(searchTerm.value) ||
      o.recordNo?.includes(searchTerm.value);
  const matchStatus = statusFilter.value === 'all' || o.status === statusFilter.value;
  return matchSearch && matchStatus;
}));
const statusCounts = computed(() => ({
  pending: orders.value.filter((o) => o.statusCode === 1 || o.statusCode === 2).length,
  processing: orders.value.filter((o) => o.statusCode === 3 || o.statusCode === 4).length,
  completed: orders.value.filter((o) => o.statusCode === 5 || o.statusCode === 6).length,
  published: orders.value.filter((o) => o.statusCode === 7).length,
}));
const loadData = async () => {
  loading.value = true;
  try {
    const res = await getLaboratoryRecordListPage({
      pageNum: pagination.value.pageNum,
      pageSize: pagination.value.pageSize,
      patientName: searchTerm.value || undefined,
      recordStatus: statusFilter.value !== 'all' ? getStatusKey(statusFilter.value) : undefined,
    });
    const list = (res.data?.records || []).map((item) => ({
      id: item.id,
      recordNo: item.recordNo,
      itemName: item.laboratoryItemName,
      patientName: item.patientName,
      patientNo: item.patientNo,
      gender: item.gender,
      age: item.age,
      doctorName: item.applyDoctorName,
      deptName: item.applyDeptName,
      orderTime: item.createTime?.split('T')[0],
      statusCode: item.recordStatus || 1,
      // 未知码值渲染成「未知(n)」，不回落成某个合法状态
      status: statusMap[item.recordStatus] ?? (item.recordStatus == null ? '未知' : `未知(${item.recordStatus})`),
      price: item.price || 0,
      reportSignId: item.reportSignId,
      reportSignedTime: item.reportSignedTime,
      auditSignId: item.auditSignId,
      auditSignedTime: item.auditSignedTime,
      specimenType: item.specimenType,
      purpose: item.laboratoryPurpose,
      clinicalDiagnosis: item.clinicalDiagnosis,
      results: [],
    }));
    orders.value = list;
    pagination.value.total = res.data?.total || 0;
  } catch (error) {
    console.error('加载检验记录失败:', error);
  } finally {
    loading.value = false;
  }
};
const getStatusKey = (statusName) => {
  for (const [key, value] of Object.entries(statusMap)) {
    if (value === statusName)
      return parseInt(key);
  }
  return null;
};
const handleSearch = () => {
  pagination.value.pageNum = 1;
  loadData();
};
const handleReset = () => {
  searchTerm.value = '';
  statusFilter.value = 'all';
  pagination.value.pageNum = 1;
  loadData();
};
const handleSizeChange = (val) => {
  pagination.value.pageSize = val;
  pagination.value.pageNum = 1;
  loadData();
};
const handleCurrentChange = (val) => {
  pagination.value.pageNum = val;
  loadData();
};
const handleViewDetail = async (row) => {
  selectedOrder.value = row;
  // 详情弹框展示审核医师签名笔迹：列表行不带这个大字段，需取详情补齐
  try {
    const res = await getLaboratoryDetail(row.id);
    if (res.data?.record) {
      selectedOrder.value = {...row, ...res.data.record};
    }
  } catch (e) {
    console.error('加载检验详情失败', e);
  }
  showDetailDialog.value = true;
};
const handleReceiveSpecimen = async (row) => {
  try {
    await ElMessageBox.confirm(`确认接收 ${row.patientName} 的标本？`, '接收标本', {
      confirmButtonText: '确认接收',
      cancelButtonText: '取消',
      type: 'info',
    });
    await receiveSpecimen(row.id, '当前用户');
    ElMessage.success('标本接收成功');
    loadData();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const handleResultEntry = async (row) => {
  selectedOrder.value = row;
  // 加载已有的检验结果
  let itemId = row.laboratoryItemId;
  try {
    const res = await getLaboratoryDetail(row.id);
    itemId = res.data?.record?.laboratoryItemId || itemId;
    if (res.data?.results?.length > 0) {
      laboratoryResultForm.value = res.data.results.map((r) => ({
        id: r.id,
        laboratoryItemId: r.laboratoryItemId,
        laboratoryItemCode: r.laboratoryItemCode,
        laboratoryItemName: r.laboratoryItemName,
        resultValue: r.resultValue || '',
        resultUnit: r.resultUnit || '',
        referenceRange: r.referenceRange || '',
        abnormalFlag: r.abnormalFlag ?? FLAG_AUTO_JUDGE,
        abnormalDesc: r.abnormalDesc || '',
        abnormalFlagText: r.abnormalFlagText,
        judgeNote: r.judgeNote,
      }));
    } else {
      // 根据检验大项目加载明细项目
      await loadLaboratoryItemDetails(row, itemId);
    }
  } catch {
    await loadLaboratoryItemDetails(row, itemId);
  }
  // 初始化诊断和建议
  laboratoryDiagnosis.value = '';
  laboratorySuggestions.value = '';
  showResultDialog.value = true;
};
// 加载检验项目明细
const loadLaboratoryItemDetails = async (row, itemId) => {
  try {
    if (itemId) {
      // 根据检验项目ID加载明细
      const detailRes = await getLaboratoryItemDetailList(itemId);
      const details = detailRes.data || [];
      if (details.length > 0) {
        laboratoryResultForm.value = details.map((d) => ({
          laboratoryItemId: d.laboratoryItemId,
          laboratoryItemCode: d.itemCode,
          laboratoryItemName: d.itemName,
          resultValue: '',
          resultUnit: d.unit || '',
          referenceRange: d.referenceRange || '',
          abnormalFlag: FLAG_AUTO_JUDGE,
          abnormalDesc: '',
        }));
        return;
      }
    }
    // 没有配置明细，使用默认
    laboratoryResultForm.value = [{
      laboratoryItemName: row.itemName,
      resultValue: '',
      resultUnit: '',
      referenceRange: '',
      abnormalFlag: FLAG_AUTO_JUDGE,
    }];
  } catch (e) {
    console.error('加载检验项目明细失败:', e);
    laboratoryResultForm.value = [{
      laboratoryItemName: row.itemName,
      resultValue: '',
      resultUnit: '',
      referenceRange: '',
      abnormalFlag: FLAG_AUTO_JUDGE,
    }];
  }
};
const handleSubmitResult = async () => {
  if (!selectedOrder.value)
    return;
  // 录入结果是过程签（报告尚未定稿）：只凭登录态落报告医师签名，不弹 PIN；
  // 真正对外签发在「审核」，审核才要本人确认。
  try {
    await inputLabResult(selectedOrder.value.id, {
      results: laboratoryResultForm.value.map((r) => ({
        ...r,
        abnormalFlag: r.abnormalFlag === FLAG_AUTO_JUDGE ? null : r.abnormalFlag,
      })),
      diagnosis: laboratoryDiagnosis.value,
      suggestions: laboratorySuggestions.value,
    }, '');
    ElMessage.success('检验结果提交成功');
    showResultDialog.value = false;
    loadData();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{

  }
};
const handleAudit = async (row) => {
  selectedOrder.value = {...row};
  auditRemark.value = '';
  auditSignImage.value = '';
  auditSignLoading.value = true;
  // 审核签名笔迹：打开审核弹框时引用当前登录医师档案预维护的笔迹（后端审核时落库，这里仅预览）
  getEmployeeCurrent().then((res) => {
    if (res.code === 200 && res.data?.signImage) {
      auditSignImage.value = res.data.signImage;
    }
    currentEmpName.value = res.data?.empName || '';
  }).catch(() => {
    auditSignImage.value = '';
  }).finally(() => {
    auditSignLoading.value = false;
  });
  // 加载检验结果
  try {
    const res = await getLaboratoryDetail(row.id);
    if (res.data?.record) {
      Object.assign(selectedOrder.value, res.data.record);
    }
    if (res.data?.results) {
      selectedOrder.value.results = res.data.results;
    }
  } catch (e) {
    console.error('加载详情失败', e);
  }
  showAuditDialog.value = true;
};
const handleSubmitAudit = async () => {
  if (!selectedOrder.value)
    return;
  // 报告医师与审核医师必须两个人：同一账号不能自写自审（后端硬闸，这里先提示省一次 PIN）
  if (selectedOrder.value.reportBy && currentEmpName.value === selectedOrder.value.reportBy) {
    ElMessage.warning('这份检验报告的报告医师就是您本人，不能审核自己书写的报告，请由另一位医师审核');
    return;
  }
  // 审核即落审核医师签名：先取 PIN，取消则不提交
  const pin = await pinDialogRef.value.askPin();
  if (pin == null) {
    ElMessage.info('已取消签名，审核未提交');
    return;
  }
  try {
    await auditLaboratory(selectedOrder.value.id, pin);
    ElMessage.success('审核成功');
    showAuditDialog.value = false;
    loadData();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{

  }
};
const addLabResultItem = () => {
  laboratoryResultForm.value.push({
    laboratoryItemId: undefined,
    laboratoryItemCode: '',
    laboratoryItemName: '',
    resultValue: '',
    resultUnit: '',
    referenceRange: '',
    abnormalFlag: FLAG_AUTO_JUDGE,
  });
};
const removeLabResultItem = (index) => {
  laboratoryResultForm.value.splice(index, 1);
};
onMounted(() => {
  loadData();
});
</script>
