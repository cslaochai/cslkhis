import request from './request'

// ========== 流程定义 ==========

export function flowDefinitionListPage(params) {
    return request.get('/workflow/definition/listPage', {params})
}

export function flowDefinitionDetail(id) {
    return request.get('/workflow/definition/getDetailById', {params: {id}})
}

export function flowDefinitionUpsert(data) {
    return request.post('/workflow/definition/upsert', data)
}

export function flowDefinitionPublish(id) {
    return request.post('/workflow/definition/publish', null, {params: {id}})
}

export function flowDefinitionDelete(id) {
    return request.post('/workflow/definition/deleteById', null, {params: {id}})
}

export function flowDefinitionSelectList() {
    return request.get('/workflow/definition/selectList')
}

// ========== 流程运行 ==========

export function flowStart(data) {
    return request.post('/workflow/runtime/start', data)
}

/** 统一入口：一段文本先过意图识别，再启动对应流程 */
export function flowDispatch(data) {
    return request.post('/workflow/runtime/dispatch', data)
}

export function flowMyTasks(params) {
    return request.get('/workflow/runtime/listMyTasks', {params})
}

/** 我签过字的流程（已办回看） */
export function flowMyHandled(params) {
    return request.get('/workflow/runtime/listMyHandled', {params})
}

/** 我发起、还在等别人签的流程（发起人看进度、催办） */
export function flowMyStarted(params) {
    return request.get('/workflow/runtime/listMyStarted', {params})
}

export function flowApprove(data) {
    return request.post('/workflow/runtime/approve', data)
}

/** 催办：给当前节点审批人推站内信，同一人同一待办 4 小时内不重发 */
export function flowUrge(data) {
    return request.post('/workflow/runtime/urge', data)
}

export function flowReject(data) {
    return request.post('/workflow/runtime/reject', data)
}

export function flowWithdraw(instanceId) {
    return request.post('/workflow/runtime/withdraw', null, {params: {instanceId}})
}

export function flowInstance(id) {
    return request.get('/workflow/runtime/getInstance', {params: {id}})
}

export function flowHistory(instanceId) {
    return request.get('/workflow/runtime/listHistory', {params: {instanceId}})
}

/** 审批路径：走哪些节点、走到哪、下一步交给谁（待办处置框展示） */
export function flowRoute(instanceId) {
    return request.get('/workflow/runtime/getRoute', {params: {instanceId}})
}

export function flowByBusinessId(businessId) {
    return request.get('/workflow/runtime/listByBusinessId', {params: {businessId}})
}
