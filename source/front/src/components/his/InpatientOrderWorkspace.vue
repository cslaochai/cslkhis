<template>
  <div ref="rootRef" :style="workspaceH ? { height: `${workspaceH}px` } : undefined" class="flex items-stretch gap-4">
    <aside
        class="flex w-64 shrink-0 flex-col overflow-hidden rounded-lg border border-slate-200 bg-white shadow-sm"
        data-testid="p1-admission-list"
    >
      <div class="flex items-center justify-between border-b border-slate-100 px-3 py-2">
        <span class="text-sm font-medium text-slate-700">{{ admissionListTitle }}</span>
        <span class="text-xs text-slate-400" data-testid="p1-admission-total">{{ admissionTotal }} 人</span>
      </div>

      <!-- 科主任默认「我主管」，要全科再切一下：科主任自己管床少，一进站铺满全科 20+ 患者反而找不到自己的人 -->
      <div v-if="showScopeSwitch" class="border-b border-slate-100 px-2 py-1.5">
        <el-radio-group v-model="admissionScope" size="small" @change="searchAdmissions">
          <el-radio-button value="MINE">我/本组</el-radio-button>
          <el-radio-button value="DEPT">本科室</el-radio-button>
        </el-radio-group>
      </div>

      <div class="space-y-2 border-b border-slate-100 p-2">
        <el-input
            v-model="admissionKeyword"
            :prefix-icon="Search"
            clearable
            data-testid="p1-admission-search"
            placeholder="姓名 / 住院号"
            size="small"
            @clear="searchAdmissions"
            @keyup.enter="searchAdmissions"
        />
      </div>

      <div v-loading="admissionLoading" class="min-h-0 flex-1 overflow-y-auto p-1">
        <button
            v-for="a in admissions"
            :key="a.admissionId"
            :class="String(a.admissionId) === admissionId ? 'bg-[#1269B5]/10 ring-1 ring-[#1269B5]/40' : 'hover:bg-slate-50'"
            class="mb-0.5 w-full rounded-md px-2 py-1.5 text-left transition-colors"
            data-testid="p1-admission-item"
            type="button"
            @click="selectAdmission(a)"
        >
          <div class="flex items-center gap-1.5">
            <span class="shrink-0 rounded bg-slate-100 px-1 text-[11px] font-medium text-slate-600">
              {{ a.bedNo || '未分床' }}
            </span>
            <span
                :class="String(a.admissionId) === admissionId ? 'text-[#1269B5]' : 'text-slate-800'"
                class="truncate text-sm font-medium"
            >{{ a.patientName || '' }}</span>
          </div>
          <div class="mt-0.5 truncate text-xs text-slate-400">
            {{ a.diagnosis || a.mainDiagnosisName || '未录诊断' }} · {{ fmtDate(a.admitTime) }} 入院
          </div>
          <!-- 主管医师必须逐行露出：科主任按科室子树看全科患者，不写清"这是谁的患者"就得逐个点开确认 -->
          <div class="mt-0.5 truncate text-[11px]" data-testid="p1-admission-doctor">
            <span class="text-slate-400">主管</span>
            <span class="ml-1 font-medium text-slate-600">{{ a.doctorName || '未指定' }}</span>
            <span v-if="isMine(a)" class="ml-1.5 rounded bg-[#1269B5]/10 px-1 text-[#1269B5]">我主管</span>
          </div>
        </button>

        <div v-if="!admissionLoading && !admissions.length" class="px-2 py-8 text-center text-xs text-slate-400">
          <!-- 空态要说清是「哪个空」：未绑定科室 / 有关键字没命中 / 本科室确实没人 -->
          <p data-testid="p1-admission-empty">{{
              !myDeptId
                  ? '当前账号未绑定科室，请在系统管理中维护所属科室'
                  : (admissionKeyword.trim() ? '没有符合条件的在院患者' : admissionEmptyText)
            }}</p>
        </div>
      </div>

      <div
          v-if="admissionTotal > admissions.length"
          class="border-t border-slate-100 px-3 py-1.5 text-[11px] leading-4 text-amber-600"
      >共 {{ admissionTotal }} 人，仅显示前 {{ admissions.length }} 人，请用姓名缩小范围
      </div>
    </aside>

    <!-- ===== 右栏：医嘱工作区 ===== -->
    <div class="flex min-w-0 flex-1 flex-col gap-4">
      <div class="shrink-0">
        <h1 class="text-xl font-semibold text-slate-900">{{ isNurse ? '住院护士工作站' : '住院医生站' }}</h1>
      </div>

      <!-- ===== 患者上下文横幅（常驻页头） =====
           真实 HIS 的住院工作站是「以患者为中心」的：床号、住院号、过敏史、主治、住院天数
           必须一直挂在页头 —— 医生开医嘱时最贵的动作是"回头再查一遍这是谁"。
           原先这里放的是四张全院统计卡（待校对/待执行/医嘱总数/执行记录），数字既不可点也不指向
           任何动作，在单患者工作区里纯属噪声；计数已并到下方页签的角标上，一眼看到且不占高度。 -->
      <div
          class="shrink-0 rounded-lg border border-slate-200 bg-white px-5 py-4 shadow-sm"
          data-testid="p1-current-patient"
      >
        <div class="flex flex-wrap items-start justify-between gap-4">
          <div class="min-w-0">
            <div class="flex flex-wrap items-baseline gap-x-3 gap-y-1">
              <span class="text-2xl font-semibold leading-8 text-slate-900">
                {{ currentAdmission?.bedNo || '未分床' }} · {{ currentAdmission?.patientName || '未选择患者' }}
              </span>
              <span class="text-base text-slate-600">
                {{ patientGenderText(currentAdmission?.gender) }}
                <span class="mx-1 text-slate-300">|</span>
                {{ patientAgeText(currentAdmission?.age) }}
                <span class="mx-1 text-slate-300">|</span>
                住院号 {{ currentAdmission?.admissionNo || '' }}
                <span class="mx-1 text-slate-300">|</span>
                {{ isNurse ? '病区' : '科室' }} {{ currentAdmission?.wardName || currentAdmission?.deptName || '' }}
              </span>
            </div>

            <div class="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-slate-600">
              <span>主管医师 <b class="font-medium text-slate-800">{{ currentAdmission?.doctorName || '' }}</b></span>
              <span class="text-slate-300">·</span>
              <span>
                入院 {{ fmtDate(currentAdmission?.admitTime) }}
                <b v-if="currentAdmission?.inpatientDays !== undefined && currentAdmission?.inpatientDays !== null"
                   class="font-medium text-slate-800">
                  （已住院 {{ currentAdmission.inpatientDays }} 天）
                </b>
              </span>
              <template v-if="currentAdmission?.insuranceType">
                <span class="text-slate-300">·</span>
                <span>医保 {{ currentAdmission.insuranceType }}</span>
              </template>
              <template v-if="currentAdmission?.patientNo">
                <span class="text-slate-300">·</span>
                <span>患者号 {{ currentAdmission.patientNo }}</span>
              </template>
            </div>

            <div class="mt-2 flex flex-wrap items-center gap-2">
              <span class="text-sm text-slate-500">入院诊断</span>
              <span class="max-w-[46rem] truncate text-sm font-medium text-slate-900">
                {{ diagnosisText }}
              </span>
              <!-- 过敏是**红条级**提示，不是普通字段：真 HIS 把它放在诊断同一行、用色块包起来，
                   因为医生扫一眼就能看到；藏进弹框等于没做。 -->
              <span
                  v-if="allergyText"
                  class="flex max-w-[34rem] items-center gap-1.5 rounded-md bg-red-50 px-2.5 py-1 text-sm font-medium text-red-700 ring-1 ring-red-200"
              >
                <el-icon class="shrink-0"><Warning/></el-icon>
                <span class="truncate">过敏：{{ allergyText }}</span>
              </span>
              <span v-else-if="currentAdmission" class="text-xs text-slate-400">暂无已知过敏史记录</span>
            </div>
          </div>

          <div class="flex shrink-0 items-center gap-2">
            <el-button :disabled="!currentAdmission" data-testid="p1-patient-profile"
                       @click="patientDialogVisible = true">
              患者全景
            </el-button>
            <!-- 出院评估是医生站页内入口，不再叠按钮码：管理员进医生站也要能看到这一视角 -->
            <el-button
                v-if="!isNurse && currentAdmission"
                :icon="Document"
                data-testid="p1-discharge-assess"
                @click="openDischargeAssess"
            >出院评估</el-button>
            <!-- 出院办理（释放床位、回写首页）是主管医师的开单动作：管理员只读、护士站不出现，
                 别的医生的病人也点不了（后端 InpatientServiceImpl.assertAttendingDoctor 同口径） -->
            <el-button
                v-if="canConfirmDischarge"
                :icon="CircleCheck"
                data-testid="p1-discharge-confirm"
                :title="dischargeConfirmBlockReason"
                type="danger"
                @click="openDischargeConfirm"
            >出院办理</el-button>
            <!-- 病案首页是医生站页内入口：护士与管理员只读（后端 saveSummary 同口径） -->
            <el-button
                v-if="canEditSummary && currentAdmission"
                v-perm="'ipd:inpatient:edit'"
                :icon="Tickets"
                data-testid="p1-inpatient-summary"
                @click="openSummary"
            >病案首页</el-button>
            <!-- 病危/病重通知：当前患者上下文直接开单/上级审签/签收/回执，不再跳孤儿台账页重选患者 -->
            <el-button
                v-if="currentAdmission"
                :icon="Warning"
                data-testid="p1-critical-notice"
                @click="noticePanelVisible = true"
            >病危通知</el-button>
            <!-- 床旁泵还机：护士拔泵就还，不必等设备科来收（到点没还的由后端定时任务自动回收） -->
            <el-button
                v-if="isNurse && currentAdmission"
                v-perm="'asset:deviceRental:return'"
                :icon="RefreshLeft"
                data-testid="p1-device-return"
                @click="openDeviceReturn"
            >归还设备</el-button>
            <el-button :icon="Refresh" @click="refreshAll">刷新</el-button>
          </div>
        </div>
      </div>

      <!-- ===== 临床路径横幅（在径才出现）：当前路径日 + 本日计划步骤 =====
           软约束：只提醒「今天路径上该做什么」、开单后提示登记变异，绝不拦开医嘱。 -->
      <div v-if="pathEnroll"
           class="shrink-0 mt-2 rounded-lg border border-teal-200 bg-teal-50/60 px-5 py-2.5 shadow-sm"
           data-testid="cp-ws-banner">
        <div class="flex flex-wrap items-center gap-x-3 gap-y-1.5 text-sm">
          <span class="font-semibold text-teal-800">临床路径在径</span>
          <span class="text-slate-700">{{ pathEnroll.pathwayName }} {{ pathEnroll.version }}</span>
          <span class="text-slate-300">·</span>
          <span class="text-slate-700">当前路径日
            <b class="text-base font-semibold text-teal-700">{{ pathEnroll.currentDay }}</b>/{{ pathEnroll.totalDays }}
          </span>
          <template v-if="pathEnroll.varianceCount > 0">
            <span class="text-slate-300">·</span>
            <span class="text-amber-700">变异 {{ pathEnroll.varianceCount }} 次</span>
          </template>
        </div>
        <div class="mt-1.5 flex flex-wrap items-center gap-1.5">
          <span class="text-xs text-slate-500">本日计划</span>
          <span v-for="s in pathPlanSteps" :key="s.id"
                class="rounded-md bg-white px-2 py-0.5 text-xs text-teal-800 ring-1 ring-teal-200">
            {{ s.itemName }}
          </span>
          <span v-if="!pathPlanSteps.length" class="text-xs text-slate-400">本路径日无计划步骤</span>
          <!-- 按路径开立：把人确认过的路径日计划回填成医嘱明细，改完由医生自己提交（不自动发医嘱） -->
          <el-button v-if="canWriteCurrentOrders && pathPlanSteps.length" v-perm="'ipd:order:add'"
                     class="ml-auto" data-testid="cp-ws-apply-plan" link size="small" type="primary"
                     @click="applyPathPlan">按路径开立
          </el-button>
        </div>
      </div>

      <!-- ===== 未入径提示：入院 24h 内主管医生按病种选择路径（软约束，不入径不影响开医嘱） ===== -->
      <div v-else-if="!isNurse && !isAdmin && admissionId && currentAdmission"
           class="shrink-0 mt-2 flex flex-wrap items-center gap-x-3 gap-y-1 rounded-lg border border-slate-200 bg-slate-50 px-5 py-2 text-sm"
           data-testid="cp-ws-noenroll">
        <span class="text-slate-600">本患者未入临床路径</span>
        <span v-if="pathNoEnroll" class="text-xs text-amber-700" data-testid="cp-ws-noenroll-record">
          已登记不入径：{{ noEnrollReasonText(pathNoEnroll.reasonType) }}<template v-if="pathNoEnroll.reason">（{{ pathNoEnroll.reason }}）</template>
        </span>
        <span class="ml-auto flex items-center gap-1.5">
          <el-button v-perm="'qc:clinicalPath:edit'" data-testid="cp-ws-noenroll-btn" size="small" @click="openNoEnrollDialog">
            {{ pathNoEnroll ? '修改不入径原因' : '登记不入径原因' }}
          </el-button>
          <el-button v-perm="'qc:clinicalPath:edit'" :icon="Plus" data-testid="cp-ws-enroll-btn"
                     size="small" type="primary" plain @click="openEnrollDialog">选择路径入径
          </el-button>
        </span>
      </div>

      <!-- 工作区主体：页签即动作队列。ws-fill 让卡片撑满剩余高度、表格在自己的面板内滚
           （样式见文件末尾），否则 4 条医嘱下面是一片屏幕空白，不像工作站。 -->
      <el-tabs v-model="activeTab" class="ws-fill rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <!-- ============== 医嘱列表 ============== -->
        <el-tab-pane name="order">
          <template #label>
          <span class="inline-flex items-center gap-1.5">
            医嘱列表
            <span v-if="orderTotal" class="text-xs text-slate-400">({{ orderTotal }})</span>
          </span>
          </template>
          <div class="mb-3 flex flex-wrap items-center gap-3">
            <el-input
                v-model="orderQuery.keyword"
                :prefix-icon="Search"
                class="!w-64"
                clearable
                placeholder="搜索医嘱号 / 项目名称"
                @keyup.enter="loadOrders"
            />
            <el-select v-model="orderQuery.orderType" class="!w-32" clearable placeholder="医嘱类型">
              <el-option v-for="t in orderTypeMap" :key="t.value" :label="t.label" :value="t.value"/>
            </el-select>
            <el-select v-model="orderQuery.orderStatus" class="!w-32" clearable placeholder="医嘱状态">
              <el-option v-for="t in orderStatusMap" :key="t.value" :label="t.label" :value="t.value"/>
            </el-select>
            <el-button type="primary" @click="loadOrders">查询</el-button>
            <!-- 开立是医生动作：护士站（mode=nurse）不渲染入口，码固定 ipd:order:add。
                 双重闸门：mode 先排除护士站，v-perm 再按按钮码收敛（未拿到集合时默认不显示）。 -->
            <el-button v-if="canWriteCurrentOrders" v-perm="'ipd:order:add'" :icon="Plus" class="!ml-auto"
                       data-testid="p1-open-order" type="primary" @click="openCreate">
              开立医嘱
            </el-button>
          </div>

          <!-- 列宽口径：真实 HIS 的医嘱单是「一屏读完一条医嘱」，横向滚动等于让医生左右扫来扫去。
               所以把 组套 并进项目、停止/作废原因 并进状态、开立+校对+双签 合成一列，
               固定列合计压到 ~810px（1680 视口下无横滚）。 -->
          <el-table v-loading="orderLoading" :data="orders" border data-testid="p1-order-table"
                    height="100%" style="width: 100%">
            <el-table-column label="医嘱号" prop="orderNo" show-overflow-tooltip width="130"/>
            <el-table-column label="患者 / 床位" width="100">
              <template #default="{ row }">
                <div class="text-sm font-medium text-slate-800">{{ row.patientName || '' }}</div>
                <div class="text-xs text-slate-400">{{ row.bedNo || '' }}</div>
              </template>
            </el-table-column>
            <el-table-column align="center" label="类型" width="80">
              <template #default="{ row }">
                <el-tag :type="row.orderType === 1 ? 'primary' : 'info'" effect="plain" size="small">
                  {{ row.orderTypeText }}
                </el-tag>
                <el-tag v-if="row.isUrgent === 1" class="!mt-0.5" size="small" type="danger">加急</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="医嘱内容" min-width="240">
              <template #default="{ row }">
                <div class="text-sm font-medium text-slate-800">{{ row.itemName || '' }}</div>
                <div class="text-xs text-slate-500">
                  {{ row.orderClassText }}
                  <!-- 来源要在表上看得见：模板/组套/路径开的医嘱事后要能捞出来（哪些方案被反复用、
                       是不是常用那几个），只在开立那一刻提示一下等于没记。
                       排进类别这一行而不是项目名后面：项目名长度不定，同行放会把它挤出列宽看不见。 -->
                  <el-tag v-if="row.source > 1" :data-testid="`p1-source-tag-${row.orderNo}`" class="!ml-1" effect="plain" size="small"
                          :type="sourceTagType(row.source)"
                  >
                    {{ row.sourceText }}
                  </el-tag>
                  <span v-if="row.spec"> · {{ row.spec }}</span>
                  <span v-if="row.dosage"> · 单次 {{ row.dosage }}{{ row.dosageUnit || '' }} × {{
                      row.quantity ?? 1
                    }}</span>
                  <span v-if="row.frequency || row.route"> · {{
                      [row.frequency, row.route].filter(Boolean).join(' · ')
                    }}</span>
                </div>
                <div class="text-xs text-slate-400">
                  {{ row.orderGroup ? `组套 ${row.orderGroup}（同起同停）` : '单条（无组套）' }}
                  <span v-if="row.startTime"> · 起 {{ fmtTime(row.startTime) }}</span>
                  <span v-if="row.stopTime"> · 停 {{ fmtTime(row.stopTime) }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column align="right" label="金额" width="80">
              <template #default="{ row }">
                <div class="text-sm text-slate-800">{{ fmtMoney(row.amount) }}</div>
                <div class="text-xs text-slate-400">{{ fmtMoney(row.price) }}/{{ row.unit || '次' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="110">
              <template #default="{ row }">
                <el-tag :type="statusTagType(row.orderStatus)" size="small">{{ row.orderStatusText }}</el-tag>
                <div v-if="row.pendingExecCount" class="mt-0.5 text-xs text-slate-400">待执行 {{
                    row.pendingExecCount
                  }}
                </div>
                <!-- 停止/作废原因是**稽核要看的东西**，但它只在已停/已废的行上有意义，
                     单独占一列会让 90% 的行显示「—」，所以挂在状态下面。 -->
                <div v-if="row.stopReason" class="mt-0.5 text-xs text-red-600">{{ row.stopReason }}</div>
              </template>
            </el-table-column>
            <el-table-column label="开立 / 校对（双签）" width="190">
              <template #default="{ row }">
                <div class="text-xs text-slate-600">{{ row.doctorName || '' }} · {{ fmtTime(row.orderTime) }}</div>
                <div class="text-xs text-slate-400">校对 {{
                    row.verifyNurseName || ''
                  }}{{ row.verifyTime ? ` · ${fmtTime(row.verifyTime)}` : '' }}
                </div>
                <!-- 医嘱是**双签**：医生开立一条、护士校对一条。两个勾必须分开显示 ——
                     合成一个"已签名"会让"护士还没校对"看起来和"校对完了"一样。 -->
                <div :data-testid="`p5-order-sign-${row.orderNo}`" class="mt-0.5 text-xs">
                  <el-tag :effect="row.doctorSigned ? 'light' : 'plain'" :type="row.doctorSigned ? 'success' : 'info'"
                          size="small">
                    开立{{ row.doctorSigned ? '已签' : '未签' }}
                  </el-tag>
                  <el-tag :effect="row.nurseSigned ? 'light' : 'plain'" :type="row.nurseSigned ? 'success' : 'info'" class="ml-1"
                          size="small">
                    校对{{ row.nurseSigned ? '已签' : '未签' }}
                  </el-tag>
                </div>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="260">
              <template #default="{ row }">
                <!-- 校对是护士岗位动作（ipd:nurse:edit），医生站不出现：
                     医生自己开、自己校 = 双签形同虚设，且 verify 落库会把医生姓名写进校对护士列。 -->
                <el-button :icon="CircleCheck" v-if="isNurse && row.canVerify" v-perm="'ipd:nurse:edit'" link type="primary"
                           @click="doVerify([row.id])">校对
                </el-button>
                <!-- 修改只对医生开放，且读后端 canEdit（=待校对）：后端 updateOne 早就支持单条改，
                     原先页面上没有入口，医生开错只能作废重开，白留一条作废记录。 -->
                <el-button :icon="Edit" v-if="canWriteCurrentOrders && row.canEdit" v-perm="'ipd:order:edit'" data-testid="p1-edit-order" link
                           type="primary" @click="openEdit(row)">修改
                </el-button>
                <el-button :icon="VideoPause" v-if="canWriteCurrentOrders && row.canStop" v-perm="'ipd:order:edit'" link type="warning"
                           @click="doStop(row)">停止
                </el-button>
                <el-button :icon="CircleClose" v-if="canWriteCurrentOrders && row.canCancel" v-perm="'ipd:order:delete'" link type="danger"
                           @click="doCancel(row)">作废
                </el-button>
                <span v-if="isNurse ? !row.canVerify : (!canWriteCurrentOrders || (!row.canEdit && !row.canStop && !row.canCancel))"
                      class="text-xs text-slate-400">—</span>
              </template>
            </el-table-column>
            <template #empty>
              <div v-if="orderLoading" class="py-6 text-sm text-slate-400">医嘱加载中…</div>
              <div v-else class="py-6 text-sm text-slate-400">
                {{ isNurse || !canWriteCurrentOrders ? '该患者暂无医嘱' : '该患者暂无医嘱，点右上「开立医嘱」新建' }}
              </div>
            </template>
          </el-table>
          <div class="mt-3 flex justify-end">
            <el-pagination
                v-model:current-page="orderPagination.pageNum"
                v-model:page-size="orderPagination.pageSize"
                :page-sizes="PAGE_SIZES"
                :total="orderTotal"
                layout="total, sizes, prev, pager, next"
                @size-change="loadOrders"
                @current-change="loadOrders"
            />
          </div>
        </el-tab-pane>

        <!-- ============== 待校对（护士站专属：校对是护士的动作，医生站不放这个队列） ============== -->
        <el-tab-pane v-if="isNurse" name="verify">
          <template #label>
          <span class="inline-flex items-center gap-1.5">
            待校对
            <el-tag v-if="stats.pendingVerify" effect="light" size="small" type="danger">{{
                stats.pendingVerify
              }}</el-tag>
          </span>
          </template>
          <div class="mb-3 flex flex-wrap items-center gap-3">
            <el-alert
                :closable="false"
                class="!py-1"
                show-icon
                title="未校对的医嘱不会进入执行队列（医嘱双人核对的最低要求）。批量校对只要有一条状态不合法就整批拒绝，不做部分成功。"
                type="warning"
            />
            <el-button
                v-perm="orderPerm('edit')"
                :icon="CircleCheck"
                data-testid="p1-verify-selected"
                type="primary"
                @click="doVerify(verifySelection.map(r => r.id))"
            >
              批量校对（{{ verifySelection.length }}）
            </el-button>
          </div>
          <el-table
              v-loading="verifyLoading"
              :data="verifyRows"
              border
              data-testid="p1-verify-table"
              height="100%"
              style="width: 100%"
              @selection-change="handleVerifySelection"
          >
            <el-table-column type="selection" width="46"/>
            <el-table-column label="医嘱号" prop="orderNo" show-overflow-tooltip width="130"/>
            <el-table-column label="患者 / 床位" width="100">
              <template #default="{ row }">
                <div class="text-sm text-slate-800">{{ row.patientName }}</div>
                <div class="text-xs text-slate-400">{{ row.bedNo }}</div>
              </template>
            </el-table-column>
            <el-table-column label="项目" min-width="240">
              <template #default="{ row }">
                <div class="text-sm font-medium text-slate-800">{{ row.itemName }}</div>
                <div class="text-xs text-slate-400">
                  {{ row.orderTypeText }} · {{ row.orderClassText }}
                  <span v-if="row.dosage"> · {{ row.dosage }}{{ row.dosageUnit }} {{ row.route }}</span>
                </div>
                <!-- 校对是**按组套整体核**的（同起同停），组套号必须在校对列表上直接可见，
                     否则护士只能一条一条点开看它们是不是一组。 -->
                <div class="text-xs text-slate-500">{{
                    row.orderGroup ? `组套 ${row.orderGroup}（同起同停）` : '单条（无组套）'
                  }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="开立（签名）" width="170">
              <template #default="{ row }">
                <div class="text-xs text-slate-600">{{ row.doctorName || '' }} · {{ fmtTime(row.orderTime) }}</div>
                <!-- 待校对列表特别要看签名：开立名没签上的医嘱在校对前就能发现，
                     不用等到出了纠纷才去翻签名验签页。 -->
                <el-tag :data-testid="`p5-order-verify-sign-${row.orderNo}`" :type="row.doctorSigned ? 'success' : 'danger'"
                        size="small">
                  开立{{ row.doctorSigned ? '已签' : '未签' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="110">
              <template #default="{ row }">
                <el-button :icon="CircleCheck" v-perm="orderPerm('edit')" link type="primary" @click="doVerify([row.id])">
                  校对
                </el-button>
                <!-- 作废是医生的动作（ipd:order:delete 只授医生/科主任）：护士校对时发现医嘱有问题，
                     走通知开嘱医生处理，不在校对队列里直接作废 —— 原来这里挂 orderPerm('delete')，
                     护士永远拿不到该码，按钮实际从未出现过。 -->
              </template>
            </el-table-column>
            <template #empty>
              <div class="py-6 text-sm text-slate-400">没有待校对医嘱</div>
            </template>
          </el-table>
          <div class="mt-3 flex justify-end">
            <el-pagination
                v-model:current-page="verifyPagination.pageNum"
                v-model:page-size="verifyPagination.pageSize"
                :page-sizes="PAGE_SIZES"
                :total="verifyTotal"
                layout="total, sizes, prev, pager, next"
                @size-change="loadVerifyRows"
                @current-change="loadVerifyRows"
            />
          </div>
        </el-tab-pane>

        <!-- ============== 待执行（护士站主入口）：执行＝给药/处置落地并触发计费，
             是护理执行岗的动作。医生站不渲染该队列，执行进度看「执行记录」只读页签。 ============== -->
        <el-tab-pane v-if="isNurse" name="exec">
          <template #label>
          <span class="inline-flex items-center gap-1.5">
            待执行
            <el-tag v-if="stats.pendingExec" effect="light" size="small" type="warning">{{ stats.pendingExec }}</el-tag>
          </span>
          </template>
          <div class="mb-3 flex flex-wrap items-center gap-3">
            <el-alert
                :closable="false"
                class="!py-1"
                show-icon
                title="加急优先、按计划时间升序。已执行会同步计费；跳过必须写明原因且不计费（执行记录一律留痕，不删除）。"
                type="info"
            />
            <el-button
                v-perm="orderPerm('edit')"
                :icon="Select"
                data-testid="p1-exec-selected"
                type="primary"
                @click="doExecute(2)"
            >
              批量执行（{{ execSelection.length }}）
            </el-button>
            <el-button v-perm="orderPerm('edit')" @click="doExecute(3)">批量跳过</el-button>
          </div>
          <el-table
              v-loading="execLoading"
              :data="pendingRows"
              border
              data-testid="p1-exec-table"
              height="100%"
              style="width: 100%"
              @selection-change="handleExecSelection"
          >
            <el-table-column type="selection" width="46"/>
            <el-table-column label="计划时间" width="140">
              <template #default="{ row }">
                <div class="text-xs text-slate-700">{{ fmtTime(row.planTime) }}</div>
                <el-tag v-if="row.isUrgent === 1" effect="dark" size="small" type="danger">加急</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="床位 / 患者" width="100">
              <template #default="{ row }">
                <div class="text-sm font-medium text-slate-800">{{ row.bedNo || '' }}</div>
                <div class="text-xs text-slate-400">{{ row.patientName || '' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="医嘱内容" min-width="240">
              <template #default="{ row }">
                <div class="text-sm font-medium text-slate-800">
                  {{ row.itemName }}
                  <el-tag v-if="row.isUrgent === 1" class="!ml-1" size="small" type="danger">加急</el-tag>
                </div>
                <div class="text-xs text-slate-400">
                  {{ row.orderTypeText }} · {{ row.orderClassText }} · {{ row.orderNo }}
                </div>
                <div class="text-xs text-slate-500">
                  <span v-if="row.dosage">{{ row.dosage }}{{ row.dosageUnit }} {{ row.route }} {{
                      row.frequency
                    }} × {{ row.quantity }} · </span>开立 {{ row.doctorName || '' }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="计费" width="110">
              <template #default="{ row }">
                <el-tag :type="row.charged ? 'success' : 'info'" effect="plain" size="small">
                  {{ row.charged ? '已计费' : '未计费' }}
                </el-tag>
                <div class="text-xs text-slate-400">{{ fmtMoney(row.amount) }}</div>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="240">
              <template #default="{ row }">
                <el-button :icon="VideoPlay" v-perm="orderPerm('edit')" link type="primary" @click="doExecuteOne(row, 2)">
                  执行
                </el-button>
                <el-button :icon="DArrowRight" v-perm="orderPerm('edit')" link type="warning" @click="doExecuteOne(row, 3)">
                  跳过
                </el-button>
                <!-- 静脉类医嘱才给泵入口：护士执行前先把床旁泵备好（申请 → 设备科审批发放 → 绑定该患者） -->
                <el-button :icon="FirstAidKit" v-if="isNurse && isInfusionRow(row)" v-perm="'asset:deviceRental:apply'"
                           link type="primary" @click.stop="openDeviceRental(row)">
                  申请设备
                </el-button>
              </template>
            </el-table-column>
            <template #empty>
              <div class="py-6 text-sm text-slate-400">没有待执行医嘱</div>
            </template>
          </el-table>
          <div class="mt-3 flex justify-end">
            <el-pagination
                v-model:current-page="pendingPagination.pageNum"
                v-model:page-size="pendingPagination.pageSize"
                :page-sizes="PAGE_SIZES"
                :total="pendingTotal"
                layout="total, sizes, prev, pager, next"
                @size-change="loadPendingRows"
                @current-change="loadPendingRows"
            />
          </div>
        </el-tab-pane>

        <!-- ============== 执行记录 ============== -->
        <el-tab-pane label="执行记录" name="execLog">
          <div class="mb-3 flex flex-wrap items-center gap-3">
            <el-select v-model="logQuery.execStatus" class="!w-32" clearable placeholder="执行状态"
                       @change="loadLogRows">
              <el-option :value="1" label="待执行"/>
              <el-option :value="2" label="已执行"/>
              <el-option :value="3" label="已跳过"/>
            </el-select>
            <el-button type="primary" @click="loadLogRows">查询</el-button>
          </div>
          <el-table v-loading="logLoading" :data="logRows" border data-testid="p1-execlog-table"
                    height="100%" style="width: 100%">
            <el-table-column label="计划 / 执行" width="150">
              <template #default="{ row }">
                <div class="text-xs text-slate-500">计划 {{ fmtTime(row.planTime) }}</div>
                <div class="text-xs text-slate-700">执行 {{ fmtTime(row.execTime) }}</div>
              </template>
            </el-table-column>
            <el-table-column label="患者 / 床位" width="100">
              <template #default="{ row }">
                <div class="text-sm text-slate-800">{{ row.patientName }}</div>
                <div class="text-xs text-slate-400">{{ row.bedNo }}</div>
              </template>
            </el-table-column>
            <el-table-column label="医嘱内容" min-width="220">
              <template #default="{ row }">
                <div class="text-sm text-slate-800">{{ row.itemName }}</div>
                <div class="text-xs text-slate-400">
                  {{ row.orderNo }} · {{ row.orderClassText }} · 第 {{ row.execSeq }} 次 ·
                  医嘱{{ row.orderStatusText || '' }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="执行状态" width="150">
              <template #default="{ row }">
                <el-tag :type="row.execStatus === 2 ? 'success' : row.execStatus === 3 ? 'warning' : 'info'"
                        size="small">
                  {{ row.execStatusText }}
                </el-tag>
                <div v-if="row.execNurseName" class="text-xs text-slate-400">{{ row.execNurseName }}</div>
                <!-- 跳过原因与执行状态是一回事的两半（"没执行"必须当场说清为什么），
                     单独开一列会让 90% 的行显示「—」。 -->
                <div v-if="row.execNote" :class="row.execStatus === 3 ? 'text-red-600' : 'text-slate-500'"
                     class="text-xs">
                  {{ row.execNote }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="输液闭环" width="110">
              <template #default="{ row }">
                <template v-if="row.infusion">
                  <el-tag
                      :type="infusionPhase(row) === 'done' ? 'info' : infusionPhase(row) === 'running' ? 'success' : 'warning'"
                      data-testid="g14-infusion-tag" size="small"
                  >
                    {{ INFUSION_PHASE_TEXT[infusionPhase(row)] }}
                  </el-tag>
                  <div v-if="row.dripRate" class="text-xs text-slate-400">{{ row.dripRate }} 滴/分</div>
                </template>
                <span v-else class="text-xs text-slate-300">—</span>
              </template>
            </el-table-column>
            <el-table-column label="计费" width="120">
              <template #default="{ row }">
                <el-tag :type="row.charged ? 'success' : 'info'" effect="plain" size="small">
                  {{ row.charged ? '已计费' : '未计费' }}
                </el-tag>
                <div v-if="row.chargeNo" class="text-xs text-slate-400">{{ row.chargeNo }}</div>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="90">
              <template #default="{ row }">
                <!-- 输液闭环（开始→巡视→结束）是护理执行动作：医生站看执行记录只读，不给这个入口 -->
                <el-button :icon="FirstAidKit"
                    v-if="isNurse && row.infusion && row.execStatus === 2"
                    data-testid="g14-open-infusion" link type="primary"
                    @click="openInfusion(row)"
                >
                  输液
                </el-button>
              </template>
            </el-table-column>
            <template #empty>
              <div class="py-6 text-sm text-slate-400">暂无执行记录</div>
            </template>
          </el-table>
          <div class="mt-3 flex justify-end">
            <el-pagination
                v-model:current-page="logPagination.pageNum"
                v-model:page-size="logPagination.pageSize"
                :page-sizes="PAGE_SIZES"
                :total="execTotal"
                layout="total, sizes, prev, pager, next"
                @size-change="loadLogRows"
                @current-change="loadLogRows"
            />
          </div>
        </el-tab-pane>

        <!-- ============== 检验回报（仅医生站） ==============
             真实 HIS 的住院医生站必定带「检验 / 检查回报」：医生开完医嘱之后的下一个动作就是看回报，
             原先只能在护士站之外另开医技工作站，等于把医生的工作流截成两段。 -->
        <el-tab-pane v-if="!isNurse" label="检验回报" name="lab">
          <div class="mb-3 flex flex-wrap items-center gap-3">
            <el-button :icon="Refresh" size="small" @click="loadLabRows">刷新回报</el-button>
          </div>

          <el-table v-loading="labLoading" :data="labRows" border data-testid="p1-lab-table" height="100%"
                    style="width: 100%">
            <el-table-column label="检验号" prop="recordNo" show-overflow-tooltip width="140"/>
            <el-table-column label="项目 / 标本" min-width="200">
              <template #default="{ row }">
                <div class="text-sm font-medium text-slate-800">{{ row.laboratoryItemName || '' }}</div>
                <div class="text-xs text-slate-400">
                  {{ row.specimenType || '无标本' }}
                  <span v-if="row.specimenNo"> · {{ row.specimenNo }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column align="center" label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="labTagType(row.recordStatus)" size="small">
                  {{ labStatusText(row.recordStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="开单" width="120">
              <template #default="{ row }">
                <div class="text-xs text-slate-600">{{ row.applyDoctorName || '' }}</div>
                <div class="text-xs text-slate-400">{{ row.applyDeptName || '' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="采样 / 报告" width="160">
              <template #default="{ row }">
                <div class="text-xs text-slate-600">采样 {{ fmtTime(row.sampleTime) }}</div>
                <div class="text-xs text-slate-400">报告 {{ fmtTime(row.reportTime) }}</div>
              </template>
            </el-table-column>
            <el-table-column label="结论" min-width="180">
              <template #default="{ row }">
                <span class="text-sm text-slate-700">{{ row.suggestions || '' }}</span>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="110">
              <template #default="{ row }">
                <el-button :icon="View" :data-testid="`p1-lab-detail-${row.id}`" link type="primary"
                           @click="openLabDetail(row)">
                  查看报告
                </el-button>
              </template>
            </el-table-column>
            <template #empty>
              <div class="py-6 text-sm text-slate-400">{{
                  currentPatientId ? '该患者暂无检验申请与回报' : '请先在左侧选择患者'
                }}
              </div>
            </template>
          </el-table>
          <div class="mt-3 flex justify-end">
            <el-pagination
                v-model:current-page="labPagination.pageNum"
                v-model:page-size="labPagination.pageSize"
                :page-sizes="PAGE_SIZES"
                :total="labTotal"
                layout="total, sizes, prev, pager, next"
                @size-change="loadLabRows"
                @current-change="loadLabRows"
            />
          </div>
        </el-tab-pane>

        <!-- ============== 检查回报（仅医生站） ============== -->
        <el-tab-pane v-if="!isNurse" label="检查回报" name="inspection">
          <div class="mb-3 flex flex-wrap items-center gap-3">
            <p class="text-sm text-slate-500">
              按患者查询影像与功能检查回报；「检查所见 / 结论」为报告原文，未出报告时为空。
            </p>
            <el-button :icon="Refresh" size="small" @click="loadInsRows">刷新回报</el-button>
          </div>

          <el-table v-loading="insLoading" :data="insRows" border data-testid="p1-inspection-table"
                    height="100%" style="width: 100%">
            <el-table-column label="检查号" prop="recordNo" show-overflow-tooltip width="140"/>
            <el-table-column label="项目 / 部位" min-width="200">
              <template #default="{ row }">
                <div class="text-sm font-medium text-slate-800">{{ row.inspectionItemName || '' }}</div>
                <div class="text-xs text-slate-400">{{ row.bodyPart || '' }}<span
                    v-if="row.inspectionDeptName"> · {{ row.inspectionDeptName }}</span></div>
              </template>
            </el-table-column>
            <el-table-column align="center" label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="insTagType(row.recordStatus)" size="small">
                  {{ insStatusText(row.recordStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="开单" width="120">
              <template #default="{ row }">
                <div class="text-xs text-slate-600">{{ row.applyDoctorName || '' }}</div>
                <div class="text-xs text-slate-400">{{ row.applyDeptName || '' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="预约 / 报告" width="160">
              <template #default="{ row }">
                <div class="text-xs text-slate-600">预约 {{ fmtTime(row.appointmentTime) }}</div>
                <div class="text-xs text-slate-400">报告 {{ fmtTime(row.reportTime) }}</div>
              </template>
            </el-table-column>
            <el-table-column label="结论摘要" min-width="200">
              <template #default="{ row }">
                <span class="text-sm text-slate-700">{{ row.resultConclusion || '' }}</span>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="110">
              <template #default="{ row }">
                <el-button :icon="View" :data-testid="`p1-ins-detail-${row.id}`" link type="primary"
                           @click="openInsDetail(row)">
                  查看报告
                </el-button>
              </template>
            </el-table-column>
            <template #empty>
              <div class="py-6 text-sm text-slate-400">{{
                  currentPatientId ? '该患者暂无检查申请与回报' : '请先在左侧选择患者'
                }}
              </div>
            </template>
          </el-table>
          <div class="mt-3 flex justify-end">
            <el-pagination
                v-model:current-page="insPagination.pageNum"
                v-model:page-size="insPagination.pageSize"
                :page-sizes="PAGE_SIZES"
                :total="insTotal"
                layout="total, sizes, prev, pager, next"
                @size-change="loadInsRows"
                @current-change="loadInsRows"
            />
          </div>
        </el-tab-pane>
      </el-tabs>

      <!-- ============== 患者全景弹框（全站唯一实现，数据源 = 主档详情 + CDR 时间轴） ============== -->
      <PatientDetailDialog
          v-model="patientDialogVisible"
          :patient="currentAdmission ? { patientId: currentAdmission.patientId, patientName: currentAdmission.patientName } : null"
          :patient-id="currentPatientId"
      />

      <!-- ============== 检验报告详情（只读：结果明细 + 判定文案来自后端） ============== -->
      <!-- 临床侧设备借用申请（患者 + 医嘱带入），提交后进设备科统一待办审批 -->
    <DeviceRentalApplyDialog v-model="deviceRentalVisible" :preset="deviceRentalPreset"/>
    <!-- 临床侧设备归还（列该患者在用借用单），归还后设备科验收解绑 -->
    <DeviceRentalReturnDialog v-model="deviceReturnVisible" :preset="deviceReturnPreset"/>

    <el-dialog v-model="labDetailDialog" title="检验报告" top="6vh" width="860px">
        <div v-loading="labDetailLoading" class="min-h-[10rem]">
          <template v-if="labDetail">
            <div class="flex flex-wrap items-baseline gap-x-4 gap-y-1 text-sm">
              <span class="text-lg font-semibold text-slate-900">{{
                  labDetail.record?.laboratoryItemName || ''
                }}</span>
              <span class="text-slate-600">{{ labDetail.record?.recordNo || '' }}</span>
              <span class="text-slate-500">{{ labStatusText(labDetail.record?.recordStatus) }}</span>
              <span class="text-slate-500">标本 {{ labDetail.record?.specimenType || '' }}</span>
              <span class="text-slate-500">采样 {{ fmtTime(labDetail.record?.sampleTime) }}</span>
              <span class="text-slate-500">报告 {{ fmtTime(labDetail.record?.reportTime) }}</span>
            </div>

            <el-table :data="labDetail.results || []" border class="mt-3" data-testid="p1-lab-detail-table"
                      size="small">
              <el-table-column label="项目" min-width="160" prop="laboratoryItemName"/>
              <el-table-column align="right" label="结果" width="120">
                <template #default="{ row }">
                  <span class="font-medium text-slate-900">{{ row.resultValue ?? '' }}</span>
                  <span class="ml-1 text-xs text-slate-400">{{ row.resultUnit || '' }}</span>
                </template>
              </el-table-column>
              <el-table-column align="right" label="参考区间" prop="referenceRange" width="150"/>
              <el-table-column align="center" label="判定" width="90">
                <template #default="{ row }">
                  <el-tag
                      :effect="row.abnormalFlagText === '正常' || !row.abnormalFlagText ? 'plain' : 'light'"
                      :type="row.abnormalFlagText === '正常' || !row.abnormalFlagText ? 'info' : 'danger'"
                      size="small"
                  >
                    {{ row.abnormalFlagText || '' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="备注 / 判定依据" min-width="160">
                <template #default="{ row }">
                  <span class="text-xs text-slate-500">{{ row.judgeNote || row.remark || '' }}</span>
                </template>
              </el-table-column>
              <template #empty>
                <div class="py-6 text-sm text-slate-400">该申请尚未录入结果明细</div>
              </template>
            </el-table>

            <div v-if="labDetail.report" class="mt-3 rounded-md bg-slate-50 p-3 text-sm text-slate-700">
              <p><span class="text-slate-500">报告号</span> {{ labDetail.report.reportNo || '' }}</p>
              <p v-if="labDetail.report.conclusion"><span class="text-slate-500">结论</span>
                {{ labDetail.report.conclusion }}</p>
              <p v-if="labDetail.report.suggestions"><span class="text-slate-500">建议</span>
                {{ labDetail.report.suggestions }}</p>
              <p class="text-xs text-slate-400">审核 {{ labDetail.report.auditBy || '' }} ·
                {{ fmtTime(labDetail.report.auditTime) }}</p>
            </div>
          </template>
          <p v-else-if="!labDetailLoading" class="text-sm text-slate-500">未取到报告内容，可关闭后重试。</p>
        </div>
        <template #footer>
          <el-button @click="labDetailDialog = false">关闭</el-button>
        </template>
      </el-dialog>

      <!-- ============== 检查报告详情（只读，字段来自列表接口，无需二次请求） ============== -->
      <el-dialog v-model="insDetailDialog" title="检查报告" top="8vh" width="760px">
        <div v-if="insDetail" class="space-y-3 text-sm">
          <div class="flex flex-wrap items-baseline gap-x-4 gap-y-1">
            <span class="text-lg font-semibold text-slate-900">{{ insDetail.inspectionItemName || '' }}</span>
            <span class="text-slate-600">{{ insDetail.recordNo || '' }}</span>
            <span class="text-slate-500">{{ insStatusText(insDetail.recordStatus) }}</span>
            <span class="text-slate-500">部位 {{ insDetail.bodyPart || '' }}</span>
            <span class="text-slate-500">执行 {{ fmtTime(insDetail.executeTime) }}</span>
          </div>
          <div v-if="insDetail.clinicalDiagnosis">
            <p class="text-xs text-slate-500">临床诊断</p>
            <p class="text-slate-800">{{ insDetail.clinicalDiagnosis }}</p>
          </div>
          <div v-if="insDetail.inspectionPurpose">
            <p class="text-xs text-slate-500">检查目的</p>
            <p class="text-slate-800">{{ insDetail.inspectionPurpose }}</p>
          </div>
          <div>
            <p class="text-xs text-slate-500">检查所见</p>
            <p class="whitespace-pre-wrap text-slate-800">{{ insDetail.resultDescription || '暂未填写' }}</p>
          </div>
          <div>
            <p class="text-xs text-slate-500">检查结论</p>
            <p class="whitespace-pre-wrap font-medium text-slate-900">{{ insDetail.resultConclusion || '暂未出具' }}</p>
          </div>
        </div>
        <template #footer>
          <el-button @click="insDetailDialog = false">关闭</el-button>
        </template>
      </el-dialog>

      <!-- ============== 输液执行闭环弹窗（G14） ============== -->
      <el-dialog v-model="infusionDialog" title="输液执行闭环（开始 → 巡视 → 结束）" top="6vh" width="680px">
        <div v-if="infusionExec" class="mb-3 rounded border border-slate-200 bg-slate-50 p-3 text-sm">
          <span class="font-medium text-slate-800">{{ infusionExec.patientName }}</span>
          <span class="ml-2 text-xs text-slate-500">床 {{ infusionExec.bedNo || '' }} · {{ infusionExec.itemName }} · 第 {{
              infusionExec.execSeq
            }} 次</span>
          <el-tag :type="infusionPhase(infusionExec) === 'done' ? 'info' : infusionPhase(infusionExec) === 'running' ? 'success' : 'warning'" class="ml-2"
                  data-testid="g14-infusion-phase"
                  size="small">
            {{ INFUSION_PHASE_TEXT[infusionPhase(infusionExec)] }}
          </el-tag>
          <!-- 输注中才发现要控速（泵入/限滴速）也在这里补申请，不用退出去找菜单 -->
          <el-button v-perm="'asset:deviceRental:apply'" class="ml-2" size="small" @click="openDeviceRental(infusionExec)">
            申请输液泵
          </el-button>
        </div>

        <div class="grid grid-cols-1 gap-3 md:grid-cols-3">
          <!-- ① 开始 -->
          <div class="rounded border border-slate-200 p-3" data-testid="g14-infusion-start">
            <p class="mb-2 text-sm font-medium text-slate-700">① 开始输注</p>
            <template v-if="infusionExec && !infusionExec.infusionStartTime">
              <el-input-number v-model="infusionDripRate" :max="300" :min="1" controls-position="right"
                               placeholder="滴速" style="width: 100%"/>
              <el-button v-perm="orderPerm('edit')" class="mt-2 !w-full" data-testid="g14-do-start" type="primary"
                         @click="doStartInfusion">开始输注
              </el-button>
            </template>
            <p v-else class="text-xs text-slate-500" data-testid="g14-started-at">
              {{
                infusionExec?.infusionStartTime ? `已于 ${String(infusionExec.infusionStartTime).replace('T', ' ').slice(0, 16)} 开始（${infusionExec.dripRate ?? ''} 滴/分）` : ''
              }}
            </p>
          </div>
          <!-- ② 巡视 -->
          <div class="rounded border border-slate-200 p-3" data-testid="g14-infusion-round">
            <p class="mb-2 text-sm font-medium text-slate-700">② 巡视</p>
            <template v-if="infusionExec && infusionExec.infusionStartTime && !infusionExec.infusionEndTime">
              <el-input-number v-model="infusionForm.dripRate" :max="300" :min="1" controls-position="right"
                               placeholder="当前滴速（滴/分）" style="width: 100%"/>
              <el-input-number v-model="infusionForm.remainingVolume" :max="5000" :min="0" class="mt-2"
                               controls-position="right" placeholder="余量 ml" style="width: 100%"/>
              <el-input v-model="infusionForm.remark" class="mt-2" placeholder="穿刺部位/局部情况"/>
              <el-button v-perm="orderPerm('edit')" class="mt-2 !w-full" data-testid="g14-do-round" type="primary"
                         @click="doInfusionRound">记录巡视
              </el-button>
            </template>
            <p v-else class="text-xs text-slate-400">{{
                infusionExec?.infusionEndTime ? '该袋已结束' : '先「开始输注」再巡视'
              }}</p>
          </div>
          <!-- ③ 结束 -->
          <div class="rounded border border-slate-200 p-3" data-testid="g14-infusion-finish">
            <p class="mb-2 text-sm font-medium text-slate-700">③ 结束输注</p>
            <template v-if="infusionExec && infusionExec.infusionStartTime && !infusionExec.infusionEndTime">
              <el-radio-group v-model="infusionForm.adverseFlag">
                <el-radio :value="0">无不良反应</el-radio>
                <el-radio :value="1">有不良反应</el-radio>
              </el-radio-group>
              <el-input v-if="infusionForm.adverseFlag === 1" v-model="infusionForm.adverseNote" :rows="2"
                        class="mt-2"
                        placeholder="不良反应描述（必填，事后追溯的起点）" type="textarea"/>
              <el-button v-perm="orderPerm('edit')" class="mt-2 !w-full" data-testid="g14-do-finish" type="warning"
                         @click="doFinishInfusion">结束输注
              </el-button>
            </template>
            <p v-else class="text-xs text-slate-500" data-testid="g14-finished-at">
              {{
                infusionExec?.infusionEndTime ? `已于 ${String(infusionExec.infusionEndTime).replace('T', ' ').slice(0, 16)} 结束${infusionExec.adverseFlag === 1 ? '（有不良反应：' + (infusionExec.adverseNote || '') + '）' : '（无不良反应）'}` : ''
              }}
            </p>
          </div>
        </div>

        <div class="mt-4">
          <p class="mb-2 text-sm font-medium text-slate-700">巡视记录（时间升序，共 {{ infusionRounds.length }} 条）</p>
          <el-timeline v-if="infusionRounds.length" data-testid="g14-rounds">
            <el-timeline-item v-for="r in infusionRounds" :key="r.id"
                              :timestamp="String(r.roundTime || '').replace('T', ' ').slice(0, 16)">
              <span v-if="r.dripRate" class="text-sm text-slate-700">{{ r.dripRate }} 滴/分</span>
              <span v-if="r.remainingVolume != null" class="ml-2 text-sm text-slate-700">余 {{
                  r.remainingVolume
                }} ml</span>
              <span class="ml-2 text-xs text-slate-400">{{ r.roundNurseName || '' }} {{ r.remark || '' }}</span>
            </el-timeline-item>
          </el-timeline>
          <div v-else class="py-3 text-center text-sm text-slate-400">暂无巡视记录</div>
        </div>
      </el-dialog>

      <!-- ============== 开立 / 修改医嘱弹窗 ============== -->
      <el-dialog v-model="openDialog"
                 :title="isEditing ? '修改医嘱' : '开立住院医嘱'"
                 top="6vh" width="1000px">
        <el-form label-width="90px">
          <div class="grid grid-cols-1 gap-x-4 md:grid-cols-3">
            <el-form-item label="医嘱类型">
              <el-select v-model="form.orderType" :disabled="isEditing" class="!w-full" data-testid="p1-form-type">
                <el-option v-for="t in orderTypeMap" :key="t.value" :label="t.label" :value="t.value"/>
              </el-select>
            </el-form-item>
            <el-form-item label="加急">
              <el-select v-model="form.isUrgent" :disabled="isEditing" class="!w-full">
                <el-option :value="0" label="普通"/>
                <el-option :value="1" label="加急"/>
              </el-select>
            </el-form-item>
            <el-form-item label="组套号">
              <el-input v-model="form.orderGroup" :disabled="isEditing" placeholder="留空由系统生成；同一组套同起同停"/>
            </el-form-item>
            <el-form-item label="开始时间">
              <el-date-picker
                  v-model="form.startTime"
                  :disabled="isEditing"
                  class="!w-full"
                  placeholder="留空取当前时间"
                  type="datetime"
                  value-format="YYYY-MM-DD HH:mm:ss"
              />
            </el-form-item>
            <el-form-item label="计划结束">
              <el-date-picker
                  v-model="form.planEndTime"
                  class="!w-full"
                  placeholder="长期医嘱可留空"
                  type="datetime"
                  value-format="YYYY-MM-DD HH:mm:ss"
              />
            </el-form-item>
            <el-form-item label="备注">
              <el-input v-model="form.remark" placeholder="选填"/>
            </el-form-item>
          </div>

          <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
            <span class="text-sm font-medium text-slate-700">医嘱明细</span>
            <div class="flex flex-wrap items-center gap-2">
              <!-- 模板只服务医生：后端模板接口要 ipd:order:*，护士挂上入口也只会拿到 403 -->
              <template v-if="!isNurse">
                <!-- 单选即套用（不做"选中再点确定"两步）。价格按现价重取，开始时间与加急不由模板决定。 -->
                <el-select
                    v-if="!isEditing"
                    v-model="applyTemplateId"
                    :fit-input-width="false"
                    :loading="templateLoading"
                    class="!w-60"
                    clearable
                    data-testid="p1-apply-template"
                    filterable
                    placeholder="套用我的模板"
                    size="small"
                    @change="applyTemplate"
                >
                  <el-option v-for="t in templateOptions" :key="t.id" :label="t.templateName" :value="String(t.id)">
                    <span>{{ t.templateName }}</span>
                    <span class="float-right text-xs text-slate-400">{{ t.itemCount }} 条 · {{ t.orderTypeText }}</span>
                  </el-option>
                  <template #empty>
                    <div class="px-3 py-2 text-xs text-slate-400">还没有模板：填好下面的明细后点「另存为模板」</div>
                  </template>
                </el-select>
                <!-- 科室/全院组套：个人模板下拉只出本人建的，共享组套走这里（与模板互斥，后套的覆盖明细） -->
                <el-select
                    v-if="!isEditing"
                    v-model="applyOrderSetId"
                    v-perm="'ipd:orderSet:list'"
                    :fit-input-width="false"
                    :loading="orderSetLoading"
                    class="!w-52"
                    clearable
                    data-testid="p1-apply-order-set"
                    filterable
                    placeholder="套用组套"
                    size="small"
                    @change="applyOrderSet"
                    @visible-change="(v) => { if (v && !orderSetOptions.length) loadOrderSetOptions() }"
                >
                  <el-option v-for="s in orderSetOptions" :key="s.id" :label="s.templateName" :value="String(s.id)">
                    <span>{{ s.templateName }}</span>
                    <span class="float-right text-xs text-slate-400">{{ s.itemCount }} 条 · {{ s.scopeText }}</span>
                  </el-option>
                  <template #empty>
                    <div class="px-3 py-2 text-xs text-slate-400">没有可套用的组套</div>
                  </template>
                </el-select>
                <el-button v-if="!isEditing" v-perm="'ipd:order:list'" :icon="Collection" data-testid="p1-template-manager"
                           size="small" @click="openTemplateManager">
                  模板管理
                </el-button>
                <el-button v-perm="'ipd:order:add'" data-testid="p1-save-template" size="small" @click="saveAsTemplate">
                  另存为模板
                </el-button>
              </template>
              <el-button v-if="!isEditing" :icon="Plus" plain size="small" type="primary" @click="addItem">加一条
              </el-button>
            </div>
          </div>

          <div v-for="(item, idx) in form.items" :key="idx"
               class="mb-3 rounded border border-slate-200 bg-slate-50 p-3">
            <div class="grid grid-cols-2 gap-x-3 gap-y-2 md:grid-cols-4">
              <el-form-item class="!mb-0" label="类别" label-width="56px">
                <el-select v-model="item.orderClass" class="!w-full" data-testid="p1-item-class"
                           @change="onClassChange(idx)">
                  <el-option v-for="c in orderClassMap" :key="c.value" :label="c.label" :value="c.value"/>
                </el-select>
              </el-form-item>
              <!-- 项目：有字典的类别（药品/检查/检验）给可搜索下拉，选中自动带出编码/规格/单位/单价；
                   无字典的类别（治疗/护理/手术/输血/监护/其他/临床营养）退回手输，但保留同一 testid 便于验证。
                   item.manual：套用模板时该编码在字典里已查不到（下架），也走手输 ——
                   否则下拉因为值匹配不到任何选项会显示成空白，医生看不见项目名却把旧名提交上去。
                   ⚠ v-model 绑的是**选中项 id**（字符串），不是 itemCode —— 两者若混用，下拉会
                   因为"值匹配不到任何选项"而回显原始 id。itemCode 由 pickDictItem 回填。 -->
              <el-form-item class="!mb-0 md:col-span-2" label="项目" label-width="56px">
                <el-select
                    v-if="optionsOfClass(item.orderClass).length && !item.manual"
                    v-model="item.dictId"
                    :fit-input-width="false"
                    :loading="dictLoading"
                    class="!w-full"
                    clearable
                    data-testid="p1-item-name"
                    filterable
                    placeholder="搜索并选择项目（可输入名称筛选）"
                    @change="(v: string) => pickDictItem(idx, v)"
                >
                  <el-option
                      v-for="o in optionsOfClass(item.orderClass)"
                      :key="o.id"
                      :label="o.drugName || o.itemName"
                      :value="String(o.id)"
                  >
                    <span>{{ o.drugName || o.itemName }}</span>
                    <span class="float-right text-xs text-slate-400">
                    {{ o.specification || o.spec || '' }}
                    <template v-if="o.retailPrice != null || o.price != null"> ¥{{
                        o.retailPrice ?? o.price
                      }}</template>
                  </span>
                  </el-option>
                </el-select>
                <el-input v-else v-model="item.itemName" :placeholder="item.manual ? '项目名称（字典里已查不到该编码，请核对或改用下拉重选）' : '项目/药品名称（必填，本类别无字典，手工录入）'"
                          data-testid="p1-item-name"/>
              </el-form-item>
              <el-form-item class="!mb-0" label="编码" label-width="56px">
                <el-input v-model="item.itemCode" placeholder="选项目自动带出"/>
              </el-form-item>
              <el-form-item class="!mb-0" label="规格" label-width="56px">
                <el-input v-model="item.spec" placeholder="如 1.0g"/>
              </el-form-item>
              <el-form-item class="!mb-0" label="单位" label-width="56px">
                <el-input v-model="item.unit" placeholder="支/次"/>
              </el-form-item>
              <el-form-item class="!mb-0" label="剂量" label-width="56px">
                <el-input v-model="item.dosage" placeholder="药品必填"/>
              </el-form-item>
              <!-- 剂量单位/途径/频次：口径单点在 lib/drugUsage.js（sql/142 起从字典读，读不到用内置候选） -->
              <el-form-item class="!mb-0" label="剂量单位" label-width="76px">
                <el-select v-model="item.dosageUnit" allow-create class="!w-full" clearable filterable
                           placeholder="g/ml">
                  <el-option v-for="u in dosageUnitOptions" :key="u" :label="u" :value="u"/>
                </el-select>
              </el-form-item>
              <el-form-item class="!mb-0" label="途径" label-width="56px">
                <el-select v-model="item.route" allow-create class="!w-full" clearable filterable
                           placeholder="口服/静滴">
                  <el-option v-for="r in routeOptions" :key="r" :label="r" :value="r"/>
                </el-select>
              </el-form-item>
              <el-form-item class="!mb-0" label="频次" label-width="56px">
                <el-select v-model="item.frequency" allow-create class="!w-full" clearable filterable
                           placeholder="qd/bid">
                  <el-option v-for="f in frequencyOptions" :key="f.value" :label="f.label" :value="f.value"/>
                </el-select>
              </el-form-item>
              <el-form-item class="!mb-0" label="数量" label-width="56px">
                <el-input v-model="item.quantity"/>
              </el-form-item>
              <el-form-item class="!mb-0" label="单价" label-width="56px">
                <el-input v-model="item.price" data-testid="p1-item-price" placeholder="选项目自动带出，可改"/>
              </el-form-item>
              <div class="flex items-center">
                <el-button v-if="!isEditing" :icon="Delete" link type="danger" @click="removeItem(idx)">删除本行
                </el-button>
                <span v-else class="text-xs text-slate-400">修改只改这一条</span>
              </div>
            </div>
          </div>

          <!-- 字典选择、剂量/途径必填、修改后重签等规则由表单校验与后端硬校验兜底，不在界面堆说明文案 -->
        </el-form>
        <template #footer>
          <el-button v-perm="orderPerm('add')" :loading="saving" data-testid="p1-submit-order" type="primary"
                     @click="submitOrder">
            {{ isEditing ? '保存修改' : '提交医嘱' }}
          </el-button>
          <el-button @click="openDialog = false">取消</el-button>
        </template>
      </el-dialog>

      <!-- ============== 医嘱模板管理（医生个人） ============== -->
      <el-dialog v-model="templateDialog" title="我的医嘱模板" top="8vh" width="900px">
        <div class="mb-3 flex flex-wrap items-center gap-3">
          <el-input
              v-model="templateQuery.keyword"
              :prefix-icon="Search"
              class="!w-64"
              clearable
              data-testid="p1-template-search"
              placeholder="模板名称 / 适用场景"
              size="small"
              @keyup.enter="templateQuery.pageNum = 1; loadTemplatePage()"
          />
          <el-button size="small" type="primary" @click="templateQuery.pageNum = 1; loadTemplatePage()">查询</el-button>
        </div>

        <el-table
            ref="templateTableRef"
            v-loading="templateLoading"
            :data="templateRows"
            border
            data-testid="p1-template-table"
            row-key="id"
            style="width: 100%"
        >
          <el-table-column type="expand">
            <template #default="{ row }">
              <div class="px-6 py-2">
                <p v-if="previewTemplateId !== String(row.id)" class="text-xs text-slate-400">
                  点上方「明细」加载模板项目</p>
                <template v-else>
                  <p v-if="!previewItems.length" class="text-xs text-slate-400">没有明细</p>
                  <el-table v-else :data="previewItems" border max-height="220" size="small" style="width: 100%">
                    <el-table-column label="类别" width="80">
                      <template #default="scope"><span class="text-xs">{{ scope.row.orderClassText }}</span></template>
                    </el-table-column>
                    <el-table-column label="项目" min-width="200">
                      <template #default="scope">
                        <div class="text-sm text-slate-800">{{ scope.row.itemName }}</div>
                        <div class="text-xs text-slate-400">{{
                            scope.row.itemCode || '无编码'
                          }}{{ scope.row.spec ? ' · ' + scope.row.spec : '' }}
                        </div>
                      </template>
                    </el-table-column>
                    <el-table-column label="用法" min-width="180">
                      <template #default="scope">
                      <span class="text-xs text-slate-600">
                        {{ scope.row.dosage ? scope.row.dosage + (scope.row.dosageUnit || '') : '' }}
                        {{ scope.row.route || '' }} {{ scope.row.frequency || '' }}
                        × {{ scope.row.quantity ?? 1 }}{{ scope.row.unit || '' }}
                      </span>
                      </template>
                    </el-table-column>
                    <el-table-column align="right" label="参考价" width="100">
                      <template #default="scope"><span class="text-xs">{{ fmtMoney(scope.row.price) }}</span></template>
                    </el-table-column>
                  </el-table>
                </template>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="模板名称" min-width="180" prop="templateName"/>
          <el-table-column align="center" label="类型" width="90">
            <template #default="{ row }">
              <el-tag :type="row.orderType === 1 ? 'primary' : 'info'" effect="plain" size="small">{{
                  row.orderTypeText
                }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column align="center" label="条数" prop="itemCount" width="70"/>
          <el-table-column label="适用场景 / 备注" min-width="180">
            <template #default="{ row }"><span class="text-xs text-slate-500">{{ row.remark || '' }}</span></template>
          </el-table-column>
          <el-table-column label="创建时间" width="140">
            <template #default="{ row }"><span class="text-xs">{{ fmtTime(row.createTime) }}</span></template>
          </el-table-column>
          <el-table-column fixed="right" label="操作" width="170">
            <template #default="{ row }">
              <el-button :icon="previewTemplateId === String(row.id) ? Operation : View" link type="primary" @click="toggleTemplatePreview(row)">
                {{ previewTemplateId === String(row.id) ? '收起' : '明细' }}
              </el-button>
              <el-button :icon="CopyDocument" v-perm="'ipd:order:add'" link type="primary"
                         @click="applyTemplate(String(row.id))">套用
              </el-button>
              <el-button :icon="Delete" v-perm="'ipd:order:delete'" link type="danger" @click="removeTemplate(row)">删除
              </el-button>
            </template>
          </el-table-column>
          <template #empty>
            <div class="py-6 text-sm text-slate-400">还没有模板。在「开立医嘱」里填好明细后点「另存为模板」即可。</div>
          </template>
        </el-table>
        <div class="mt-3 flex justify-end">
          <el-pagination
              v-model:current-page="templateQuery.pageNum"
              v-model:page-size="templateQuery.pageSize"
              :page-sizes="PAGE_SIZES"
              :total="templateTotal"
              layout="total, sizes, prev, pager, next"
              @size-change="loadTemplatePage"
              @current-change="loadTemplatePage"
          />
        </div>
        <template #footer>
          <span class="mr-3 text-xs text-slate-400">「套用」会把明细灌进开立弹窗，价格按当前字典价重取</span>
          <el-button type="primary" @click="templateDialog = false">关闭</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- 出院：assess=签评估 + 写出院记录 + 开证明；full=连「确认出院」一起办（只给主管医师/科主任） -->
    <InpatientDischargeEdit
        v-model="dischargeAssessVisible"
        :row="dischargeAssessRow"
        :employees="[]"
        :mode="dischargeMode"
        @saved="refreshAll"
    />

    <!-- 病案首页：出院前由主管医生填写（诊断/手术/费用），科主任审核；归档后页面只读 -->
    <InpatientSummaryEdit v-model="summaryVisible" :id="summaryAdmissionId" @saved="refreshAll"/>

    <!-- 病危/病重通知：当前患者上下文弹框（与住院病历工作台共用） -->
    <CriticalNoticePanel v-model="noticePanelVisible" :admission-id="admissionId" @changed="refreshAll"/>

    <!-- 入院 24h 内选路径入径：只登记在径，不生成医嘱、不拦开单 -->
    <el-dialog v-model="enrollDlgVisible" title="选择临床路径入径" width="560px">
      <el-form label-width="90px">
        <el-form-item label="患者">
          <span class="text-slate-800">{{ currentAdmission?.patientName || '' }}</span>
          <span class="ml-2 text-xs text-slate-400">{{ currentAdmission?.admissionNo || admissionId }}</span>
        </el-form-item>
        <el-form-item label="路径模板">
          <el-select v-model="enrollForm.pathwayId" :fit-input-width="false" class="w-full" filterable
                     placeholder="输入病种名称检索（默认本科室模板）" data-testid="cp-ws-pathway-select">
            <el-option v-for="p in enrollPathways" :key="p.id"
                       :label="enrollOptionLabel(p)" :value="p.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="入径日期">
          <el-date-picker v-model="enrollForm.enrollDate" class="w-full" placeholder="入径日期"
                          type="date" value-format="YYYY-MM-DD"/>
        </el-form-item>
        <el-form-item label="知情同意" required>
          <el-checkbox v-model="enrollForm.consentSigned" data-testid="cp-ws-consent">已告知患者并签署《临床路径知情同意书》</el-checkbox>
        </el-form-item>
        <div v-if="enrollAdmitHint" :class="enrollAdmitHint.tone" class="pl-[90px] -mt-2 pb-1 text-xs"
             data-testid="cp-ws-admit-hint">
          {{ enrollAdmitHint.text }}
        </div>
      </el-form>
      <template #footer>
        <el-button @click="enrollDlgVisible = false">取消</el-button>
        <el-button :disabled="!enrollForm.pathwayId || !enrollForm.consentSigned" :loading="enrolling" type="primary"
                   @click="submitEnroll">
          确认入径
        </el-button>
      </template>
    </el-dialog>

    <!-- 不入径原因登记：一次住院未入径时登记原因（与在径互斥），供不入径率统计 -->
    <el-dialog v-model="noEnrollDlgVisible" :title="pathNoEnroll ? '修改不入径原因' : '登记不入径原因'" width="480px">
      <el-form label-width="90px">
        <el-form-item label="患者">
          <span class="text-slate-800">{{ currentAdmission?.patientName || '' }}</span>
          <span class="ml-2 text-xs text-slate-400">{{ currentAdmission?.admissionNo || admissionId }}</span>
        </el-form-item>
        <el-form-item label="原因类型" required>
          <el-select v-model="noEnrollForm.reasonType" :fit-input-width="false" class="w-full"
                     data-testid="cp-ws-noenroll-reason" placeholder="选择不入径原因">
            <el-option v-for="d in noEnrollReasonDict" :key="d.dictValue" :label="d.dictLabel"
                       :value="Number(d.dictValue)"/>
          </el-select>
        </el-form-item>
        <el-form-item label="原因说明">
          <el-input v-model="noEnrollForm.reason" :rows="3" data-testid="cp-ws-noenroll-text" maxlength="200"
                    placeholder="选「其他」时必填" show-word-limit type="textarea"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="noEnrollDlgVisible = false">取消</el-button>
        <el-button :disabled="!noEnrollForm.reasonType" :loading="noEnrollSaving" data-testid="cp-ws-noenroll-submit"
                   type="primary" @click="submitNoEnroll">
          保存
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import {computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {CircleCheck, Collection, Delete, Document, Plus, Refresh, RefreshLeft, Search, Select, Tickets, Warning, CopyDocument, Operation, View, FirstAidKit, DArrowRight, VideoPlay, CircleClose, VideoPause, Edit} from '@element-plus/icons-vue';
import {getInpatientListPage, getMyDeptInpatientListPage} from '@/api/inpatient';
import {getPatientFullDetail} from '@/api/patient';
import {getInspectionRecordListPage, getLaboratoryDetail, getLaboratoryRecordListPage} from '@/api/medicaltech';
import PatientDetailDialog from '@/components/his/PatientDetailDialog.vue';
import DeviceRentalApplyDialog from '@/components/his/DeviceRentalApplyDialog.vue';
import DeviceRentalReturnDialog from '@/components/his/DeviceRentalReturnDialog.vue';
import InpatientDischargeEdit from '@/views/inpatient/InpatientDischargeEdit.vue';
import InpatientSummaryEdit from '@/views/inpatient/InpatientSummaryEdit.vue';
import CriticalNoticePanel from '@/views/critical/CriticalNoticePanel.vue';
import {getDrugSelectList, getInspectionSelectList, getLaboratorySelectList, getUserInfo} from '@/api/system';
import {patientAgeText, patientGenderText} from '@/lib/patientGender';
import {DICT_TYPE, loadDictDataMap} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {dosageUnitOptions, frequencyOptions, loadOrderUsageOptions, routeOptions} from '@/lib/drugUsage';
import {ORDER_CLASS_OPTIONS} from '@/lib/orderItemDict';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {hasPerm} from '@/lib/perm';
import {CHIEF_DOCTOR_ROLE, DISCHARGE_ROLES, hasAnyRole} from '@/lib/inpatientOps';
import {
  addInfusionRound,
  cancelInpatientOrder,
  completeOrderExec,
  deleteOrderTemplateById,
  finishInfusion,
  getInfusionRounds,
  getInpatientOrderListPage,
  getInpatientOrderPendingExecCount,
  getInpatientOrderPendingVerifyCount,
  getOrderExecList,
  getOrderExecPendingList,
  getOrderSetDetailById,
  getOrderSetSelectList,
  getOrderTemplateById,
  getOrderTemplateListPage,
  getOrderTemplateSelectList,
  saveInpatientOrder,
  startInfusion,
  stopInpatientOrder,
  upsertOrderTemplate,
  verifyInpatientOrder,
} from '@/api/inpatientOrder';
import {enrollUpsert, getActiveEnrollByAdmission, getActivePathwayList, getNoEnrollByAdmission, listAdmissionsForEnroll, noEnrollUpsert, pathwayOrderCheck, varianceUpsert} from '@/api/pathway';

const props = defineProps({
  mode: {type: String, required: false, default: 'doctor'}
});
const isNurse = computed(() => props.mode === 'nurse');
const currentRole = localStorage.getItem('currentRole') || '';
// 系统管理员没有挂科室：左栏退回全院在院患者，否则进医生站永远空列表、连出院评估都看不到
const isAdmin = computed(() => (localStorage.getItem('currentRole') || '') === '10012');
const admissionListTitle = computed(() => {
  if (isNurse.value) return '本病区在院患者';
  if (showScopeSwitch.value && admissionScope.value === 'MINE') return '我/本组的在院患者';
  return currentRole === CHIEF_DOCTOR_ROLE ? '本科室在院患者' : '我的在院患者';
});
const admissionEmptyText = computed(() => {
  if (isNurse.value) return '本病区暂无在院患者';
  if (showScopeSwitch.value && admissionScope.value === 'MINE') return '本组暂无在院患者，可切到「本科室」查看';
  return currentRole === CHIEF_DOCTOR_ROLE ? '本科室暂无在院患者' : '暂无主管或同组患者';
});
/** 科主任可以「只看自己的人 / 看全科」，其他医师岗固定按主管关系，护士站按病区 */
const showScopeSwitch = computed(() => !isNurse.value && currentRole === CHIEF_DOCTOR_ROLE);
const admissionScope = ref('MINE');
/** 这一行是不是本人主管（科主任按科室子树看全科时，用来把自己的人挑出来） */
const myEmployeeId = String(localStorage.getItem('employeeId') || '');
const isMine = (a) => !!myEmployeeId && !!a?.doctorId && String(a.doctorId) === myEmployeeId;
// 只有「校对/执行」按 mode 切码：护士站用 ipd:nurse:edit（后端 /verify、/exec/complete 两侧都认）。
// 开立、停止、作废是医生动作，码固定 ipd:order:*——历史上把它们映射成 ipd:nurse:edit，
// 护士点了必 403（护士站没有 ipd:order:edit，两个码不是一回事）。
const orderPerm = (action) => {
  if (action === 'edit')
    return isNurse.value ? 'ipd:nurse:edit' : 'ipd:order:edit';
  return `ipd:order:${action}`;
};
// ---------------- 基础数据 ----------------
const rootRef = ref(null);
const workspaceH = ref(0);
const measureWorkspace = () => {
  const el = rootRef.value;
  if (!el)
    return;
  const top = el.getBoundingClientRect().top;
  // 24 = main 的下内边距（p-6）；480 兜底：视口太矮时宁可出整页滚动条，也不把表格压成一条缝
  workspaceH.value = Math.max(480, window.innerHeight - top - 24);
};
const admissions = ref([]);
const admissionId = ref('');
const currentAdmission = ref(null);
// 后端按主管/医疗组/科主任计算 writable；旧响应没有该字段时不前置隐藏，写操作仍由后端兜底。
const canWriteCurrentOrders = computed(() => !isNurse.value && !isAdmin.value
  && currentAdmission.value?.writable !== false);
const dischargeAssessVisible = ref(false);
const dischargeAssessRow = ref(null);
/** assess=只签评估与文书；full=连确认出院一起办 */
const dischargeMode = ref('assess');
/**
 * 出院办理的归属闸：岗位必须是医师岗（医生/急诊医生/科主任），且是本患者的主管医师。
 * 科主任可代本科室任何患者；老数据没登记入院医生（doctorId 空）判不了归属，放行交后端兜。
 */
const dischargeConfirmBlockReason = computed(() => {
  const a = currentAdmission.value;
  if (!a) return '未选择患者';
  if (currentRole === CHIEF_DOCTOR_ROLE) return '';
  const mine = String(localStorage.getItem('employeeId') || '');
  if (!a.doctorId || !mine) return '';
  return String(a.doctorId) === mine ? '' : `仅该患者的主管医师（${a.doctorName || '—'}）或科主任可办理出院`;
});
const canConfirmDischarge = computed(() => !isNurse.value && !isAdmin.value
  && currentAdmission.value
  && hasAnyRole(currentRole, DISCHARGE_ROLES)
  && !dischargeConfirmBlockReason.value);
const openDischargeAssess = () => {
  const a = currentAdmission.value;
  if (!a)
    return;
  dischargeAssessRow.value = {
    id: a.admissionId,
    admissionId: a.admissionId,
    patientName: a.patientName,
    admissionNo: a.admissionNo,
    mainDiagnosisName: a.mainDiagnosisName || a.diagnosis,
  };
  dischargeMode.value = 'assess';
  dischargeAssessVisible.value = true;
};
const openDischargeConfirm = () => {
  const a = currentAdmission.value;
  if (!a)
    return;
  dischargeAssessRow.value = {
    id: a.admissionId,
    admissionId: a.admissionId,
    patientName: a.patientName,
    admissionNo: a.admissionNo,
    mainDiagnosisName: a.mainDiagnosisName || a.diagnosis,
  };
  dischargeMode.value = 'full';
  dischargeAssessVisible.value = true;
};

// 病案首页（含诊断明细、手术操作）是主管医生录、科主任审核的临床作业：
// 护士站只办入出院，系统管理员只读（后端 InpatientController.saveSummary 同口径兜底）。
const summaryVisible = ref(false);
const summaryAdmissionId = computed(() => currentAdmission.value?.admissionId || null);
const canEditSummary = computed(() => !isNurse.value && !isAdmin.value && hasPerm('ipd:inpatient:edit'));
const openSummary = () => {
  if (!currentAdmission.value)
    return;
  summaryVisible.value = true;
};
const admissionKeyword = ref('');
const admissionLoading = ref(false);
const admissionTotal = ref(0);
/** 左栏单次拉取上限。超出时页面显式提示「仅显示前 N 人」，不静默截断 */
const ADMISSION_PAGE_SIZE = 200;
const myDeptId = ref('');
const orderTypeMap = [
  {value: 1, label: '长期'},
  {value: 2, label: '临时'},
];
const orderClassMap = ORDER_CLASS_OPTIONS;
const orderStatusMap = [
  {value: 1, label: '待校对'}, {value: 2, label: '已校对'}, {value: 3, label: '执行中'},
  {value: 4, label: '已完成'}, {value: 5, label: '已停止'}, {value: 6, label: '已作废'},
];
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '');
/** 医嘱来源标签底色（文案一律走后端字典 sourceText，前端不另存一份码值文案） */
const sourceTagType = (source) => (source === 2 ? 'warning' : source === 3 ? 'success' : 'primary');
const fmtMoney = (v) => (v === null || v === undefined ? '' : `¥${Number(v).toFixed(2)}`);
const statusTagType = (s) => {
  if (s === 1)
    return 'danger';
  if (s === 2)
    return 'warning';
  if (s === 3)
    return 'primary';
  if (s === 4)
    return 'success';
  if (s === 5)
    return 'info';
  return 'info';
};
const fmtDate = (v) => (v ? String(v).replace('T', ' ').slice(0, 10) : '');
/** 当前登录员工的科室：只用于空态提示；真正的过滤在后端按登录态做 */
const loadMyDept = async () => {
  try {
    const res = await getUserInfo();
    myDeptId.value = res.data?.deptId ? String(res.data.deptId) : '';
  } catch (error) {
    console.warn('获取当前用户科室失败:', error);
  }
};
const loadAdmissions = async () => {
  admissionLoading.value = true;
  try {
    const loadPage = isAdmin.value ? getInpatientListPage : getMyDeptInpatientListPage;
    const res = await loadPage({
      admitStatus: 1,
      patientName: admissionKeyword.value.trim() || undefined,
      // 只有科主任这档后端认 scope（MINE/DEPT），其他岗位传了也走各自固定口径
      scope: showScopeSwitch.value ? admissionScope.value : undefined,
      pageNum: 1,
      pageSize: ADMISSION_PAGE_SIZE,
    });
    admissions.value = (res.data?.records || []);
    admissionTotal.value = Number(res.data?.total ?? 0);
    // 左右必须一致：当前选中的患者已不在列表里（换范围 / 改关键字）就落到第一条，列表为空则清空选中
    const stillIn = admissions.value.some(a => String(a.admissionId) === admissionId.value);
    if (!stillIn) {
      const first = admissions.value[0] || null;
      admissionId.value = first ? String(first.admissionId) : '';
      currentAdmission.value = first;
    }
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    admissionLoading.value = false;
  }
};
const selectAdmission = async (a) => {
  if (String(a.admissionId) === admissionId.value)
    return;
  admissionId.value = String(a.admissionId);
  currentAdmission.value = a;
  await handleAdmissionChange();
};
const searchAdmissions = async () => {
  await loadAdmissions();
  await handleAdmissionChange();
};
// ---------------- 患者上下文横幅（真 HIS：床号/住院号/天数/主治/过敏常驻页头，不开弹框也要看得见） ----------------
const patientDialogVisible = ref(false);
/** 病危/病重通知患者上下文弹框（当前在院患者） */
const noticePanelVisible = ref(false);
/** 过敏史文本（展示口径走后端已脱敏的 getDetailById，前端不遮码） */
const allergyText = ref('');
/** 诊断口径：入院诊断优先，未录时用病案首页主要诊断，两者都没有才说「未录诊断」 */
const diagnosisText = computed(() => currentAdmission.value?.diagnosis || currentAdmission.value?.mainDiagnosisName || '未录诊断');
const loadAllergy = async (patientId) => {
  allergyText.value = '';
  if (!patientId)
    return;
  try {
    const res = await getPatientFullDetail(patientId);
    const d = res?.data;
    if (!d)
      return;
    const named = (d.allergies || []).map((a) => a.allergenName).filter(Boolean);
    allergyText.value = d.allergyHistory || (named.length ? `对 ${[...new Set(named)].join('、')} 过敏` : '');
  } catch (e) {
    // 过敏史只是横幅上的一行警示，拉不到不弹错、不挡医嘱主线
    console.warn('加载过敏史失败', e);
  }
};
const stats = ref({pendingVerify: 0, pendingExec: 0});
const loadStats = async () => {
  try {
    const [v, e] = await Promise.all([
      getInpatientOrderPendingVerifyCount(admissionId.value || undefined),
      getInpatientOrderPendingExecCount(admissionId.value || undefined),
    ]);
    stats.value = {pendingVerify: Number(v.data ?? 0), pendingExec: Number(e.data ?? 0)};
  } catch (error) {
    console.error('加载医嘱统计失败:', error);
  }
};
// ---------------- 检查 / 检验回报（仅医生站） ----------------
const recordStatusDict = ref({});
const insStatusText = (v) => dictLabelText(recordStatusDict.value[DICT_TYPE.INSPECTION_RECORD_STATUS], v);
const labStatusText = (v) => dictLabelText(recordStatusDict.value[DICT_TYPE.LABORATORY_RECORD_STATUS], v);
/** 状态色只看「报告出没出」：已出结果及之后是绿，已审核/已取消是灰，其余（登记~检测中）是进行中的蓝 */
const insTagType = (s) => ((s === 4 || s === 5 || s === 6) ? 'success' : s === 7 ? 'info' : 'primary');
const labTagType = (s) => ((s === 5 || s === 6 || s === 7) ? 'success' : s === 8 ? 'info' : 'primary');
const insRows = ref([]);
const insTotal = ref(0);
const insLoading = ref(false);
const insPagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
/** 当前展开查看的检查报告（表格里只放结论摘要，点「查看报告」出全文） */
const insDetail = ref(null);
const insDetailDialog = ref(false);
const labRows = ref([]);
const labTotal = ref(0);
const labLoading = ref(false);
const labPagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const labDetail = ref(null);
const labDetailDialog = ref(false);
const labDetailLoading = ref(false);
/** 回报按患者查：接口入参是 patientId（不是 admissionId），住院/门诊同一患者的历史回报都能捞到 */
const currentPatientId = computed(() => currentAdmission.value?.patientId || '');
const loadInsRows = async () => {
  if (isNurse.value)
    return;
  if (!currentPatientId.value) {
    insRows.value = [];
    insTotal.value = 0;
    return;
  }
  insLoading.value = true;
  try {
    const res = await getInspectionRecordListPage({
      patientId: currentPatientId.value,
      pageNum: insPagination.value.pageNum,
      pageSize: insPagination.value.pageSize,
    });
    insRows.value = (res.data?.records || []);
    insTotal.value = Number(res.data?.total ?? 0);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    insLoading.value = false;
  }
};
const loadLabRows = async () => {
  if (isNurse.value)
    return;
  if (!currentPatientId.value) {
    labRows.value = [];
    labTotal.value = 0;
    return;
  }
  labLoading.value = true;
  try {
    const res = await getLaboratoryRecordListPage({
      patientId: currentPatientId.value,
      pageNum: labPagination.value.pageNum,
      pageSize: labPagination.value.pageSize,
    });
    labRows.value = (res.data?.records || []);
    labTotal.value = Number(res.data?.total ?? 0);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    labLoading.value = false;
  }
};
/** 检验结果明细只在详情接口里（列表 VO 没有 results），所以点「查看报告」才发这个请求 */
const openLabDetail = async (row) => {
  labDetailDialog.value = true;
  labDetailLoading.value = true;
  labDetail.value = null;
  try {
    const res = await getLaboratoryDetail(row.id);
    labDetail.value = (res.data || null);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    labDetailLoading.value = false;
  }
};
// 检查的「检查所见 / 结论」列表接口就带回来了，不再多打一次详情
const openInsDetail = (row) => {
  insDetail.value = row;
  insDetailDialog.value = true;
};
// ---------------- 医嘱列表 ----------------
const activeTab = ref(isNurse.value ? 'verify' : 'order');
const orderLoading = ref(false);
const orders = ref([]);
const orderTotal = ref(0);
const orderQuery = ref({
  orderType: null,
  orderStatus: null,
  keyword: '',
});
const orderPagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const loadOrders = async () => {
  orderLoading.value = true;
  try {
    const res = await getInpatientOrderListPage({
      admissionId: admissionId.value || undefined,
      pageNum: orderPagination.value.pageNum,
      pageSize: orderPagination.value.pageSize,
      orderType: orderQuery.value.orderType ?? undefined,
      orderStatus: orderQuery.value.orderStatus ?? undefined,
      keyword: orderQuery.value.keyword || undefined,
    });
    orders.value = (res.data?.records || []);
    orderTotal.value = Number(res.data?.total ?? 0);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    orderLoading.value = false;
  }
};
const verifyLoading = ref(false);
const verifyRows = ref([]);
const verifyTotal = ref(0);
const verifyPagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const verifySelection = ref([]);
const loadVerifyRows = async () => {
  verifyLoading.value = true;
  try {
    const res = await getInpatientOrderListPage({
      admissionId: admissionId.value || undefined,
      pendingVerifyOnly: 1,
      pageNum: verifyPagination.value.pageNum,
      pageSize: verifyPagination.value.pageSize,
    });
    verifyRows.value = (res.data?.records || []);
    verifyTotal.value = Number(res.data?.total ?? 0);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    verifyLoading.value = false;
  }
};
const handleVerifySelection = (rows) => {
  verifySelection.value = rows;
};
const execLoading = ref(false);
const pendingRows = ref([]);
const execTotal = ref(0);
const pendingTotal = ref(0);
const pendingPagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const execSelection = ref([]);
const loadPendingRows = async () => {
  execLoading.value = true;
  try {
    const res = await getOrderExecPendingList({
      admissionId: admissionId.value || undefined,
      pageNum: pendingPagination.value.pageNum,
      pageSize: pendingPagination.value.pageSize,
    });
    pendingRows.value = (res.data?.records || []);
    pendingTotal.value = Number(res.data?.total ?? 0);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    execLoading.value = false;
  }
};
const handleExecSelection = (rows) => {
  execSelection.value = rows;
};
const logLoading = ref(false);
const logRows = ref([]);
const logPagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const logQuery = ref({execStatus: null});
const loadLogRows = async () => {
  logLoading.value = true;
  try {
    const res = await getOrderExecList({
      admissionId: admissionId.value || undefined,
      execStatus: logQuery.value.execStatus ?? undefined,
      pageNum: logPagination.value.pageNum,
      pageSize: logPagination.value.pageSize,
    });
    logRows.value = (res.data?.records || []);
    execTotal.value = Number(res.data?.total ?? 0);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    logLoading.value = false;
  }
};
const pathEnroll = ref(null);
const todayStr = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};
/** 未入径原因登记（与在径互斥；只在未在径时展示） */
const pathNoEnroll = ref(null);
const loadPathwayEnroll = async () => {
  pathEnroll.value = null;
  pathNoEnroll.value = null;
  if (isNurse.value || !admissionId.value)
    return;
  try {
    const res = await getActiveEnrollByAdmission(admissionId.value, {silent: true});
    pathEnroll.value = res?.data || null;
    if (!pathEnroll.value) {
      try {
        const ne = await getNoEnrollByAdmission(admissionId.value);
        pathNoEnroll.value = ne?.data || null;
      } catch (e2) {
        console.warn('加载不入径登记失败', e2);
      }
    }
  } catch (e) {
    // 路径横幅只是提示，拉不到不弹错、不挡医嘱主线
    console.warn('加载临床路径失败', e);
  }
};
/** 本路径日计划步骤（横幅 chip） */
const pathPlanSteps = computed(() => {
  const e = pathEnroll.value;
  if (!e)
    return [];
  return (e.steps || []).filter((s) => s.dayNo === e.currentDay);
});

// ---- 按路径开立：路径只提供「今天该做什么」的项目清单，医嘱仍由医生确认后开立 ----
/** 本次明细来自哪个路径日（`入径ID#路径日`，空=不是按路径开立），提交时映射成 source=4 */
const appliedPathDayKey = ref('');
/** 名称精确匹配（忽略空格）：路径步骤多数只写项目名不带编码，名称完全相等才算命中，绝不做模糊匹配药品 */
const findDictByName = (orderClass, name) => {
  const key = String(name || '').replace(/\s+/g, '');
  if (!key)
    return null;
  return optionsOfClass(orderClass)
      .find((o) => String(o.drugName || o.itemName || '').replace(/\s+/g, '') === key) || null;
};
/**
 * 按路径开立：把本路径日计划步骤回填成医嘱明细。
 * 只回填、不提交——剂量/途径/频次、加减项由医生按患者定，提交走的还是同一条开立接口。
 * 护理/评估/宣教/手术操作不是医嘱项目，只在提示里报数，不替医生编医嘱。
 */
/**
 * 从规格首段取默认单次剂量：`250ml/袋` → {dosage: 250, unit: 'ml'}，`1.0g/支` → {dosage: 1, unit: 'g'}。
 * 只取第一段、只认常见剂量单位；解析不出就留空让医生填，不给药品瞎编剂量。
 */
const parseSpecDose = (spec) => {
  const m = String(spec || '').match(/^\s*(\d+(?:\.\d+)?)\s*(mg|ml|ug|μg|g|IU|iu|片|粒|支|袋)/);
  return m ? {dosage: Number(m[1]), unit: m[2]} : {dosage: undefined, unit: ''};
};
const applyPathPlan = async () => {
  const enroll = pathEnroll.value;
  const steps = pathPlanSteps.value;
  if (!enroll || !steps.length) {
    ElMessage.warning('本路径日没有计划步骤');
    return;
  }
  if (isEditing.value) {
    ElMessage.warning('修改单条医嘱时不能按路径开立');
    return;
  }
  if (!dictLoaded.value)
    await loadOrderItemDicts();
  const rows = [];
  const manualNames = [];
  const unmapped = [];
  const notOrder = [];
  steps.forEach((s) => {
    const type = s.itemType ?? 1;
    // 先按字典认项目：铺底路径的 itemType 标注并不严格（血常规有的标成 5-病情评估），
    // 认项目只认字典。用药优先药品池；其余先检验再检查，最后才回落到药品池（如"氨溴索注射液"标成诊疗）
    const pools = type === 2 ? [1] : [3, 2, 1];
    let orderClass = 0;
    let hit = null;
    for (const cls of pools) {
      hit = findDictByCode(cls, s.itemCode) || findDictByName(cls, s.itemName);
      if (hit) {
        orderClass = cls;
        break;
      }
    }
    if (!hit) {
      if (type === 2) {
        // 用药项字典里没有：不猜规格价，按手输把路径写的名称带出来，用法由医生补
        manualNames.push(s.itemName);
        rows.push({ ...emptyItem(), manual: true, itemName: s.itemName });
      } else if (type === 4 || type === 5 || type === 6) {
        notOrder.push(s.itemName);
      } else {
        unmapped.push(s.itemName);
      }
      return;
    }
    const now = Number(hit.retailPrice ?? hit.price);
    const row = {
      ...emptyItem(),
      orderClass,
      dictId: String(hit.id),
      itemCode: hit.drugCode || hit.itemCode || '',
      itemName: hit.drugName || hit.itemName || s.itemName,
      spec: hit.specification || '',
      unit: hit.unit || '',
      price: Number.isFinite(now) ? now : undefined,
    };
    // 药品必须带单次剂量才能提交：按规格首段给个默认值（如 1 支），医生可改；
    // 检验/检查没有剂量概念，不填
    if (orderClass === 1) {
      const {dosage, unit} = parseSpecDose(hit.specification);
      row.dosage = dosage;
      row.dosageUnit = unit;
    }
    // 路径步骤的 content 是自然语言要求（"入院当日完成"），不解析成剂量/频次，留给医生按患者定
    rows.push(row);
  });
  if (!rows.length) {
    ElMessage.warning(`本路径日 ${steps.length} 项均非医嘱项目（护理/评估/宣教），需自行开立`);
    return;
  }
  openCreate();
  appliedPathDayKey.value = `${enroll.id}#${enroll.currentDay}`;
  form.value.items = rows;
  ElMessage.success(`已带出 D${enroll.currentDay} 计划 ${rows.length} 条医嘱，确认用法后提交`);
  const notes = [];
  if (manualNames.length)
    notes.push(`${manualNames.length} 条用药字典无此项目，已带名称待补用法`);
  if (unmapped.length)
    notes.push(`${unmapped.length} 项未匹配字典，需自行开立`);
  if (notOrder.length)
    notes.push(`${notOrder.length} 项护理/评估/宣教不入医嘱`);
  if (notes.length)
    ElMessage.warning(notes.join('；'));
};

// ---- 入院 24h 内选路径入径（主管医生在医生站完成，不再去质控页代录） ----
const enrollDlgVisible = ref(false);
const enrolling = ref(false);
const enrollPathways = ref([]);
const enrollAdmitCode = ref('');
const enrollForm = reactive({pathwayId: null, enrollDate: todayStr(), consentSigned: false});
/** 模板准入编码前缀是否命中患者入院诊断编码；模板未配置准入编码视为不限制 */
const enrollPrefixMatch = (p) => {
  if (!p?.icd10Prefix)
    return true;
  const code = String(enrollAdmitCode.value || '').trim().toUpperCase();
  if (!code)
    return false;
  return String(p.icd10Prefix).split(/[,，]/).map((s) => s.trim().toUpperCase()).filter(Boolean)
      .some((pre) => code.startsWith(pre));
};
const enrollOptionLabel = (p) => {
  const base = `${p.pathwayName} ${p.version}（${p.pathwayCode}）`;
  if (!p.icd10Prefix || !enrollAdmitCode.value)
    return base;
  return enrollPrefixMatch(p) ? `${base} ·符合准入` : base;
};
const enrollAdmitHint = computed(() => {
  const p = enrollPathways.value.find((x) => String(x.id) === String(enrollForm.pathwayId));
  if (!p || !p.icd10Prefix)
    return null;
  if (!enrollAdmitCode.value)
    return {text: '该患者入院诊断未填 ICD-10 编码，无法校验准入病种（入径时会被拒绝，请先补全入院诊断）', tone: 'text-amber-600'};
  return enrollPrefixMatch(p)
      ? {text: `入院诊断编码 ${enrollAdmitCode.value} 符合该模板准入病种`, tone: 'text-emerald-700'}
      : {text: `入院诊断编码 ${enrollAdmitCode.value} 不在该模板准入编码（${p.icd10Prefix}）内，不能入径`, tone: 'text-rose-600'};
});
const openEnrollDialog = async () => {
  enrollForm.pathwayId = null;
  enrollForm.enrollDate = todayStr();
  enrollForm.consentSigned = false;
  enrollAdmitCode.value = '';
  enrollDlgVisible.value = true;
  try {
    // 本科室模板优先；科室没有可用模板时退回全院，避免下拉空着没法入径
    const deptRes = myDeptId.value ? await getActivePathwayList({deptId: myDeptId.value}) : {data: []};
    let list = deptRes?.data || [];
    if (!list.length)
      list = (await getActivePathwayList({}))?.data || [];
    // 取该次住院的入院诊断编码（准入病种比对用；取不到不挡打开弹框）
    try {
      const kw = currentAdmission.value?.admissionNo || currentAdmission.value?.patientName || '';
      const cands = await listAdmissionsForEnroll({keyword: kw || undefined, limit: 20});
      const hit = (cands?.data || []).find((x) => String(x.admissionId) === String(admissionId.value));
      enrollAdmitCode.value = hit?.admitDiagnosisCode || '';
    } catch (e2) {
      console.warn('加载入院诊断编码失败', e2);
    }
    // 命中准入编码的模板排前面，医生优先选
    if (enrollAdmitCode.value) {
      list = [...list].sort((a, b) => Number(enrollPrefixMatch(b)) - Number(enrollPrefixMatch(a)));
    }
    enrollPathways.value = list;
  } catch (e) {
    console.error('加载路径模板失败', e);
    enrollPathways.value = [];
  }
};
const submitEnroll = async () => {
  if (!admissionId.value || !enrollForm.pathwayId)
    return;
  if (!enrollForm.consentSigned) {
    ElMessage.warning('请先确认已告知患者并签署临床路径知情同意书');
    return;
  }
  enrolling.value = true;
  try {
    // admissionId 是雪花串，按字符串下发由后端反序列化为 Long，前端不做 Number 转换（19 位会丢精度）
    const res = await enrollUpsert({
      admissionId: String(admissionId.value),
      pathwayId: enrollForm.pathwayId,
      enrollDate: enrollForm.enrollDate,
      consentSigned: 1,
      enrollSource: 1,
    });
    if (res.code === 200) {
      ElMessage.success('已入径，本日计划见页头横幅');
      enrollDlgVisible.value = false;
      await loadPathwayEnroll();
    }
  } catch (e) {
    console.error('入径失败', e);
  } finally {
    enrolling.value = false;
  }
};

// ---- 不入径原因登记（未入径时登记原因，与在径互斥） ----
const noEnrollDlgVisible = ref(false);
const noEnrollSaving = ref(false);
const noEnrollReasonDict = ref([]);
const noEnrollForm = reactive({reasonType: null, reason: ''});
const noEnrollReasonText = (v) => dictLabelText(noEnrollReasonDict.value, v);
const loadNoEnrollReasonDict = async () => {
  try {
    const m = await loadDictDataMap(DICT_TYPE.PATHWAY_NOENROLL_REASON);
    noEnrollReasonDict.value = m?.[DICT_TYPE.PATHWAY_NOENROLL_REASON] || [];
  } catch (e) {
    console.error('加载不入径原因字典失败', e);
  }
};
const openNoEnrollDialog = () => {
  noEnrollForm.reasonType = pathNoEnroll.value?.reasonType ?? null;
  noEnrollForm.reason = pathNoEnroll.value?.reason || '';
  noEnrollDlgVisible.value = true;
};
const submitNoEnroll = async () => {
  if (!admissionId.value || !noEnrollForm.reasonType) {
    ElMessage.warning('请选择不入径原因类型');
    return;
  }
  // 原因类型选「其他」时须写说明（后端同样校验）
  if (Number(noEnrollForm.reasonType) === 5 && !noEnrollForm.reason.trim()) {
    ElMessage.warning('不入径原因选择「其他」时须填写说明');
    return;
  }
  noEnrollSaving.value = true;
  try {
    const res = await noEnrollUpsert({
      admissionId: String(admissionId.value),
      reasonType: noEnrollForm.reasonType,
      reason: noEnrollForm.reason.trim() || undefined,
    });
    if (res.code === 200) {
      ElMessage.success('不入径原因已登记');
      noEnrollDlgVisible.value = false;
      await loadPathwayEnroll();
    }
  } catch (e) {
    console.error('不入径登记失败', e);
  } finally {
    noEnrollSaving.value = false;
  }
};

const checkPathwayDeviation = async (items) => {
  if (!admissionId.value)
    return;
  try {
    const res = await pathwayOrderCheck({
      admissionId: admissionId.value,
      items: items.map(i => ({itemCode: i.itemCode, itemName: i.itemName})),
    });
    const c = res?.data;
    if (!c?.enrolled || !c?.comparable || !(c.deviations || []).length)
      return;
    const names = c.deviations.map((d) => d.itemName || d.itemCode).join('、');
    await ElMessageBox.confirm(`医嘱已开立，但本单有 ${c.deviations.length} 条不在「${c.pathwayName} ${c.version}」路径计划内：${names}。建议登记变异留痕（当前路径日 ${c.dayNo}/${c.totalDays}）。`, '临床路径偏离提示', {
      confirmButtonText: '登记变异',
      cancelButtonText: '暂不登记',
      type: 'warning'
    });
    const {value} = await ElMessageBox.prompt('变异原因（医嘱变动）', '登记变异', {
      inputPattern: /\S+/, inputErrorMessage: '变异原因必填', inputValue: `偏离路径计划：${names}`,
    });
    await varianceUpsert({
      enrollId: c.enrollId, dayNo: c.dayNo, varianceType: 1,
      varianceReason: value.trim(), occurredDate: todayStr(),
    });
    ElMessage.success('变异已登记');
    await loadPathwayEnroll();
  } catch (e) {
    if (e !== 'cancel' && e?.message !== 'cancel')
      console.error('临床路径偏离比对失败', e);
  }
};
const reloadAll = async () => {
  // 待校对/待执行两个队列只属于护士站；医生站只拉医嘱列表、执行记录与计数（执行进度只读）
  const tasks = [loadOrders(), loadLogRows(), loadStats()];
  if (isNurse.value)
    tasks.push(loadVerifyRows(), loadPendingRows());
  await Promise.all(tasks);
};
const refreshAll = async () => {
  await Promise.all([loadAllergy(currentPatientId.value), loadInsRows(), loadLabRows(), loadPathwayEnroll(), reloadAll()]);
};
const handleAdmissionChange = async () => {
  orderPagination.value.pageNum = 1;
  verifyPagination.value.pageNum = 1;
  pendingPagination.value.pageNum = 1;
  logPagination.value.pageNum = 1;
  insPagination.value.pageNum = 1;
  labPagination.value.pageNum = 1;
  // 换患者 = 横幅过敏史 + 医技回报 + 医嘱四张表全部重来，不能只刷一半（否则横幅还是上一个人的过敏史）
  await refreshAll();
};
const openDialog = ref(false);
const saving = ref(false);
const emptyItem = () => ({
  orderClass: 1, dictId: '', itemCode: '', itemName: '', spec: '', unit: '',
  dosage: undefined, dosageUnit: '', route: '', frequency: '', quantity: 1, price: undefined,
});
const form = ref({
  /** 空=新开一组；有值=修改这一条「待校对」医嘱（后端 updateOne 只认单条、且不许动组套共享字段） */
  id: '',
  orderType: 2,
  isUrgent: 0,
  orderGroup: '',
  startTime: '',
  planEndTime: '',
  remark: '',
  items: [emptyItem()],
});
/** 本次表单内容来自哪个个人模板（空=手开）。提交时映射成医嘱的 source：2-模板 1-医生 */
const appliedTemplateId = ref('');
/** 本次表单内容来自哪个医嘱组套（个人/科室/全院，同一张表 scope=2/3）。与模板互斥，提交时记 source=3 */
const appliedOrderSetId = ref('');
const isEditing = computed(() => !!form.value.id);
/** 后端 DATETIME 出参 → el-date-picker 的 value-format（空格分隔，绝不传 ISO T） */
const toPickerTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 19) : '');
const openCreate = () => {
  form.value = {
    id: '',
    orderType: 2,
    isUrgent: 0,
    orderGroup: '',
    startTime: '',
    planEndTime: '',
    remark: '',
    items: [emptyItem()]
  };
  appliedTemplateId.value = '';
  appliedOrderSetId.value = '';
  appliedPathDayKey.value = '';
  // 下拉的 v-model 也要一起清：不然上次套过的模板还显示在框里，
  // 明细却是空的，再点同一个模板也不触发 change（值没变）→ 医生以为套过了
  applyTemplateId.value = '';
  applyOrderSetId.value = '';
  openDialog.value = true;
  loadOrderItemDicts().then(resolveDictIds);
  loadTemplateOptions();
};
/** 修改一条待校对医嘱：整张表单就是这一条项目，组套共享字段只读 */
const openEdit = (row) => {
  form.value = {
    id: String(row.id),
    orderType: row.orderType ?? 2,
    isUrgent: row.isUrgent ?? 0,
    orderGroup: row.orderGroup || '',
    startTime: toPickerTime(row.startTime),
    planEndTime: toPickerTime(row.planEndTime),
    remark: row.remark || '',
    items: [{
      orderClass: row.orderClass ?? 1,
      dictId: '',
      itemCode: row.itemCode || '',
      itemName: row.itemName || '',
      spec: row.spec || '',
      unit: row.unit || '',
      dosage: row.dosage ?? undefined,
      dosageUnit: row.dosageUnit || '',
      route: row.route || '',
      frequency: row.frequency || '',
      quantity: row.quantity ?? 1,
      price: row.price ?? undefined,
    }],
  };
  appliedTemplateId.value = '';
  appliedOrderSetId.value = '';
  appliedPathDayKey.value = '';
  openDialog.value = true;
  loadOrderItemDicts().then(resolveDictIds);
};
const addItem = () => {
  form.value.items.push(emptyItem());
};
const removeItem = (idx) => {
  if (form.value.items.length <= 1) {
    ElMessage.warning('至少保留一条医嘱明细');
    return;
  }
  form.value.items.splice(idx, 1);
};
const drugOptions = ref([]);
const inspectionOptions = ref([]);
const laboratoryOptions = ref([]);
const dictLoading = ref(false);
const dictLoaded = ref(false);
const loadOrderItemDicts = async () => {
  if (dictLoaded.value || dictLoading.value)
    return;
  dictLoading.value = true;
  try {
    const [drugRes, inspRes, labRes] = await Promise.all([
      getDrugSelectList({}), // 不传 drugType = 全部类型（西药/中成药/中药饮片）
      getInspectionSelectList(),
      getLaboratorySelectList(),
      // 途径/频次/剂量单位（sql/142 起走字典）：与项目字典一起拉，失败各自降级，互不影响
      loadOrderUsageOptions(),
    ]);
    drugOptions.value = drugRes?.data || [];
    inspectionOptions.value = inspRes?.data || [];
    laboratoryOptions.value = labRes?.data || [];
    dictLoaded.value = true;
  } catch (e) {
    // 字典拉不到就退化成手输，不挡开立 —— 但把原因说出来，别让人以为"字典就是空的"
    console.error('加载医嘱项目字典失败，本次退化为手工录入', e);
    ElMessage.warning('医嘱项目字典加载失败，可手工录入项目名称');
  } finally {
    dictLoading.value = false;
  }
};
/** 按行当前类别给候选字典（药品/检查/检验；其余类别无字典，走手输） */
const optionsOfClass = (orderClass) => {
  if (orderClass === 1)
    return drugOptions.value;
  if (orderClass === 2)
    return inspectionOptions.value;
  if (orderClass === 3)
    return laboratoryOptions.value;
  return [];
};
const pickDictItem = (idx, val) => {
  const item = form.value.items[idx];
  if (!item)
    return;
  item.manual = false;
  if (!val) { // 清空选择：名称/编码跟着清掉，避免"有名称没编码"的孤儿行
    item.itemName = '';
    item.itemCode = '';
    return;
  }
  const pool = optionsOfClass(item.orderClass);
  const hit = pool.find(o => String(o.id) === String(val));
  if (!hit)
    return;
  item.itemName = hit.drugName || hit.itemName || '';
  item.itemCode = hit.drugCode || hit.itemCode || '';
  item.spec = hit.specification || hit.spec || '';
  item.unit = hit.unit || '';
  const price = hit.retailPrice ?? hit.price;
  if (price != null)
    item.price = Number(price);
};
/** 换类别：清空已选项目，避免跨类脏数据（规格/单位/编码都跟着类别走） */
const onClassChange = (idx) => {
  const item = form.value.items[idx];
  if (!item)
    return;
  item.dictId = '';
  item.manual = false;
  item.itemCode = '';
  item.itemName = '';
  item.spec = '';
  item.unit = '';
  item.price = undefined;
};
/** 按编码回查字典项（模板/医嘱行 → 下拉选中态与现价的唯一桥梁） */
const findDictByCode = (orderClass, itemCode) => {
  if (!itemCode)
    return null;
  return optionsOfClass(orderClass).find((o) => (o.drugCode || o.itemCode) === itemCode) || null;
};
/** 字典池异步到位后，把每行的下拉选中态按编码补回来（否则下拉会显示空白或原始 id） */
const resolveDictIds = () => {
  form.value.items.forEach((item) => {
    if (!item.itemCode)
      return;
    const hit = findDictByCode(item.orderClass, item.itemCode);
    if (hit) {
      item.dictId = String(hit.id);
      item.manual = false;
    }
  });
};
// ---------------- 医嘱模板（个人模板：套用 / 另存为 / 管理） ----------------
// 模板不落库到医嘱表：套用只是回填开立表单，医生改完仍走 /order/save（source=2 记"来自模板"）。
// 医嘱的双签、组套同起同停、欠费管控、执行计划与计费快照因此完全不受影响。
const templateOptions = ref([]);
const templateLoading = ref(false);
/** 开立弹窗顶部「套用模板」的选中值：单选即套用，不做"选中后再点确定"两步 */
const applyTemplateId = ref('');
const loadTemplateOptions = async () => {
  templateLoading.value = true;
  try {
    const res = await getOrderTemplateSelectList();
    templateOptions.value = res?.data || [];
  } catch (error) {
    console.error('加载医嘱模板列表失败:', error);
    templateOptions.value = [];
  } finally {
    templateLoading.value = false;
  }
};
const applyTemplate = async (id) => {
  if (!id)
    return;
  if (isEditing.value) {
    ElMessage.warning('修改单条医嘱时不能套用模板（一次只能改一条项目）');
    applyTemplateId.value = '';
    return;
  }
  try {
    const res = await getOrderTemplateById(id);
    fillItemsFromDetail(res?.data, '模板');
    // 两个下拉互斥：套了模板就把组套框清空，免得框里留着上一次的组套让人以为明细来自它
    applyOrderSetId.value = '';
  } catch (error) {
    
    applyTemplateId.value = '';
  }
};
// ---------------- 医嘱组套（个人/科室/全院共享，与个人模板同一张表 scope=2/3） ----------------
// 组套维护页在过去只能建、不能套；这里把组套接进开立弹窗，套用口径与模板完全一致：
// 只回填明细，价格按现价重取，开始时间/加急仍由医生现场定。
const orderSetOptions = ref([]);
const orderSetLoading = ref(false);
const applyOrderSetId = ref('');
const loadOrderSetOptions = async () => {
  orderSetLoading.value = true;
  try {
    const res = await getOrderSetSelectList();
    orderSetOptions.value = res?.data || [];
  } catch (error) {
    console.error('加载医嘱组套失败:', error);
    orderSetOptions.value = [];
  } finally {
    orderSetLoading.value = false;
  }
};
const applyOrderSet = async (id) => {
  if (!id)
    return;
  if (isEditing.value) {
    ElMessage.warning('修改单条医嘱时不能套用组套（一次只能改一条项目）');
    applyOrderSetId.value = '';
    return;
  }
  try {
    const res = await getOrderSetDetailById(id);
    fillItemsFromDetail(res?.data, '组套');
    applyTemplateId.value = '';
  } catch (error) {
    applyOrderSetId.value = '';
  }
};
/** 模板/组套共用回填：只填明细与医嘱类型，不动开始时间、加急、备注 */
const fillItemsFromDetail = (detail, kind) => {
  const rows = detail?.items || [];
  if (!rows.length) {
    ElMessage.warning(`该${kind}没有明细`);
    return;
  }
  const items = [];
  const repriced = [];
  const delisted = [];
  rows.forEach((row) => {
    const item = {
      ...emptyItem(),
      orderClass: row.orderClass ?? 9,
      itemCode: row.itemCode || '',
      itemName: row.itemName || '',
      spec: row.spec || '',
      unit: row.unit || '',
      dosage: row.dosage ?? undefined,
      dosageUnit: row.dosageUnit || '',
      route: row.route || '',
      frequency: row.frequency || '',
      quantity: row.quantity ?? 1,
      price: row.price ?? undefined,
    };
    const hit = findDictByCode(item.orderClass, item.itemCode);
    if (hit) {
      item.dictId = String(hit.id);
      // 价格以**现价**为准：医嘱价是开立快照，模板/组套里的旧价只是参考
      const now = Number(hit.retailPrice ?? hit.price);
      if (Number.isFinite(now) && now !== Number(item.price ?? 0)) {
        item.price = now;
        repriced.push(item.itemName);
      }
    } else if (optionsOfClass(item.orderClass).length) {
      // 该项目所在类别有字典，但编码已查不到（多半是下架了）：
      // 退回手输把名字如实显示出来，让医生自己确认或重选，而不是留一个空下拉让他猜
      item.manual = true;
      delisted.push(item.itemName);
    }
    items.push(item);
  });
  form.value.items = items;
  if (detail.orderType)
    form.value.orderType = detail.orderType;
  // 模板与组套互斥：记下来源只决定 source，三处不能同时挂
  appliedPathDayKey.value = '';
  if (kind === '组套') {
    appliedOrderSetId.value = String(detail.id);
    appliedTemplateId.value = '';
  } else {
    appliedTemplateId.value = String(detail.id);
    appliedOrderSetId.value = '';
  }
  ElMessage.success(`已套用${kind}「${detail.templateName}」，${items.length} 条明细`);
  if (repriced.length) {
    ElMessage.warning(`${repriced.length} 条已按当前价改价（${kind}存的是录入时参考价）：${repriced.slice(0, 3).join('、')}${repriced.length > 3 ? ' …' : ''}`);
  }
  if (delisted.length) {
    ElMessage.warning(`${delisted.length} 条项目字典里已查不到，请核对名称或重新选择：${delisted.slice(0, 3).join('、')}${delisted.length > 3 ? ' …' : ''}`);
  }
};
const saveAsTemplate = async () => {
  const rows = form.value.items.filter(i => (i.itemName || '').trim().length > 0);
  if (!rows.length) {
    ElMessage.warning('当前没有填写医嘱项目，无法存为模板');
    return;
  }
  let name = '';
  try {
    const {value} = await ElMessageBox.prompt(`把当前 ${rows.length} 条医嘱存为你自己的模板（下次在开立弹窗顶部「套用模板」里选它）。只存项目与用法，不存开始时间与加急。`, '另存为模板', {
      inputPlaceholder: '如：CAP 初始经验治疗 / 术后镇痛',
      confirmButtonText: '保存模板',
      cancelButtonText: '取消',
      inputValidator: (v) => (v && v.trim().length > 0 ? true : '模板名称不能为空'),
    });
    name = (value || '').trim();
  } catch (error) {
    if (error === 'cancel' || error === 'close')
      return;
    
    return;
  }
  try {
    const res = await upsertOrderTemplate({
      templateName: name,
      orderType: form.value.orderType,
      items: rows.map(toOrderItemPayload),
    });
    ElMessage.success(`模板「${name}」已保存（${rows.length} 条）`);
    await loadTemplateOptions();
    applyTemplateId.value = String(res.data ?? '');
    if (templateDialog.value)
      await loadTemplatePage();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const templateDialog = ref(false);
const templateRows = ref([]);
const templateTotal = ref(0);
const templateQuery = ref({keyword: '', pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
/** 展开预览的模板 id（明细行按点开哪条查哪条，不一次性全拉） */
const previewTemplateId = ref('');
const previewItems = ref([]);
/** 展开行由「明细」按钮驱动：el-table 的展开状态认行对象引用，翻页/刷新后一律收起 */
const templateTableRef = ref(null);
const collapseTemplatePreview = () => {
  const old = templateRows.value.find(r => String(r.id) === previewTemplateId.value);
  if (old)
    templateTableRef.value?.toggleRowExpansion(old, false);
  previewTemplateId.value = '';
  previewItems.value = [];
};
const openTemplateManager = () => {
  templateDialog.value = true;
  previewTemplateId.value = '';
  previewItems.value = [];
  loadTemplatePage();
};
const loadTemplatePage = async () => {
  templateLoading.value = true;
  // 行对象会被整批换掉，展开状态跟着失效，先收起免得显示上一条的明细
  previewTemplateId.value = '';
  previewItems.value = [];
  try {
    const res = await getOrderTemplateListPage({
      keyword: templateQuery.value.keyword.trim() || undefined,
      pageNum: templateQuery.value.pageNum,
      pageSize: templateQuery.value.pageSize,
    });
    templateRows.value = res?.data?.records || [];
    templateTotal.value = Number(res?.data?.total ?? 0);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    templateLoading.value = false;
  }
};
const toggleTemplatePreview = async (row) => {
  const wasSame = previewTemplateId.value === String(row.id);
  collapseTemplatePreview();
  if (wasSame)
    return;
  previewTemplateId.value = String(row.id);
  templateTableRef.value?.toggleRowExpansion(row, true);
  try {
    const res = await getOrderTemplateById(row.id);
    previewItems.value = res?.data?.items || [];
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const removeTemplate = async (row) => {
  try {
    await ElMessageBox.confirm(`删除模板「${row.templateName}」只影响以后套用，已经按它开出的医嘱不受影响。`, '删除模板', {
      confirmButtonText: '确认删除',
      cancelButtonText: '取消',
      type: 'warning'
    });
  } catch (error) {
    if (error === 'cancel' || error === 'close')
      return;
    throw error;
  }
  try {
    await deleteOrderTemplateById(row.id);
    if (applyTemplateId.value === String(row.id))
      applyTemplateId.value = '';
    ElMessage.success('模板已删除');
    await loadTemplatePage();
    await loadTemplateOptions();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
/** 医嘱明细行 → 后端 InpatientOrderItemDTO（开立、修改、存模板共用同一份映射，避免两处漂移） */
const toOrderItemPayload = (i) => ({
  orderClass: i.orderClass,
  itemCode: i.itemCode || undefined,
  itemName: i.itemName,
  spec: i.spec || undefined,
  unit: i.unit || undefined,
  dosage: i.dosage ?? undefined,
  dosageUnit: i.dosageUnit || undefined,
  route: i.route || undefined,
  frequency: i.frequency || undefined,
  quantity: i.quantity ?? 1,
  price: i.price ?? 0,
});
const submitOrder = async () => {
  if (!admissionId.value) {
    ElMessage.warning('请先选择在院患者');
    return;
  }
  const items = form.value.items
      .filter(i => (i.itemName || '').trim().length > 0)
      .map(toOrderItemPayload);
  if (items.length === 0) {
    ElMessage.warning('请至少填写一条医嘱项目名称');
    return;
  }
  if (isEditing.value && items.length > 1) {
    ElMessage.warning('修改单条医嘱只能保留一条项目；需要加项目请走「开立医嘱」');
    return;
  }
  // 医嘱开立是过程签（执行链内部动作，不是对外文书）：凭登录态落开立医师签名，不弹 PIN
  saving.value = true;
  try {
    const res = await saveInpatientOrder({
      // 修改：只带 id 与这一条项目，组套共享字段原样回传（后端拒绝任何变更）
      id: form.value.id || undefined,
      admissionId: admissionId.value,
      orderType: form.value.orderType,
      orderGroup: form.value.orderGroup || undefined,
      isUrgent: form.value.isUrgent,
      startTime: form.value.startTime || undefined,
      planEndTime: form.value.planEndTime || undefined,
      remark: form.value.remark || undefined,
      // 来源只用于事后统计：1-医生 2-模板 3-组套 4-临床路径（三者互斥）
      source: isEditing.value ? undefined
          : appliedPathDayKey.value ? 4
              : appliedOrderSetId.value ? 3
                  : appliedTemplateId.value ? 2 : 1,
      items,
      pin: '',
    });
    ElMessage.success(isEditing.value
        ? `医嘱已修改（${res.data}），原开立签名已作废并重签，等待护士校对`
        : `医嘱已开立，组套号 ${res.data}`);
    openDialog.value = false;
    await reloadAll();
    // 软约束：开单成功后与在径模板比对，只提示登记变异、不回滚医嘱
    if (!isEditing.value && pathEnroll.value)
      await checkPathwayDeviation(items);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    saving.value = false;
  }
};
const doVerify = async (ids) => {
  if (ids.length === 0) {
    ElMessage.warning('请先勾选要校对的医嘱');
    return;
  }
  // 校对是过程签（核对动作）：凭登录态落护士签名，不弹 PIN
  try {
    const res = await verifyInpatientOrder({orderIds: ids, pin: ''});
    ElMessage.success(`已校对 ${res.data} 条医嘱`);
    await reloadAll();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{

  }
};
const doStop = async (row) => {
  try {
    const {value} = await ElMessageBox.prompt(`医嘱 ${row.orderNo}（${row.itemName}）${row.orderGroup ? '，同组套医嘱会整组停止' : ''}。停止原因必填：`, '停止医嘱', {
      inputPlaceholder: '如：症状缓解，遵医嘱停用',
      confirmButtonText: '确认停止',
      cancelButtonText: '取消'
    });
    const res = await stopInpatientOrder({orderId: row.id, stopReason: value});
    ElMessage.success(`已停止 ${res.data} 条医嘱`);
    await reloadAll();
  } catch (error) {
    if (error === 'cancel' || error === 'close')
      return;
    
  }
};
const doCancel = async (row) => {
  try {
    const {value} = await ElMessageBox.prompt(`医嘱 ${row.orderNo}（${row.itemName}）${row.orderGroup ? '，属组套的会整组作废' : ''}。作废原因必填：`, '作废医嘱', {
      inputPlaceholder: '如：开错项目',
      confirmButtonText: '确认作废',
      cancelButtonText: '取消'
    });
    await cancelInpatientOrder({orderId: row.id, cancelReason: value});
    ElMessage.success('医嘱已作废');
    await reloadAll();
  } catch (error) {
    if (error === 'cancel' || error === 'close')
      return;
    
  }
};
const doExecute = async (status) => {
  const ids = execSelection.value.map(r => r.id);
  if (ids.length === 0) {
    ElMessage.warning('请先勾选要处理的执行记录');
    return;
  }
  let note = '';
  if (status === 3) {
    try {
      const {value} = await ElMessageBox.prompt('跳过必须写明原因（飞检问的是「这条医嘱为什么没有执行记录」）：', '跳过执行', {
        inputPlaceholder: '如：患者外出检查未做',
        confirmButtonText: '确认跳过',
        cancelButtonText: '取消'
      });
      note = value;
    } catch (error) {
      if (error === 'cancel' || error === 'close')
        return;
      throw error;
    }
  }
  try {
    const res = await completeOrderExec({
      execIds: ids,
      execStatus: status,
      execNote: note || undefined,
    });
    ElMessage.success(status === 2 ? `已记录执行 ${res.data} 条（已计费）` : `已记录跳过 ${res.data} 条（不计费）`);
    await reloadAll();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const doExecuteOne = async (row, status) => {
  execSelection.value = [row];
  await doExecute(status);
};
/**
 * 设备借用申请：不设独立菜单，按「患者 + 本条医嘱」从执行链发起。
 * 入口两处——执行队列（备泵再执行）与输液执行闭环（输注中要控速），都落到 DeviceRentalApplyDialog。
 * 申请权在护理岗（asset:deviceRental:apply），设备科只审批/发放，医生不下设备单。
 */
const deviceRentalVisible = ref(false);
const deviceRentalPreset = ref({});
/** 静脉类途径才谈得上床旁输液泵；口径与后端 InpatientInfusionService 识别输液的途径关键字一致 */
const INFUSION_ROUTE_KEYS = ['静滴', '静注', '静推', '静脉', '泵入'];
const isInfusionRow = (row) => {
  const route = String(row?.route || '');
  return INFUSION_ROUTE_KEYS.some((k) => route.includes(k)) || /输液|输注/.test(String(row?.itemName || ''));
};
const openDeviceRental = (row) => {
  const a = currentAdmission.value || {};
  const admissionId = row?.admissionId || a.admissionId || '';
  deviceRentalPreset.value = {
    admissionId: admissionId ? String(admissionId) : '',
    patientName: row?.patientName || a.patientName || '',
    bedNo: row?.bedNo || a.bedNo || '',
    wardName: row?.wardName || a.wardName || '',
    purpose: row?.itemName
        ? `遵医嘱「${row.itemName}」${row.route ? '（' + row.route + '）' : ''}执行，需控速，申请床旁输液泵`
        : '住院治疗需要床旁设备',
    equipmentKeyword: '输液泵',
    urgency: row?.isUrgent === 1 ? 3 : 1,
  };
  deviceRentalVisible.value = true;
};
/**
 * 设备归还：按当前患者查「使用中」的借用单，逐张还。
 * 归还只是把单推进到待验收（设备仍绑着），设备科验收才解绑回共享池。
 */
const deviceReturnVisible = ref(false);
const deviceReturnPreset = ref({});
const openDeviceReturn = () => {
  const a = currentAdmission.value || {};
  deviceReturnPreset.value = {
    admissionId: a.admissionId ? String(a.admissionId) : '',
    patientName: a.patientName || '',
    bedNo: a.bedNo || '',
    wardName: a.wardName || '',
  };
  deviceReturnVisible.value = true;
};
const infusionDialog = ref(false);
const infusionLoading = ref(false);
const infusionExec = ref(null);
const infusionRounds = ref([]);
const infusionDripRate = ref(undefined);
const infusionForm = ref({
  dripRate: undefined,
  remainingVolume: undefined,
  adverseFlag: 0,
  adverseNote: '',
  remark: '',
});
const infusionPhase = (row) => {
  if (row.infusionEndTime)
    return 'done';
  if (row.infusionStartTime)
    return 'running';
  return 'none';
};
const INFUSION_PHASE_TEXT = {
  none: '未开始',
  running: '输注中',
  done: '已结束',
};
const openInfusion = async (row) => {
  infusionExec.value = row;
  infusionDripRate.value = row.dripRate ?? undefined;
  infusionForm.value = {dripRate: undefined, remainingVolume: undefined, adverseFlag: 0, adverseNote: '', remark: ''};
  infusionDialog.value = true;
  await loadInfusionRounds();
};
const loadInfusionRounds = async () => {
  if (!infusionExec.value)
    return;
  infusionLoading.value = true;
  try {
    const res = await getInfusionRounds(infusionExec.value.id);
    infusionRounds.value = (res.data || []);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    infusionLoading.value = false;
  }
};
const requireExecRow = () => {
  if (!infusionExec.value)
    throw new Error('请先选择执行行');
  return infusionExec.value;
};
const doStartInfusion = async () => {
  const row = requireExecRow();
  if (!infusionDripRate.value) {
    ElMessage.warning('开始输注必须记录滴速（滴/分）');
    return;
  }
  try {
    const res = await startInfusion({execId: row.id, dripRate: infusionDripRate.value});
    ElMessage.success('输注已开始');
    infusionExec.value = {...infusionExec.value, ...res.data};
    await loadLogRows();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const doInfusionRound = async () => {
  const row = requireExecRow();
  try {
    await addInfusionRound({
      execId: row.id,
      dripRate: infusionForm.value.dripRate ?? undefined,
      remainingVolume: infusionForm.value.remainingVolume ?? undefined,
      remark: infusionForm.value.remark || undefined,
    });
    ElMessage.success('巡视已记录');
    infusionForm.value.dripRate = undefined;
    infusionForm.value.remainingVolume = undefined;
    infusionForm.value.remark = '';
    await loadInfusionRounds();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const doFinishInfusion = async () => {
  const row = requireExecRow();
  if (infusionForm.value.adverseFlag === 1 && !infusionForm.value.adverseNote) {
    ElMessage.warning('标记了不良反应，必须填写描述');
    return;
  }
  try {
    const res = await finishInfusion({
      execId: row.id,
      adverseFlag: infusionForm.value.adverseFlag,
      adverseNote: infusionForm.value.adverseFlag === 1 ? infusionForm.value.adverseNote : undefined,
    });
    ElMessage.success('输注已结束');
    infusionExec.value = {...infusionExec.value, ...res.data};
    await loadLogRows();
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
onMounted(async () => {
  measureWorkspace();
  window.addEventListener('resize', measureWorkspace);
  await Promise.all([
    loadMyDept(),
    isNurse.value ? Promise.resolve() : loadDictDataMap(`${DICT_TYPE.INSPECTION_RECORD_STATUS},${DICT_TYPE.LABORATORY_RECORD_STATUS},${DICT_TYPE.PATHWAY_NOENROLL_REASON}`).then((m) => {
      recordStatusDict.value = m;
      noEnrollReasonDict.value = m?.[DICT_TYPE.PATHWAY_NOENROLL_REASON] || [];
    }),
  ]);
  await loadAdmissions();
  await refreshAll();
  await nextTick();
  measureWorkspace();
});
onBeforeUnmount(() => window.removeEventListener('resize', measureWorkspace));
// 切页签时表体高度要重算：各页签上方工具条行数不同（换行时高 40 / 80），
watch(activeTab, async () => {
  await nextTick();
  measureWorkspace();
});
</script>

<style scoped>
/* 工作区撑满视口：高度从卡片一层层传到表格，表格在自己的 body 里滚，分页条钉在卡片底部。
   不这么做的现象是「4 条医嘱 + 一片到屏幕底的空白」，那是网页思维，不是工作站。 */
.ws-fill {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  min-height: 0;
}

.ws-fill :deep(.el-tabs__header) {
  flex-shrink: 0;
  margin-bottom: 12px;
}

.ws-fill :deep(.el-tabs__content) {
  display: flex;
  flex: 1 1 auto;
  min-height: 0;
  overflow: hidden;
}

.ws-fill :deep(.el-tabs__content > .el-tab-pane) {
  display: flex;
  flex: 1 1 auto;
  min-height: 0;
  flex-direction: column;
}

.ws-fill :deep(.el-tabs__content > .el-tab-pane > .el-table) {
  flex: 1 1 auto;
  min-height: 0;
}

/* 工具条、批量操作条、分页条都不许被压扁 */
.ws-fill :deep(.el-tabs__content > .el-tab-pane > *:not(.el-table)) {
  flex-shrink: 0;
}
</style>
