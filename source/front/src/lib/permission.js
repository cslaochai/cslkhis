/**
 * 「当前角色能做什么」——前端可见性口径
 *
 * 唯一来源：当前登录角色**可见的菜单**（`/system/menu/userMenus`，后端已按 currentRole 过滤），
 * 取菜单上的 `permission` 字段。**角色配菜单即配权限** —— 不在前端维护「角色码 → 能力」的
 * 硬编码映射（角色会增删、映射必然过期；Dashboard/Login/Report 三处硬编码角色码已经吃过亏）。
 * 与 `lib/role-workspace.js` 同一思路：能力完全由「角色管理 → 菜单权限」决定。
 *
 * ⚠ 这是**可见性**，不是权限边界。真正的边界在服务端：
 * `@PreAuthorize` + 按当前角色收敛的权限集（见 JwtAuthenticationFilter#applyRolePermissions）。
 * 前端隐藏只负责"不给用户看到进不去的入口"，知道 URL 的人照样能发请求 —— 别把它当安全机制。
 *
 * ⚠ 判定不了时**不显示**（fail-closed）：菜单接口还没返回、挂了、或返回空 —— 一律当作
 * 「当前角色没有这个入口」。按钮/入口/区块默认不渲染，**只有确认命中权限码才显示**。
 * 宁可少给一个入口，也不让"未校验"的入口先露出来（漏的入口点进去就是一次越权尝试）。
 * 与 `lib/perm.js`（v-perm 按钮闸门）同一口径；服务端 `@PreAuthorize` 仍是唯一安全边界。
 * 集合是响应式的：加载成功后模板会重新求值，入口自动出现，不必手动刷新。
 */
import {computed, ref} from 'vue'
import {loadMenuTree} from '@/lib/menu-cache'

/** 当前角色的权限码集合 */
const permissionSet = ref(new Set())
/** 是否已成功判定过（false = 还不知道，一律按无权限处理） */
const resolved = ref(false)
let pending = null

/**
 * 加载当前角色权限（幂等，并发调用共享同一个请求）
 * @param {boolean} force 强制重取
 * @returns {Promise<Set<string>>}
 */
export function loadPermissions(force = false) {
    if (resolved.value && !force) return Promise.resolve(permissionSet.value)
    if (pending && !force) return pending
    pending = loadMenuTree(force)
        .then(tree => {
            const set = new Set()
            const walk = (nodes) => {
                for (const node of nodes || []) {
                    if (node?.permission) set.add(node.permission)
                    walk(node?.children)
                }
            }
            walk(tree)
            permissionSet.value = set
            resolved.value = true
            return set
        })
        .catch(e => {
            // 不置 resolved：本次一律按「无权限」处理（fail-closed）；下次进页面会再试，成功后入口自动出现
            console.warn('取当前角色权限失败，本次按无权限处理（服务端仍会拦截）', e)
            return permissionSet.value
        })
        .finally(() => {
            pending = null
        })
    return pending
}

/**
 * 是否拥有某个权限码
 * @param {string} code 权限码（如 `patient:cdr:list`）；空值视为不需要权限
 * @returns {boolean} 方案未就绪时返回 false（不显示）
 */
export function hasPermission(code) {
    if (!code) return true
    if (!resolved.value) return false
    return permissionSet.value.has(code)
}

/**
 * 是否拥有其中**任意一个**权限码（用于"多个岗位共用同一入口"的场景，如检查/检验报告详情
 * 既是医生站要看、也是技师站要看的，两边的菜单码不同）
 * @param {string[]} codes
 * @returns {boolean} 方案未就绪时返回 false（不显示）
 */
export function hasAnyPermission(codes) {
    if (!codes || !codes.length) return true
    if (!resolved.value) return false
    return codes.some(code => permissionSet.value.has(code))
}

/**
 * 权限集合是否已成功判定（响应式）。
 * 用途：区分「还没判定」与「判定为无权」——前者什么都不渲染，后者才显示"未开通"之类提示，
 * 避免进页面先闪一句「未开通权限」再恢复正常。
 */
export const permissionsResolved = computed(() => resolved.value)

/** 清空（切换角色后调用；当前实现里切角色会整页刷新，模块状态自然重建） */
export function resetPermissions() {
    permissionSet.value = new Set()
    resolved.value = false
    pending = null
}
