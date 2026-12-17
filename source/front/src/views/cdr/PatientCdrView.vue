<template>
  <div class="min-h-[70vh] bg-slate-50"></div>
  <!-- 侧边栏入口已下线：360 视图只在患者上下文以弹框打开，本路由只作深链兜底 -->
  <PatientCdrDialog :model-value="open" :patient-id="pid" @update:model-value="onToggle"/>
</template>

<script setup>
import {ref} from 'vue';
import {useRoute, useRouter} from 'vue-router';
import PatientCdrDialog from '@/components/his/PatientCdrDialog.vue';

const route = useRoute();
const router = useRouter();
const pid = ref(route.query.patientId ? String(route.query.patientId) : null);
const open = ref(true);

// 关掉弹框就离开本页：有站内来路则回退，直接输 URL 进来的回患者管理
const onToggle = (v) => {
  open.value = v;
  if (v)
    return;
  const back = window.history.state?.back;
  if (back && String(back).startsWith('/'))
    router.back();
  else
    router.push('/patients');
};
</script>
