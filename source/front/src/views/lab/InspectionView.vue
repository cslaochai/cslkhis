<template>
  <div v-loading="loading">
    <!-- 统计卡片 -->
    <div class="mb-3 grid grid-cols-2 gap-4 sm:grid-cols-4">
      <div v-for="item in [
        { label: '待处理', value: statusCounts.pending, color: 'text-slate-600', bg: 'bg-slate-50' },
        { label: '检查中', value: statusCounts.processing, color: 'text-amber-600', bg: 'bg-amber-50' },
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
            <el-option v-for="s in ['已登记','已签到','检查中','已出结果','已审核']" :key="s" :label="s" :value="s"/>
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
        <el-table-column label="检查项目" min-width="120" prop="itemName"/>
        <el-table-column label="部位" width="200">
          <template #default="{ row }">
            <span class="text-xs">{{ row.bodyPart }}</span>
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
        <el-table-column fixed="right" label="操作" width="260">
          <template #default="{ row }">
            <el-button :icon="View" link type="primary" @click="handleViewDetail(row)">详情
            </el-button>
            <el-button :icon="VideoPlay"
                v-if="row.statusCode === 1"
                link type="info"
                @click="handleCheckIn(row)">
              签到
            </el-button>
            <el-button :icon="VideoPlay"
                v-if="row.statusCode === 2"
                link type="warning"
                @click="handleStartExam(row)">
              开始检查
            </el-button>
            <!-- sql/138 分岗：放射项目（item_type=1）技师只做「拍片完成」，诊断结论归放射诊断工作站 -->
            <el-dropdown
                v-if="(row.statusCode === 3 && row.itemType === 1)
                      || (row.statusCode === 3 && row.itemType !== 1)
                      || (row.statusCode === 4) && hasPerm('medtech:inspectionWorkstation:audit')"
                trigger="click">
              <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                <el-dropdown-item
                    :icon="CircleCheck"
                    v-if="row.statusCode === 3 && row.itemType === 1"
                    @click="handleFinishShoot(row)"
                    divided
                >拍片完成</el-dropdown-item>
                <el-dropdown-item
                    :icon="EditPen"
                    v-if="row.statusCode === 3 && row.itemType !== 1"
                    @click="handleResultEntry(row)"
                >录入</el-dropdown-item>
                <el-dropdown-item
                    :icon="CircleCheck"
                    v-if="(row.statusCode === 4) && hasPerm('medtech:inspectionWorkstation:audit')"
                    @click="handleAudit(row)"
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
    <InspectionDetail v-model="showDetailDialog" :order="selectedOrder"/>

    <!-- 结果录入对话框 -->
    <el-dialog v-model="showResultDialog" destroy-on-close title="检查结果录入" width="900px">
      <template v-if="selectedOrder">
        <div class="space-y-4">
          <div class="rounded-lg bg-slate-50 p-3 text-sm">
            <span class="text-slate-500">患者：</span>
            <span class="font-medium">{{ selectedOrder.patientName }}</span>
            <span class="mx-2 text-slate-300">|</span>
            <span class="text-slate-500">项目：</span>
            <span class="font-medium">{{ selectedOrder.itemName }}</span>
          </div>

          <div class="grid grid-cols-2 gap-4">
            <!-- 左侧：影像录入（结果录入时顺手传片/模拟导入，写权限由按钮码控制） -->
            <div class="rounded-lg border border-slate-200 p-3">
              <ExamImagePanel :apply-id="selectedOrder.applyId" :biz-type="1"/>
            </div>
            <!-- 右侧：录入表单 -->
            <div class="space-y-3">
              <div>
                <label class="mb-1 block text-sm font-medium text-slate-700">检查所见 <span
                    class="text-red-500">*</span></label>
                <el-input v-model="inspectionResultForm.resultDescription" :autosize="{ minRows: 4, maxRows: 8 }"
                          placeholder="请根据影像描述检查所见，如：胸廓对称，气管居中，双肺纹理清晰..."
                          type="textarea"/>
              </div>
              <div>
                <label class="mb-1 block text-sm font-medium text-slate-700">影像诊断/印象 <span
                    class="text-red-500">*</span></label>
                <el-input v-model="inspectionResultForm.resultConclusion" :autosize="{ minRows: 2, maxRows: 4 }"
                          placeholder="请根据检查所见给出诊断意见"
                          type="textarea"/>
              </div>
              <div>
                <label class="mb-1 block text-sm font-medium text-slate-700">建议</label>
                <el-input v-model="inspectionResultForm.suggestions" :autosize="{ minRows: 2, maxRows: 3 }"
                          placeholder="请填写建议，如：建议结合临床，必要时进一步检查"
                          type="textarea"/>
              </div>
            </div>
          </div>
        </div>
      </template>
      <template #footer>
        <el-button type="primary" @click="handleSubmitResult">提交结果</el-button>
        <el-button @click="showResultDialog = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 审核对话框 -->
    <el-dialog v-model="showAuditDialog" destroy-on-close title="审核检查报告" width="800px">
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
              <div><span class="text-slate-500">申请科室：</span><span
                  class="font-medium">{{ selectedOrder.deptName }}</span></div>
              <div><span class="text-slate-500">检查项目：</span><span class="font-medium">{{
                  selectedOrder.itemName
                }}</span></div>
              <div><span class="text-slate-500">申请医生：</span><span class="font-medium">{{
                  selectedOrder.doctorName
                }}</span></div>
              <div><span class="text-slate-500">检查部位：</span><span
                  class="font-medium">{{ selectedOrder.bodyPart }}</span></div>
              <div><span class="text-slate-500">报告医师：</span><span
                  class="font-medium">{{ selectedOrder.reportBy || selectedOrder.executeBy || '—' }}</span></div>
            </div>
          </div>

          <!-- 检查所见 -->
          <div v-if="selectedOrder.resultDescription" class="rounded-lg border border-slate-200 p-4">
            <h4 class="mb-2 text-sm font-bold text-slate-700">检查所见</h4>
            <p class="text-sm text-slate-700 whitespace-pre-wrap">{{ selectedOrder.resultDescription }}</p>
          </div>

          <!-- 影像诊断 -->
          <div v-if="selectedOrder.resultConclusion" class="rounded-lg border border-slate-200 p-4">
            <h4 class="mb-2 text-sm font-bold text-slate-700">影像诊断/印象</h4>
            <p class="text-sm text-slate-700 whitespace-pre-wrap">{{ selectedOrder.resultConclusion }}</p>
          </div>

          <!-- 建议 -->
          <div v-if="selectedOrder.suggestions" class="rounded-lg border border-slate-200 p-4">
            <h4 class="mb-2 text-sm font-bold text-slate-700">建议</h4>
            <p class="text-sm text-slate-700 whitespace-pre-wrap">{{ selectedOrder.suggestions }}</p>
          </div>

          <!-- 影像展示（审核岗只读看图，不能改历史影像） -->
          <ExamImagePanel :apply-id="selectedOrder.applyId" :biz-type="1" readonly/>

          <!-- 审核意见 -->
          <div class="rounded-lg border border-slate-200 p-4">
            <h4 class="mb-2 text-sm font-bold text-slate-700">审核意见</h4>
            <el-input v-model="auditRemark" :rows="3" placeholder="请输入审核意见（可选）..." type="textarea"/>
          </div>

          <!-- 审核医师签名：引用员工档案预维护的签名笔迹（后端审核时自动落库） -->
          <div class="rounded-lg border border-slate-200 p-4">
            <h4 class="mb-2 text-sm font-bold text-slate-700">审核医师签名</h4>
            <div v-if="auditSignLoading" class="text-xs text-slate-400">正在加载当前登录医师的签名笔迹…</div>
            <div v-else-if="auditSignImage" class="flex items-center gap-3">
              <img :src="auditSignImage" alt="审核医师签名笔迹" class="h-12 rounded border border-slate-200 bg-slate-100"/>
              <span class="text-xs text-slate-500">将引用当前登录医师（员工档案）预维护的签名笔迹完成审核</span>
            </div>
            <div v-else class="text-xs text-amber-600">
              当前登录医师在员工档案未维护签名笔迹，本次审核仅完成电子证书签名（无笔迹落款）
            </div>
          </div>
        </div>
      </template>
      <template #footer>
        <el-button v-perm="'medtech:inspectionWorkstation:audit'" type="primary" @click="handleSubmitAudit">
          <el-icon class="mr-0.5">
            <Check/>
          </el-icon>
          确认审核通过
        </el-button>
        <el-button @click="showAuditDialog = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 软签二次确认：出结果与审核各落一次签名，由签名人本人输入 PIN -->
    <SignPinDialog ref="pinDialogRef" v-model="pinDialogVisible"/>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from 'vue';
import {Check, Search, View, CircleCheck, EditPen, VideoPlay, MoreFilled, ArrowDown} from '@element-plus/icons-vue'
import {ElMessage, ElMessageBox} from 'element-plus';
import {
  auditInspection,
  checkIn,
  executeInspection,
  finishShoot,
  getInspectionDetail,
  getInspectionRecordListPage,
  startInspection
} from '@/api/medicaltech';
import {patientGenderText} from '@/lib/patientGender';
import {getEmployeeCurrent} from '@/api/system';
import ExamImagePanel from '@/components/his/ExamImagePanel.vue';
import SignPinDialog from '@/components/his/SignPinDialog.vue';
import InspectionDetail from './InspectionDetail.vue';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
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
const inspectionResultForm = ref({
  resultDescription: '',
  resultConclusion: '',
  suggestions: '',
});
const statusMap = {
  1: '已登记',
  2: '已签到',
  3: '检查中',
  4: '已出结果',
  5: '已审核',
  6: '已发布',
};
const statusTagType = (status) => {
  if (status.includes('已审核') || status.includes('已发布'))
    return 'success';
  if (status.includes('检查中'))
    return 'warning';
  if (status.includes('已取消'))
    return 'danger';
  return 'info';
};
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
  processing: orders.value.filter((o) => o.statusCode === 3).length,
  completed: orders.value.filter((o) => o.statusCode === 4 || o.statusCode === 5).length,
  published: orders.value.filter((o) => o.statusCode === 6).length,
}));
const loadData = async () => {
  loading.value = true;
  try {
    const res = await getInspectionRecordListPage({
      pageNum: pagination.value.pageNum,
      pageSize: pagination.value.pageSize,
      patientName: searchTerm.value || undefined,
      recordStatus: statusFilter.value !== 'all' ? getStatusKey(statusFilter.value) : undefined,
    });
    const list = (res.data?.records || []).map((item) => ({
      id: item.id,
      recordNo: item.recordNo,
      itemName: item.inspectionItemName,
      patientName: item.patientName,
      patientNo: item.patientNo,
      gender: item.gender,
      age: item.age,
      doctorName: item.applyDoctorName,
      deptName: item.applyDeptName,
      orderTime: item.createTime?.split('T')[0],
      statusCode: item.recordStatus || 1,
      // 未知码值渲染成「未知(n)」，不回落成某个合法状态 —— 回落会把陌生状态伪装成正常
      status: statusMap[item.recordStatus] ?? (item.recordStatus == null ? '未知' : `未知(${item.recordStatus})`),
      price: item.price || 0,
      reportSignId: item.reportSignId,
      reportSignedTime: item.reportSignedTime,
      auditSignId: item.auditSignId,
      auditSignedTime: item.auditSignedTime,
      bodyPart: item.bodyPart,
      purpose: item.inspectionPurpose,
      clinicalDiagnosis: item.clinicalDiagnosis,
      resultDescription: item.resultDescription,
      resultConclusion: item.resultConclusion,
      suggestions: item.suggestions,
      resultImage: item.resultImage,
      applyId: item.applyId,
      applyNo: item.applyNo,
      itemType: item.itemType ?? null,
    }));
    orders.value = list;
    pagination.value.total = res.data?.total || 0;
  } catch (error) {
    console.error('加载检查记录失败:', error);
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
    const res = await getInspectionDetail(row.id);
    if (res.data?.record) {
      selectedOrder.value = {...row, ...res.data.record};
    }
  } catch (e) {
    console.error('加载检查详情失败', e);
  }
  showDetailDialog.value = true;
};
const handleCheckIn = async (row) => {
  try {
    await ElMessageBox.confirm(`确认患者 ${row.patientName} 已到达？`, '签到确认', {
      confirmButtonText: '确认签到',
      cancelButtonText: '取消',
      type: 'info',
    });
    await checkIn(row.id);
    ElMessage.success('签到成功');
    loadData();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const handleStartExam = async (row) => {
  try {
    await ElMessageBox.confirm(`确认开始为 ${row.patientName} 进行检查？`, '开始检查', {
      confirmButtonText: '确认开始',
      cancelButtonText: '取消',
      type: 'warning',
    });
    await startInspection(row.id);
    ElMessage.success('已开始检查');
    loadData();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
/**
 * 拍片完成（sql/138，放射项目专用）。
 *
 * 放射类的报告由放射诊断医师在「放射诊断工作站」书写，技师在这里只把记录推进到
 * 「已出结果」，不建报告也不签名 —— 后端 executeInspection 对放射项目是硬拒绝的，
 * 所以这里必须走另一个按钮，不然技师点「录入」只会撞一句报错。
 */
const handleFinishShoot = async (row) => {
  try {
    await ElMessageBox.confirm(`确认 ${row.patientName} 的「${row.itemName}」已拍片完成？完成后转到放射诊断工作站待书写报告。`, '拍片完成', {
      confirmButtonText: '确认完成',
      cancelButtonText: '取消',
      type: 'info'
    });
  } catch (e) {
    return;
  }
  try {
    await finishShoot(row.id);
    ElMessage.success('拍片完成，已转到放射诊断工作站');
    loadData();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const handleResultEntry = async (row) => {
  selectedOrder.value = row;
  inspectionResultForm.value = {
    resultDescription: row.resultDescription || '',
    resultConclusion: row.resultConclusion || '',
    suggestions: row.suggestions || '',
  };
  showResultDialog.value = true;
};
const handleSubmitResult = async () => {
  if (!selectedOrder.value)
    return;
  // 出结果是过程签（报告尚未定稿）：凭登录态落报告医师签名，不弹 PIN；审核才要本人确认。
  try {
    await executeInspection(selectedOrder.value.id, {
      resultDescription: inspectionResultForm.value.resultDescription,
      resultConclusion: inspectionResultForm.value.resultConclusion,
      suggestions: inspectionResultForm.value.suggestions,
    }, '');
    ElMessage.success('检查结果提交成功');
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
  try {
    const res = await getInspectionDetail(row.id);
    if (res.data?.record) {
      Object.assign(selectedOrder.value, res.data.record);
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
    ElMessage.warning('这份报告的报告医师就是您本人，不能审核自己书写的报告，请由另一位医师审核');
    return;
  }
  // 审核即落审核医师签名：先取 PIN，取消则不提交
  const pin = await pinDialogRef.value.askPin();
  if (pin == null) {
    ElMessage.info('已取消签名，审核未提交');
    return;
  }
  try {
    await auditInspection(selectedOrder.value.id, pin);
    ElMessage.success('审核成功');
    showAuditDialog.value = false;
    loadData();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{

  }
};
onMounted(() => {
  loadData();
});
</script>
