const sm2 = require("sm-crypto").sm2;
const BASE = "http://localhost:8081/api";
const PKG = "2350000000000000503";

let failures = 0;
function ok(cond, label, extra) {
  console.log((cond ? "PASS  " : "FAIL  ") + label + (extra !== undefined ? "  => " + JSON.stringify(extra) : ""));
  if (!cond) failures++;
}
async function j(method, url, token, body) {
  const res = await fetch(BASE + url, {
    method,
    headers: {"Content-Type": "application/json", ...(token ? {Authorization: "Bearer " + token} : {})},
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  let data; try { data = JSON.parse(text); } catch { data = text; }
  return {status: res.status, data};
}
async function login(username, roleCode, pwd) {
  const pk = (await j("GET", "/auth/publicKey")).data.data;
  const enc = sm2.doEncrypt(pwd || "123456", pk.publicKey, 1);
  const r = await j("POST", "/auth/login", null, {username, password: enc, roleCode: roleCode || ""});
  if (r.status !== 200 || r.data.code !== 200) throw new Error("login failed " + username + " " + JSON.stringify(r.data));
  return {token: r.data.data.token, role: r.data.data.currentRole, userId: r.data.data.userId};
}
async function detail(token) {
  const r = await j("GET", "/patient/checkup/package/getDetailById?id=" + PKG, token);
  return r.data.data;
}
function itemPayload(d) {
  return (d.items || []).map(it => ({itemSource: it.itemSource ?? it.itemType, itemId: it.itemId}));
}
async function save(token, d, patch) {
  const body = {
    id: String(d.id), packageName: d.packageName, genderLimit: d.genderLimit, price: d.price,
    floorRate: d.floorRate, description: d.description, status: d.status, remark: d.remark,
    items: itemPayload(d), ...patch,
  };
  const r = await j("POST", "/patient/checkup/package/save", token, body);
  return r;
}
async function myTasks(user) {
  const r = await j("GET", "/workflow/runtime/listMyTasks?pageNum=1&pageSize=20&keyword=体检套餐", user.token);
  const rows = r.data?.data?.records || r.data?.data || [];
  return rows.filter(t => t.businessId === PKG);
}
async function flowHistory(token) {
  const r = await j("GET", "/workflow/runtime/listByBusinessId?businessId=" + PKG, token);
  const list = r.data?.data || [];
  return list;
}
(async () => {
  const lv = await login("lvzhikang", "10050");          // 物价员（建价/提交/撤回）
  const su = await login("sufengping", "10058");          // 财务科负责人（初审）
  const cheng = await login("chengdingqing", "10029");    // 院领导（大额/新套餐）
  const tan = await login("tanxiangli", "10036");         // 医务科（不应看到待办）
  ok(su.role === "10058", "苏凤萍以 财务科负责人(10058) 登录", su.role);
  ok(cheng.role === "10029", "程定庆以 院领导(10029) 登录", cheng.role);

  let d = await detail(lv.token);
  ok(d && String(d.id) === PKG, "读套餐 503", {status: d.status, reviewStatus: d.reviewStatus, price: d.price, listPrice: d.listPrice});

  // ---------- 场景1：新套餐（首次提交）→ 财务负责人 → 院领导 ----------
  let r = await save(lv.token, d, {price: 263, floorRate: 0.55});
  ok(r.data.code === 200, "调底线为 55% 保存（草稿）", {code: r.data.code, msg: r.data.message, status: r.data.data?.reviewStatus});
  d = await detail(lv.token);
  r = await j("POST", "/patient/checkup/package/submitReview?id=" + PKG, lv.token);
  ok(r.data.code === 200 && r.data.data.reviewStatus === 1, "首次提交 → 待审核(1)", {code: r.data.code, msg: r.data.message});

  let tSu = await myTasks(su);
  ok(tSu.length === 1 && tSu[0].flowCode === "CHECKUP_PACKAGE_PRICE" && tSu[0].nodeCode === "APPROVE_PRICE",
     "财务科负责人收到待办（节点 APPROVE_PRICE）", tSu.map(t => t.nodeName));
  ok((await myTasks(cheng)).length === 0, "提交阶段院领导无待办（未到网关）");
  ok((await myTasks(tan)).length === 0, "医务科无待办");
  ok((await myTasks(lv)).length === 0, "物价员无待办（不能自审）");

  // 待审核时改价被拒
  r = await save(lv.token, d, {price: 260});
  ok(r.data.code !== 200 && /审核中/.test(r.data.message || ""), "待审核期间改价被拒", r.data.message);

  r = await j("POST", "/workflow/runtime/approve", su.token, {taskId: tSu[0].taskId, message: "成本测算合理，同意"});
  ok(r.data.code === 200, "财务负责人初审通过", {code: r.data.code, msg: r.data.message});

  let tCheng = await myTasks(cheng);
  ok(tCheng.length === 1 && tCheng[0].nodeCode === "APPROVE_VP", "新套餐触发网关 → 院领导收到待办", tCheng.map(t => t.nodeName));
  ok((await myTasks(su)).length === 0, "初审后财务负责人待办清空");

  r = await j("POST", "/workflow/runtime/approve", cheng.token, {taskId: tCheng[0].taskId, message: "同意"});
  ok(r.data.code === 200, "院领导审批通过", {code: r.data.code, msg: r.data.message});
  d = await detail(lv.token);
  ok(d.reviewStatus === 2 && d.approveBy === "程定庆" && d.approveOpinion === "同意",
     "新套餐终态回写：已生效(2) + 审批人程定庆 + 意见", {reviewStatus: d.reviewStatus, approveBy: d.approveBy, opinion: d.approveOpinion});
  ok((await myTasks(cheng)).length === 0 && (await myTasks(su)).length === 0, "流程结束，所有人待办清空");

  // ---------- 场景2：老套餐小额让利（<=100）→ 只到财务负责人即生效 ----------
  r = await save(lv.token, d, {price: 250});
  ok(r.data.code === 200 && r.data.data.reviewStatus === 0, "已生效套餐改价保存 → 回到草稿(0)", {code: r.data.code, msg: r.data.message, rs: r.data.data?.reviewStatus});
  r = await j("POST", "/patient/checkup/package/submitReview?id=" + PKG, lv.token);
  ok(r.data.code === 200 && r.data.data.reviewStatus === 1, "改价后再次提交 → 待审核(1)");
  tSu = await myTasks(su);
  ok(tSu.length === 1, "财务科负责人收到第二单待办");
  r = await j("POST", "/workflow/runtime/approve", su.token, {taskId: tSu[0].taskId, message: "同意"});
  ok(r.data.code === 200, "财务负责人审批（小额，网关走 DEFAULT）", {code: r.data.code, msg: r.data.message});
  d = await detail(lv.token);
  ok(d.reviewStatus === 2 && d.approveBy === "苏凤萍", "小额让利只到财务负责人即已生效，审批人=苏凤萍", {reviewStatus: d.reviewStatus, approveBy: d.approveBy, opinion: d.approveOpinion});
  ok((await myTasks(cheng)).length === 0, "小额让利未惊动院领导（院领导无待办）");

  // ---------- 场景3：老套餐大额让利（>100）→ 财务负责人 → 院领导 ----------
  r = await save(lv.token, d, {price: 160});   // 让利额 263-160 = 103 > 100，且高于底线 144.65
  ok(r.data.code === 200, "改价 160（让利 103>100）保存草稿", {code: r.data.code, msg: r.data.message});
  r = await j("POST", "/patient/checkup/package/submitReview?id=" + PKG, lv.token);
  ok(r.data.code === 200, "提交大额让利套餐 → 待审核");
  tSu = await myTasks(su);
  r = await j("POST", "/workflow/runtime/approve", su.token, {taskId: tSu[0].taskId, message: "同意"});
  ok(r.data.code === 200, "财务负责人初审通过");
  tCheng = await myTasks(cheng);
  ok(tCheng.length === 1 && tCheng[0].nodeCode === "APPROVE_VP", "让利额 >100 触发网关 → 院领导收到待办", tCheng.map(t => t.nodeName));
  r = await j("POST", "/workflow/runtime/approve", cheng.token, {taskId: tCheng[0].taskId, message: "同意"});
  d = await detail(lv.token);
  ok(r.data.code === 200 && d.reviewStatus === 2 && d.approveBy === "程定庆", "大额让利终审后已生效，审批人=程定庆", {reviewStatus: d.reviewStatus, approveBy: d.approveBy});

  // ---------- 场景4：驳回（意见回写）----------
  r = await save(lv.token, d, {price: 240});
  ok(r.data.code === 200, "改价 240 保存草稿");
  r = await j("POST", "/patient/checkup/package/submitReview?id=" + PKG, lv.token);
  tSu = await myTasks(su);
  ok(tSu.length === 1, "提交后财务负责人收到待办");
  r = await j("POST", "/workflow/runtime/reject", su.token, {taskId: tSu[0].taskId, message: "请补充成本测算后重报"});
  ok(r.data.code === 200, "财务负责人驳回", {code: r.data.code, msg: r.data.message});
  d = await detail(lv.token);
  ok(d.reviewStatus === 3 && d.approveBy === "苏凤萍" && /成本测算/.test(d.approveOpinion || ""),
     "驳回回写：已驳回(3) + 审批人 + 驳回意见", {reviewStatus: d.reviewStatus, approveBy: d.approveBy, opinion: d.approveOpinion});
  ok((await myTasks(su)).length === 0 && (await myTasks(cheng)).length === 0, "驳回后各岗待办清空");

  // ---------- 场景5：撤回（流程实例取消 + 待办撤销）----------
  r = await save(lv.token, d, {price: 255});
  ok(r.data.code === 200, "驳回后改价 255 保存草稿");
  r = await j("POST", "/patient/checkup/package/submitReview?id=" + PKG, lv.token);
  ok(r.data.code === 200, "再次提交 → 待审核");
  ok((await myTasks(su)).length === 1, "财务负责人待办出现");
  r = await j("POST", "/patient/checkup/package/withdrawReview?id=" + PKG, lv.token);
  ok(r.data.code === 200 && r.data.data.reviewStatus === 0, "提交人撤回 → 草稿(0)", {code: r.data.code, msg: r.data.message});
  ok((await myTasks(su)).length === 0, "撤回后财务负责人待办消失");
  const insts = await flowHistory(lv.token);
  const last = insts[insts.length - 1];
  ok(last && last.flowStatus === "CANCELED", "流程实例终态 CANCELED", last ? last.flowStatus : null);

  const hist = await j("GET", "/workflow/runtime/listHistory?instanceId=" + (insts[0]?.id || ""), lv.token);
  console.log("样例流转轨迹：", JSON.stringify(hist.data?.data || []).slice(0, 500));

  console.log(failures === 0 ? "\nALL PASS" : `\n${failures} FAILED`);
  process.exit(failures === 0 ? 0 : 1);
})().catch(e => { console.error("ERROR", e); process.exit(2); });