<template>
  <div class="grid grid-cols-1 gap-3 md:grid-cols-3">
    <button
        v-for="action in actions"
        :key="action.to + action.label"
        class="qa-btn"
        type="button"
        @click="router.push(action.to)"
    >
      <span class="qa-icon">
        <component :is="iconOf(action.icon)"/>
      </span>
      <span class="min-w-0 flex-1">
        <span class="block truncate text-[15px] font-semibold text-slate-800">{{ action.label }}</span>
        <span class="mt-0.5 block truncate text-[13px] text-slate-500">{{ action.desc }}</span>
      </span>
    </button>
  </div>
</template>

<script setup>
import {computed} from 'vue';
import {useRouter} from 'vue-router';
import {
  Bell,
  ChatDotRound,
  FirstAidKit,
  List,
  Money,
  Notebook,
  OfficeBuilding,
  Postcard,
  Tickets,
  User,
} from '@element-plus/icons-vue';
import {FALLBACK_ACTIONS, QUICK_ACTIONS} from '@/lib/workbench-widgets';
import {hasPerm} from '@/lib/perm';

defineProps({
  code: {type: String, required: true},
  data: {type: [Object, null], required: false},
  error: {type: [String, null], required: false}
});
const router = useRouter();

const ICONS = {Bell, ChatDotRound, FirstAidKit, List, Money, Notebook, OfficeBuilding, Postcard, Tickets, User};
const iconOf = (name) => ICONS[name] || List;

/**
 * 三个动作 = 当前岗位今天就可能触发的业务。
 * 按按钮权限取，没配到三个才用兜底补齐——兜底项可带权限（如「患者 360」要 patient:cdr:list），
 * 没这个码的岗位拿不到，避免把前台导诊直接送进全量诊疗记录。
 */
const actions = computed(() => {
  const picked = QUICK_ACTIONS.filter(a => hasPerm(a.perm)).slice(0, 3);
  if (picked.length >= 3)
    return picked;
  const merged = [...picked];
  for (const fallback of FALLBACK_ACTIONS.filter(a => !a.perm || hasPerm(a.perm))) {
    if (merged.length >= 3)
      break;
    if (!merged.some(a => a.to === fallback.to))
      merged.push(fallback);
  }
  return merged;
});
</script>

<style scoped>
.qa-btn {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  background: #F8FAFC;
  border: 1px solid var(--his-card-border);
  border-radius: var(--his-radius);
  transition: border-color .2s ease, background-color .2s ease;
}

.qa-btn:hover {
  background: #fff;
  border-color: var(--his-primary);
}

.qa-icon {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  color: var(--his-primary);
  background: #E8F1FA;
  border-radius: 8px;
}

.qa-icon :deep(svg) {
  width: 18px;
  height: 18px;
}
</style>
