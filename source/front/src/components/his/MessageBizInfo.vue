<!--
  站内信通用信息面板：弹框内的「只读事实」部分（正文 + payload 业务要素 + 类型/归属）。

  收件箱不再做路由跳转——消息点开后就在这里看全、就地处置。所以这里必须把收件人判断
  所需要素摊开：业务单号、患者、科室、时限、金额等，全部来自 sys_message.payload
  （后端发消息时写好），不额外查库，避免"点开一条待办再打三个接口"。
-->
<template>
  <div class="space-y-3 text-sm">
    <div class="flex flex-wrap items-center gap-2">
      <el-tag :class="typeTagClass" effect="plain" size="small">{{ typeLabel }}</el-tag>
      <span class="text-xs text-slate-400">{{ sendTimeText }}</span>
      <span v-if="ownerText" class="text-xs text-slate-400">· 归属 {{ ownerText }}</span>
      <el-tag v-if="urgencyTag" effect="dark" size="small" type="danger">{{ urgencyTag }}</el-tag>
    </div>

    <p class="whitespace-pre-wrap leading-6 text-slate-700">{{ message.content || '（本条消息没有正文）' }}</p>

    <div v-if="fields.length" class="rounded-lg border border-slate-200 bg-slate-50/60 p-3">
      <div class="grid grid-cols-2 gap-x-6 gap-y-1.5">
        <p v-for="f in fields" :key="f.label" class="truncate">
          <span class="text-slate-400">{{ f.label }}：</span>
          <span class="text-slate-700">{{ f.text }}</span>
        </p>
      </div>
    </div>
  </div>
</template>

<script setup>
import {computed} from 'vue';
import {
  messageActionOwner,
  messageLabel,
  messagePayloadFields,
  messageSeverity,
  messageTagClass
} from '@/lib/messageCatalog';

const props = defineProps({
  message: {type: Object, required: true},
});

const typeLabel = computed(() => messageLabel(props.message?.bizType));
const typeTagClass = computed(() => messageTagClass(props.message?.bizType));
const ownerText = computed(() => messageActionOwner(props.message?.bizType) || '');
const fields = computed(() => messagePayloadFields(props.message?.payload));
const sendTimeText = computed(() => {
  const t = props.message?.sendTime;
  return t ? String(t).replace('T', ' ').slice(0, 16) : '';
});
/** 通知型里只有危急值这类 urgent 才值得在弹框顶部再喊一次（紧急度口径取目录，不读消息行的 severity 码） */
const urgencyTag = computed(() => (messageSeverity(props.message?.bizType) === 'urgent' ? '紧急' : ''));
</script>
