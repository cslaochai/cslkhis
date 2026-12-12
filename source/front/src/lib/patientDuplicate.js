import {ElMessageBox} from 'element-plus'
import {matchPatientByIdCard} from '@/api/patient'
import {patientGenderText} from '@/lib/patientGender'

/**
 * 建档查重（统一口径）。
 *
 * <p>所有「新建患者」入口（患者管理、预约登记、体检登记、急诊登记）落库前都走这里：
 * 按身份证号查一次，命中就弹出该患者是谁、让操作员选「沿用该档案」还是「返回修改」。
 * 为什么不是后端直接报错：报错只有一个红条，操作员不知道命中的是谁，
 * 只能自己再去搜一遍患者号 —— 这正是各窗口重复建档的来源。
 *
 * <p>返回：
 * - `{reuse: false, patient: null}` 没命中（身份证为空 / 格式不对 / 库里没有）
 * - `{reuse: true, patient}` 命中且操作员选择沿用
 * - `{cancel: true}` 命中但操作员选择返回修改，调用方应直接 return，不要落库
 *
 * <p>查重接口本身失败时按"未命中"放行：查重是提示，不能因为它挂了就把建档一起挂掉，
 * 后端 addPatient 还有一道同证硬拦截兜底。
 */
export async function resolvePatientDuplicate(idCard, {actionText = '建档'} = {}) {
    const cert = (idCard || '').trim()
    if (!cert) return {reuse: false, patient: null}

    let patient = null
    try {
        const res = await matchPatientByIdCard(cert)
        patient = res?.data || null
    } catch (error) {
        console.error('身份证查重失败，按未命中继续建档:', error)
        return {reuse: false, patient: null}
    }
    if (!patient) return {reuse: false, patient: null}

    const age = patient.age == null ? '年龄未知' : `${patient.age}岁`
    const visit = patient.lastVisitTime
        ? `，最近就诊 ${String(patient.lastVisitTime).slice(0, 10)}`
        : '，尚无就诊记录'
    const message = `该身份证已建档：${patient.patientName}（${patientGenderText(patient.gender)} · ${age}），`
        + `患者号 ${patient.patientNo}${visit}。\n\n`
        + (actionText === '建档'
            ? '继续将再建一份档案，既往过敏史与检验检查会挂在新档案上看不到。'
            : '')

    try {
        await ElMessageBox.confirm(message, '该身份证已建档', {
            confirmButtonText: '沿用该档案',
            cancelButtonText: '返回修改',
            type: 'warning',
            // 换行只靠 CSS 保留，不拼 HTML 串（患者姓名是用户输入，不能进 HTML）
            customClass: 'patient-dup-confirm',
        })
        return {reuse: true, patient}
    } catch {
        return {cancel: true}
    }
}