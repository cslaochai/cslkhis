import {getDiagnosisTierPrices} from '@/api/appoint';

/**
 * 门诊诊查费职级档位（与后端 TitleTierMapping 一一对应）。
 *
 * <p>档位名称与医保子码是前端常量；**金额一律不写死**——权威在价表
 * （sys_charge_policy_price，政策 OPD_CONSULT），由「价格管理」维护，
 * 页面进来先 loadTierPrices() 取一次，改价不用发前端。
 * 之前这里抄了一份 9/22/31/70，价表调价后号源还按旧价出，是双口径的根。
 */
export const DIAGNOSIS_TIER_LIST = [
  {value: 1, label: '普通（主治及以下）', ybCode: '011102020010000'},
  {value: 2, label: '副主任医师', ybCode: '011102020010001'},
  {value: 3, label: '主任医师', ybCode: '011102020010002'},
  {value: 4, label: '知名专家', ybCode: '011102020010003'}
];

/** 档位码 → 金额（元），来自价表缓存；未加载或价表缺档返回 null，调用方自行处理 */
let tierPriceMap = {};

/** 拉取档位价（页面 setup 时 await 一次；失败不抛，页面照常显示档位、金额留空） */
export const loadTierPrices = async () => {
  try {
    const res = await getDiagnosisTierPrices();
    const list = res?.data || [];
    tierPriceMap = Object.fromEntries(
      list.filter((t) => t.amount != null).map((t) => [Number(t.tier), Number(t.amount)])
    );
  } catch (e) {
    console.error('[diagnosisTier] 诊查费档位价加载失败', e);
    tierPriceMap = {};
  }
  return tierPriceMap;
};

/** 档位码 → 文案；未知码回落成「档位X」，不空白（前端字典缺失时也能看出异常） */
export const tierLabel = (tier) =>
  DIAGNOSIS_TIER_LIST.find((t) => Number(t.value) === Number(tier))?.label || (tier ? `档位${tier}` : '');

/** 档位码 → 政策全额（元）；未知档或价表未加载返回 null（不返回 0，0 会被当成"免费号"） */
export const tierAmount = (tier) => tierPriceMap[Number(tier)] ?? null;

/**
 * 员工职称码（字典 sys_hospital_title）→ 诊查费档位。
 *
 * 🔑 白名单精确匹配，**不能用 startsWith('3') 之类的前缀**：字典里 302副主任药师、
 * 303副主任护师、304副主任技师紧挨着 301副主任医师，前缀匹配会把药事/护理/医技人员
 * 全算成「副主任医师加收」，挂错号就是错账。
 */
const TITLE_TIER_MAP = {
  '201': 1, // 主治（主管）医师
  '301': 2, // 副主任医师
  '401': 3  // 主任医师
};

/** 知名专家只对主任医师开放选项，但**不自动选中**：它是名单制认定，不该由职称推导 */
const EXPERT_ALLOWED_TITLES = ['401'];

/**
 * 按员工档案推导号源默认档位。
 *
 * <p>知名专家（档位 4）刻意<b>不从职称推导</b>：它每期名单会调整，由系统按职称猜等于
 * 把定价权交给一份永远过期的名单。主任医师默认给档位 3，排班人员可手工改成 4。
 * 这里只回档位，不回金额：金额由服务端按档位从价表重算，前端展示用 tierAmount()。
 *
 * @param emp 员工档案（EmployeeVO），需含 title 字段
 * @param currentTier 当前已选档位；非空且人工调过则保留，不被职称覆盖
 * @returns {{diagnosisTier:number, diagnosisFee:number|null, isExpert:number, expertFee:number}}
 */
export const tierDefaultOf = (emp, currentTier) => {
  const derived = TITLE_TIER_MAP[String(emp?.title ?? '')] || 1;
  // 已人工选过档位就尊重人工选择 —— 知名专家、名额分配等都不是职称能推导的
  const tier = Number(currentTier) >= 1 && Number(currentTier) <= 4 ? Number(currentTier) : derived;
  return {
    diagnosisTier: tier,
    diagnosisFee: tierAmount(tier),
    // isExpert / expertFee 仅作展示标记，不再参与计价（后端已标 @Deprecated）
    isExpert: tier >= 2 ? 1 : 0,
    expertFee: 0
  };
};

/** 该职称是否允许选「知名专家」档（前端据此禁用/隐藏该选项） */
export const expertTierAllowed = (emp) => EXPERT_ALLOWED_TITLES.includes(String(emp?.title ?? ''));
