<template>
  <div class="p-4" :class="{'p-screen--wall': isWall}">
    <!-- 顶部：科室/病区选择 + 病区概况。墙屏模式（meta.wall）下不给控件，只显示 URL 带进来的科室/病区 -->
    <div class="bg-white rounded-lg shadow-sm px-4 py-3 mb-4 flex flex-wrap items-center gap-x-6 gap-y-3">
      <div v-if="isWall" class="flex items-baseline gap-3">
        <span class="text-[22px] font-bold tracking-wider text-[#0F172A]">病区护理大屏</span>
        <span class="text-[15px] text-gray-500">{{ currentDeptName }} · {{ wardLabel }}</span>
      </div>
      <div v-else class="flex items-center gap-2">
        <span class="text-[13px] text-gray-500">科室</span>
        <!-- 病区监护只看「住院」服务范围的科室：体检中心、门诊、医技、药房没有住院床位，不该出现在这里 -->
        <DeptTreeSelect v-model="deptId" mode="LEAF" dept-type="4" placeholder="请选择科室" @change="onDeptChange"/>
        <span class="text-[13px] text-gray-500 ml-2">病区</span>
        <el-select v-model="wardId" :fit-input-width="false" style="width: 180px">
          <el-option label="全部病区" value="ALL"/>
          <el-option v-for="w in wardOptions" :key="w.wardId" :label="w.wardName" :value="w.wardId"/>
        </el-select>
      </div>

      <div class="flex items-center gap-6 ml-auto">
        <div class="text-center">
          <div class="text-[22px] font-bold leading-6">
            {{ stats.occupied }}<span class="text-[13px] font-normal text-gray-400">/{{ wardBeds.length }}</span>
          </div>
          <div class="text-[12px] text-gray-500">在院 / 床位</div>
        </div>
        <div class="text-center">
          <div class="text-[22px] font-bold leading-6 text-[#0E9488]">{{ stats.devices }}</div>
          <div class="text-[12px] text-gray-500">床旁设备</div>
        </div>
        <div class="text-center">
          <div class="text-[22px] font-bold leading-6" :class="stats.alarm ? 'text-red-600' : 'text-gray-400'">
            {{ stats.alarm }}
          </div>
          <div class="text-[12px] text-gray-500">设备告警</div>
        </div>
        <div class="text-center">
          <div class="text-[22px] font-bold leading-6" :class="stats.uncovered ? 'text-orange-600' : 'text-gray-500'">
            {{ stats.uncovered }}
          </div>
          <div class="text-[12px] text-gray-500">未接设备</div>
        </div>
        <div class="text-center">
          <div class="text-[22px] font-bold leading-6 text-gray-500">{{ stats.free }}</div>
          <div class="text-[12px] text-gray-500">空床</div>
        </div>
      </div>

      <div class="flex items-center gap-2 text-[12px] text-gray-400">
        <span class="inline-block w-2 h-2 rounded-full bg-green-500 animate-pulse"></span>
        自动刷新 {{ isWall ? 30 : 10 }}s · {{ lastRefresh || '' }}
        <!-- 静音开关只在顶栏（Header）一处，本页不再重复；这里只提示浏览器的解锁状态。墙屏不发声，故整段隐藏 -->
        <span v-if="!isWall && !alertAudioReady" class="text-orange-500" title="浏览器要求页面先被点击过才能出声，点页面任意处即可">
          声音未解锁（点页面任意处）
        </span>
        <span v-if="!isWall && alertMuted" class="text-gray-400">提示音已静音（顶栏可开）</span>
        <span class="text-gray-400">当前 {{ alarmCount }} 条告警</span>
        <span v-if="!isWall && lastBeepText" class="text-gray-400">上次发声 {{ lastBeepText }}</span>
        <span v-if="recentAlarmText" class="text-orange-600 max-w-[300px] truncate" :title="recentAlarmText">
          最近告警 {{ recentAlarmText }}
        </span>
        <el-button v-if="!isWall" size="small" type="primary" plain :icon="Refresh" :loading="loading" @click="loadBeds()">刷新</el-button>
      </div>
    </div>

    <!-- 床位卡：一床一卡，床旁设备指标挂在患者卡上。
         作业页按卡片最小宽 460px 自适应列数（宽屏约 500px 一卡），避免大屏上 3 列把单卡拉到 700px 宽；
         5 格体征 + 血压「123/75」在 500px 卡宽里仍读得清。墙屏另有固定 3 列。 -->
    <div v-loading="loading" class="grid gap-3"
         :class="isWall ? 'p-screen-grid' : 'grid-cols-[repeat(auto-fill,minmax(460px,1fr))]'">
      <div v-for="bed in visibleBeds" :key="bed.bedId"
           class="bg-white rounded-lg shadow-sm border border-gray-100 overflow-hidden transition hover:shadow-md"
           :class="[bed.patientName ? '' : 'opacity-60', (bed.patientName && (isWall || pumpsOf(bed).length || bedSensorOf(bed))) ? 'cursor-pointer' : '']"
           @click="openBed(bed)">
        <!-- 卡头：床号 + 护理级别 + 告警 -->
        <div class="flex items-center gap-1.5 px-2.5 py-1.5 border-b"
             :class="cardHeaderClass(bed)">
          <span class="text-[15px] font-bold">{{ bed.bedNo }} 床</span>
          <!-- 看“全部病区”时床号会重复（每个病区都有 01 床），必须带病区名才分得清 -->
          <span v-if="wardId === 'ALL' && bed.wardName" class="text-[12px] font-normal text-gray-500">{{ bed.wardName }}</span>
          <el-tag v-if="pumpsOf(bed).length" size="small" type="success" effect="plain">
            输液泵{{ pumpsOf(bed).length > 1 ? ' ×' + pumpsOf(bed).length : '' }}
          </el-tag>
          <el-tag v-if="bed.patientName && bed.nursingLevelText" size="small" effect="plain">
            {{ bed.nursingLevelText }}
          </el-tag>
          <el-tag v-if="bed.critical" size="small" type="danger" effect="dark">危重</el-tag>
          <el-tag v-if="pumpsOf(bed).some(p => p.alarm) || bedSensorOf(bed)?.vitalBad || monitorOf(bed)?.vitalBad" size="small" type="danger" effect="dark" class="ml-auto">
            设备告警
          </el-tag>
        </div>

        <div class="px-2.5 py-2" :class="bed.patientName ? '' : 'text-gray-400'">
          <template v-if="bed.patientName">
            <div class="flex items-baseline gap-2">
              <span class="text-[17px] font-semibold truncate">{{ bed.patientName }}</span>
              <span class="text-[12px] text-gray-500">{{ genderText(bed.gender) }} · {{ bed.age ? bed.age + '岁' : '年龄未录' }}</span>
            </div>
            <div class="mt-0.5 text-[12px] text-gray-500 flex items-center gap-3">
              <span>住院 <b class="text-gray-700">{{ bed.admitDays ?? '' }}</b> 天</span>
              <span class="truncate">医生 {{ bed.doctorName || '' }}</span>
            </div>
            <div class="mt-1 text-[12px] text-orange-600 truncate" v-if="bed.allergyHistory">
              过敏：{{ bed.allergyHistory }}
            </div>

            <!-- 床旁设备实时指标：一台患者可挂多台泵（多通道输液），按绑定关系逐台列。
                 墙屏只留卡头的「输液泵 ×n」标签，通道明细属于坐下来的作业页 -->
            <div class="mt-2 rounded-md border border-gray-100 bg-gray-50 px-2.5 py-1.5" v-if="!isWall && pumpsOf(bed).length">
              <div class="flex items-center justify-between mb-1">
                <span class="text-[12px] text-gray-500">床旁输液泵</span>
                <span class="text-[11px] text-gray-400">住院申领 · 设备科台账</span>
              </div>
              <div v-for="p in pumpsOf(bed)" :key="p.id"
                   class="py-1.5 border-b last:border-b-0 border-gray-200/70">
                <div class="flex items-center justify-between text-[12px] text-gray-500">
                  <span class="truncate">输液泵 <b class="text-gray-700">{{ p.deviceNo }}</b>
                    <span class="ml-1 text-gray-400">{{ p.bindSourceText }} · {{ shortTime(p.bindTime) }}</span>
                  </span>
                  <span class="flex items-center gap-1" :class="p.online ? 'text-green-600' : 'text-gray-400'">
                    <span class="inline-block w-1.5 h-1.5 rounded-full"
                          :class="p.online ? 'bg-green-500' : 'bg-gray-400'"></span>
                    {{ p.telemetry ? (p.online ? '在线' : '离线') : '未上报' }}
                  </span>
                </div>
                <div class="mt-1 flex items-end justify-between">
                  <div class="flex items-end gap-4">
                    <div>
                      <span class="text-[16px] font-bold leading-5" :class="p.online ? 'text-[#1269B5]' : 'text-gray-400'">{{ metric(p.telemetry, 'rate') }}</span>
                      <span class="text-[11px] text-gray-500 ml-0.5">滴/分</span>
                    </div>
                    <div>
                      <span class="text-[16px] font-bold leading-5" :class="p.online ? 'text-gray-700' : 'text-gray-400'">{{ metric(p.telemetry, 'remainingMl') }}</span>
                      <span class="text-[11px] text-gray-500 ml-0.5">ml</span>
                    </div>
                    <div>
                      <span class="text-[16px] font-bold leading-5"
                            :class="!p.online ? 'text-gray-400' : lowBattery(p.telemetry) ? 'text-red-600' : 'text-gray-700'">
                        {{ metric(p.telemetry, 'battery') }}</span>
                      <span class="text-[11px] text-gray-500 ml-0.5">%</span>
                    </div>
                  </div>
                  <div class="flex items-center gap-3 text-[12px]">
                    <span v-if="p.telemetry" class="text-[#1269B5] cursor-pointer" @click.stop="openPumpTrend(p)">趋势</span>
                  </div>
                </div>
              </div>
            </div>

            <!-- 床垫体征：与输液泵分开显示，护士一眼区分「输注」和「在床/生命体征」 -->
            <div v-if="bedSensorOf(bed)" class="mt-2 rounded-md border border-gray-100 bg-gray-50 px-2.5 py-1.5">
              <div class="flex items-center justify-between text-[12px] text-gray-500">
                <span>智能床垫 <b class="text-gray-700">{{ bedSensorOf(bed).deviceNo }}</b></span>
                <span class="flex items-center gap-1" :class="bedSensorOf(bed).online ? 'text-green-600' : 'text-gray-400'">
                  <span class="inline-block w-1.5 h-1.5 rounded-full"
                        :class="bedSensorOf(bed).online ? 'bg-green-500' : 'bg-gray-400'"></span>
                  {{ bedSensorOf(bed).online ? '在线' : '离线' }}
                </span>
              </div>
              <div class="mt-1 grid grid-cols-3 gap-2 text-center">
                <div>
                  <div class="text-[11px] text-gray-400">心率</div>
                  <div class="text-[16px] font-bold leading-5"
                       :class="!bedSensorOf(bed).online ? 'text-gray-400' : bedSensorOf(bed).hrBad ? 'text-red-600' : 'text-gray-800'">
                    {{ bedSensorOf(bed).inBed && bedSensorOf(bed).hr ? bedSensorOf(bed).hr : '' }}<span class="text-[10px] text-gray-400 ml-0.5">bpm</span>
                  </div>
                </div>
                <div>
                  <div class="text-[11px] text-gray-400">呼吸</div>
                  <div class="text-[16px] font-bold leading-5"
                       :class="!bedSensorOf(bed).online ? 'text-gray-400' : bedSensorOf(bed).rrBad ? 'text-red-600' : 'text-gray-800'">
                    {{ bedSensorOf(bed).inBed && bedSensorOf(bed).rr ? bedSensorOf(bed).rr : '' }}<span class="text-[10px] text-gray-400 ml-0.5">次/分</span>
                  </div>
                </div>
                <div>
                  <div class="text-[11px] text-gray-400">在床状态</div>
                  <div class="text-[16px] font-bold leading-5"
                       :class="!bedSensorOf(bed).online ? 'text-gray-400' : bedSensorOf(bed).inBed ? 'text-[#0E9488]' : 'text-orange-600'">
                    {{ !bedSensorOf(bed).online ? '离线' : bedSensorOf(bed).inBed ? '在床' : '离床' }}
                  </div>
                </div>
              </div>
              <!-- 体动与累计翻身：原「病区床位安全」页只多这两列，合并后在这里看，不再单开一页 -->
              <div class="mt-1.5 flex items-center justify-between border-t border-gray-200/70 pt-1.5 text-[11px] text-gray-500">
                <span>体动 <b class="text-gray-800">{{ bedSensorOf(bed).online && bedSensorOf(bed).movement != null ? bedSensorOf(bed).movement : '—' }}</b> 次</span>
                <span>累计翻身 <b class="text-gray-800">{{ bedSensorOf(bed).online && bedSensorOf(bed).turns != null ? bedSensorOf(bed).turns : '—' }}</b> 次</span>
              </div>
            </div>
            <!-- 床旁监护仪：生命体征数值 + ECG 波形，固定床旁按床号对齐 -->
            <div v-if="monitorOf(bed)" class="mt-2 rounded-md border border-gray-100 bg-gray-50 px-2.5 py-1.5">
              <div class="flex items-center justify-between text-[12px] text-gray-500">
                <span>床旁监护仪 <b class="text-gray-700">{{ monitorOf(bed).deviceNo }}</b></span>
                <span class="flex items-center gap-1" :class="monitorOf(bed).online ? 'text-green-600' : 'text-gray-400'">
                  <span class="inline-block w-1.5 h-1.5 rounded-full"
                        :class="monitorOf(bed).online ? 'bg-green-500' : 'bg-gray-400'"></span>
                  {{ monitorOf(bed).online ? '在线' : '离线' }}
                </span>
              </div>
              <!-- 离线监护仪的读数是最后上报的旧值，统一压灰：不按"当前生命体征"读 -->
              <div class="mt-1 grid grid-cols-5 gap-1 text-center">
                <div class="min-w-0">
                  <div class="text-[11px] text-gray-400">心率</div>
                  <div class="whitespace-nowrap text-[16px] font-bold leading-5"
                       :class="!monitorOf(bed).online ? 'text-gray-400' : monitorOf(bed).hrBad ? 'text-red-600' : 'text-gray-800'">
                    {{ monitorOf(bed).hr ?? '' }}<span class="text-[10px] text-gray-400 ml-0.5">bpm</span>
                  </div>
                </div>
                <div class="min-w-0">
                  <div class="text-[11px] text-gray-400">血氧</div>
                  <div class="whitespace-nowrap text-[16px] font-bold leading-5"
                       :class="!monitorOf(bed).online ? 'text-gray-400' : monitorOf(bed).spo2Bad ? 'text-red-600' : 'text-gray-800'">
                    {{ monitorOf(bed).spo2 ?? '' }}<span class="text-[10px] text-gray-400 ml-0.5">%</span>
                  </div>
                </div>
                <div class="min-w-0">
                  <div class="text-[11px] text-gray-400">血压</div>
                  <div class="whitespace-nowrap text-[16px] font-bold leading-5"
                       :class="!monitorOf(bed).online ? 'text-gray-400' : monitorOf(bed).bpBad ? 'text-red-600' : 'text-gray-800'">
                    {{ monitorOf(bed).sbp ?? '—' }}/{{ monitorOf(bed).dbp ?? '—' }}
                  </div>
                </div>
                <div class="min-w-0">
                  <div class="text-[11px] text-gray-400">呼吸</div>
                  <div class="whitespace-nowrap text-[16px] font-bold leading-5"
                       :class="!monitorOf(bed).online ? 'text-gray-400' : monitorOf(bed).rrBad ? 'text-red-600' : 'text-gray-800'">
                    {{ monitorOf(bed).rr ?? '' }}<span class="text-[10px] text-gray-400 ml-0.5">次/分</span>
                  </div>
                </div>
                <div class="min-w-0">
                  <div class="text-[11px] text-gray-400">体温</div>
                  <div class="whitespace-nowrap text-[16px] font-bold leading-5"
                       :class="!monitorOf(bed).online ? 'text-gray-400' : monitorOf(bed).tempBad ? 'text-red-600' : 'text-gray-800'">
                    {{ monitorOf(bed).temp ?? '' }}<span class="text-[10px] text-gray-400 ml-0.5">℃</span>
                  </div>
                </div>
              </div>
              <!-- ECG 波形窗只给作业页：墙屏 3~5 米外看不清波形，逐点动画反而抢注意力 -->
              <div v-if="!isWall" class="mt-1.5 flex items-center gap-2">
                <span class="text-[11px] text-gray-400 shrink-0 w-16 truncate">{{ monitorOf(bed).rhythmLabel || '—' }}</span>
                <MonitorEcgCanvas class="flex-1" :data="monitorOf(bed).wave?.ecg || []"/>
              </div>
            </div>
            <!-- 一个设备都没有时只给一行，不再铺三块虚线占位，护士扫一眼就知道“这张床没接设备” -->
            <div v-if="!pumpsOf(bed).length && !bedSensorOf(bed) && !monitorOf(bed)"
                 class="mt-2 rounded-md border border-dashed border-gray-200 px-2.5 py-1.5 text-center text-[12px] text-gray-400"
                 title="在「物资设备 · 设备共享调配」申请，设备科发放后绑定">
              未接入床旁设备
            </div>
            <div v-if="pumpsOf(bed).length || bedSensorOf(bed) || monitorOf(bed)"
                 class="mt-2 flex items-center justify-between text-[12px] text-gray-400">
              <span>{{ lastDeviceTime(bed) ? '更新 ' + lastDeviceTime(bed) : '' }}</span>
              <span v-if="!isWall" class="text-[#1269B5] cursor-pointer" @click.stop="openTrend(bed)">查看患者趋势 ›</span>
            </div>
          </template>
          <template v-else>
            <div class="text-[15px] font-medium">{{ bed.bedNo }} 床 · 空床</div>
            <div class="mt-1 text-[12px]">可收治</div>
          </template>
        </div>
      </div>
    </div>

    <div v-if="!loading && !visibleBeds.length" class="text-center text-gray-400 py-16">
      该科室暂无床位数据{{ loadError ? '：' + loadError : '' }}
    </div>

    <!-- 墙屏下钻：点床位卡看这一床的患者明细（数据取本页同一帧，弹框不二次取数） -->
    <WardBedDetailDialog v-if="isWall" v-model="bedDetailVisible" :card="bedDetailCard" :events="bedDetailEvents" wide/>
    <DeviceHistoryDialog v-else v-model="trendVisible" :device="trendDevice"/>
  </div>
</template>

<script setup>
/**
 * 病区患者监护大屏（护士站视角）。一个页面两种形态：
 *   - 作业页 `/iot-ward`：10 秒轮询 + SSE 秒达 + 告警发声 + 泵通道明细 + ECG 波形 + 趋势下钻；
 *   - 墙屏 `/board/ward`（`meta.wall`）：30 秒轮询、无 SSE 无发声、放大版面、隐藏趋势/波形/泵通道，
 *     点床位卡改开「这一床的患者明细」弹框。URL 带 `?deptId=&wardId=` 绑定科室/病区，装屏时写死链接。
 * 两块形态共用本页一套取数与判定（原「病区护理大屏」独立页已并入，不再各写一份阈值与设备归属逻辑）。
 *
 * 设计口径（对齐 IHE PCD DEC / Philips IntelliBridge / 迈瑞 eGateway 的做法）：
 * 界面以「患者/床位」为主键，设备只是挂在患者身上的数据源——护士关心的是「3 床这个人的输液/体征现在怎么样」，
 * 不是「PUMP-03 这台泵的原始指标」。所以这里不铺设备清单，而是：
 *   1) 病区床位图（HIS 住院域，权威患者信息）
 *   2) 设备—患者绑定关系（biz_iot_device_bind，绑定对象是住院就诊 admissionId）
 *   3) 输液泵最新值 + 床垫体征（时序库，按 device_no / bed_no 对齐）
 * 三者按 admissionId/床号合并：泵跟着患者走，转床不用重绑；床垫固定在床位。
 * <p>
 * 本页严格只读：绑定/解绑统一由「物资设备 · 设备共享调配」的发放/验收触发，监控页不出现任何设备操作按钮。
 * 设备清单页 /iot-devices 保留为设备科/运维视角。
 *
 * 入口不依赖「病区列表」接口（那个在非住院岗位可能取不到），直接给科室下拉：
 * 监控大屏是全院的屏，科室下拉取全院（scope=ALL），选哪个科室就看哪个科室的床；
 * 床位图走 /board/ward/bedMap（全院口径），不再按登录岗位科室收口。
 */
import {computed, onMounted, onUnmounted, ref} from 'vue';
import {useRoute} from 'vue-router';
import {Refresh} from '@element-plus/icons-vue';
import {ElMessage} from 'element-plus';
import {getBoardWardBedMap} from '@/api/board';
import {iotBoardActiveBinds, iotBoardDeviceSelectList, iotBoardEventListPage, iotBoardLatestList, iotBoardWaveformList} from '@/api/iotBoard';
// 设备告警实时流：设备事件（阻塞/余量/断电）落库即推一帧；断线退回本页 10 秒轮询
import {openIotAlarmStream} from '@/api/iotAlarmStream';
import {BOARD_ALARM_STREAM_PATH} from '@/api/iotBoard';
import MonitorEcgCanvas from './MonitorEcgCanvas.vue';
// 提示音：与顶栏站内消息共用同一套静音开关与音色（浏览器解锁策略也在那个模块处理）
import {ALARM_REPEAT_MS, alertAudioReady, alertMuted, lastAlertAt, playAlert} from '@/lib/alertSound';
import {loadDeptTreeOptions, flattenDeptTree} from '@/lib/deptOptions';
import {deviceMatchesBed} from '@/lib/iotBedMatch';
import {genderText, isStale, metricValue, numberValue, shortTime, truthy} from '@/lib/iotTelemetry';
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue';
import DeviceHistoryDialog from './DeviceHistoryDialog.vue';
import WardBedDetailDialog from './WardBedDetailDialog.vue';

const route = useRoute();
/** 墙屏模式（`/board/ward` → meta.wall）：同一份数据、同一套判定，只换刷新节奏、字号与可见模块 */
const isWall = !!route.meta?.wall;
/** 作业页 10 秒；墙屏 30 秒（与原病区护理大屏一致，走廊电视不需要 10 秒抖动） */
const POLL_MS = isWall ? 30000 : 10000;

/**
 * 体征阈值：**全系统唯一判定处**。
 * 原病区护理大屏、原床位安全页、监护仪三处各写一套（床垫心率 50~110 / 监护心率 50~120 / 呼吸 10~26 混杂），
 * 同一个人换块屏看颜色就变了。这里统一：心率 50~120、呼吸 8~26、血氧 ≥93、
 * 收缩压 90~160、舒张压 55~100、体温 ≤37.5。床垫与监护仪同阈值——测量源不同，判定口径不能不同。
 */
const LIMITS = {
    hrMin: 50, hrMax: 120,
    rrMin: 8, rrMax: 26,
    spo2Min: 93,
    sbpMin: 90, sbpMax: 160,
    dbpMin: 55, dbpMax: 100,
    tempMax: 37.5,
};

const depts = ref([]);
const deptId = ref(null);
const wardId = ref('ALL');
const beds = ref([]);
const devices = ref([]);
const activeBinds = ref([]);
const bedDevices = ref([]);
const bedLatest = ref([]);
// 床旁监护仪：台账按床号对齐（同床垫，固定床旁不跟患者），最新遥测与波形按设备编号索引
const monitorDevices = ref([]);
const monitorLatest = ref([]);
const monitorWave = ref([]);
const loading = ref(false);
const loadError = ref('');
const lastRefresh = ref('');
const trendVisible = ref(false);
const trendDevice = ref(null);
/* 墙屏下钻弹框：点床位卡看这一床的患者明细 */
const bedDetailVisible = ref(false);
const bedDetailCard = ref(null);

// ========== 告警提示音：SSE 秒达 + 10 秒轮询兜底，按「告警键」去重 ==========
// 为什么按设备/床位去重而不按事件：一台泵阻塞会连续上报多条事件、体征越界会连续多轮轮询命中。
// 口径：新出现的告警立刻响 → 持续未解除按级别重响（严重 15 秒 / 警告 60 秒，见 ALARM_REPEAT_MS）→ 解除后停。
// 不做「每轮都响」，否则 10 秒一轮会把护士站变成噪音源；轮询兜底的实际间隔会有约一个轮询周期的粒度误差。
let closeAlarmStream = null;
const lastAlarmBeep = new Map();    // 告警键 → {at, level}（pump:设备号 / bed:设备号:vital）
let alarmPrimed = false;            // 首轮静默：接班/刷新页面不该把历史告警集体叫一遍
const buzzedEvents = new Set();     // 已发声的事件ID（SSE 重连补发、QoS1 重复帧去重）

// ========== 科室告警流水（事件级） ==========
// 床位卡只认「泵阻塞 / 体征越界」，但告警中心里还有冷链超温、离床超时、资产离区、机器人低电等二级以上事件。
// 护士站既然挂了声音，口径应是「本科室有报警就响」，不能只响能画到卡片上的那两类。
// 数据来自 /iot/event/listPage（deptId + minLevel=2 + 近 15 分钟 + 未处理），按事件 ID 去重。
const recentAlarm = ref(null);
/** 近 15 分钟未处理事件（本科室）：顶栏取最近一条，墙屏下钻按床号过滤 */
const alarmRows = ref([]);
const seenEventIds = new Set();
// 设备档案科室（deviceNo → deptName）：事件表的 dept_id 只由「在用绑定」折算，
// 没绑到患者的泵（如设备在病区、但还没挂到床）dept_id 为空，靠它把告警折回本科室。
const deviceDept = ref(new Map());

const currentDeptName = computed(() => depts.value.find(d => String(d.id) === String(deptId.value))?.deptName || '未选择科室');

// 选中业务父科室时按子树聚合：告警归属判定覆盖「自身 + 全部后代」科室，不再只认精确科室
const descendantScope = computed(() => {
  const root = String(deptId.value ?? '');
  const childrenByParent = new Map();
  for (const d of depts.value) {
    const pid = String(d.parentId ?? '');
    if (!childrenByParent.has(pid)) childrenByParent.set(pid, []);
    childrenByParent.get(pid).push(d);
  }
  const ids = new Set([root]);
  const names = new Set();
  const queue = [root];
  while (queue.length) {
    const pid = queue.shift();
    for (const child of childrenByParent.get(pid) || []) {
      const cid = String(child.id);
      if (ids.has(cid)) continue;
      ids.add(cid);
      names.add(child.deptName);
      queue.push(cid);
    }
  }
  const rootNode = depts.value.find(d => String(d.id) === root);
  if (rootNode) names.add(rootNode.deptName);
  return {ids, names};
});
const wardOptions = computed(() => {
    const map = new Map();
    for (const bed of beds.value) {
        if (bed.wardId && !map.has(String(bed.wardId))) {
            map.set(String(bed.wardId), {wardId: bed.wardId, wardName: bed.wardName || '未命名病区'});
        }
    }
    return [...map.values()];
});
const wardBeds = computed(() => wardId.value === 'ALL'
    ? beds.value
    : beds.value.filter(b => String(b.wardId) === String(wardId.value)));
/** 墙屏头：全部病区时给出「全部病区」或多病区汇总口径，不显示下拉 */
const wardLabel = computed(() => {
    if (wardId.value === 'ALL') {
        return wardOptions.value.length > 1
            ? '全部病区'
            : (wardOptions.value[0]?.wardName || '病区');
    }
    return wardOptions.value.find(w => String(w.wardId) === String(wardId.value))?.wardName || '病区';
});
/** 只显示有患者的床：护士站看的是“现在的病人”，空床不进大屏（空床数在右上角统计里给） */
const visibleBeds = computed(() => wardBeds.value.filter(b => b.patientName));

const stats = computed(() => {
    const occupied = wardBeds.value.filter(b => b.patientName).length;
    const devicesCount = wardBeds.value.reduce((n, b) => n + pumpsOf(b).length + (bedSensorOf(b) ? 1 : 0)
        + (monitorOf(b) ? 1 : 0), 0);
    const uncovered = wardBeds.value.filter(b => b.patientName && !pumpsOf(b).length && !bedSensorOf(b) && !monitorOf(b)).length;
    const alarm = wardBeds.value.reduce((n, b) => n + pumpsOf(b).filter(p => p.alarm).length
        + (bedSensorOf(b)?.vitalBad ? 1 : 0) + (monitorOf(b)?.vitalBad ? 1 : 0), 0);
    return {occupied, devices: devicesCount, alarm, uncovered, free: wardBeds.value.length - occupied};
});

/** 最新遥测按设备编号索引：采样在 TDengine，绑定在 MySQL，两边靠 device_no 对齐 */
const telemetryByNo = computed(() => {
    const map = new Map();
    for (const d of devices.value) map.set(d.deviceNo, d);
    return map;
});

/** 床垫固定装在床位；同一科室多病区床号会重复，必须「病区 + 床号」两段一起判 */
const bedTelemetryByNo = computed(() => {
    const map = new Map();
    for (const d of bedLatest.value) map.set(d.deviceNo, d);
    return map;
});
const scopedBedDevices = computed(() => {
    const names = descendantScope.value.names;
    return bedDevices.value.filter(dev => dev.bedNo
        && (!dev.deptName || (names.size ? names.has(dev.deptName) : true)));
});
const bedDeviceOf = (bed) => scopedBedDevices.value.find(dev => deviceMatchesBed(dev, bed)) || null;

/**
 * 床位对应的床垫体征。床垫是固定设备，患者转床后床垫不跟着走，
 * 因此按「病区 + 床号」找设备、再看该设备最新值，而不是按 admissionId。
 * 空床一律不返回设备：床上没有在院患者，床垫读数不代表任何人，不能拿来展示或告警。
 */
const bedSensorOf = (bed) => {
    if (!bed?.patientName) return null;
    const dev = bedDeviceOf(bed);
    if (!dev) return null;
    const telemetry = bedTelemetryByNo.value.get(dev.deviceNo) || null;
    const online = !!telemetry && !isStale(telemetry);
    const inBed = truthy(metricValue(telemetry, 'inBed'));
    const hr = numberValue(metricValue(telemetry, 'heartRate'));
    const rr = numberValue(metricValue(telemetry, 'respRate'));
    const hrBad = online && inBed && hr != null && (hr > LIMITS.hrMax || hr < LIMITS.hrMin);
    const rrBad = online && inBed && rr != null && (rr > LIMITS.rrMax || rr < LIMITS.rrMin);
    // 体动次数与累计翻身次数：原「病区床位安全」页的独有指标，合并口径后与心率/呼吸同源同设备
    const movement = numberValue(metricValue(telemetry, 'bodyMovement'));
    const turns = numberValue(metricValue(telemetry, 'turns'));
    return {
        deviceNo: dev.deviceNo,
        telemetry,
        online,
        inBed,
        hr,
        rr,
        hrBad,
        rrBad,
        movement,
        turns,
        vitalBad: hrBad || rrBad,
        lastSeen: telemetry?.ts ? shortTime(telemetry.ts) : '',
    };
};

/** 监护仪最新遥测 / 波形按设备编号索引 */
const monitorTelemetryByNo = computed(() => {
  const map = new Map();
  for (const d of monitorLatest.value) map.set(d.deviceNo, d);
  return map;
});
const monitorWaveByNo = computed(() => {
  const map = new Map();
  for (const w of monitorWave.value) map.set(w.deviceNo, w);
  return map;
});
/** 监护仪固定装在床旁；口径同床垫，按「病区 + 床号」找设备 */
const scopedMonitorDevices = computed(() => {
  const names = descendantScope.value.names;
  return monitorDevices.value.filter(dev => dev.bedNo
      && (!dev.deptName || (names.size ? names.has(dev.deptName) : true)));
});
const monitorDeviceOf = (bed) => scopedMonitorDevices.value.find(dev => deviceMatchesBed(dev, bed)) || null;

/**
 * 这张床的床旁监护仪。监护仪跟床走，按「病区 + 床号」找台账、再按设备编号取最新遥测与波形窗。
 * 空床不返回监护数据：床上没人，波形和生命体征都不属于任何人。
 * 越界阈值与床垫同源（`LIMITS`）：心率 50~120、呼吸 8~26、血氧 ≥93、血压 90~160/55~100、体温 ≤37.5。
 */
const monitorOf = (bed) => {
  if (!bed?.patientName) return null;
  const dev = monitorDeviceOf(bed);
  if (!dev) return null;
  const telemetry = monitorTelemetryByNo.value.get(dev.deviceNo) || null;
  const wave = monitorWaveByNo.value.get(dev.deviceNo) || null;
  const online = !!telemetry && !isStale(telemetry);
  const hr = numberValue(metricValue(telemetry, 'heartRate'));
  const spo2 = numberValue(metricValue(telemetry, 'spo2'));
  const sbp = numberValue(metricValue(telemetry, 'sbp'));
  const dbp = numberValue(metricValue(telemetry, 'dbp'));
  const rr = numberValue(metricValue(telemetry, 'respRate'));
  const temp = numberValue(metricValue(telemetry, 'tempC'));
  const rhythmLabel = metricValue(telemetry, 'rhythmLabel');
  const hrBad = online && hr != null && (hr > LIMITS.hrMax || hr < LIMITS.hrMin);
  const spo2Bad = online && spo2 != null && spo2 < LIMITS.spo2Min;
  const bpBad = online && ((sbp != null && (sbp > LIMITS.sbpMax || sbp < LIMITS.sbpMin))
      || (dbp != null && (dbp > LIMITS.dbpMax || dbp < LIMITS.dbpMin)));
  const rrBad = online && rr != null && (rr > LIMITS.rrMax || rr < LIMITS.rrMin);
  const tempBad = online && temp != null && temp > LIMITS.tempMax;
  return {
    deviceNo: dev.deviceNo,
    telemetry,
    wave,
    online,
    hr, spo2, sbp, dbp, rr, temp, rhythmLabel,
    hrBad, spo2Bad, bpBad, rrBad, tempBad,
    vitalBad: hrBad || spo2Bad || bpBad || rrBad || tempBad,
    lastSeen: telemetry?.ts ? shortTime(telemetry.ts) : '',
  };
};

/** 在用绑定按住院就诊索引：泵跟着患者走，转床后仍挂同一张床位卡 */
const bindsByAdmission = computed(() => {
    const map = new Map();
    for (const b of activeBinds.value) {
        const key = String(b.admissionId);
        if (!map.has(key)) map.set(key, []);
        map.get(key).push(b);
    }
    return map;
});

/**
 * 这张床的输液泵（可能多台：多通道输液）。
 * 每项 = 绑定关系 + 该泵最新遥测，online 以最近一次上报时间判（>60s 视为离线）。
 */
const pumpsOf = (bed) => {
    if (!bed?.admissionId) return [];
    const binds = bindsByAdmission.value.get(String(bed.admissionId)) || [];
    return binds.map(b => {
        const telemetry = telemetryByNo.value.get(b.deviceNo) || null;
        return {
            ...b,
            telemetry,
            online: !!telemetry && !isStale(telemetry),
            alarm: !!telemetry && metricValue(telemetry, 'occluded') === '是',
        };
    });
};

const lastPumpTime = (bed) => {
    const times = pumpsOf(bed).map(p => p.telemetry?.ts).filter(Boolean);
    if (!times.length) return '';
    return shortTime(times.sort().at(-1));
};
const lastDeviceTime = (bed) => {
    const pump = lastPumpTime(bed);
    const sensor = bedSensorOf(bed)?.lastSeen || '';
    const mon = monitorOf(bed)?.lastSeen || '';
    return [pump, sensor, mon].filter(Boolean).sort().at(-1) || '';
};

const metric = (device, key) => {
    const v = metricValue(device, key);
    return v == null || v === '' ? '' : v;
};
const lowBattery = (d) => {
    const v = Number(metricValue(d, 'battery'));
    return Number.isFinite(v) && v <= 20;
};

const cardHeaderClass = (bed) => {
    if (pumpsOf(bed).some(p => p.alarm) || bedSensorOf(bed)?.vitalBad || monitorOf(bed)?.vitalBad) return 'bg-red-50 border-red-100';
    if (bed.critical) return 'bg-orange-50 border-orange-100';
    return bed.patientName ? 'bg-[#F2F7FC] border-gray-100' : 'bg-gray-50 border-gray-100';
};

/**
 * 当前所有告警键：输液泵阻塞 + 床垫体征越界（心率/呼吸超阈值）。
 * 只算当前病区视图里的床：切到某病区时不替别的病区叫。
 */
const alarmKeys = () => {
    const keys = new Set();
    for (const bed of wardBeds.value) {
        for (const p of pumpsOf(bed)) {
            if (p.alarm) keys.add(`pump:${p.deviceNo}`);
        }
        const sensor = bedSensorOf(bed);
        if (sensor?.vitalBad) keys.add(`bed:${sensor.deviceNo}:vital`);
        const mon = monitorOf(bed);
        if (mon?.vitalBad) keys.add(`mon:${mon.deviceNo}:vital`);
    }
    return keys;
};

/**
 * 告警键 → 音色级别：泵阻塞与体征越界都是「病人这头有事」，按严重档；其余按警告档。
 * 重响间隔跟着级别走，严重档叫得更勤（与真实监护设备一致）。
 */
const levelOfAlarmKey = (key) => (key.startsWith('pump:') || key.endsWith(':vital')) ? 'critical' : 'warning';

/**
 * 轮询兜底也要响（SSE 断了不能变成哑巴）：
 * - 新出现的告警键 → 立刻响；
 * - 一直在的告警键 → 距上次发声满该级别间隔（严重 15 秒 / 警告 60 秒）再响一次；
 * - 已解除的键从表里删掉，恢复后再次异常就是「新告警」。
 * SSE 正常时事件会先把键与时间记进 lastAlarmBeep，这里不会重复响。
 */
const syncAlarmSound = (silent = false) => {
    // 墙屏不发声（无人值守、浏览器也未解锁音频）：只画红卡，不出声
    if (isWall) return;
    const now = alarmKeys();
    const nowMs = Date.now();
    const due = new Set();
    for (const key of now) {
        const level = levelOfAlarmKey(key);
        const rec = lastAlarmBeep.get(key);
        if (silent) {
            lastAlarmBeep.set(key, {at: nowMs, level});
            continue;
        }
        if (!rec) {
            lastAlarmBeep.set(key, {at: nowMs, level});
            due.add(level);
            continue;
        }
        rec.level = level;
        if (nowMs - rec.at >= (ALARM_REPEAT_MS[level] || ALARM_REPEAT_MS.warning)) {
            rec.at = nowMs;
            due.add(level);
        }
    }
    for (const key of [...lastAlarmBeep.keys()]) {
        if (!now.has(key)) lastAlarmBeep.delete(key);
    }
    // 同一轮里严重与警告都有到期，只响一次，按最高级别
    if (due.has('critical')) playAlert('critical');
    else if (due.has('warning')) playAlert('warning');
};

const pad2 = (n) => String(n).padStart(2, '0');
const fmtDateTime = (d) => `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`
    + ` ${pad2(d.getHours())}:${pad2(d.getMinutes())}:${pad2(d.getSeconds())}`;

/** 设备档案：各类型设备编号 → 归属科室名。切科室时拉一次，不随 10 秒轮询反复请求 */
const DEVICE_TYPES_FOR_ALARM = ['infusion', 'bed', 'monitor', 'coldchain', 'asset', 'robot', 'env', 'gas', 'cabinet', 'uv', 'dialysis'];
const loadDeviceDirectory = async () => {
    const lists = await Promise.all(DEVICE_TYPES_FOR_ALARM
        .map((t) => iotBoardDeviceSelectList({deviceType: t}).catch(() => null)));
    const map = new Map();
    for (const res of lists) {
        for (const d of res?.data || []) {
            if (d.deviceNo) map.set(d.deviceNo, d.deptName || '');
        }
    }
    deviceDept.value = map;
};

/**
 * 拉本科室近 15 分钟未处理的二级以上事件：
 * - 归属判定两道：事件自带的 deptId（在用绑定折算）或「设备档案科室 = 当前科室」
 *   —— 后者覆盖「设备在病区但没绑床」的泵，否则这类阻塞告警会彻底丢掉；
 * - 新事件 → 响一次（级别 3 → 严重档，其余 → 警告档）；
 * - 首轮/切科室静默，把已有事件记进 seenEventIds，不把接班时的一屏历史告警集体叫一遍；
 * - 顶部显示最近一条，让「响过」有迹可循。
 */
const loadAlarmFeed = async (silent = false) => {
    if (!deptId.value) return;
    if (!deviceDept.value.size) await loadDeviceDirectory();
    const now = new Date();
    const start = new Date(now.getTime() - 15 * 60 * 1000);
    const res = await iotBoardEventListPage({
        pageNum: 1,
        pageSize: 50,
        minLevel: 2,
        handledFlag: 0,
        startTime: fmtDateTime(start),
        endTime: fmtDateTime(now),
    });
    const scope = descendantScope.value;
    const rows = (res.data?.records || []).filter((r) => {
        if (r.deptId && scope.ids.has(String(r.deptId))) return true;
        const devDept = deviceDept.value.get(r.deviceNo);
        return !!devDept && scope.names.has(devDept);
    });
    alarmRows.value = rows;
    if (rows.length) recentAlarm.value = rows[0];
    let beepLevel = '';
    for (const r of rows) {
        const id = String(r.id ?? '');
        if (!id || seenEventIds.has(id)) continue;
        seenEventIds.add(id);
        if (silent || isWall) continue;
        if (Number(r.level) >= 3) beepLevel = 'critical';
        else if (!beepLevel) beepLevel = 'warning';
    }
    if (beepLevel) playAlert(beepLevel);
};

/** 连接科室告警流：设备事件一落库就响，不用等下一轮 10 秒。墙屏只读且无人值守，不接 */
const connectAlarmStream = () => {
    if (isWall) return;
    if (closeAlarmStream) {
        closeAlarmStream();
        closeAlarmStream = null;
    }
    if (!deptId.value) return;
    closeAlarmStream = openIotAlarmStream({
        deptId: deptId.value,
        // 全院口径：跨科调配过来的泵告警也要进这块屏
        path: BOARD_ALARM_STREAM_PATH,
        onAlarm: (data) => {
            if (!data || data.type !== 'iot-alarm') return;
            const eventId = String(data.eventId ?? '');
            if (eventId && buzzedEvents.has(eventId)) return;
            if (eventId) buzzedEvents.add(eventId);
            const level = Number(data.level) || 1;
            const tone = level >= 3 ? 'critical' : 'warning';
            // 先记账再响：随后 loadBeds 会把这台泵算进当前告警，避免轮询兜底再响一遍
            if (data.deviceNo) lastAlarmBeep.set(`pump:${data.deviceNo}`, {at: Date.now(), level: tone});
            if (level >= 2) playAlert(tone);
            loadBeds(); // 卡片立即变红，不等下一轮轮询
        },
        onFallback: (reason) => {
            console.warn('设备告警 SSE 断开，退回 10 秒轮询：', reason);
            closeAlarmStream = null;
        },
    });
};

/** 切科室：发声记录与去重集合都得重来，否则会把新科室的历史告警当成「新告警」叫一遍 */
const resetAlarmState = () => {
    lastAlarmBeep.clear();
    alarmPrimed = false;
    buzzedEvents.clear();
    seenEventIds.clear();
    recentAlarm.value = null;
};

/** 当前告警条数（顶栏状态用） */
const alarmCount = computed(() => alarmKeys().size);

/** 顶部状态：上次真的发声的时间 / 最近一条科室告警（有没有出声、响了什么，一眼可见） */
const lastBeepText = computed(() => lastAlertAt.value
    ? new Date(lastAlertAt.value).toLocaleTimeString('zh-CN', {hour12: false})
    : '');
const recentAlarmText = computed(() => {
    const a = recentAlarm.value;
    if (!a) return '';
    const time = String(a.ts || '').slice(11, 16);
    // 大屏上下文已是当前选中科室，补「病区 / 床号」即可区分同科室多病区的重号床；设备号退括号
    const location = [a.wardName, a.bedNo ? `${a.bedNo} 床` : ''].filter(Boolean).join(' / ');
    const head = location ? `${location}${a.deviceNo ? `（${a.deviceNo}）` : ''}` : (a.deviceNo || '');
    return `${time} ${head} ${a.eventCodeText || a.detail || ''}`.trim();
});

const loadDepts = async () => {
    try {
        depts.value = flattenDeptTree(await loadDeptTreeOptions({mode: 'TREE', scope: 'ALL'}));
        if (!depts.value.length) {
            loadError.value = '当前岗位没有被授权任何科室';
            return;
        }
        // 默认当前岗位所在科室；没有岗位科室时退第一个住院类科室，不再硬编码演示科室
        const own = depts.value.find(d => String(d.id) === String(localStorage.getItem('deptId')));
        const inpatient = depts.value.find(d => String(d.deptType || '').includes('4'));
        deptId.value = (own || inpatient || depts.value[0]).id;
        // 墙屏靠 URL 参数绑定（?deptId=&wardId=2），装屏时把链接写死，不要求电视前有人点下拉
        const deptFromUrl = String(route.query.deptId || '');
        if (isWall && deptFromUrl && depts.value.some(d => String(d.id) === deptFromUrl)) {
            deptId.value = deptFromUrl;
        }
        const wardFromUrl = String(route.query.wardId || '');
        if (isWall && wardFromUrl && wardFromUrl !== 'undefined') {
            wardId.value = wardFromUrl;
        }
    } catch (e) {
        console.error('加载科室下拉失败', e);
        loadError.value = '科室下拉加载失败，请检查权限或网络';
    }
};

/**
 * 按床位主键原地合并：轮询每次拿回的都是全新对象，直接 beds.value = 新数组会让每张卡整块重建，
 * 护士看到的就是「闪一下」。同 key 的对象复用（只覆盖属性），页面只更新变了的文本。
 */
const mergeByBedId = (list) => {
    const old = new Map(beds.value.map(b => [b.bedId, b]));
    beds.value = list.map(n => {
        const o = old.get(n.bedId);
        if (!o) return n;
        old.delete(n.bedId);
        Object.assign(o, n);
        return o;
    });
};

/**
 * silent = true（10 秒轮询）：不置 loading（否则每轮盖一层遮罩，就是那个「闪」）、
 * 不弹失败提示（10 秒一次的报错弹窗会盖住大屏）；失败时保留上一帧数据。
 * silent = false（首屏/切科室/点刷新）：照旧显示遮罩与错误。
 */
const loadBeds = async ({silent = false} = {}) => {
    if (!deptId.value) return;
    if (!silent) {
        loading.value = true;
        loadError.value = '';
    }
    try {
        const [bedRes, devRes, bindRes, bedDevRes, bedLatestRes, monDevRes, monLatestRes] = await Promise.all([
            getBoardWardBedMap({deptId: deptId.value}),
            iotBoardLatestList({deviceType: 'infusion'}),
            iotBoardActiveBinds({deviceType: 'infusion'}),
            iotBoardDeviceSelectList({deviceType: 'bed'}),
            iotBoardLatestList({deviceType: 'bed'}),
            iotBoardDeviceSelectList({deviceType: 'monitor'}),
            iotBoardLatestList({deviceType: 'monitor'}),
        ]);
        const nextBeds = (bedRes.data?.beds || [])
            .filter(b => b.bedNo)
            // 有患者的床排前面，空床沉底：护士站第一眼只看在院患者
            .sort((a, b) => (b.patientName ? 1 : 0) - (a.patientName ? 1 : 0)
                || String(a.bedNo).localeCompare(String(b.bedNo), 'zh-CN', {numeric: true}));
        mergeByBedId(nextBeds);
        // 墙屏 URL 写死的病区若不在本科室（换科室/病区改名），回落「全部病区」，不留一屏空白
        if (wardId.value !== 'ALL' && !wardOptions.value.some(w => String(w.wardId) === String(wardId.value))) {
            wardId.value = 'ALL';
        }
        loadError.value = '';
        devices.value = devRes.data || [];
        activeBinds.value = bindRes.data || [];
        bedDevices.value = bedDevRes.data || [];
        bedLatest.value = bedLatestRes.data || [];
        monitorDevices.value = monDevRes.data || [];
        monitorLatest.value = monLatestRes.data || [];
        // 波形窗按台账编号批量取（波形在内存缓冲，独立于遥测是否已落库）；缓冲没有的设备自然不返回
        const monNos = monitorDevices.value.map(d => d.deviceNo).filter(Boolean);
        const waveRes = monNos.length ? await iotBoardWaveformList({deviceNos: monNos}).catch(() => null) : null;
        monitorWave.value = waveRes?.data || [];
        if (!beds.value.length) loadError.value = '该科室暂无床位';
        lastRefresh.value = new Date().toLocaleTimeString('zh-CN', {hour12: false});
        // 轮询兜底发声：首轮静默，之后只叫「新出现」的告警（SSE 已在线的会被它提前记账，不会双响）
        syncAlarmSound(!alarmPrimed);
        loadAlarmFeed(!alarmPrimed).catch((e) => console.warn('科室告警流水拉取失败', e));
        alarmPrimed = true;
    } catch (e) {
        console.error('加载病区监护数据失败', e);
        const msg = e?.response?.data?.message || e?.message || '接口调用失败';
        loadError.value = msg;
        if (!silent) ElMessage.error(msg);
    } finally {
        if (!silent) loading.value = false;
    }
};

const onDeptChange = () => {
    wardId.value = 'ALL';
    resetAlarmState();
    loadBeds();
    connectAlarmStream();
};

const openTrend = (bed) => {
    const p = pumpsOf(bed).find(x => x.telemetry);
    if (p) {
        openPumpTrend(p);
        return;
    }
    const sensor = bedSensorOf(bed);
    if (sensor?.telemetry) {
        trendDevice.value = {...sensor.telemetry, deviceNo: sensor.deviceNo, deviceType: 'bed',
            deviceTypeLabel: `${bed.bedNo} 床床垫`};
        trendVisible.value = true;
        return;
    }
    const mon = monitorOf(bed);
    if (mon?.telemetry) {
        trendDevice.value = {...mon.telemetry, deviceNo: mon.deviceNo, deviceType: 'monitor',
            deviceTypeLabel: `${bed.bedNo} 床监护仪`};
        trendVisible.value = true;
    }
};

const openPumpTrend = (pump) => {
    if (!pump?.telemetry) return;
    trendDevice.value = {...pump.telemetry, deviceTypeLabel: '输液泵'};
    trendVisible.value = true;
};

/** 墙屏下钻弹框里「本床」的未处理告警：与顶栏同一批事件，按床号过滤 */
const bedDetailEvents = computed(() => {
    const bedNo = bedDetailCard.value?.bedNo;
    if (!bedNo) return [];
    return alarmRows.value.filter(ev => String(ev.bedNo || '') === String(bedNo));
});

/** 体征格：只列真有读数的项（没接设备/离线不出「—」，护士不用二次判断） */
const wallVitals = (bed) => {
    const sensor = bedSensorOf(bed);
    const mon = monitorOf(bed);
    const list = [];
    if (sensor) {
        if (sensor.online && sensor.inBed) {
            if (sensor.hr != null) list.push({label: '床垫心率', value: sensor.hr, unit: 'bpm', bad: sensor.hrBad});
            if (sensor.rr != null) list.push({label: '床垫呼吸', value: sensor.rr, unit: '次/分', bad: sensor.rrBad});
        }
        list.push({label: '在床', value: !sensor.online ? '离线' : sensor.inBed ? '在床' : '离床', bad: sensor.online && !sensor.inBed});
        if (sensor.online && sensor.movement != null) list.push({label: '体动', value: sensor.movement, bad: false});
        if (sensor.online && sensor.turns != null) list.push({label: '累计翻身', value: sensor.turns, unit: '次', bad: false});
    }
    if (mon?.online) {
        if (mon.hr != null) list.push({label: '监护心率', value: mon.hr, unit: 'bpm', bad: mon.hrBad});
        if (mon.spo2 != null) list.push({label: '血氧', value: mon.spo2, unit: '%', bad: mon.spo2Bad});
        if (mon.sbp != null || mon.dbp != null) list.push({label: '血压', value: `${mon.sbp ?? '—'}/${mon.dbp ?? '—'}`, unit: 'mmHg', bad: mon.bpBad});
        if (mon.rr != null) list.push({label: '监护呼吸', value: mon.rr, unit: '次/分', bad: mon.rrBad});
        if (mon.temp != null) list.push({label: '体温', value: mon.temp, unit: '℃', bad: mon.tempBad});
    }
    return list;
};

/**
 * 墙屏下钻的卡片模型：把本页三个数据源（床垫 / 监护仪 / 输液泵）折成弹框认识的形状，
 * 数据全部来自当前这一帧，弹框不二次取数（否则弹框数字和身后那面墙对不上）。
 */
const wallCardOf = (bed) => {
    const sensor = bedSensorOf(bed);
    const mon = monitorOf(bed);
    const pumps = pumpsOf(bed);
    const pumpAlarm = pumps.some(p => p.alarm);
    const reasons = [];
    let danger = false;
    if (sensor && !sensor.online) reasons.push('床垫离线');
    if (sensor?.hrBad) {
        reasons.push(`心率 ${sensor.hr}（正常 ${LIMITS.hrMin}~${LIMITS.hrMax}）`);
        danger = true;
    }
    if (sensor?.rrBad) {
        reasons.push(`呼吸 ${sensor.rr}（正常 ${LIMITS.rrMin}~${LIMITS.rrMax}）`);
        danger = true;
    }
    if (sensor?.online && !sensor.inBed) reasons.push('当前离床');
    if (mon?.hrBad) {
        reasons.push(`监护心率 ${mon.hr}（正常 ${LIMITS.hrMin}~${LIMITS.hrMax}）`);
        danger = true;
    }
    if (mon?.spo2Bad) {
        reasons.push(`血氧 ${mon.spo2}%（正常 ≥${LIMITS.spo2Min}）`);
        danger = true;
    }
    if (mon?.bpBad) {
        reasons.push(`血压 ${mon.sbp ?? '—'}/${mon.dbp ?? '—'}（正常 ${LIMITS.sbpMin}~${LIMITS.sbpMax}/${LIMITS.dbpMin}~${LIMITS.dbpMax}）`);
        danger = true;
    }
    if (mon?.rrBad) {
        reasons.push(`监护呼吸 ${mon.rr}（正常 ${LIMITS.rrMin}~${LIMITS.rrMax}）`);
        danger = true;
    }
    if (mon?.tempBad) {
        reasons.push(`体温 ${mon.temp}℃（正常 ≤${LIMITS.tempMax}）`);
        danger = true;
    }
    if (pumpAlarm) {
        reasons.push('输液泵阻塞');
        danger = true;
    }
    const alarmLevel = danger ? 'danger' : (reasons.length ? 'warning' : '');
    const deviceText = [sensor ? `床垫 ${sensor.deviceNo}` : '', mon ? `监护 ${mon.deviceNo}` : '']
        .filter(Boolean).join(' · ');
    return {
        bedNo: bed.bedNo,
        patientName: bed.patientName,
        genderText: genderText(bed.gender),
        age: bed.age,
        admitDays: bed.admitDays,
        doctorName: bed.doctorName || '',
        allergyHistory: bed.allergyHistory || '',
        nursingLevelText: bed.nursingLevelText || '',
        critical: !!bed.critical,
        wardName: bed.wardName || '',
        reasons,
        vitals: wallVitals(bed),
        deviceText,
        pumpCount: pumps.length,
        pumpAlarm,
        alarmLevel,
    };
};

/**
 * 点床位卡：作业页看设备趋势（原有行为），墙屏看「这一床的患者明细」。
 * 墙屏是只读观察台，下钻只回答「3 床这个人现在什么情况」，不下发任何写操作。
 */
const openBed = (bed) => {
    if (!bed?.patientName) return;
    if (!isWall) {
        openTrend(bed);
        return;
    }
    bedDetailCard.value = wallCardOf(bed);
    bedDetailVisible.value = true;
};

let timer = null;
onMounted(async () => {
    await loadDepts();
    await loadBeds();
    connectAlarmStream();
    timer = setInterval(() => {
        // 轮询静默：不挂 loading 遮罩，数据原地合并，护士看到的是数字直接变而不是整屏重绘
        if (!document.hidden) loadBeds({silent: true});
    }, POLL_MS);
});
onUnmounted(() => {
    if (timer) clearInterval(timer);
    if (closeAlarmStream) closeAlarmStream();
});
</script>

<style scoped>
/*
 * 墙屏模式（meta.wall）：同一份数据、同一套判定，只放大版面。
 * 用 zoom 整体放大而不是逐处改 px——字号/间距/描边一起变大，也不会出现
 * 「门诊屏 16px、护理屏 24px、急诊屏 18px」各写一套尺寸的口径漂移。
 * min-height 除以缩放比：zoom 会把这层的高度一起放大，不除会多出一截滚动条。
 */
.p-screen--wall {
    zoom: 1.32;
    min-height: calc(100vh / 1.32);
    background: #F1F5F9;
}

/* 墙屏 3 列（同作业页上限），zoom 放大后每格 ~95px，血压 124/76 + 呼吸 16次/分 不再互相压字。 */
.p-screen--wall .p-screen-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
}
</style>

