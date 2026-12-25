import {createRouter, createWebHistory} from 'vue-router';

const routes = [
    {
        path: '/login',
        name: 'Login',
        component: () => import('@/views/login/LoginView.vue'),
    },
    {
        // 病区护理大屏：与「病区患者监护」同一实现，墙屏只是 meta.wall（30 秒刷新、放大版面、隐藏趋势/波形）。
        // standalone 跳过 DashboardLayout（侧栏在走廊电视上纯属噪声），仍要登录（token 与普通页面同一份）。
        // 装屏时 URL 带 ?deptId=&wardId= 绑定科室/病区。
        path: '/board/ward',
        name: 'WardBoard',
        component: () => import('@/views/iot/WardMonitorView.vue'),
        meta: {title: '病区护理大屏', standalone: true, wall: true},
    },
    {
        // 门诊候诊屏：诊区走廊挂屏，只读候诊队列与叫号
        path: '/board/opd',
        name: 'OpdBoard',
        component: () => import('@/views/board/OpdBoardView.vue'),
        meta: {title: '门诊候诊屏', standalone: true},
    },
    {
        // 急诊大屏：抢救区/分诊台上方，只读候诊、抢救、留观态势
        path: '/board/emergency',
        name: 'EmergencyBoard',
        component: () => import('@/views/board/EmergencyBoardView.vue'),
        meta: {title: '急诊大屏', standalone: true},
    },
    {
        // 手术室公告屏：手术室门口与家属等候区，只读排台进度
        path: '/board/or',
        name: 'OrBoard',
        component: () => import('@/views/board/OrBoardView.vue'),
        meta: {title: '手术室公告屏', standalone: true},
    },
    {
        path: '/',
        component: () => import('@/components/his/DashboardLayout.vue'),
        children: [
            {path: '', name: 'Workbench', component: () => import('@/views/dashboard/WorkbenchView.vue')},
            // 老链接兜底：102 侧栏已隐藏（sql/333），消息列表并入统一待办（sql/334 全角色可见）。
            // 这里只做重定向，页面不再单独维护，避免两套消息列表实现漂移。
            {path: 'messages', name: 'Messages', redirect: {path: '/todos', query: {scope: 'ALL'}}},
            {
                // 统一待办：消息待办 + 流程待办聚合成一张列表（菜单 sys_menu 29654，门户目录 100）
                path: 'todos',
                name: 'UnifiedTodo',
                component: () => import('@/views/todos/UnifiedTodoView.vue'),
                meta: {title: '统一待办'}
            },
            {
                path: 'appointments',
                name: 'Appointments',
                component: () => import('@/views/appointments/AppointmentsView.vue')
            },
            {path: 'triage', name: 'Triage', component: () => import('@/views/triage/TriageView.vue')},
            {
                path: 'doctor-workstation',
                name: 'DoctorWorkstation',
                component: () => import('@/views/doctor-workstation/DoctorWorkstationView.vue'),
                meta: {patientWorkspace: true}
            },
            {
                path: 'records',
                name: 'Records',
                component: () => import('@/views/records/RecordsView.vue'),
                meta: {title: '门诊病历查询（已下线）', standalone: true}
            },
            {
                path: 'today-visits',
                name: 'TodayVisits',
                component: () => import('@/views/today-visits/TodayVisitsView.vue')
            },
            {
                // 我的就诊：门诊医生当天本人接诊患者的回看台账（病历 / 我开的处置 / 整改与更正入口）
                path: 'my-visits',
                name: 'MyVisits',
                component: () => import('@/views/my-visits/MyVisitsView.vue'),
                meta: {title: '我的就诊'}
            },
            {
                path: 'outpatient-log',
                name: 'OutpatientLog',
                component: () => import('@/views/outpatient-log/OutpatientLogView.vue'),
                meta: {title: '门诊日志'}
            },
            {
                path: 'my-unreported',
                name: 'MyUnreported',
                component: () => import('@/views/outpatient-log/MyUnreportedView.vue'),
                meta: {title: '传染病待报自查'}
            },
            {
                // 我开的处置：已并入「我的就诊」第二个页签（661），菜单 9210000000000078001 隐藏只留权限码。
                // 路由保留供深链/旧收藏直接落地，不再出现在侧栏。
                path: 'my-treatment-applies',
                name: 'MyTreatmentApplies',
                component: () => import('@/views/treatment/MyTreatmentAppliesView.vue'),
                meta: {title: '我开的处置'}
            },
            {
                path: 'emergency',
                name: 'Emergency',
                component: () => import('@/views/emergency/EmergencyView.vue'),
                meta: {title: '急诊分诊工作台'}
            },
            {
                path: 'emergency-doctor',
                name: 'EmergencyDoctor',
                component: () => import('@/views/emergency/EmergencyDoctorView.vue'),
                meta: {title: '急诊医生工作站', patientWorkspace: true}
            },
            {
                // 口腔牙位图：菜单 9210000000000081001（module_code=dental，只给开通该模块的科室）
                path: 'dental',
                name: 'DentalChart',
                component: () => import('@/views/dental/DentalChartView.vue'),
                meta: {title: '口腔牙位图'}
            },
            {path: 'inpatient', name: 'Inpatient', component: () => import('@/views/inpatient/InpatientView.vue')},
            {
                path: 'inpatient-ward',
                name: 'InpatientWard',
                component: () => import('@/views/inpatient/InpatientView.vue'),
                props: {mode: 'ward'}
            },
            {
                path: 'inpatient-order',
                name: 'InpatientOrder',
                component: () => import('@/views/inpatient/InpatientOrderView.vue')
            },
            {
                path: 'inpatient-record',
                name: 'InpatientRecord',
                component: () => import('@/views/inpatient/InpatientRecordView.vue')
            },
            {
                path: 'inpatient-settlement',
                name: 'InpatientSettlement',
                component: () => import('@/views/inpatient/InpatientSettlementView.vue')
            },
            {
                path: 'order-base-dict',
                name: 'OrderBaseDict',
                component: () => import('@/views/inpatient/OrderBaseDictView.vue'),
                meta: {title: '医嘱基础字典'}
            },
            {
                path: 'order-set',
                name: 'OrderSetTemplate',
                component: () => import('@/views/inpatient/OrderSetTemplateView.vue'),
                meta: {title: '医嘱组套（套餐）维护'}
            },
            // 物联网：设备平台（cs-platform）数据在 HIS 侧的三个入口
            // 下面这 6 个「监控大屏」页面已从侧栏撤除（sys_menu 590），入口统一到顶栏 BoardConsole 的大弹框。
            // meta.standalone 让路由守卫放行：菜单树里没有它们，不放行则旧链接、工作台指标卡点进去会被弹回首页。
            // 只读数据边界仍在服务端（各屏接口 isAuthenticated + 岗位科室收口），这里不是权限口子。
            {
                path: 'iot-ward',
                name: 'IotWard',
                component: () => import('@/views/iot/WardMonitorView.vue'),
                meta: {title: '病区患者监护', standalone: true}
            },
            {
                path: 'iot-devices',
                name: 'IotDevices',
                component: () => import('@/views/iot/DeviceMonitorView.vue'),
                meta: {title: '医疗设备监控', standalone: true}
            },
            {
                // 顶栏「机器人管理」与设备告警跳转都指向这一页，菜单行 is_visible=0（侧栏不重复出现），
                // 菜单树里没有它就过不了守卫 —— 标 standalone 放行；派车/取消等写动作仍由服务端
                // iot:robotDispatch:assign/cancel 收口，管理员（只有 list）进来是只读看车队与任务单
                path: 'iot-robot-dispatch',
                name: 'IotRobotDispatch',
                component: () => import('@/views/iot/RobotDispatchView.vue'),
                meta: {title: '机器人调度', standalone: true}
            },
            {
                // 设备管理 900 → 430 菜单；站点是基础数据，不在调度台里维护
                path: 'iot-robot-station',
                name: 'IotRobotStation',
                component: () => import('@/views/equipment/RobotStationView.vue'),
                meta: {title: '机器人站点'}
            },
            {
                path: 'pharmacy-coldchain',
                name: 'PharmacyColdChain',
                component: () => import('@/views/iot/ColdChainView.vue'),
                meta: {title: '药房冷链监控', standalone: true}
            },
            {
                path: 'iot-gas',
                name: 'IotGas',
                component: () => import('@/views/iot/GasMonitorView.vue'),
                meta: {title: '医用气体监测', standalone: true}
            },
            {
                path: 'iot-assets',
                name: 'IotAssets',
                component: () => import('@/views/iot/AssetTrackingView.vue'),
                meta: {title: '资产定位与维保', standalone: true}
            },
            {
                path: 'iot-events',
                name: 'IotEvents',
                component: () => import('@/views/iot/IotEventView.vue'),
                meta: {title: '设备告警中心', standalone: true}
            },
            // 监控大屏 · 工作区内的屏入口：从侧栏点进来是普通页面（带侧栏，能一路点下去看明细）。
            // 顶层的 /board/* 保留给走廊电视直接访问（独立全屏页，不套 DashboardLayout）。
            // 病区护理大屏已并入「病区患者监护」（/iot-ward），墙屏走 /board/ward 同一页 wall 模式，没有第二个页面。
            // /screens/ward 是这条菜单的老地址（462 前 sys_menu 4500000000000000102 指向它）：留作兼容入口，
            // 直接渲染同一页、不做 redirect，旧收藏与未刷新的旧菜单点进来都是内容而不是白屏。别再往它挂新菜单。
            {
                path: 'screens/ward',
                name: 'WardBoardScreen',
                component: () => import('@/views/iot/WardMonitorView.vue'),
                meta: {title: '病区护理大屏', legacy: true}
            },
            {
                path: 'screens/opd',
                name: 'OpdBoardScreen',
                component: () => import('@/views/board/OpdBoardView.vue'),
                // legacy：菜单随「监控大屏」目录一起撤了（sys_menu 590），墙屏请用 /board/opd；
                // 留在收藏夹里的旧地址照旧能开，不白屏
                meta: {title: '门诊候诊屏', legacy: true}
            },
            {
                path: 'screens/emergency',
                name: 'EmergencyBoardScreen',
                component: () => import('@/views/board/EmergencyBoardView.vue'),
                meta: {title: '急诊大屏', legacy: true}
            },
            {
                path: 'screens/or',
                name: 'OrBoardScreen',
                component: () => import('@/views/board/OrBoardView.vue'),
                meta: {title: '手术室公告屏', legacy: true}
            },
            // 导诊服务台：便民借还 + 综合服务登记 + 院内导航（菜单 29657，表见 sql/467、468）
            {
                path: 'frontdesk',
                name: 'FrontDesk',
                component: () => import('@/views/frontdesk/FrontDeskView.vue'),
                meta: {title: '导诊服务台'}
            },
            {path: 'nurse', name: 'Nurse', component: () => import('@/views/nurse/NurseView.vue')},
            // 护士长手册：病区级管理视角聚合页（sys_menu 8920614350000000001，护理管理 330 下 sort 1）
            {
                path: 'nurse-lead',
                name: 'NurseLeadBoard',
                component: () => import('@/views/nurse/NurseLeadBoard.vue'),
                meta: {title: '护士长手册'}
            },
            {
                path: 'nurse-schedule',
                name: 'NurseSchedule',
                component: () => import('@/views/nurse/NurseScheduleView.vue'),
                meta: {title: '护理排班'}
            },
            // 我的排班：护士本人班次只读（菜单 9210000000000015001，权限码 nursing:schedule:self）
            // 排班管理仍走 /nurse-schedule，只给护士长/护理部/排班员
            {
                path: 'my-schedule',
                name: 'MySchedule',
                component: () => import('@/views/nurse/MyScheduleView.vue'),
                meta: {title: '我的排班'}
            },
            {
                path: 'nursing-qc',
                name: 'NursingQc',
                component: () => import('@/views/nurse/NursingQcView.vue'),
                meta: {title: '护理质控'}
            },
            {path: 'surgery', name: 'Surgery', component: () => import('@/views/surgery/SurgeryView.vue')},
            {
                path: 'surgery-my-cases',
                name: 'SurgeryMyCases',
                component: () => import('@/views/surgery/SurgeryMyCases.vue'),
                meta: {title: '我的台次'}
            },
            {
                path: 'anesthesia',
                name: 'Anesthesia',
                component: () => import('@/views/anesthesia/AnesthesiaView.vue'),
                meta: {title: '麻醉工作站'}
            },
            {
                path: 'infectious-report',
                name: 'InfectiousReport',
                component: () => import('@/views/infectious-report/InfectiousReportView.vue'),
                meta: {title: '传染病报告卡'}
            },
            {
                path: 'infection-monitor',
                name: 'InfectionMonitor',
                component: () => import('@/views/infection-monitor/InfectionMonitorView.vue'),
                meta: {title: '院感监测'}
            },
            {
                path: 'hand-hygiene',
                name: 'HandHygiene',
                component: () => import('@/views/infection-monitor/HandHygieneView.vue'),
                meta: {standalone: true, title: '手卫生依从性（已并入院感监测）'}
            },
            {
                path: 'public-health',
                name: 'PublicHealth',
                component: () => import('@/views/public-health/PublicHealthReportView.vue'),
                meta: {title: '公卫上报'}
            },
            {
                path: 'consultation',
                name: 'Consultation',
                component: () => import('@/views/consultation/ConsultationView.vue')
            },
            {
                path: 'transfer',
                name: 'Transfer',
                component: () => import('@/views/transfer/TransferView.vue'),
                meta: {title: '转科管理'}
            },
            {
                path: 'bed-center',
                name: 'BedCenter',
                component: () => import('@/views/bedcenter/BedCenterView.vue'),
                meta: {title: '床位管理'}
            },
            {
                path: 'bed-center-team',
                name: 'BedCenterTeam',
                component: () => import('@/views/bedcenter/BedTeamConfigView.vue'),
                meta: {title: '医护包床'}
            },
            {
                path: 'bed-rooms',
                name: 'WardRooms',
                component: () => import('@/views/bedcenter/WardRoomView.vue'),
                meta: {title: '病区房间'}
            },
            {
                path: 'death-certificate',
                name: 'DeathCertificate',
                component: () => import('@/views/death/DeathCertificateView.vue'),
                meta: {title: '死亡证明与登记'}
            },
            {
                path: 'inpatient-leave',
                name: 'InpatientLeave',
                component: () => import('@/views/inpatientLeave/InpatientLeaveView.vue'),
                meta: {title: '患者请假离院'}
            },
            {
                path: 'critical-notice',
                name: 'CriticalNotice',
                component: () => import('@/views/critical/CriticalNoticeView.vue'),
                meta: {title: '病危重通知'}
            },
            {
                path: 'discharge-drug',
                name: 'DischargeDrug',
                component: () => import('@/views/dischargedrug/DischargeDrugView.vue')
            },
            {path: 'followup', name: 'Followup', component: () => import('@/views/followup/FollowupView.vue')},
            {path: 'referral', name: 'Referral', component: () => import('@/views/referral/ReferralView.vue')},
            {
                path: 'arrears-control',
                name: 'ArrearsControl',
                component: () => import('@/views/arrears/ArrearsControlView.vue')
            },
            {
                path: 'inspection-workstation',
                name: 'InspectionWorkstation',
                component: () => import('@/views/module-center/ExamCenterView.vue')
            },
            {
                path: 'radio-diagnosis',
                name: 'RadioDiagnosis',
                component: () => import('@/views/lab/RadioDiagnosisView.vue'),
                meta: {title: '放射诊断工作站'}
            },
            {
                path: 'exam-film',
                name: 'ExamFilm',
                component: () => import('@/views/lab/ExamFilmView.vue'),
                meta: {title: '胶片量方与发放'}
            },
            {
                path: 'ecg',
                name: 'Ecg',
                component: () => import('@/views/lab/EcgWorkstationView.vue'),
                meta: {title: '心电工作站'}
            },
            {
                path: 'laboratory-workstation',
                name: 'LaboratoryWorkstation',
                component: () => import('@/views/module-center/LisCenterView.vue')
            },
            {path: 'specimen', name: 'Specimen', component: () => import('@/views/specimen/SpecimenView.vue')},
            {path: 'pathology', name: 'Pathology', component: () => import('@/views/pathology/PathologyView.vue')},
            {path: 'endoscopy', name: 'Endoscopy', component: () => import('@/views/endoscopy/EndoscopyView.vue')},
            {path: 'ultrasound', name: 'Ultrasound', component: () => import('@/views/ultrasound/UltrasoundView.vue')},
            {path: 'lis-qc', name: 'LisQc', component: () => import('@/views/lisqc/LisQcView.vue')},
            {path: 'lis-eqa', name: 'LisEqa', component: () => import('@/views/lisqc/LisEqaView.vue')},
            {path: 'blood-bank', name: 'BloodBank', component: () => import('@/views/bloodbank/BloodBankView.vue')},
            {
                path: 'exam-appointment',
                name: 'ExamAppointment',
                component: () => import('@/views/module-center/ExamAppointmentCenterView.vue')
            },
            {
                path: 'exam-device-slot',
                name: 'ExamDeviceSlot',
                component: () => import('@/views/exam-appointment/ExamDeviceSlotView.vue'),
                meta: {title: '检查设备与号源'}
            },
            {
                path: 'treatment-station',
                name: 'TreatmentStation',
                component: () => import('@/views/treatment/TreatmentStationView.vue'),
                meta: {title: '门诊治疗室'}
            },
            {
                path: 'chronic-record',
                name: 'ChronicRecord',
                component: () => import('@/views/chronic/ChronicRecordView.vue'),
                meta: {title: '慢病档案与长处方台账'}
            },
            {path: 'pharmacy', name: 'Pharmacy', component: () => import('@/views/pharmacy/PharmacyView.vue')},
            {
                // 药品字典（菜单 5660000000000000001，药品与药事 500 下）
                path: 'drug-dict',
                name: 'DrugDict',
                component: () => import('@/views/pharmacy/DrugDictView.vue'),
                meta: {title: '药品字典'}
            },
            {
                path: 'pharmacy-window',
                name: 'PharmacyWindow',
                component: () => import('@/views/pharmacy-window/PharmacyWindowView.vue')
            },
            {
                path: 'prescription-audit',
                name: 'PrescriptionAudit',
                component: () => import('@/views/pharmacy-window/PrescriptionAuditView.vue')
            },
            {
                path: 'narcotic-register',
                name: 'NarcoticRegister',
                component: () => import('@/views/pharmacy-window/NarcoticRegisterView.vue')
            },
            {
                path: 'dispense-queue',
                name: 'DispenseQueue',
                component: () => import('@/views/pharmacy-window/DispenseQueueView.vue'),
                meta: {title: '取药队列'}
            },
            {
                path: 'purchase-order',
                name: 'PurchaseOrder',
                component: () => import('@/views/pharmacy/PurchaseOrderView.vue')
            },
            {
                path: 'drug-inbound',
                name: 'DrugInbound',
                component: () => import('@/views/pharmacy/DrugInboundView.vue')
            },
            {path: 'supplier', name: 'Supplier', component: () => import('@/views/pharmacy/SupplierView.vue')},
            {path: 'rx-review', name: 'RxReview', component: () => import('@/views/pharmacy/RxReviewView.vue')},
            {
                path: 'rx-publicity',
                name: 'RxPublicity',
                component: () => import('@/views/pharmacy/RxPublicityView.vue')
            },
            {
                path: 'antibiotic-catalog',
                name: 'AntibioticCatalog',
                component: () => import('@/views/pharmacy/AntibioticCatalogView.vue'),
                meta: {title: '抗菌药物分级目录'}
            },
            {
                path: 'antibiotic-auth',
                name: 'AntibioticAuth',
                component: () => import('@/views/pharmacy/AntibioticAuthView.vue'),
                meta: {title: '抗菌药物处方权管理'}
            },
            {
                path: 'antibiotic-monitor',
                name: 'AntibioticMonitor',
                component: () => import('@/views/pharmacy/AntibioticMonitorView.vue'),
                meta: {title: '抗菌药物使用监测'}
            },
            {
                path: 'antibiotic-incision',
                name: 'AntibioticIncision',
                component: () => import('@/views/pharmacy/AntibioticIncisionView.vue'),
                meta: {title: 'I类切口预防用药点评'}
            },
            {
                path: 'vte-prevent',
                name: 'VtePrevent',
                component: () => import('@/views/nurse/VtePreventView.vue'),
                meta: {title: 'VTE 风险防控'}
            },
            {
                path: 'vte-monitor',
                name: 'VteMonitor',
                component: () => import('@/views/nurse/VteMonitorView.vue'),
                meta: {title: '院内 VTE 监测'}
            },
            {
                path: 'nutrition-screen',
                name: 'NutritionScreen',
                component: () => import('@/views/nutrition/NutritionScreenView.vue'),
                meta: {title: '营养风险筛查'}
            },
            {
                path: 'diet-plan',
                name: 'DietPlan',
                component: () => import('@/views/nutrition/DietPlanView.vue'),
                meta: {title: '膳食医嘱执行'}
            },
            {
                path: 'meal-order',
                name: 'MealOrder',
                component: () => import('@/views/nutrition/MealOrderView.vue'),
                meta: {title: '订餐配送'}
            },
            {
                path: 'nutrition-consult',
                name: 'NutritionConsult',
                component: () => import('@/views/nutrition/NutritionConsultView.vue'),
                meta: {title: '营养会诊'}
            },
            {
                path: 'nutrition-stats',
                name: 'NutritionStats',
                component: () => import('@/views/nutrition/NutritionStatsView.vue'),
                meta: {title: '营养指标监测'}
            },
            {path: 'cashier', name: 'Cashier', component: () => import('@/views/cashier/CashierView.vue')},
            {
                path: 'finance',
                name: 'Finance',
                component: () => import('@/views/finance/FinanceView.vue'),
                meta: {title: '财务管理', standalone: true}
            },
            // 医保结算：结算清单 / 出院前复核 / 对账差异 三个页签同页（见 InsuranceSettleView）
            {path: 'insurance', name: 'Insurance', component: () => import('@/views/insurance/InsuranceSettleView.vue')},
            {
                // 对账差异台账：账期差异逐笔留存（待办只是提醒，本页是底账）
                path: 'insurance/reconcile-diffs',
                name: 'InsuranceReconcileDiff',
                component: () => import('@/views/insurance/InsuranceReconcileDiffView.vue')
            },
            {
                path: 'insurance-mapping',
                name: 'InsuranceMapping',
                component: () => import('@/views/insurance/InsuranceMappingView.vue')
            },
            {
                path: 'insurance-deduct',
                name: 'InsuranceDeduct',
                component: () => import('@/views/insurance/InsuranceDeductView.vue')
            },
            {
                // 门诊慢特病：患者备案 / 病种目录 两个页签同页（见 InsuranceChronicTabView）
                path: 'insurance-chronic',
                name: 'InsuranceChronic',
                component: () => import('@/views/insurance/InsuranceChronicTabView.vue')
            },
            {
                path: 'chronic-catalog',
                name: 'ChronicCatalog',
                component: () => import('@/views/insurance/ChronicCatalogView.vue'),
                meta: {title: '门诊慢特病病种目录'}
            },
            {
                path: 'compliance-audit',
                name: 'ComplianceAudit',
                component: () => import('@/views/insurance/ComplianceAuditView.vue'),
                meta: {title: '医保合规审核台账'}
            },
            {path: 'invoice', name: 'Invoice', component: () => import('@/views/invoice/InvoiceView.vue')},
            {path: 'refund', name: 'Refund', component: () => import('@/views/refund/RefundView.vue')},
            {
                path: 'refund-flow',
                name: 'RefundFlow',
                component: () => import('@/views/refund-flow/RefundFlowView.vue')
            },
            {path: 'fee-record', name: 'FeeRecord', component: () => import('@/views/fee-record/FeeRecordView.vue')},
            {
                path: 'settlement-bill',
                name: 'SettlementBill',
                component: () => import('@/views/settlement-bill/SettlementBillView.vue')
            },
            {
                path: 'payment-txn',
                name: 'PaymentTxn',
                component: () => import('@/views/payment-txn/PaymentTxnView.vue')
            },
            {
                // 医保基础配置：政策参数 / 目录对照 两个页签同页（见 InsuranceConfigView）
                path: 'insurance-policy',
                name: 'InsurancePolicy',
                component: () => import('@/views/insurance/InsuranceConfigView.vue')
            },
            {
                path: 'revisit-policy',
                name: 'RevisitPolicy',
                component: () => import('@/views/revisit-policy/RevisitFeePolicyView.vue')
            },
            {path: 'price', name: 'Price', component: () => import('@/views/price/PriceView.vue')},
            {path: 'pay-channel', name: 'PayChannel', component: () => import('@/views/finance/PayChannelView.vue')},
            {
                path: 'medical-record',
                name: 'MedicalRecord',
                component: () => import('@/views/medical-record/MedicalRecordView.vue')
            },
            {
                path: 'medical-review',
                name: 'MedicalReview',
                component: () => import('@/views/medical-record/MedicalReviewView.vue')
            },
            {
                path: 'critical-value',
                name: 'CriticalValue',
                component: () => import('@/views/critical-value/CriticalValueView.vue')
            },
            {
                path: 'adverse-event',
                name: 'AdverseEvent',
                component: () => import('@/views/adverse-event/AdverseEventView.vue'),
                meta: {title: '不良事件', standalone: true}
            },
            {
                path: 'transfusion',
                name: 'Transfusion',
                component: () => import('@/views/module-center/TransfusionCenterView.vue')
            },
            {path: 'patients', name: 'Patients', component: () => import('@/views/patients/PatientsView.vue')},
            {path: 'empi', name: 'PatientIndex', component: () => import('@/views/empi/PatientIndexView.vue')},
            // 360 已下线侧边栏菜单，只在患者上下文（列表行 / 详情弹框）以弹框打开；
            // 本路由只作旧链接/深链兜底。侧边栏没有它 → 必须标 standalone，
            // 否则 router/guard.js 第 ⑤ 条会按「不在菜单树」把它弹回工作台。
            // /cdr（患者 360 视图）路由已随「详情与 360 合并」删除：全景内容现由 PatientDetailDialog 承担，
            // 菜单 703 也已在 558 下线。外部深链一律走患者详情弹框，不再保留独立路由。
            {path: 'data-quality', name: 'DataQuality', component: () => import('@/views/quality/DataQualityView.vue')},
            {
                path: 'medical-record-qc',
                name: 'MedicalRecordQc',
                component: () => import('@/views/quality/MedicalRecordQcView.vue')
            },
            {
                // 临床规则维护：术式与性别/适应证/年龄等开单侧拦截规则（医务科维护，病案质控员只读）
                path: 'qc-rule',
                name: 'QcRule',
                component: () => import('@/views/quality/QcRuleView.vue'),
                meta: {title: '临床规则维护'}
            },
            {
                path: 'medical-record-correction',
                name: 'EmrCorrection',
                component: () => import('@/views/medical-record/EmrCorrectionView.vue'),
                // 不挂菜单（入口是「病历查阅与审核」中心的更正页签），消息中心深链要能直接落到本页
                meta: {title: '病历更正审批', standalone: true}
            },
            {
                path: 'medical-record-archive',
                name: 'MedicalRecordArchive',
                component: () => import('@/views/medical-record/MedicalRecordArchiveView.vue')
            },
            {
                path: 'archive-borrow',
                name: 'ArchiveBorrow',
                component: () => import('@/views/medical-record/ArchiveBorrowView.vue'),
                meta: {title: '病案借阅复印'}
            },
            {
                path: 'coding-task',
                name: 'CodingTask',
                component: () => import('@/views/medical-record/CodingTaskView.vue'),
                meta: {title: '编码任务池'}
            },
            // ---- 一种菜单多 tab 的合并页（见 施工手册/病历与质量安全-模块重构施工蓝图.md P2） ----
            {
                path: 'medical-record-center',
                name: 'MedicalRecordCenter',
                component: () => import('@/views/module-center/RecordReviewCenterView.vue'),
                meta: {title: '病历查阅与审核'}
            },
            {
                path: 'archive-center',
                name: 'ArchiveCenter',
                component: () => import('@/views/module-center/ArchiveCenterView.vue'),
                meta: {title: '病案管理'}
            },
            {
                path: 'specialty-qc',
                name: 'SpecialtyQcCenter',
                component: () => import('@/views/module-center/SpecialtyQcCenterView.vue'),
                meta: {title: '专项质控'}
            },
            {
                // 急诊交班台账：交接班核心制度的落实凭证（谁交给谁、交了几人），读者是科主任/医务科，
                // 不是当班医生（医生站的交班动作在 /emergency-doctor）。原先塞在「专项质控」页签里，读者与归属都不对。
                path: 'emergency-handover',
                name: 'EmergencyHandoverLedger',
                component: () => import('@/views/emergency/EmergencyHandoverLedgerView.vue'),
                meta: {title: '急诊交班台账'}
            },
            {
                path: 'medical-safety',
                name: 'MedicalSafetyCenter',
                component: () => import('@/views/module-center/MedicalSafetyCenterView.vue'),
                meta: {title: '医疗安全'}
            },
            {
                path: 'public-health-center',
                name: 'PublicHealthCenter',
                component: () => import('@/views/module-center/PublicHealthCenterView.vue'),
                meta: {title: '公卫上报'}
            },
            {
                path: 'ward-dispense',
                name: 'WardDispense',
                component: () => import('@/views/pharmacy/WardDispenseView.vue'),
                meta: {title: '住院摆药'}
            },
            {
                path: 'pivas',
                name: 'Pivas',
                component: () => import('@/views/pharmacy/PivasView.vue'),
                meta: {title: '静配中心'}
            },
            {
                path: 'stocktake',
                name: 'Stocktake',
                component: () => import('@/views/pharmacy/StocktakeView.vue'),
                meta: {title: '药房盘点'}
            },
            {
                path: 'tcm-decoct',
                name: 'TcmDecoct',
                component: () => import('@/views/pharmacy/TcmDecoctView.vue'),
                meta: {title: '中药代煎'}
            },
            {
                path: 'drug-transfer',
                name: 'DrugTransfer',
                component: () => import('@/views/pharmacy/DrugTransferView.vue'),
                meta: {title: '药品调拨'}
            },
            {
                path: 'supplier-return',
                name: 'SupplierReturn',
                component: () => import('@/views/pharmacy/SupplierReturnView.vue'),
                meta: {title: '供应商退货'}
            },
            {
                path: 'drug-trace',
                name: 'DrugTrace',
                component: () => import('@/views/pharmacy/DrugTraceView.vue'),
                meta: {title: '药品追溯码'}
            },
            {
                path: 'clinical-path',
                name: 'ClinicalPath',
                component: () => import('@/views/clinical-path/ClinicalPathView.vue'),
                meta: {title: '临床路径'}
            },
            {
                path: 'dialysis',
                name: 'Dialysis',
                component: () => import('@/views/module-center/DialysisCenterView.vue'),
                meta: {title: '血液净化中心'}
            },
            {
                path: 'dialysis-machine',
                name: 'DialysisMachine',
                component: () => import('@/views/dialysis/DialysisMachineView.vue'),
                meta: {title: '血液净化机位管理'}
            },
            {
                path: 'icu',
                name: 'Icu',
                component: () => import('@/views/icu/IcuView.vue'),
                meta: {title: 'ICU 专科监护'}
            },
            {
                path: 'teleconsult',
                name: 'TeleConsult',
                component: () => import('@/views/teleconsult/TeleConsultView.vue'),
                meta: {title: '远程会诊'}
            },
            {
                path: 'online-consult',
                name: 'OnlineConsult',
                component: () => import('@/views/teleconsult/OnlineConsultView.vue'),
                meta: {title: '线上问诊'}
            },
            {
                path: 'day-surgery',
                name: 'DaySurgery',
                component: () => import('@/views/day-surgery/DaySurgeryView.vue'),
                meta: {title: '日间手术'}
            },
            {
                path: 'day-surgery-item',
                name: 'DaySurgeryItem',
                component: () => import('@/views/day-surgery/DaySurgeryItemView.vue'),
                meta: {title: '日间手术准入目录'}
            },
            {
                path: 'dispute',
                name: 'Dispute',
                component: () => import('@/views/dispute/DisputeView.vue'),
                meta: {title: '医疗纠纷与投诉'}
            },
            {
                path: 'survey',
                name: 'Survey',
                component: () => import('@/views/survey/SurveyView.vue'),
                meta: {title: '满意度评价'}
            },
            {
                path: 'infusionRoom',
                name: 'InfusionRoom',
                component: () => import('@/views/infusion/InfusionRoomView.vue'),
                meta: {title: '门诊输液站'}
            },
            {
                path: 'singleDisease',
                name: 'SingleDisease',
                component: () => import('@/views/quality/SingleDiseaseView.vue'),
                meta: {title: '单病种质控'}
            },
            {
                path: 'signature-verify',
                name: 'SignatureVerify',
                component: () => import('@/views/sign/SignatureVerifyView.vue'),
                meta: {title: '签名验签'}
            },
            {
                path: 'sign-cert',
                name: 'SignatureCert',
                component: () => import('@/views/sign/SignatureCertView.vue'),
                meta: {title: '签名证书'}
            },
            {
                path: 'health-record',
                name: 'HealthRecord',
                component: () => import('@/views/health-record/HealthRecordView.vue'),
                meta: {title: '健康档案'}
            },
            {
                path: 'doctors',
                name: 'Doctors',
                component: () => import('@/views/doctors/DoctorsView.vue'),
                meta: {title: '医生管理'}
            },
            {path: 'schedule', name: 'Schedule', component: () => import('@/views/schedule/ScheduleView.vue')},
            {
                path: 'shift-dict',
                name: 'ShiftDict',
                component: () => import('@/views/schedule/ShiftDictView.vue'),
                // 20261221 起：班次字典/公共工位/值班类型/值班点位/人力配置标准五册合并为「排班字典管理」
                meta: {title: '排班字典管理'}
            },
            // 原独立菜单并入排班字典管理的三个 Tab，旧地址保留并跳转，避免书签/历史入口 404
            {path: 'duty-type', redirect: {path: '/shift-dict', query: {tab: 'dutyType'}}},
            {path: 'duty-post', redirect: {path: '/shift-dict', query: {tab: 'dutyPost'}}},
            {path: 'staff-plan-rule', redirect: {path: '/shift-dict', query: {tab: 'staffPlan'}}},
            {
                path: 'staff-schedule',
                name: 'StaffSchedule',
                component: () => import('@/views/schedule/StaffScheduleView.vue'),
                meta: {title: '员工排班'}
            },
            {
                path: 'schedule-approve',
                name: 'ScheduleApprove',
                component: () => import('@/views/schedule/ScheduleApproveView.vue'),
                meta: {title: '排班审批中心'}
            },
            {
                path: 'er-duty',
                name: 'ErDuty',
                component: () => import('@/views/schedule/ErDutyView.vue'),
                meta: {title: '急诊值班'}
            },
            {
                path: 'er-schedule',
                name: 'ErSchedule',
                component: () => import('@/views/schedule/ErScheduleView.vue'),
                meta: {title: '急诊排班'}
            },
            {
                path: 'er-schedule-audit',
                name: 'ErScheduleAudit',
                component: () => import('@/views/schedule/ErScheduleAuditView.vue'),
                meta: {title: '急诊排班审核'}
            },
            {
                path: 'schedule-overview',
                name: 'ScheduleOverview',
                component: () => import('@/views/schedule/ScheduleOverview.vue'),
                meta: {title: '排班总览'}
            },
            {
                path: 'schedule-history',
                name: 'ScheduleHistory',
                component: () => import('@/views/schedule/ScheduleHistoryView.vue'),
                meta: {title: '排班历史查询'}
            },
            {
                path: 'perf',
                name: 'Performance',
                component: () => import('@/views/performance/PerformanceView.vue'),
                meta: {title: '绩效与成本核算'}
            },
            {
                path: 'checkup',
                name: 'Checkup',
                component: () => import('@/views/checkup/CheckupView.vue'),
                meta: {title: '体检登记'}
            },
            {
                path: 'checkup-package',
                name: 'CheckupPackage',
                component: () => import('@/views/checkup/CheckupPackageView.vue'),
                meta: {title: '体检套餐'}
            },
            {
                path: 'checkup-pricing',
                name: 'CheckupPricing',
                component: () => import('@/views/checkup/CheckupPricingView.vue'),
                meta: {title: '体检价格定价'}
            },
            {
                path: 'bi',
                name: 'BiDashboard',
                component: () => import('@/views/bi/BiDashboard.vue'),
                meta: {title: 'BI 驾驶舱'}
            },
            {
                // DRG/DIP：入组模拟 / DIP 模拟 / 结算测算 / 权重费率 四个页签同页（见 DrgTabView）
                path: 'drgsim',
                name: 'GroupSim',
                component: () => import('@/views/drg/DrgTabView.vue'),
                meta: {title: '医保付费测算'}
            },
            {
                // DRG 权重与费率维护（菜单 5660000000000000011，医保管理 4106 下）
                path: 'drg-weight',
                name: 'DrgWeight',
                component: () => import('@/views/drg/DrgWeightView.vue'),
                meta: {title: 'DRG 权重与费率'}
            },
            {
                // 医保付费结算已并入「医保付费测算」聚合壳的「医保结算」页签（见菜单 SQL 400）；
                // 旧链接重定向到壳页对应页签，不再单独加载组件。
                path: 'medpaysettle',
                name: 'MedpaySettle',
                redirect: {path: '/drgsim', query: {tab: 'settle'}},
                meta: {title: '医保付费结算'}
            },
            {
                path: 'statreport',
                name: 'StatReport',
                component: () => import('@/views/statreport/StatReportView.vue'),
                meta: {title: '病案统计上报'}
            },
            {
                path: 'duty-roster',
                name: 'DutyRoster',
                component: () => import('@/views/duty/DutyRosterView.vue'),
                meta: {title: '全院总值班'}
            },
            {
                path: 'duty-log',
                name: 'DutyLog',
                component: () => import('@/views/duty/DutyLogView.vue'),
                meta: {title: '总值班日志（交班本）'}
            },
            {
                path: 'duty-call',
                name: 'DutyCall',
                component: () => import('@/views/duty/DutyCallView.vue'),
                meta: {title: '听班呼叫'}
            },
            {
                path: 'departments',
                name: 'Departments',
                component: () => import('@/views/departments/DepartmentsView.vue')
            },
            {
                path: 'inspection-items',
                name: 'InspectionItems',
                component: () => import('@/views/medical-items/InspectionItemsView.vue')
            },
            {
                path: 'laboratory-items',
                name: 'LaboratoryItems',
                component: () => import('@/views/medical-items/LaboratoryItemsView.vue')
            },
            {
                path: 'equipment',
                name: 'Equipment',
                component: () => import('@/views/equipment/EquipmentView.vue'),
                meta: {title: '设备管理'}
            },
            {
                path: 'device-rental',
                name: 'DeviceRental',
                component: () => import('@/views/equipment/DeviceRentalView.vue'),
                // 菜单行 3800000000000000101 为隐藏菜单（is_visible=0），从统一待办「单据」/补发审批直达；
                // 路由守卫放行，读写权限仍由接口 @PreAuthorize + 菜单按钮码收口
                meta: {title: '设备共享调配', standalone: true}
            },
            {
                path: 'equipment-maintain-plan',
                name: 'EquipmentMaintainPlan',
                component: () => import('@/views/equipment/MaintainPlanView.vue'),
                meta: {title: '维保计划'}
            },
            {path: 'supplies', name: 'Supplies', component: () => import('@/views/supplies/SuppliesView.vue')},
            {
                path: 'consumable-dict',
                name: 'ConsumableDict',
                component: () => import('@/views/supplies/ConsumableDictView.vue'),
                meta: {title: '耗材字典'}
            },
            {
                path: 'cssd',
                name: 'Cssd',
                component: () => import('@/views/cssd/CssdView.vue'),
                meta: {title: '消毒供应-供应作业'}
            },
            {
                path: 'cssd-my',
                name: 'CssdMy',
                component: () => import('@/views/nurse/CssdWorkspace.vue'),
                meta: {title: '消毒供应-申领签收'}
            },
            {
                path: 'cssd-template',
                name: 'CssdTemplate',
                component: () => import('@/views/cssd/CssdTemplateView.vue'),
                meta: {title: '消毒供应-器械模板'}
            },
            {
                path: 'waste',
                name: 'Waste',
                component: () => import('@/views/waste/WasteView.vue'),
                meta: {title: '医废管理'}
            },
            {path: 'system/user', name: 'SystemUser', component: () => import('@/views/system/user/UserView.vue')},
            {path: 'system/role', name: 'SystemRole', component: () => import('@/views/system/role/RoleView.vue')},
            {path: 'system/permApply', name: 'SystemPermApply', component: () => import('@/views/system/permApply/PermApplyView.vue')},
            {path: 'system/menu', name: 'SystemMenu', component: () => import('@/views/system/menu/MenuView.vue')},
            {
                path: 'system/dept',
                name: 'SystemDept',
                component: () => import('@/views/system/dept/DeptView.vue'),
                meta: {title: '部门管理'}
            },
            {
                path: 'system/employee',
                name: 'SystemEmployee',
                component: () => import('@/views/system/employee/EmployeeView.vue')
            },
            {
                path: 'system/techAuth',
                name: 'SystemTechAuth',
                component: () => import('@/views/system/techAuth/TechAuthView.vue')
            },
            {
                // 手术分级管理目录：术式级别唯一口径，三、四级逐项授权从这里选术式（sys_menu 9190000000000000001）
                path: 'system/operationCatalog',
                name: 'SystemOperationCatalog',
                component: () => import('@/views/system/operationCatalog/OperationCatalogView.vue')
            },
            {
                // 手术间主数据：排台总表的列取自这里（sys_menu 8930000000000000001，手术管理下）
                path: 'surgery-rooms',
                name: 'SurgeryRooms',
                component: () => import('@/views/surgery/OperationRoomView.vue'),
                meta: {title: '手术间管理'}
            },
            {
                path: 'system/ward',
                name: 'SystemWard',
                component: () => import('@/views/system/ward/WardView.vue'),
                meta: {title: '病区管理'}
            },
            {
                path: 'system/medGroup',
                name: 'SystemMedGroup',
                component: () => import('@/views/system/medGroup/MedGroupView.vue'),
                meta: {title: '医疗组管理'}
            },
            {
                path: 'system/medSubject',
                name: 'SystemMedSubject',
                component: () => import('@/views/system/medSubject/MedSubjectView.vue'),
                meta: {title: '上报科室代码对照'}
            },
            {path: 'system/dict', name: 'SystemDict', component: () => import('@/views/system/dict/DictView.vue')},
            {
                path: 'system/icd-code',
                name: 'SystemIcdCode',
                component: () => import('@/views/system/IcdCodeView.vue'),
                meta: {title: '编码字典（ICD）'}
            },
            {
                path: 'system/config',
                name: 'SystemConfig',
                component: () => import('@/views/system/config/ConfigView.vue')
            },
            {
                path: 'system/patientTag',
                name: 'SystemPatientTag',
                component: () => import('@/views/system/tag/PatientTagView.vue')
            },
            {
                path: 'system/patientFaq',
                name: 'SystemPatientFaq',
                component: () => import('@/views/system/faq/FaqView.vue'),
                meta: {title: '患者常见问题'}
            },
            {
                path: 'system/labPlain',
                name: 'SystemLabPlain',
                component: () => import('@/views/system/faq/LabPlainItemView.vue'),
                meta: {title: '检验项目白话词典'}
            },
            {
                path: 'system/serviceTicket',
                name: 'SystemServiceTicket',
                component: () => import('@/views/system/service/ServiceTicketView.vue'),
                meta: {title: '工单受理'}
            },
            {
                path: 'system/workbench',
                name: 'SystemWorkbench',
                component: () => import('@/views/system/workbench/WorkbenchConfigView.vue')
            },
            {
                path: 'system/drugKnowledge',
                name: 'SystemDrugKnowledge',
                component: () => import('@/views/system/DrugKnowledgeView.vue')
            },
            {path: 'system/log', name: 'SystemLog', component: () => import('@/views/system/LogView.vue')},
            {
                path: 'reports',
                name: 'Reports',
                component: () => import('@/views/reports/ReportsView.vue'),
                meta: {title: '运营统计报表'}
            },
            {
                path: 'ai-operation-qa',
                name: 'AiOperationQa',
                component: () => import('@/views/ai/OperationQaView.vue'),
                meta: {title: 'AI 运营问数'}
            },
            {
                path: 'ai-admin',
                name: 'AiAdmin',
                component: () => import('@/views/ai/AiAdminView.vue'),
                meta: {title: 'RAG 知识库配置'}
            },
            {
                path: 'knowledge-graph',
                name: 'KnowledgeGraph',
                component: () => import('@/views/ai/KnowledgeGraphView.vue'),
                meta: {title: '知识图谱'}
            },
            {
                // 菜单由 sys_menu 29652 分发（目录 29651 工作流，仅授系统管理员 role_id=1）
                // 流程待办不单开页面：并入门户→统一待办（sys_menu 29654）的聚合列表；
                // 消息待办页（102）已并入统一待办：列表做成「全部消息」页签、侧栏隐藏（sql/331–333）
                path: 'workflow/definition',
                name: 'WorkflowDefinition',
                component: () => import('@/views/workflow/FlowDefinitionView.vue'),
                meta: {title: '流程定义'}
            },
            {
                // 拖拽设计器：挂在流程定义 path 之下，guard 按 '/workflow/definition' 前缀放行；
                // 不进菜单（入口是列表页的新增/编辑按钮）
                path: 'workflow/definition/designer/:id?',
                name: 'WorkflowDesigner',
                component: () => import('@/views/workflow/FlowDesignerView.vue'),
                meta: {title: '流程设计器'}
            },
        ],
    },
];
const router = createRouter({
    history: createWebHistory(import.meta.env.BASE_URL),
    routes,
});
export default router;