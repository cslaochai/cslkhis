import request from './request'

// 「我的就诊」分页：就诊医生由服务端按登录人收口，入参不含 doctorId
export function getMyVisitPage(params) {
    return request.post('/emr/myVisit/listPage', params)
}
