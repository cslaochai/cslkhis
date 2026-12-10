/**
 * 工作台卡片注册表（前端唯一的一份「卡片编码 → 组件」映射）
 *
 * 口径（sql/448）：工作台只回答「我该干什么」，不承担全院统计。
 * 全院/科室的运行数在 BI 驾驶舱（/bi），菜单树在顶部导航，都不在这里复制一份。
 */
import MessageListWidget from '@/components/workbench/MessageListWidget.vue'
import CounterGridWidget from '@/components/workbench/CounterGridWidget.vue'
import QuickActionWidget from '@/components/workbench/QuickActionWidget.vue'

/**
 * @param {string} code 卡片编码
 * @returns {{component: any, props?: Object}|null}
 */
export const WIDGET_REGISTRY = {
    myTodo: {component: MessageListWidget},
    myClinicalToday: {component: CounterGridWidget},
    wardNursingToday: {component: CounterGridWidget},
    quickAction: {component: QuickActionWidget},
}

/**
 * 数字卡的指标口径：key 取后端 SQL 别名，label 是展示名，to 是点击落点。
 * 每个数字都能点进去办那件事——只摆数不给入口，就是又造了一个「看板」。
 */
export const METRIC_SPECS = {
    myClinicalToday: [
        {
            items: [
                {key: 'todayScheduleCount', label: '今日排班', to: '/doctor-workstation'},
                {key: 'waitingCount', label: '候诊人数', to: '/doctor-workstation'},
                {key: 'myInpatientCount', label: '我的住院患者', to: '/inpatient'},
                {key: 'todoVerifyOrderCount', label: '待校对医嘱', danger: true, to: '/inpatient-order'},
                {key: 'todoConsultationCount', label: '待我会诊', danger: true, to: '/consultation'},
                {key: 'criticalValueCount', label: '待处理危急值', danger: true, to: '/critical-value'},
                {key: 'todoArchiveCount', label: '待归档病历', danger: true, to: '/inpatient-record'},
            ],
        },
    ],
    wardNursingToday: [
        {
            items: [
                {key: 'wardInpatientCount', label: '病区在院', to: '/bed-center'},
                {key: 'bedOccupied', label: '占用床位', pairKey: 'bedTotal', format: 'pair', to: '/iot-ward'},
                {key: 'todayAdmitCount', label: '今日入院', to: '/inpatient'},
                {key: 'todayDischargeCount', label: '今日出院', to: '/inpatient'},
                {key: 'todoExecCount', label: '待执行医嘱', danger: true, to: '/nurse'},
            ],
        },
    ],
}

/**
 * 快捷业务动作候选：都是「今天要办的一件事」，不是页面导航。
 * perm 一律取 sys_menu 里真实存在的按钮码（menu_type=3），库中没有的码会让按钮永久消失。
 * 按 perm 过滤后取前三个；不足三个时用 FALLBACK_ACTIONS 补齐，保证卡片不开天窗。
 */
export const QUICK_ACTIONS = [
    {label: '挂号收费', desc: '窗口挂号 / 挂号费结算', to: '/appointments', perm: 'opd:appointments:add', icon: 'Tickets'},
    {label: '接诊', desc: '进入医生工作站', to: '/doctor-workstation', perm: 'opd:doctorWorkstation:add', icon: 'FirstAidKit'},
    {label: '分诊叫号', desc: '分诊队列与叫号', to: '/triage', perm: 'opd:triage:add', icon: 'Bell'},
    {label: '办理入院', desc: '床位登记与排队', to: '/bed-center', perm: 'ipd:bedCenter:admit', icon: 'OfficeBuilding'},
    {label: '护理记录', desc: '护士工作站', to: '/nurse', perm: 'ipd:nurse:add', icon: 'Notebook'},
    {label: '收费窗口', desc: '门急诊收费与结算', to: '/cashier', perm: 'finance:cashier:add', icon: 'Money'},
    // 导诊台自己的动作：借还/服务登记/院内导航都在这一页，不能让它掉到兜底里去
    {label: '导诊服务台', desc: '便民借还 / 服务登记 / 院内导航', to: '/frontdesk', perm: 'frontdesk:desk:view', icon: 'Postcard'},
]

/**
 * 兜底动作：补足到三个用的通用入口。
 * `perm` 有值时同样按按钮权限过滤——「患者 360」进的是全量诊疗记录（病历/处方/检验），
 * 前台、收费、药房这类岗位不该从兜底里拿到它（/cdr 菜单也没授给他们，点进去会被守卫弹回）。
 */
export const FALLBACK_ACTIONS = [
    {label: '统一待办', desc: '跨模块待办与消息', to: '/todos', icon: 'List'},
    {label: '患者 360', desc: '查患者全量诊疗记录', to: '/cdr', perm: 'patient:cdr:list', icon: 'User'},
    {label: '消息中心', desc: '未读通知与公告', to: '/messages', icon: 'ChatDotRound'},
]
