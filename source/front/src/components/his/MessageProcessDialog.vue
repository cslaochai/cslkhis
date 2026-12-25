<template>
  <el-dialog v-model="visible" :title="dialogTitle" destroy-on-close width="60%">
    <div v-loading="loading" class="min-h-[120px]">
      <!-- 危急值：结构化详情 + 闭环动作 -->
      <template v-if="isCritical && criticalDetail">
        <div class="space-y-3 text-sm">
          <div class="flex flex-wrap items-center gap-2 rounded-lg border border-red-200 bg-red-50 p-3">
            <span class="font-semibold text-red-700">{{ criticalDetail.itemName || '' }}</span>
            <span class="text-slate-600">{{ criticalDetail.patientName || '' }}
              {{ criticalDetail.genderText || '' }} {{
                criticalDetail.age != null ? criticalDetail.age + '岁' : ''
              }}</span>
            <el-tag
                :type="criticalDetail.status === 1 ? 'danger' : criticalDetail.status === 2 ? 'warning' : criticalDetail.status === 4 ? 'info' : 'success'"
                size="small">
              {{ criticalDetail.statusText || `未知(${criticalDetail.status})` }}
            </el-tag>
            <el-tag v-if="criticalDetail.overdue && criticalDetail.status !== 3 && criticalDetail.status !== 4"
                    effect="dark" size="small" type="danger">已超时
            </el-tag>
          </div>

          <div class="grid grid-cols-2 gap-2">
            <p><strong>危急值号：</strong>{{ criticalDetail.criticalNo || '' }}</p>
            <p><strong>结果：</strong>
              <span class="font-semibold text-red-600">{{ criticalDetail.resultValue || '' }}</span>
              {{ criticalDetail.resultUnit || '' }}
              <span class="text-slate-400">（参考 {{ criticalDetail.referenceRange || '' }}）</span>
            </p>
            <p><strong>异常类型：</strong>{{ criticalDetail.criticalTypeText || '' }}</p>
            <p><strong>危急描述：</strong>{{ criticalDetail.criticalDesc || '' }}</p>
            <p><strong>报告科室：</strong>{{ criticalDetail.reportDeptName || '' }}</p>
            <p><strong>报告人：</strong>{{ criticalDetail.reportBy || '' }}（{{ fmtTime(criticalDetail.reportTime) }}）
            </p>
            <p><strong>处置时限：</strong>{{ fmtTime(criticalDetail.deadlineTime) }}</p>
            <p v-if="criticalDetail.receiveBy"><strong>接收：</strong>{{
                criticalDetail.receiveBy
              }}（{{ fmtTime(criticalDetail.receiveTime) }}）</p>
            <p v-if="criticalDetail.handleBy"><strong>处置：</strong>{{
                criticalDetail.handleBy
              }}（{{ fmtTime(criticalDetail.handleTime) }}）</p>
          </div>

          <div v-if="criticalDetail.handleMeasure" class="border-t pt-3">
            <p class="mb-1 font-bold text-slate-700">处置措施：</p>
            <p class="whitespace-pre-wrap rounded bg-slate-50 p-2">{{ criticalDetail.handleMeasure }}</p>
          </div>

          <!-- 闭环动作：待接收 → 确认接收；已接收 → 填处置措施 -->
          <div v-if="canReceive" class="border-t pt-3">
            <el-button v-perm="'portal:messages:edit'" :loading="receiving" type="danger" @click="submitReceive">
              确认接收
            </el-button>
            <p class="mt-2 text-xs text-slate-400">确认接收后须在处置时限内填写处置措施完成闭环。</p>
          </div>
          <div v-else-if="canHandle" class="space-y-2 border-t pt-3">
            <el-input v-model="handleMeasure" :rows="3" maxlength="500" placeholder="请填写处置措施（用药/复查/通知家属等临床动作，必填）" show-word-limit
                      type="textarea"/>
            <el-button v-perm="'portal:messages:edit'" :loading="handling" type="primary" @click="submitHandle">
              提交处置
            </el-button>
          </div>
        </div>
      </template>

      <!-- 值班协调（duty-coord 一个码三类单：转诊催办 / 等床超时 / 跨科调配）。
           字段按 payload 实际带的键渲染，没带的整行不出现——历史超时催办只带了
           单号+方向+转入+等待时长，硬渲染「诊断：」「联系电话：」就是两行空白。 -->
      <template v-else-if="isDutyCoord">
        <div class="space-y-3 text-sm">
          <div class="flex flex-wrap items-center gap-2 rounded-lg border border-amber-200 bg-amber-50 p-3">
            <span class="font-semibold text-amber-700">
              {{ payloadObj.referralNo || payloadObj.waitNo || '全院协调' }}
            </span>
            <el-tag v-if="payloadObj.direction" size="small" type="warning">{{ payloadObj.direction }}</el-tag>
            <el-tag v-if="payloadObj.patientName" size="small">{{ payloadObj.patientName }}</el-tag>
            <el-tag v-if="payloadObj.waitedHours" size="small" type="danger">
              已等待 {{ payloadObj.waitedHours }} 小时
            </el-tag>
          </div>
          <div class="grid grid-cols-2 gap-2">
            <p v-if="payloadObj.toHospital"><strong>转入医院/科室：</strong>{{ payloadObj.toHospital }}</p>
            <p v-if="payloadObj.applyDeptName"><strong>申请科室：</strong>{{ payloadObj.applyDeptName }}</p>
            <p v-if="payloadObj.diagnosis"><strong>诊断：</strong>{{ payloadObj.diagnosis }}</p>
            <p v-if="payloadObj.contactPhone" class="col-span-2">
              <strong>联系电话：</strong>{{ payloadObj.contactPhone }}
            </p>
          </div>
        </div>
        <p class="mt-3 border-t pt-3 text-xs text-slate-400">
          转诊确认由开单科室或转入科室在转诊单上办理；医务科转诊协调岗在本条待办里协调，协调完直接办结。
          非办公时间由当日总值班代接，次日回交医务科继续跟进。
        </p>
      </template>

      <!-- 医保报盘日对账差异：经办人要先看到是哪几百笔，也要能逐笔交代处理结果。
           明细读「对账差异台账」（biz_insurance_reconcile_diff，按账期留存），不是每次现算；
           待处理清零才允许办结，否则差异只留台账、待办不许关。 -->
      <template v-else-if="isInsReconcile">
        <div class="space-y-3 text-sm">
          <div class="flex flex-wrap items-center gap-2 rounded-lg border border-rose-200 bg-rose-50 p-3">
            <span class="font-semibold text-rose-700">账期 {{ payloadObj.billDate || '' }}</span>
            <el-tag size="small" type="danger">差异 {{ payloadObj.diffCount || 0 }} 条</el-tag>
          </div>
          <div class="grid grid-cols-2 gap-2">
            <p><strong>本地：</strong>{{ payloadObj.localCount || 0 }} 笔<template v-if="payloadObj.localTotal"> · ¥{{ payloadObj.localTotal }}</template></p>
            <p><strong>医保侧：</strong>{{ payloadObj.remoteCount || 0 }} 笔<template v-if="payloadObj.remoteTotal"> · ¥{{ payloadObj.remoteTotal }}</template></p>
          </div>
        </div>

        <div class="mt-3 space-y-2 border-t pt-3">
          <div class="flex flex-wrap items-center gap-3 text-xs text-slate-500">
            <span>待处理 <b class="text-amber-600">{{ pendingDiffCount }}</b> 条</span>
            <span>已处理 {{ Math.max(diffTotal - pendingDiffCount, 0) }} 条</span>
          </div>
          <el-table v-loading="diffLoading" :data="diffRows" border max-height="280" size="small">
            <el-table-column label="结算清单号" min-width="150">
              <template #default="{row}"><span class="font-mono text-xs">{{ row.settleNo || '' }}</span></template>
            </el-table-column>
            <el-table-column label="医保交易号" width="120">
              <template #default="{row}">{{ row.tradeNo || '—' }}</template>
            </el-table-column>
            <el-table-column label="差异类型" width="112">
              <template #default="{row}">
                <el-tag :type="diffTypeTag(row.diffType)" effect="light" size="small">{{ row.diffTypeText }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="说明" min-width="190" prop="diffDesc" show-overflow-tooltip/>
            <el-table-column align="right" label="本地" width="86">
              <template #default="{row}">{{ row.localAmount != null ? fmtMoney(row.localAmount) : '—' }}</template>
            </el-table-column>
            <el-table-column align="right" label="医保侧" width="96">
              <template #default="{row}">
                <span v-if="row.remoteAmount == null" class="text-slate-400">无此笔</span>
                <span v-else>{{ fmtMoney(row.remoteAmount) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="92">
              <template #default="{row}">
                <el-tag :type="diffStatusTag(row.handleStatus)" effect="plain" size="small">
                  {{ row.handleStatusText }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column align="center" label="操作" width="70">
              <template #default="{row}">
                <el-button v-if="row.handleStatus === 0" v-perm="'finance:insuranceReconcile:edit'" link type="primary"
                           @click="openDiffHandle(row)">
                  处理
                </el-button>
                <span v-else class="text-slate-300">—</span>
              </template>
            </el-table-column>
            <template #empty>
              <div class="py-4 text-xs text-slate-400">本账期台账里没有差异</div>
            </template>
          </el-table>
          <el-pagination v-if="diffTotal > DIFF_PAGE_SIZE" v-model:current-page="diffPage" :page-size="DIFF_PAGE_SIZE"
                         :total="diffTotal" background layout="total, prev, pager, next" @current-change="loadInsDiffs"/>
        </div>

        <div class="mt-3 flex flex-wrap items-center gap-3 border-t pt-3">
          <el-button v-if="message.handleStatus === 0" v-perm="'finance:insurance:edit'" :disabled="pendingDiffCount > 0"
                     :loading="closingTodo" type="primary" @click="doCloseTodo">
            确认已核对
          </el-button>
          <p class="text-xs text-slate-400">
            {{ pendingDiffCount > 0 ? '待处理清完才能办结，逐笔在台账里处理。' : '差异已清零，办结后明细留在台账。' }}
          </p>
        </div>

        <InsuranceReconcileDiffEdit v-model="diffEditVisible" :row="diffEditRow" @saved="loadInsDiffs"/>
      </template>

      <!-- 急诊候诊超时：弹框内直接接诊（厂商做法是「就地办完」，不是再跳一次页面）。
           数据全部来自 payload，不额外查库；接诊调 /emergency/updateStatus(status=2) -->
      <template v-else-if="isEmgWait">
        <div class="space-y-3 text-sm">
          <div class="flex flex-wrap items-center gap-2 rounded-lg border border-red-200 bg-red-50 p-3">
            <span class="font-semibold text-red-700">已候诊 {{ payloadObj.waitMinutes || 0 }} 分钟</span>
            <el-tag size="small" type="danger">{{ payloadObj.triageLevelText || '未定级' }}</el-tag>
            <el-tag size="small" type="info">应接诊时限 {{ payloadObj.targetSeeMinutes || '' }} 分钟</el-tag>
          </div>
          <div class="grid grid-cols-2 gap-2">
            <p><strong>患者：</strong>{{ payloadObj.patientName || '' }}</p>
            <p><strong>急诊号：</strong>{{ payloadObj.emergencyNo || '' }}</p>
            <p><strong>就诊科室：</strong>{{ payloadObj.deptName || '' }}</p>
            <p><strong>超出时限：</strong>{{ overdueMinutes }}</p>
          </div>
        </div>
        <div class="mt-3 space-y-2 border-t pt-3">
          <el-button v-if="message.handleStatus === 0" v-perm="'opd:emergencyDoctor:edit'" :loading="emgAccepting"
                     type="primary" @click="acceptEmergency">
            接诊该患者
          </el-button>
          <p class="text-xs text-slate-400">接诊后患者离开候诊队列，本待办自动闭环；他人已接诊时后端会拒绝。</p>
        </div>
      </template>

      <!-- 分诊级别上调：这是抢救令，落点必须是这位患者本人。payload 曾经整段为 null，
           点「处理」只能落到一张与他无关的默认队列——患者一旦转住院，就变成「找不到这个人」。 -->
      <template v-else-if="isEmgUpgrade">
        <div class="space-y-3 text-sm">
          <div class="flex flex-wrap items-center gap-2 rounded-lg border border-red-200 bg-red-50 p-3">
            <span class="font-semibold text-red-700">{{ emgInfo.patientName || '患者' }}</span>
            <el-tag v-if="emgInfo.beforeLevelText || emgInfo.afterLevelText" size="small" type="danger">
              {{ emgInfo.beforeLevelText || '—' }} → {{ emgInfo.afterLevelText || '—' }}
            </el-tag>
            <el-tag v-if="emgInfo.mewsScore != null" size="small" type="info">MEWS {{ emgInfo.mewsScore }} 分</el-tag>
          </div>
          <div class="grid grid-cols-2 gap-2">
            <p v-if="emgInfo.emergencyNo"><strong>急诊号：</strong>{{ emgInfo.emergencyNo }}</p>
            <p v-if="emgInfo.deptName"><strong>就诊科室：</strong>{{ emgInfo.deptName }}</p>
            <p v-if="emgInfo.statusText"><strong>发出时状态：</strong>{{ emgInfo.statusText }}</p>
            <p><strong>通知时间：</strong>{{ fmtTime(message.sendTime) }}</p>
          </div>
        </div>
        <div class="mt-3 space-y-2 border-t pt-3">
          <p v-if="message.handleStatus !== 0" class="text-sm text-slate-500">
            该患者已由临床接手或已离科，本通知已闭环（{{ message.handleStatus === 2 ? '已关闭' : '已处理' }}），无需再处置。
          </p>
          <template v-else>
            <el-button v-perm="'opd:emergencyDoctor:edit'" :loading="emgAccepting" type="primary"
                       @click="acceptEmergency">
              接诊该患者
            </el-button>
            <p class="text-xs text-slate-400">接诊即接手这位患者，本通知随之闭环（他人先接诊时后端会拒绝）。</p>
          </template>
        </div>
      </template>

      <!-- 急诊待复评：分诊台的本职动作是「再评一次级」，不是点办结把提醒消掉。
           候选级别与意识档位由后端算好（payload.levelOptions / consciousnessOptions），前端只渲染。 -->
      <template v-else-if="isEmgReeval">
        <div class="space-y-3 text-sm">
          <div class="flex flex-wrap items-center gap-2 rounded-lg border border-red-200 bg-red-50 p-3">
            <span class="font-semibold text-red-700">已候诊 {{ payloadObj.waitMinutes || 0 }} 分钟</span>
            <el-tag size="small" type="danger">{{ payloadObj.triageLevelText || '未定级' }}</el-tag>
            <el-tag size="small" type="info">应接诊时限 {{ payloadObj.targetSeeMinutes || '' }} 分钟</el-tag>
            <el-tag v-if="payloadObj.mewsScore != null" size="small" type="warning">MEWS {{ payloadObj.mewsScore }} 分</el-tag>
          </div>
          <div class="grid grid-cols-2 gap-2">
            <p><strong>患者：</strong>{{ payloadObj.patientName || '' }}</p>
            <p><strong>急诊号：</strong>{{ payloadObj.emergencyNo || '' }}</p>
            <p><strong>就诊科室：</strong>{{ payloadObj.deptName || '' }}</p>
            <p><strong>超出时限：</strong>{{ overdueMinutes || '—' }}</p>
          </div>
        </div>
        <div v-if="message.handleStatus === 0 && reevalLevels.length" class="mt-3 space-y-2 border-t pt-3">
          <el-form label-width="84px" size="default">
            <el-form-item label="复评分级" required>
              <el-select v-model="reevalForm.triageLevel" class="w-56" placeholder="复评后级别">
                <el-option v-for="opt in reevalLevels" :key="opt.code" :label="opt.label" :value="opt.code"/>
              </el-select>
              <span class="ml-2 text-xs text-slate-400">只升不降</span>
            </el-form-item>
            <el-form-item label="意识状态" required>
              <el-select v-model="reevalForm.consciousness" class="w-56" placeholder="当前意识">
                <el-option v-for="opt in reevalConsciousness" :key="opt.code" :label="opt.label" :value="opt.code"/>
              </el-select>
            </el-form-item>
            <el-form-item label="复评原因" required>
              <el-input v-model="reevalForm.reason" :rows="2" maxlength="200" placeholder="重采到的意识与体征、判断依据"
                        show-word-limit type="textarea"/>
            </el-form-item>
          </el-form>
          <el-button v-perm="'opd:emergency:reeval'" :loading="reevalSubmitting" type="primary"
                     @click="submitReeval">
            提交复评
          </el-button>
          <p class="text-xs text-slate-400">复评后级别与叫号队列同步，本待办随之闭环。</p>
        </div>
        <p v-else-if="message.handleStatus === 0" class="mt-3 border-t pt-3 text-sm text-slate-500">
          这条提醒由旧版本发出，没有带复评档位，请到急诊分诊台复评；确已复评或患者已离科时，直接办结本条待办。
        </p>
        <p v-else class="mt-3 border-t pt-3 text-sm text-slate-500">
          该患者已接诊或已离科，本提醒已闭环（{{ message.handleStatus === 2 ? '已关闭' : '已处理' }}），无需再复评。
        </p>
      </template>

      <!-- 听班呼叫：呼叫单详情 + 到岗应答闭环 -->
      <template v-else-if="isDutyCall && dutyCallDetail">
        <div class="space-y-3 text-sm">
          <div class="flex flex-wrap items-center gap-2 rounded-lg border border-orange-200 bg-orange-50 p-3">
            <span class="font-semibold text-orange-700">{{ dutyCallDetail.callNo || '' }}</span>
            <el-tag :type="dutyCallStatusTagType(dutyCallDetail.status)" size="small">
              {{ dutyCallDetail.statusText || '未知状态' }}
            </el-tag>
            <el-tag v-if="dutyCallDetail.targetLevelText" type="info" size="small">
              {{ dutyCallDetail.targetLevelText }}听班
            </el-tag>
            <el-tag v-if="dutyCallDetail.patientName" size="small" type="warning">
              患者：{{ dutyCallDetail.patientName }}
              <span v-if="dutyCallDetail.patientLocation">（{{ dutyCallDetail.patientLocation }}）</span>
            </el-tag>
          </div>
          <div class="grid grid-cols-2 gap-2">
            <p><strong>值班：</strong>{{ dutyCallDetail.dutyDate || '' }} {{ dutyCallDetail.shiftTypeText || '' }}</p>
            <p><strong>呼叫科室：</strong>{{ dutyCallDetail.deptName || '' }}</p>
            <p><strong>呼叫时间：</strong>{{ fmtTime(dutyCallDetail.callTime) }}</p>
            <p><strong>到岗时间：</strong>{{ dutyCallDetail.arriveTime ? fmtTime(dutyCallDetail.arriveTime) : '未到岗' }}</p>
            <p v-if="dutyCallDetail.escalateTime" class="col-span-2 text-red-600">
              <strong>升级记录：</strong>{{ fmtTime(dutyCallDetail.escalateTime) }}
              （原 {{ dutyCallDetail.escalateFromLevelText || '' }} 未到岗，已升级）
            </p>
          </div>
          <p><strong>呼叫事由：</strong>{{ dutyCallDetail.callReason || '' }}</p>
          <p v-if="dutyCallDetail.targetPhone"><strong>值班电话：</strong>{{ dutyCallDetail.targetPhone }}</p>
        </div>
        <div v-if="dutyCallDetail.canArrive" class="space-y-2 border-t pt-3">
          <el-input v-model="arriveNote" :rows="2" maxlength="200" placeholder="到岗说明（选填，如 已到床旁）" show-word-limit
                    type="textarea"/>
          <el-button v-perm="'org:dutyCall:arrive'" :loading="handling" type="primary" @click="submitArrive">
            到岗应答
          </el-button>
        </div>
        <div v-else-if="dutyCallDetail.status === 0" class="border-t pt-3 text-sm text-gray-500">
          本次呼叫的被叫值班人不是当前登录人，到岗应答须由本人完成（到岗是有签字效力的确认，不能代办）。
        </div>
      </template>

      <!-- 急诊交班接收：移交清单逐条摊开，核对完直接办结（交班提交即自动承接，没有回执接口） -->
      <template v-else-if="isEmgHo">
        <EmgHandoverTodoHandle :message="message" @processed="onInnerProcessed"/>
      </template>

      <!-- 签名资格复核 / 需办证书：弹框内办理证书或吊销证书 -->
      <template v-else-if="isSignReview">
        <SignReviewTodoHandle :message="message" @processed="onInnerProcessed"/>
      </template>

      <!-- 病历待补签：弹框内写原因 + PIN 完成补签（与医生站「我的待补签」同一接口） -->
      <template v-else-if="isMakeupSign">
        <MakeupSignTodoHandle :message="message" @processed="onInnerProcessed"/>
      </template>

      <!-- 会诊邀请/进展：弹框内接诊与完成（结论直接回写住院病历），不跳会诊管理 -->
      <template v-else-if="isConsult">
        <ConsultTodoHandle :message="message" @processed="onInnerProcessed"/>
      </template>

      <!-- 病危/重通知上级审签：弹框内本人 PIN 复签（biz_id = 通知单 id），签完后端闭环待办 -->
      <template v-else-if="isNoticeReview">
        <CriticalNoticeReviewTodoHandle :message="message" @processed="onInnerProcessed"/>
      </template>

      <!-- 住院文书草稿超时：就地补要素并提交（签名、临床否决项与住院工作台同一套） -->
      <template v-else-if="isInpatDraft">
        <InpatDraftTodoHandle :message="message" @processed="onInnerProcessed"/>
      </template>

      <!-- 门诊病历类待办（草稿超时未提交 / 归档超期 / 质控问题 / 移交代补）：就地补交或办结，
           不再跳「病历列表 / 医生工作站」。跳转的两个硬伤：收件人常是科室上级/质控岗，
           没有医生站菜单（一跳就被守卫弹回工作台）；病历可能早已提交，列表里根本查不到这张单。 -->
      <template v-else-if="isEmr">
        <EmrTodoHandle :message="message" @processed="onInnerProcessed"/>
      </template>

      <!-- 检查/检验报告：结构化 HTML -->
      <template v-else-if="htmlContent">
        <div v-html="htmlContent"></div>
      </template>

      <!-- 其余类型：就地摊开事实（正文 + payload 业务要素），不再给「前往某页」的跳转。
           处置动作分两类：待办型在 footer 办结，通知型在 footer 标记已读。 -->
      <template v-else-if="!loading && message">
        <MessageBizInfo :message="message"/>
      </template>
    </div>
    <template #footer>
      <el-button v-if="showCloseTodo" v-perm="'portal:messages:edit'" :loading="closingTodo" type="primary"
                 @click="doCloseTodo">
        办结本条待办
      </el-button>
      <el-button v-else-if="showMarkRead" v-perm="'portal:messages:edit'" :loading="markingRead" type="primary"
                 @click="doMarkRead">
        标记已读
      </el-button>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {
  getCriticalValueDetail,
  getInspectionDetail,
  getLaboratoryDetail,
  handleCriticalValue,
  receiveCriticalValue
} from '@/api/medicaltech';
import {dutyCallArrive, getDutyCallDetail} from '@/api/dutyCall';
import {reevaluateEmergency, updateEmergencyStatus} from '@/api/emergency';
import {closeTodoMessage, readMessage} from '@/api/system';
import {getReconcileDiffList} from '@/api/settlement';
import InsuranceReconcileDiffEdit from '@/views/insurance/InsuranceReconcileDiffEdit.vue';
import EmrTodoHandle from '@/components/his/EmrTodoHandle.vue';
import InpatDraftTodoHandle from '@/components/his/InpatDraftTodoHandle.vue';
import ConsultTodoHandle from '@/components/his/ConsultTodoHandle.vue';
import CriticalNoticeReviewTodoHandle from '@/components/his/CriticalNoticeReviewTodoHandle.vue';
import SignReviewTodoHandle from '@/components/his/SignReviewTodoHandle.vue';
import MakeupSignTodoHandle from '@/components/his/MakeupSignTodoHandle.vue';
import EmgHandoverTodoHandle from '@/components/his/EmgHandoverTodoHandle.vue';
import MessageBizInfo from '@/components/his/MessageBizInfo.vue';
import {messageLabel} from '@/lib/messageCatalog';

const props = defineProps({
  modelValue: {type: Boolean, required: true},
  message: {type: null, required: true}
});
const emit = defineEmits();
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});
const bizType = computed(() => props.message?.bizType || '');
const isCritical = computed(() => bizType.value === 'critical');
// 听班呼叫：待办型消息必须在这里闭环「到岗应答」—— 只标已读等于没应答，
// 呼叫单还是「待到岗」，收件箱却看着像处理过了。
const isDutyCall = computed(() => bizType.value === 'duty-call' || bizType.value === 'duty-call-esc');
// 会诊邀请与会诊进展共用 bizType=consult：弹框内接诊 / 填结论完成，完成即回写住院病历
const isConsult = computed(() => bizType.value === 'consult');
// 急诊候诊超时：就地接诊（biz_id = 急诊记录 id，见 EmergencyServiceImpl#escalateOne 发送处）
const isEmgWait = computed(() => bizType.value === 'emg-wait');
// 分诊级别上调：同为急诊待办，但落点按患者而非候诊队列（见 messageCatalog 的 emg-reeval-up）
const isEmgUpgrade = computed(() => bizType.value === 'emg-reeval-up');
// 急诊待复评：分诊台就地复评（biz_id = 急诊记录 id），做完才算处置，不是点办结消提醒
const isEmgReeval = computed(() => bizType.value === 'emg-reeval');
// 值班协调（转诊催办）：转诊确认/取消限定开单科室或转入科室人员（ReferralServiceImpl#assertReferralAccessible），
// 总值班是协调人，不给他一键流转按钮，只把单据信息讲全
const isDutyCoord = computed(() => bizType.value === 'duty-coord');
// 医保对账差异：账期是否平是业务事实，只给「确认已核对」，账期补平后由 Trigger 自动办结
const isInsReconcile = computed(() => bizType.value === 'ins-reconcile');
// 门诊病历类消息：在弹框内就地处置（补交 / 办结），没有落地页跳转
const EMR_BIZ_TYPES = ['emr-draft-overdue', 'emr-arch', 'emr-qc', 'emr-draft-handover', 'emr-rework'];
const isEmr = computed(() => EMR_BIZ_TYPES.includes(bizType.value));
// 住院文书草稿超时：弹框内补要素 + 提交（签名/否决项与住院工作台同一套）
const isInpatDraft = computed(() => bizType.value === 'inpat-draft-overdue');
// 急诊交班接收：移交清单 + 确认办结（交班提交即自动承接）
const isEmgHo = computed(() => bizType.value === 'emg-ho');
// 签名资格复核 / 需办证书：biz_id = 员工 id，弹框内可签发或吊销
const isSignReview = computed(() => bizType.value === 'sign-review');
// 病危/重通知上级审签：biz_id = 通知单 id，弹框内本人 PIN 复签（收件人多无台账页菜单）
const isNoticeReview = computed(() => bizType.value === 'notice-review');
// 病历待补签：biz_id = 病历 id，本人写原因 + PIN 补签
const isMakeupSign = computed(() => bizType.value === 'sign');
/** 面板内已经自带动作与办结的类型：footer 不再重复给按钮 */
const SELF_ACTION_TYPES = [
  'critical', 'duty-call', 'duty-call-esc',
  'emg-wait', 'emg-reeval', 'emg-reeval-up', 'emg-ho',
  'consult', 'inpat-draft-overdue',
  'sign-review', 'sign', 'notice-review',
  'ins-reconcile',
  ...EMR_BIZ_TYPES,
];
const selfAction = computed(() => SELF_ACTION_TYPES.includes(bizType.value)
    // 旧版 emg-reeval 消息没带复评档位，面板给不出复评动作：退回 footer 办结，别让这条待办没有出口
    && !(isEmgReeval.value && props.message?.handleStatus === 0 && !(payloadObj.value?.levelOptions || []).length));
/** 待办型未办结：footer 给「办结本条待办」 */
const showCloseTodo = computed(() => !selfAction.value && props.message?.handleStatus === 0);
/** 通知型未读：footer 给「标记已读」（已读即闭环，只改本人这条消息） */
const showMarkRead = computed(() => !selfAction.value
    && props.message?.handleStatus == null
    && Number(props.message?.readStatus) === 0);
const closingTodo = ref(false);
const markingRead = ref(false);
const doCloseTodo = async () => {
  closingTodo.value = true;
  try {
    await closeTodoMessage(props.message.messageId);
    ElMessage.success('已办结');
    emit('processed');
    visible.value = false;
  } catch (error) {
    console.error('办结待办失败', error);
  } finally {
    closingTodo.value = false;
  }
};
const doMarkRead = async () => {
  markingRead.value = true;
  try {
    await readMessage(props.message.messageId);
    emit('processed');
    visible.value = false;
  } catch (error) {
    console.error('标记已读失败', error);
  } finally {
    markingRead.value = false;
  }
};
/** 子面板处置完成（补交/接诊/提交/办结）：刷新列表并关闭弹框，人留在待办页 */
const onInnerProcessed = () => {
  emit('processed');
  visible.value = false;
};
const payloadObj = computed(() => {
  try {
    return typeof props.message?.payload === 'string' ? JSON.parse(props.message.payload) : (props.message?.payload || {});
  } catch (e) {
    return {};
  }
});
// ---- 医保报盘日对账差异：读账期台账（不是现算），可就地逐笔处理 ----
const DIFF_PAGE_SIZE = 10;
const diffLoading = ref(false);
const diffRows = ref([]);
const diffTotal = ref(0);
const diffPage = ref(1);
const pendingDiffCount = ref(0);
const diffEditVisible = ref(false);
const diffEditRow = ref(null);
const fmtMoney = (val) => Number(val || 0).toFixed(2);
const diffTypeTag = (type) => ({1: 'danger', 2: 'warning', 3: 'info', 4: 'warning'}[type] || 'info');
const diffStatusTag = (status) => ({0: 'warning', 1: 'success', 2: 'success', 3: 'info', 4: 'info'}[status] || 'info');
/**
 * 账期差异读台账（biz_insurance_reconcile_diff）：按账期留存、带每笔处理结论。
 * 历史消息 payload 没带账期时列表留空，不造假数据。
 */
const loadInsDiffs = async () => {
  const billDate = payloadObj.value?.billDate;
  if (!billDate) {
    diffRows.value = [];
    diffTotal.value = 0;
    pendingDiffCount.value = 0;
    return;
  }
  diffLoading.value = true;
  try {
    const [pageRes, pendingRes] = await Promise.all([
      getReconcileDiffList({billDate, pageNum: diffPage.value, pageSize: DIFF_PAGE_SIZE}),
      getReconcileDiffList({billDate, handleStatus: 0, pageNum: 1, pageSize: 1})
    ]);
    diffRows.value = pageRes?.data?.records || [];
    diffTotal.value = pageRes?.data?.total || 0;
    pendingDiffCount.value = pendingRes?.data?.total || 0;
  } catch (error) {
    console.error('拉取对账差异台账失败', error);
  } finally {
    diffLoading.value = false;
  }
};
const openDiffHandle = (row) => {
  diffEditRow.value = row;
  diffEditVisible.value = true;
};
// 换一条消息就丢掉上一条的明细，避免账期串台；对账消息打开即加载台账
watch(() => props.message?.messageId, () => {
  diffRows.value = [];
  diffTotal.value = 0;
  diffPage.value = 1;
  pendingDiffCount.value = 0;
  if (isInsReconcile.value) {
    loadInsDiffs();
  }
}, {immediate: true});
const emgAccepting = ref(false);
/**
 * 分诊升级消息的展示口径：payload 优先，历史消息（581 之前发出的 payload 为 null）退回标题/正文解析。
 * 标题是固定格式「急诊分诊升级：{患者}（{前} → {后}）」，正文是「急诊 {急诊号} 患者 {患者} 的分诊级别由…（MEWS n 分）」，
 * 解析不出来的字段就整行不显示——比渲染一排「—」更像系统，而不是坏掉的系统。
 */
const emgInfo = computed(() => {
  const p = payloadObj.value || {};
  const title = String(props.message?.title || '');
  const content = String(props.message?.content || '');
  const nameInTitle = title.match(/：(.*?)（/);
  const levelInTitle = title.match(/（(.*?)\s*→\s*(.*?)）/);
  const noInContent = content.match(/急诊\s*(JZ\w+)/);
  const mewsInContent = content.match(/MEWS\s*(\d+)\s*分/);
  return {
    patientName: p.patientName || (nameInTitle ? nameInTitle[1] : ''),
    beforeLevelText: p.beforeLevelText || (levelInTitle ? levelInTitle[1] : ''),
    afterLevelText: p.afterLevelText || (levelInTitle ? levelInTitle[2] : ''),
    emergencyNo: p.emergencyNo || (noInContent ? noInContent[1] : ''),
    deptName: p.deptName || '',
    mewsScore: p.mewsScore != null ? p.mewsScore : (mewsInContent ? Number(mewsInContent[1]) : null),
    statusText: p.statusText || '',
  };
});
const overdueMinutes = computed(() => {
  const wait = Number(payloadObj.value.waitMinutes || 0);
  const target = Number(payloadObj.value.targetSeeMinutes || 0);
  return wait > 0 && target > 0 && wait > target ? `${wait - target} 分钟` : '';
});
const acceptEmergency = async () => {
  if (!props.message?.bizId) {
    ElMessage.warning('这条待办缺少急诊记录 id，无法就地接诊，请前往急诊工作站');
    return;
  }
  emgAccepting.value = true;
  try {
    await updateEmergencyStatus(props.message.bizId, 2);
    ElMessage.success('已接诊，该患者已离开候诊队列');
    emit('processed');
    visible.value = false;
  } catch (e) {
    // 错误文案由全局拦截器提示（无权限 / 已被他人接诊 各有后端原文）
    console.error('急诊接诊失败', e);
  } finally {
    emgAccepting.value = false;
  }
};

/** 复评表单：默认带出当前级别，避免「没动过就提交」被审计当成一次假复评 */
const reevalForm = ref({triageLevel: null, consciousness: null, reason: ''});
const reevalSubmitting = ref(false);
const reevalLevels = computed(() => payloadObj.value?.levelOptions || []);
const reevalConsciousness = computed(() => payloadObj.value?.consciousnessOptions || []);
/** 换一条消息重置表单：否则上一位患者的级别/原因会跟着带进下一条复评 */
watch(() => props.message?.messageId, () => {
  reevalForm.value = {
    triageLevel: payloadObj.value?.triageLevel ?? null,
    consciousness: null,
    reason: '',
  };
}, {immediate: true});
const submitReeval = async () => {
  const {triageLevel, consciousness, reason} = reevalForm.value;
  if (!props.message?.bizId) {
    ElMessage.warning('这条待办缺少急诊记录 id，无法就地复评');
    return;
  }
  if (!triageLevel || !consciousness) {
    ElMessage.warning('请选择复评分级与意识状态');
    return;
  }
  if (!String(reason || '').trim()) {
    ElMessage.warning('请填写复评原因');
    return;
  }
  reevalSubmitting.value = true;
  try {
    await reevaluateEmergency({
      id: props.message.bizId,
      triageLevel,
      consciousness,
      reason: String(reason).trim(),
    });
    ElMessage.success('复评已提交，该提醒自动闭环');
    emit('processed');
    visible.value = false;
  } catch (e) {
    // 文案由全局拦截器提示（只升不降 / 已被接诊 / 越权各有后端原文）
    console.error('急诊复评失败', e);
  } finally {
    reevalSubmitting.value = false;
  }
};

/** 收件箱不再有落地页跳转：处置都在本弹框内完成，没有「前往某页」的入口，也不需要探菜单权限
 */
const loading = ref(false);
// inspection / report 走结构化 HTML（与报告详情同口径）；critical 走 Vue 模板（带动作）
const htmlContent = ref('');
const criticalDetail = ref(null);
// 听班呼叫单详情（bizId → 呼叫单）
const dutyCallDetail = ref(null);
const arriveNote = ref('');
const dialogTitle = computed(() => {
  if (!props.message)
    return '消息详情';
  const label = messageLabel(bizType.value);
  const prefix = CATALOG_PREFIX[bizType.value] || '';
  return prefix ? `${prefix} · ${label}` : props.message.title || label;
});
const CATALOG_PREFIX = {
  inspection: '检查报告详情',
  report: '检验报告详情',
  critical: '危急值处置',
  'duty-call': '听班呼叫',
  'duty-call-esc': '听班呼叫超时升级',
};
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '');
const loadDetail = async () => {
  if (!props.message)
    return;
  loading.value = true;
  htmlContent.value = '';
  criticalDetail.value = null;
  dutyCallDetail.value = null;
  try {
    const id = props.message.bizId;
    if (bizType.value === 'inspection') {
      htmlContent.value = await renderInspection(id);
    } else if (bizType.value === 'report') {
      htmlContent.value = await renderLaboratory(id);
    } else if (isCritical.value) {
      await loadCritical(id);
    } else if (isDutyCall.value) {
      await loadDutyCall(id);
    }
    // 其他类型：直接展示 message.content（模板里兜底）
  } catch (error) {
    console.error('加载消息详情失败', error);
    
  } finally {
    loading.value = false;
  }
};
const loadCritical = async (id) => {
  const res = await getCriticalValueDetail(id);
  if (!res.data) {
    ElMessage.warning('未找到该危急值记录');
    return;
  }
  criticalDetail.value = res.data;
};
/* ---------- 听班呼叫：取呼叫单详情 + 到岗应答闭环 ---------- */
const loadDutyCall = async (id) => {
  const res = await getDutyCallDetail(id);
  if (!res.data) {
    ElMessage.warning('未找到该听班呼叫单');
    return;
  }
  dutyCallDetail.value = res.data;
};
/** 呼叫状态配色：待到岗橙、已到岗绿、已超时升级红、已取消灰 */
const dutyCallStatusTagType = (status) => {
  if (status === 1) return 'success';
  if (status === 2) return 'danger';
  if (status === 3) return 'info';
  return 'warning';
};
const submitArrive = async () => {
  if (!dutyCallDetail.value)
    return;
  handling.value = true;
  try {
    await dutyCallArrive({id: dutyCallDetail.value.id, arriveNote: arriveNote.value.trim()});
    ElMessage.success('已登记到岗，呼叫单闭环');
    await loadDutyCall(dutyCallDetail.value.id);
    arriveNote.value = '';
    emit('processed');
  } catch (error) /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
  } finally {
    handling.value = false;
  }
};
/* ---------- 检查/检验报告结构化渲染（自 MessagesView 收口至此） ---------- */
const renderInspection = async (recordId) => {
  const res = await getInspectionDetail(recordId);
  const record = res.data?.record || res.data;
  if (!record) {
    ElMessage.warning('未找到检查记录');
    return '';
  }
  return `
    <div class="space-y-3 text-sm">
      <div class="grid grid-cols-2 gap-2">
        <p><strong>患者姓名：</strong>${record.patientName || ''}</p>
        <p><strong>检查项目：</strong>${record.inspectionItemName || ''}</p>
        <p><strong>检查部位：</strong>${record.bodyPart || ''}</p>
        <p><strong>检查目的：</strong>${record.inspectionPurpose || ''}</p>
        <p><strong>临床诊断：</strong>${record.clinicalDiagnosis || ''}</p>
      </div>
      ${record.resultDescription ? `
      <div class="border-t pt-3">
        <p class="font-bold text-slate-700 mb-2">检查所见：</p>
        <p class="text-sm bg-slate-50 p-2 rounded whitespace-pre-wrap">${record.resultDescription}</p>
      </div>` : ''}
      ${record.resultConclusion ? `
      <div class="border-t pt-3">
        <p class="font-bold text-emerald-700 mb-2">影像诊断/印象：</p>
        <p class="text-sm bg-emerald-50 p-2 rounded whitespace-pre-wrap">${record.resultConclusion}</p>
      </div>` : ''}
      ${record.suggestions ? `
      <div class="border-t pt-3">
        <p class="font-bold text-slate-700 mb-2">建议：</p>
        <p class="text-sm bg-blue-50 p-2 rounded whitespace-pre-wrap">${record.suggestions}</p>
      </div>` : ''}
    </div>`;
};
const renderLaboratory = async (recordId) => {
  const res = await getLaboratoryDetail(recordId);
  const detail = res.data;
  const record = detail?.record || {};
  const results = detail?.results || [];
  let resultsHtml = '';
  if (results.length > 0) {
    resultsHtml = `
      <div class="border-t pt-3">
        <p class="font-bold text-slate-700 mb-2">检验结果明细（共 ${results.length} 项）</p>
        <table class="w-full text-sm border-collapse">
          <thead>
            <tr class="bg-slate-100">
              <th class="border border-slate-300 px-3 py-2 text-left">项目名称</th>
              <th class="border border-slate-300 px-3 py-2 text-left">结果</th>
              <th class="border border-slate-300 px-3 py-2 text-left">单位</th>
              <th class="border border-slate-300 px-3 py-2 text-left">参考范围</th>
              <th class="border border-slate-300 px-3 py-2 text-left">状态</th>
            </tr>
          </thead>
          <tbody>
            ${results.map((r) => `
              <tr>
                <td class="border border-slate-300 px-3 py-2">${r.laboratoryItemName || ''}</td>
                <td class="border border-slate-300 px-3 py-2 ${r.abnormalFlag === 1 ? 'text-red-600 font-bold' : ''}">${r.resultValue || ''}</td>
                <td class="border border-slate-300 px-3 py-2">${r.resultUnit || ''}</td>
                <td class="border border-slate-300 px-3 py-2">${r.referenceRange || ''}</td>
                <td class="border border-slate-300 px-3 py-2">${r.abnormalFlagText || ''}</td>
              </tr>`).join('')}
          </tbody>
        </table>
      </div>`;
  }
  return `
    <div class="space-y-3 text-sm">
      <div class="grid grid-cols-2 gap-2">
        <p><strong>患者姓名：</strong>${record.patientName || ''}</p>
        <p><strong>检验项目：</strong>${record.laboratoryItemName || ''}</p>
      </div>
      ${resultsHtml}
    </div>`;
};
/* ---------- 危急值闭环动作 ---------- */
const receiving = ref(false);
const handleMeasure = ref('');
const handling = ref(false);
/** 1 待接收 → 可确认接收；2 已接收 → 可填处置；3 已处置 / 4 已作废 → 只读 */
const canReceive = computed(() => criticalDetail.value?.status === 1);
const canHandle = computed(() => criticalDetail.value?.status === 2);
const submitReceive = async () => {
  if (!criticalDetail.value)
    return;
  receiving.value = true;
  try {
    await receiveCriticalValue(criticalDetail.value.id);
    ElMessage.success('已确认接收，请及时填写处置措施');
    await loadCritical(criticalDetail.value.id);
    emit('processed');
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    receiving.value = false;
  }
};
const submitHandle = async () => {
  if (!criticalDetail.value)
    return;
  if (!handleMeasure.value.trim()) {
    ElMessage.warning('请填写处置措施');
    return;
  }
  handling.value = true;
  try {
    await handleCriticalValue(criticalDetail.value.id, handleMeasure.value.trim());
    ElMessage.success('处置已记录，危急值闭环完成');
    await loadCritical(criticalDetail.value.id);
    emit('processed');
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    handling.value = false;
  }
};
watch(visible, (v) => {
  if (v) {
    handleMeasure.value = '';
    arriveNote.value = '';
    loadDetail();
  }
});
</script>
