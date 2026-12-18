<template>
  <div>
    <el-alert
        :closable="false"
        class="mb-3"
        show-icon
        title="市场调节价（体检套餐、特需服务等）由医院自主定价，但须「成本可查、价格备案、对外公示」：登记后先由财务科负责人复核成本测算与备案价，复核通过才能公示；公示期不少于 7 个工作日，公示期满才能对外执行，锁价 12 个月。"
        type="info"
    />

    <div class="flex flex-wrap items-center gap-3">
      <el-select v-model="subjectTypeFilter" class="!w-32" clearable placeholder="标的类型">
        <el-option :value="1" label="诊疗项目"/>
        <el-option :value="2" label="体检套餐"/>
      </el-select>
      <el-select v-model="statusFilter" class="!w-32" clearable placeholder="状态">
        <el-option v-for="s in STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value"/>
      </el-select>
      <el-input
          v-model="keyword"
          :prefix-icon="Search"
          class="!w-64"
          clearable
          placeholder="备案件号 / 标的编码 / 标的名称"
          @keyup.enter="handleSearch"
      />
      <el-button :icon="Search" type="primary" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      <el-button v-perm="'finance:price:edit'" :icon="Plus" class="ml-auto" type="primary" @click="openFiling()">
        备案登记
      </el-button>
    </div>

    <el-table v-loading="loading" :data="rows" class="mt-3" style="width: 100%" data-fill-table :height="tableMaxHeight">
      <el-table-column class-name="font-mono text-xs" label="备案件号" prop="filingNo" width="150"/>
      <el-table-column label="标的" min-width="220">
        <template #default="{ row }">
          <span class="font-mono text-xs text-slate-500">{{ row.subjectCode }}</span>
          <span class="ml-1">{{ row.subjectName }}</span>
          <el-tag class="ml-2" effect="plain" size="small">{{ row.subjectTypeDesc }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column align="right" label="备案价" width="110">
        <template #default="{ row }">
          <span class="font-semibold text-[#1269B5]">¥{{ formatMoney(row.price) }}</span>
        </template>
      </el-table-column>
      <el-table-column align="right" label="成本 / 毛利率" width="140">
        <template #default="{ row }">
          <div class="text-xs leading-5">
            <div>¥{{ formatMoney(row.costAmount) }}</div>
            <div class="text-slate-500">{{ row.marginRate || '—' }}</div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="备案机关" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">
          <div class="text-xs leading-5">
            <div>{{ row.filingAuthority }}</div>
            <div class="text-slate-500">{{ row.extFilingNo || '—' }} · {{ row.filingDate || '' }}</div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="公示" min-width="180">
        <template #default="{ row }">
          <div class="text-xs leading-5">
            <div>{{ row.publishChannel || '未公示' }}</div>
            <div class="text-slate-500">
              {{ row.publishStart || '—' }} ~ {{ row.publishEnd || '—' }}
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="财务复核" min-width="130">
        <template #default="{ row }">
          <el-tooltip :disabled="!row.reviewOpinion" :content="row.reviewOpinion" placement="top">
            <el-tag :class="reviewClass(row.reviewStatus)" class="border" effect="plain" size="small">
              {{ row.reviewStatusDesc }}
            </el-tag>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="94">
        <template #default="{ row }">
          <el-tag :class="statusClass(row.status)" class="border" effect="plain" size="small">
            {{ row.statusDesc }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="锁价至" prop="lockUntil" width="110"/>
      <el-table-column fixed="right" label="操作" width="210">
        <template #default="{ row }">
          <el-button :icon="Stamp" v-if="row.status === 1 && row.reviewStatus !== 1" v-perm="'finance:price:edit'" link
                     type="warning"
                     @click="handleSubmitReview(row)">{{ row.reviewStatus === 2 ? '重新复核' : '提交复核' }}
          </el-button>
          <el-button :icon="Promotion" v-if="row.status === 1 && row.reviewStatus === 1" v-perm="'finance:price:edit'"
                     link type="primary"
                     @click="openPublish(row)">公示
          </el-button>
          <el-button :icon="CircleCheck" v-if="row.status === 2" v-perm="'finance:price:edit'" link type="primary"
                     @click="handleEffect(row)">生效
          </el-button>
          <el-button :icon="CircleClose" v-if="row.status !== 4" v-perm="'finance:price:edit'" link type="danger"
                     @click="handleExpire(row)">作废
          </el-button>
          <el-dropdown trigger="click">
            <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
              更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
            </el-button>
            <template #dropdown>
              <el-dropdown-menu>
              <el-dropdown-item
                  :icon="View"
                  @click="openDetail(row)"
                  divided
              >详情</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
      </el-table-column>
    </el-table>
    <div v-if="!loading && rows.length === 0" class="py-12 text-center text-sm text-slate-400">
      暂无备案件
    </div>
    <div class="mt-4 flex justify-end">
      <el-pagination
          v-model:current-page="pagination.pageNum"
          v-model:page-size="pagination.pageSize"
          :page-sizes="PAGE_SIZES"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="loadList"
      />
    </div>

    <!-- 备案登记 -->
    <el-dialog v-model="filingVisible" :close-on-click-modal="false" title="市场调节价备案登记" width="640px">
      <el-form :model="filingForm" label-width="110px">
        <el-form-item label="标的类型">
          <el-radio-group v-model="filingForm.subjectType" @change="handleSubjectTypeChange">
            <el-radio :value="2">体检套餐</el-radio>
            <el-radio :value="1">诊疗项目</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="标的">
          <el-select
              v-model="filingForm.subjectId"
              :loading="subjectLoading"
              :remote-method="searchSubject"
              class="w-full"
              filterable
              placeholder="输入编码或名称搜索"
              remote
              @change="handleSubjectChange"
          >
            <el-option
                v-for="s in subjectOptions"
                :key="s.id"
                :label="`${s.code} ${s.name}`"
                :value="s.id"
            >
              <div class="flex items-center justify-between">
                <span>{{ s.code }} {{ s.name }}</span>
                <span class="ml-3 text-xs text-slate-500">¥{{ formatMoney(s.price) }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="价格属性">
          <el-radio-group v-model="filingForm.priceType">
            <el-radio :value="2">市场调节价</el-radio>
            <el-radio :value="3">试行价</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备案价格">
          <el-input-number v-model="filingForm.price" :min="0" :precision="2" :step="10" class="!w-48"/>
        </el-form-item>
        <el-form-item label="成本测算">
          <el-input-number v-model="filingForm.costAmount" :min="0" :precision="2" :step="10" class="!w-48"/>
          <span class="ml-2 text-xs text-slate-400">公示材料需能说明成本构成</span>
        </el-form-item>
        <el-form-item label="备案机关" required>
          <el-input v-model="filingForm.filingAuthority" maxlength="100" placeholder="如 长沙市医疗保障局"/>
        </el-form-item>
        <el-form-item label="备案编号">
          <el-input v-model="filingForm.extFilingNo" maxlength="64" placeholder="备案机关给出的编号"/>
        </el-form-item>
        <el-form-item label="备案日期" required>
          <el-date-picker v-model="filingForm.filingDate" type="date" value-format="YYYY-MM-DD"/>
        </el-form-item>
        <el-form-item label="公示渠道">
          <el-input v-model="filingForm.publishChannel" maxlength="100"
                    placeholder="如 医院官网 / 门诊大厅公示栏"/>
        </el-form-item>
        <el-form-item label="附件地址">
          <el-input v-model="filingForm.attachmentUrl" maxlength="500" placeholder="公示快照 / 备案回执的存档地址"/>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="filingForm.remark" maxlength="500" show-word-limit type="textarea"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="filingVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSaveFiling">登记备案</el-button>
      </template>
    </el-dialog>

    <!-- 公示 -->
    <el-dialog v-model="publishVisible" :close-on-click-modal="false" title="价格公示" width="560px">
      <el-form :model="publishForm" label-width="96px">
        <el-form-item label="备案件">
          <span class="text-sm text-slate-600">{{ current?.filingNo }} · {{ current?.subjectName }}</span>
        </el-form-item>
        <el-form-item label="公示渠道" required>
          <el-input v-model="publishForm.publishChannel" maxlength="100" placeholder="如 医院官网 / 门诊大厅公示栏"/>
        </el-form-item>
        <el-form-item label="公示期" required>
          <el-date-picker
              v-model="publishRange"
              end-placeholder="结束日"
              range-separator="至"
              start-placeholder="开始日"
              type="daterange"
              value-format="YYYY-MM-DD"
          />
        </el-form-item>
        <el-form-item label="公示快照">
          <el-input v-model="publishForm.attachmentUrl" maxlength="500" placeholder="公示页面 PDF / 截图存档地址"/>
        </el-form-item>
      </el-form>
      <div class="text-xs text-slate-400">公示期须不少于 7 个工作日（周六、周日不计），不足会被服务端拒绝。</div>
      <template #footer>
        <el-button @click="publishVisible = false">取消</el-button>
        <el-button type="primary" @click="handlePublish">开始公示</el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="备案件详情" width="620px">
      <el-descriptions v-if="current" :column="2" border size="small">
        <el-descriptions-item label="备案件号">{{ current.filingNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ current.statusDesc }}</el-descriptions-item>
        <el-descriptions-item label="标的">{{ current.subjectCode }} {{ current.subjectName }}</el-descriptions-item>
        <el-descriptions-item label="标的类型">{{ current.subjectTypeDesc }}</el-descriptions-item>
        <el-descriptions-item label="价格属性">{{ current.priceTypeDesc }}</el-descriptions-item>
        <el-descriptions-item label="备案价">¥{{ formatMoney(current.price) }}</el-descriptions-item>
        <el-descriptions-item label="成本测算">¥{{ formatMoney(current.costAmount) }}</el-descriptions-item>
        <el-descriptions-item label="毛利率">{{ current.marginRate || '—' }}</el-descriptions-item>
        <el-descriptions-item label="备案机关">{{ current.filingAuthority }}</el-descriptions-item>
        <el-descriptions-item label="备案编号">{{ current.extFilingNo || '—' }}</el-descriptions-item>
        <el-descriptions-item label="备案日期">{{ current.filingDate }}</el-descriptions-item>
        <el-descriptions-item label="锁价至">{{ current.lockUntil || '—' }}</el-descriptions-item>
        <el-descriptions-item label="财务复核">{{ current.reviewStatusDesc }}</el-descriptions-item>
        <el-descriptions-item label="复核人">
          {{ current.reviewBy || '—' }}{{ current.reviewTime ? ` · ${current.reviewTime}` : '' }}
        </el-descriptions-item>
        <el-descriptions-item :span="2" label="复核意见">{{ current.reviewOpinion || '—' }}</el-descriptions-item>
        <el-descriptions-item label="公示渠道">{{ current.publishChannel || '—' }}</el-descriptions-item>
        <el-descriptions-item label="公示期">
          {{ current.publishStart || '—' }} ~ {{ current.publishEnd || '—' }}
        </el-descriptions-item>
        <el-descriptions-item :span="2" label="附件">
          {{ current.attachmentUrl || '—' }}
        </el-descriptions-item>
        <el-descriptions-item :span="2" label="备注">{{ current.remark || '—' }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import {onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Plus, Refresh, Search, View, CircleClose, CircleCheck, Promotion, MoreFilled, ArrowDown, Stamp} from '@element-plus/icons-vue'
import {
  effectPriceFiling,
  expirePriceFiling,
  getPriceFilingList,
  getPriceList,
  publishPriceFiling,
  savePriceFiling,
  submitPriceFilingReview,
} from '@/api/price';
import {checkupPackageListPage} from '@/api/checkup';
import {formatMoney} from '@/lib/utils';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const STATUS_OPTIONS = [
  {value: 0, label: '草稿'},
  {value: 1, label: '已备案'},
  {value: 2, label: '公示中'},
  {value: 3, label: '已生效'},
  {value: 4, label: '已失效'},
];

const loading = ref(true);
const rows = ref([]);
const keyword = ref('');
const statusFilter = ref(null);
const subjectTypeFilter = ref(null);
const pagination = reactive({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});

const filingVisible = ref(false);
const filingForm = reactive({
  subjectType: 2,
  subjectId: null,
  subjectCode: '',
  subjectName: '',
  priceType: 2,
  price: null,
  costAmount: null,
  filingAuthority: '',
  extFilingNo: '',
  filingDate: '',
  publishChannel: '',
  attachmentUrl: '',
  remark: '',
});
const subjectOptions = ref([]);
const subjectLoading = ref(false);

const publishVisible = ref(false);
const publishForm = reactive({id: null, publishChannel: '', attachmentUrl: ''});
const publishRange = ref([]);

const detailVisible = ref(false);
const current = ref(null);

function statusClass(status) {
  switch (status) {
    case 3:
      return 'bg-emerald-100 text-emerald-700';
    case 2:
      return 'bg-sky-100 text-sky-700';
    case 1:
      return 'bg-amber-100 text-amber-700';
    case 4:
      return 'bg-rose-100 text-rose-700';
    default:
      return 'bg-slate-200 text-slate-500';
  }
}

function reviewClass(reviewStatus) {
  switch (reviewStatus) {
    case 1:
      return 'bg-emerald-100 text-emerald-700';
    case 2:
      return 'bg-rose-100 text-rose-700';
    default:
      return 'bg-amber-100 text-amber-700';
  }
}

async function handleSubmitReview(row) {
  try {
    await ElMessageBox.confirm(
        `将备案件 ${row.filingNo}（${row.subjectName}，备案价 ¥${formatMoney(row.price)}）提交财务科负责人复核？复核通过后才能公示。`,
        row.reviewStatus === 2 ? '重新提交复核' : '提交财务复核',
        {confirmButtonText: '提交复核', cancelButtonText: '取消'},
    );
  } catch {
    return;
  }
  try {
    await submitPriceFilingReview(row.id);
    ElMessage.success('已提交，等待财务科负责人复核');
    await loadList();
  } catch (e) {
  }
}

async function loadList() {
  loading.value = true;
  try {
    const res = await getPriceFilingList({
      keyword: keyword.value || undefined,
      status: statusFilter.value === null ? undefined : statusFilter.value,
      subjectType: subjectTypeFilter.value === null ? undefined : subjectTypeFilter.value,
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
    });
    const data = res.data || {};
    rows.value = data.records || [];
    pagination.total = Number(data.total || 0);
  } catch (e) /* 错误已由全局拦截器统一提示 */ {
    rows.value = [];
    pagination.total = 0;
  } finally {
    loading.value = false;
  }
}

/** 标的搜索：体检套餐走体检模块，诊疗项目走价表 */
async function searchSubject(kw) {
  subjectLoading.value = true;
  try {
    if (filingForm.subjectType === 2) {
      const res = await checkupPackageListPage({
        keyword: kw || undefined,
        pageNum: 1,
        pageSize: 50,
      });
      subjectOptions.value = ((res.data || {}).records || []).map(p => ({
        id: p.id,
        code: p.packageCode,
        name: p.packageName,
        price: p.price,
      }));
    } else {
      const res = await getPriceList({
        itemType: 'TREATMENT',
        keyword: kw || undefined,
        status: 1,
        pageNum: 1,
        pageSize: 50,
      });
      subjectOptions.value = ((res.data || {}).records || []).map(p => ({
        id: p.itemId,
        code: p.itemCode,
        name: p.itemName,
        price: p.price,
      }));
    }
  } catch (e) {
    subjectOptions.value = [];
  } finally {
    subjectLoading.value = false;
  }
}

function openFiling() {
  Object.assign(filingForm, {
    subjectType: 2,
    subjectId: null,
    subjectCode: '',
    subjectName: '',
    priceType: 2,
    price: null,
    costAmount: null,
    filingAuthority: '',
    extFilingNo: '',
    filingDate: '',
    publishChannel: '医院官网 / 门诊大厅公示栏',
    attachmentUrl: '',
    remark: '',
  });
  filingVisible.value = true;
  searchSubject('');
}

function handleSubjectTypeChange() {
  filingForm.subjectId = null;
  filingForm.subjectCode = '';
  filingForm.subjectName = '';
  filingForm.price = null;
  searchSubject('');
}

function handleSubjectChange(id) {
  const s = subjectOptions.value.find(x => x.id === id);
  if (!s) return;
  filingForm.subjectCode = s.code;
  filingForm.subjectName = s.name;
  filingForm.price = Number(s.price || 0);
  filingForm.costAmount = Number((Number(s.price || 0) * 0.82).toFixed(2));
}

async function handleSaveFiling() {
  if (!filingForm.subjectId) {
    ElMessage.warning('请先选择标的');
    return;
  }
  if (!filingForm.filingAuthority) {
    ElMessage.warning('请填写备案机关');
    return;
  }
  if (!filingForm.filingDate) {
    ElMessage.warning('请填写备案日期');
    return;
  }
  try {
    await savePriceFiling({...filingForm});
    ElMessage.success('备案登记完成，请提交财务复核后再公示');
    filingVisible.value = false;
    await loadList();
  } catch (e) /* 错误已由全局拦截器统一提示 */ {
  }
}

function openPublish(row) {
  current.value = row;
  publishForm.id = row.id;
  publishForm.publishChannel = row.publishChannel || '医院官网 / 门诊大厅公示栏';
  publishForm.attachmentUrl = row.attachmentUrl || '';
  publishRange.value = [];
  publishVisible.value = true;
}

async function handlePublish() {
  if (!publishForm.publishChannel) {
    ElMessage.warning('请填写公示渠道');
    return;
  }
  if (!publishRange.value || publishRange.value.length !== 2) {
    ElMessage.warning('请选择公示期');
    return;
  }
  try {
    await publishPriceFiling({
      id: publishForm.id,
      publishChannel: publishForm.publishChannel,
      publishStart: publishRange.value[0],
      publishEnd: publishRange.value[1],
      attachmentUrl: publishForm.attachmentUrl || undefined,
    });
    ElMessage.success('已进入公示');
    publishVisible.value = false;
    await loadList();
  } catch (e) {
  }
}

async function handleEffect(row) {
  try {
    await ElMessageBox.confirm(
        `置备案件 ${row.filingNo} 为「已生效」？公示期须已满，未到期服务端会拒绝。`,
        '公示期满生效',
        {confirmButtonText: '确定生效', cancelButtonText: '取消'},
    );
  } catch {
    return;
  }
  try {
    await effectPriceFiling(row.id);
    ElMessage.success('已生效');
    await loadList();
  } catch (e) {
  }
}

async function handleExpire(row) {
  let reason = '';
  try {
    const res = await ElMessageBox.prompt(`作废备案件 ${row.filingNo}，请填写作废原因：`, '作废备案件', {
      confirmButtonText: '确定作废',
      cancelButtonText: '取消',
      inputPlaceholder: '如 套餐改价 / 套餐下线',
      type: 'warning',
    });
    reason = res.value || '';
  } catch {
    return;
  }
  try {
    await expirePriceFiling(row.id, reason);
    ElMessage.success('已作废');
    await loadList();
  } catch (e) {
  }
}

function openDetail(row) {
  current.value = row;
  detailVisible.value = true;
}

function handleSearch() {
  pagination.pageNum = 1;
  loadList();
}

function handleReset() {
  keyword.value = '';
  statusFilter.value = null;
  subjectTypeFilter.value = null;
  handleSearch();
}

function handleSizeChange(size) {
  pagination.pageSize = size;
  pagination.pageNum = 1;
  loadList();
}

onMounted(loadList);
</script>