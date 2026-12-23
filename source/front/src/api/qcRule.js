import request from './request'

/**
 * 临床规则维护（术式性别/适应证/年龄等开单侧拦截规则）
 *
 * 归口医务科；规则改完即时生效（后端 QcRuleCatalog 直读库不缓存），
 * 所以这里没有任何「发布/生效」动作，保存即生效。
 */

/** 规则分页（编码/名称关键词 + 分类 + 类型 + 状态） */
export function listQcRulePage(data) {
    return request({url: '/operation/qcRule/listPage', method: 'post', data})
}

/** 规则详情（主档 + 全部词表） */
export function getQcRuleDetail(id) {
    return request({url: '/operation/qcRule/getDetailById', method: 'get', params: {id}})
}

/** 规则新增/修改（规则编码建档后不可改：它是各校验实现类的寻址键） */
export function upsertQcRule(data) {
    return request({url: '/operation/qcRule/upsert', method: 'post', data})
}

/** 规则启停（规则只停用不删除，删掉会让对应校验静默失效） */
export function updateQcRuleStatus(data) {
    return request({url: '/operation/qcRule/updateStatus', method: 'post', data})
}

/** 规则词表分页 */
export function listQcRuleTermPage(data) {
    return request({url: '/operation/qcRule/termListPage', method: 'post', data})
}

/** 词表新增/修改（同规则下「词 + 关系右值」唯一） */
export function upsertQcRuleTerm(data) {
    return request({url: '/operation/qcRule/termUpsert', method: 'post', data})
}

/** 词表删除（逻辑删） */
export function deleteQcRuleTerm(id) {
    return request({url: '/operation/qcRule/termDeleteById', method: 'post', params: {id}})
}