<template>
  <div>
    <!-- 说明卡：矩阵的规则全部写在这里，表格里只放勾选，避免每行重复解释 -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <div>
          <div class="text-base font-medium text-gray-800">岗位大屏授权</div>
          <div class="mt-1 text-sm leading-6 text-gray-500">
            勾选该岗位登录后在「监控大屏」目录下能看到哪些屏；一块都不勾的岗位侧边栏不出现该目录。<br>
            系统管理员固定可见全部大屏，不在此配置；修改后保存即生效，无需清缓存。
          </div>
        </div>
        <div class="flex shrink-0 items-center gap-3">
          <span v-if="dirtyRoles.length" class="text-sm text-orange-600">已改动 {{ dirtyRoles.length }} 个岗位，未保存</span>
          <el-button v-perm="'system:boardauth:save'" :disabled="!dirtyRoles.length" :loading="saving" type="primary"
                     @click="handleSave">保存
          </el-button>
          <el-button :icon="Refresh" @click="load">重新加载</el-button>
        </div>
      </div>
    </el-card>

    <!-- 矩阵：行是岗位，列是屏（屏随菜单增减自动增减，不写死列） -->
    <el-card class="table-card" shadow="never">
      <el-table
          v-loading="loading"
          :data="rows"
          :max-height="tableMaxHeight"
          border
          stripe
      >
        <el-table-column fixed label="岗位" min-width="200">
          <template #default="{ row }">
            <div class="font-medium text-gray-800">{{ row.roleName }}</div>
            <div class="text-xs text-gray-400">{{ row.roleCode }}</div>
          </template>
        </el-table-column>
        <el-table-column
            v-for="screen in screens"
            :key="screen.id"
            :label="screen.menuName"
            align="center"
            width="112"
        >
          <template #default="{ row }">
            <el-tag v-if="row.fixedAll" effect="plain" type="success">全部</el-tag>
            <el-checkbox
                v-else
                :model-value="row.menuIds.includes(screen.id)"
                @change="checked => toggle(row, screen.id, checked)"
            />
          </template>
        </el-table-column>
        <el-table-column align="center" label="已选" width="80">
          <template #default="{ row }">
            {{ row.fixedAll ? screens.length : row.menuIds.length }}
          </template>
        </el-table-column>
      </el-table>

      <div ref="footerRef" class="list-footer flex items-center justify-between">
        <span class="text-xs text-gray-400">
          {{ rows.length }} 个岗位 · {{ screens.length }} 块屏（屏清单取自「监控大屏」目录，新增屏会自动出现在这里；表宽超出屏幕时可横向滚动）
        </span>
      </div>
    </el-card>
  </div>
</template>

<script lang="js" setup>
import {onMounted, ref} from 'vue'
import {ElMessage} from 'element-plus'
import {Refresh} from '@element-plus/icons-vue'
import {getBoardAuthMatrix, saveBoardAuth} from '@/api/system'
import {useTableMaxHeight} from '@/lib/useTableMaxHeight'

const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight()

const loading = ref(false)
const saving = ref(false)
const screens = ref([])
/** 矩阵行：{roleId, roleCode, roleName, fixedAll, menuIds:[]} */
const rows = ref([])
/** 保存前的勾选快照，roleId -> 排序后的 id 串，用来算「哪些岗位被改过」 */
const origin = ref({})
const dirtyRoles = ref([])

function normalize(menuIds) {
  return [...menuIds].sort((a, b) => Number(a) - Number(b))
}

function markDirty(row) {
  const now = normalize(row.menuIds).join(',')
  const before = origin.value[row.roleId]
  const dirty = row.fixedAll ? false : now !== before
  if (dirty) {
    row.menuIds = [...row.menuIds]
  }
  const exists = dirtyRoles.value.some(item => item.roleId === row.roleId)
  if (dirty && !exists) {
    dirtyRoles.value.push(row)
  } else if (!dirty && exists) {
    dirtyRoles.value = dirtyRoles.value.filter(item => item.roleId !== row.roleId)
  }
}

function toggle(row, screenId, checked) {
  if (checked) {
    if (!row.menuIds.includes(screenId)) {
      row.menuIds = [...row.menuIds, screenId]
    }
  } else {
    row.menuIds = row.menuIds.filter(id => id !== screenId)
  }
  markDirty(row)
}

async function load() {
  loading.value = true
  try {
    const res = await getBoardAuthMatrix()
    const data = res.data || {}
    screens.value = data.screens || []
    rows.value = (data.roles || []).map(role => ({
      ...role,
      menuIds: role.menuIds || []
    }))
    origin.value = Object.fromEntries(rows.value.map(row => [row.roleId, normalize(row.menuIds).join(',')]))
    dirtyRoles.value = []
  } catch (e) {
    console.error('[board-auth] 加载矩阵失败', e)
  } finally {
    loading.value = false
  }
}

async function handleSave() {
  if (!dirtyRoles.value.length) {
    return
  }
  saving.value = true
  try {
    // 一个岗位一个请求：失败时能指出是哪个岗位，也不会连带把别的岗位改了一半
    for (const row of dirtyRoles.value) {
      await saveBoardAuth({roleId: row.roleId, menuIds: row.menuIds})
    }
    ElMessage.success(`已保存 ${dirtyRoles.value.length} 个岗位的大屏授权`)
    await load()
  } catch (e) {
    console.error('[board-auth] 保存失败', e)
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

