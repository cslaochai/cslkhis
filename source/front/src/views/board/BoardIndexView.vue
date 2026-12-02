<template>
  <div class="space-y-4">
    <div class="board-hint">
      <p>这里是所有「挂在墙上给人看」的屏。每块屏只服务一类岗位、一个场景，不再按子系统各开一个菜单。</p>
      <p>点卡片直接开新窗口，装上大屏的机器把地址存成书签即可；带 <code>?deptId=</code> 的地址可以固定到某个科室/病区。</p>
    </div>

    <h2 class="board-section">已上线</h2>
    <div class="board-grid">
      <button v-for="screen in liveScreens" :key="screen.path" class="screen-card" type="button" @click="open(screen)">
        <span class="screen-title">
          {{ screen.name }}
          <em v-if="screen.tag">{{ screen.tag }}</em>
        </span>
        <span class="screen-desc">{{ screen.desc }}</span>
        <span class="screen-owner">{{ screen.owner }}</span>
      </button>
    </div>

    <h2 class="board-section">规划中（未实现，列在这里是为了不再重复造页面）</h2>
    <div class="board-grid">
      <div v-for="screen in plannedScreens" :key="screen.name" class="screen-card is-planned">
        <span class="screen-title">{{ screen.name }}<em>P1</em></span>
        <span class="screen-desc">{{ screen.desc }}</span>
        <span class="screen-owner">{{ screen.owner }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
/**
 * 大屏导航页（菜单「大屏导航」/board）
 *
 * 医院里的大屏按「谁站在它面前」分类，而不是按子系统分类：
 *   护士站 → 病区护理大屏（床墙/需关注/概览）与病区患者监护（设备与波形）
 *   药房   → 取药叫号屏
 *   药库   → 冷链监控
 *   院领导 → BI 驾驶舱
 * 这个页面就是那张「屏幕清单」，新增屏先在这里登记，避免又出现「一个屏一个菜单」。
 */
import {ElMessage} from 'element-plus';

const liveScreens = [
  {
    name: '病区护理大屏',
    tag: '新',
    desc: '床位卡墙 + 需关注 + 病区概览，30 秒自动刷新，给护士站墙面电视用',
    owner: '护士站 / 护士长',
    path: '/board/ward',
  },
  {
    name: '病区患者监护',
    tag: '桌面',
    desc: '床旁设备逐台明细、ECG 波形、告警流水与提示音，给护士在工位上用',
    owner: '责任护士',
    path: '/iot-ward',
  },
  {
    name: '取药叫号屏',
    desc: '取药队列与叫号，药房窗口外挂屏',
    owner: '门诊药房',
    path: '/dispense-screen',
  },
  {
    name: '药房冷链监控',
    desc: '冰箱/冷柜温湿度与超温告警',
    owner: '药库 / 药剂科',
    path: '/pharmacy-coldchain',
  },
  {
    name: 'BI 驾驶舱',
    desc: '全院运行、收入、床位、DRG 等管理指标',
    owner: '院领导 / 运营管理',
    path: '/bi',
  },
];

const plannedScreens = [
  {name: '门诊候诊屏', desc: '按诊区叫号 + 候诊人数，替代现在的纸质屏', owner: '门诊办'},
  {name: '手术室公告屏', desc: '手术间状态/台次进度，同步家属等候区', owner: '手术室 / 家属区'},
  {name: '急诊大屏', desc: '分诊级别、留观床位、抢救室占用', owner: '急诊科'},
  {name: '科主任驾驶舱', desc: '本科室工作量、平均住院日、次均费用', owner: '科主任'},
];

const open = (screen) => {
  const win = window.open(screen.path, '_blank');
  if (!win) ElMessage.warning('浏览器拦截了新窗口，请允许弹窗或手动打开地址：' + screen.path);
};
</script>

<style scoped>
.board-hint {
  padding: 14px 16px;
  font-size: 13px;
  line-height: 22px;
  color: #475569;
  background: #F8FAFC;
  border: 1px solid var(--his-card-border);
  border-radius: var(--his-radius);
}

.board-hint code {
  padding: 1px 4px;
  font-family: inherit;
  background: #E2E8F0;
  border-radius: 3px;
}

.board-section {
  padding-left: 4px;
  font-size: 15px;
  font-weight: 600;
  color: #334155;
}

.board-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 14px;
}

.screen-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 18px;
  text-align: left;
  background: #fff;
  border: 1px solid var(--his-card-border);
  border-radius: var(--his-radius);
  box-shadow: var(--his-shadow-sm);
  transition: border-color .2s ease, box-shadow .2s ease;
}

.screen-card:not(.is-planned):hover {
  border-color: var(--his-primary);
  box-shadow: 0 6px 18px rgba(18, 105, 181, .12);
}

.screen-card.is-planned {
  color: #94A3B8;
  background: #FBFCFE;
  box-shadow: none;
}

.screen-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 600;
  color: #1E293B;
}

.screen-card.is-planned .screen-title {
  color: #94A3B8;
}

.screen-title em {
  padding: 1px 6px;
  font-size: 11px;
  font-style: normal;
  font-weight: 400;
  color: #fff;
  background: var(--his-primary);
  border-radius: 3px;
}

.screen-card.is-planned .screen-title em {
  color: #64748B;
  background: #E2E8F0;
}

.screen-desc {
  font-size: 13px;
  line-height: 20px;
  color: #64748B;
}

.screen-owner {
  margin-top: 2px;
  font-size: 12px;
  color: #94A3B8;
}
</style>
