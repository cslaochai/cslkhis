<script setup>
/**
 * 表格「操作」列单元格：动作按顺序排，前 3 个内联，超出部分收进「更多」。
 *
 * 规则（全仓统一）：
 *   可用动作 ≤ 3 个 → 全部内联，**不出现「更多」**（下拉里没有东西就不该有入口）；
 *   可用动作 > 3 个 → 前 3 个内联，其余进「更多」。
 * 判断按**当前行实际可用**的动作数算，不是按页面写死的按钮数算 —— 同一页面不同状态/角色的行，
 * 动作数本来就不一样（草稿行 5 个、已办结行 1 个），写死一个 if 必然出现「点开是空白」或「常驻更多」。
 *
 * 动作项：
 *   { key, label, icon, type, on, show, disabled, loading, title, testid, danger }
 *   - show=false / 缺省不填：该行不出现这个动作（缺省视为可用）
 *   - danger：下拉里红色文字（删除/作废一类）
 *   - testid：E2E 脚本用的 data-testid，**搬动时逐字保留**
 */
import {computed} from 'vue';
import {ArrowDown} from '@element-plus/icons-vue';

const props = defineProps({
  actions: {type: Array, default: () => []},
  /** 内联上限，默认 3（超过才收进「更多」） */
  max: {type: Number, default: 3},
});

const list = computed(() => (props.actions || []).filter((a) => a && a.show !== false));
const inline = computed(() => (list.value.length <= props.max ? list.value : list.value.slice(0, props.max)));
const more = computed(() => (list.value.length <= props.max ? [] : list.value.slice(props.max)));

const run = (a) => {
  if (a.disabled || a.loading) return;
  a.on?.();
};
</script>

<template>
  <span class="op-cell">
    <el-button
        v-for="(a, i) in inline"
        :key="a.key ?? ('inline-' + i)"
        :icon="a.icon"
        :type="a.type || 'primary'"
        :disabled="a.disabled"
        :loading="a.loading"
        :title="a.title"
        :data-testid="a.testid"
        link
        @click.stop="run(a)"
    >{{ a.label }}
    </el-button>
    <el-dropdown v-if="more.length" trigger="click">
      <el-button link style="margin-left: 8px" type="primary" @click.stop>
        <el-icon style="margin-right: 3px"><ArrowDown/></el-icon>更多
      </el-button>
      <template #dropdown>
        <el-dropdown-menu>
          <el-dropdown-item
              v-for="(a, i) in more"
              :key="a.key ?? ('more-' + i)"
              :divided="i === 0"
              :disabled="a.disabled"
              :icon="a.icon"
              :title="a.title"
              :data-testid="a.testid"
              @click.stop="run(a)"
          ><span :style="a.danger ? 'color: var(--el-color-danger)' : ''">{{ a.label }}</span>
          </el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>
  </span>
</template>
