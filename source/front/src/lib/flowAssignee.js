/**
 * 流程审批人表达式的读写。
 *
 * 引擎只认 `role:角色码@@user:员工ID` 这种串（role 比的是 currentRole，也就是 sys_role.role_code；
 * user 比员工ID或账号ID）。页面上让人手写这个串等于埋坑——写错一个字符，节点就"没人能审"，
 * 而且审批时才报"该待办不属于当前用户"。所以设计器改成「角色多选 + 人员多选」，读写都走这里。
 */

/** 解析表达式 → {roles: ['10037'], users: ['9301']}，非法/空串一律给空数组 */
export function parseAssignee(expr) {
  const roles = []
  const users = []
  String(expr || '')
    .split('@@')
    .map(s => s.trim())
    .filter(Boolean)
    .forEach(item => {
      if (item.startsWith('role:')) {
        const code = item.slice(5).trim()
        if (code && !roles.includes(code)) roles.push(code)
      } else if (item.startsWith('user:')) {
        const id = item.slice(5).trim()
        if (id && !users.includes(id)) users.push(id)
      }
    })
  return {roles, users}
}

/** 回写表达式：角色在前、人员在后（顺序稳定，避免每次保存都产生 diff） */
export function buildAssignee(roles, users) {
  const parts = []
  ;(roles || []).filter(Boolean).forEach(code => parts.push('role:' + code))
  ;(users || []).filter(Boolean).forEach(id => parts.push('user:' + id))
  return parts.join('@@')
}

/** 生成一句人话，给设计器做预览与校验提示 */
export function describeAssignee(expr) {
  const {roles, users} = parseAssignee(expr)
  if (!roles.length && !users.length) return '未配置：该节点不会生成任何待办，流程会卡住'
  const seg = []
  if (roles.length) seg.push(`${roles.length} 个角色`)
  if (users.length) seg.push(`${users.length} 名指定人员`)
  return `审批人：${seg.join(' + ')}`
}