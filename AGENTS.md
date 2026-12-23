# AI Agent 全局指令与项目规范 (AGENTS.md)

> **核心原则（Token 节省与输出约束）**
> 1. **绝对精简**：禁止寒暄、解释、总结。直接输出代码或结构化数据。
> 2. **禁止重复**：只输出**新增/修改**部分，未改动处用 `// ... 现有代码 ...` 占位。
> 3. **结构化优先**：多参数传递用 JSON，不用冗长自然语言。
> 4. **按需阅读**：不一次性输出整个文件，除非明确要求。

## 0. 仓库坐标（动手前先照此定位）

| 区域 | 路径 | 说明 |
|---|---|---|
| 后端 | `source/back_end` | 父 pom 17 个模块：`his-core-common`、`his-core-spi`、`his-ca-sdk`、13 个 `his-ms-*`、`his-web` |
| 前端 | `source/front` | Vue 3 + Element Plus + Tailwind 4，vite 3000 |
| 小程序 | `source/miniapp` | 微信小程序，`app.js` + `utils/request.js` |
| 结构基线 | `docs/01-初始化DDL/` | `00` 时序库(TDengine)、`01`–`24` 领域文件、`99` 活库对齐、`README.md` |
| 铺底数据 | `docs/02-铺底基础数据/<领域>/` | 每域一个目录 + `00_import.sql`，全量入口 `00_import_all.sql` |
| 增量变更 | `docs/03-增量SQL变更/NNN-<说明>.sql` | 当前 474 起编号；旧 `sql/125`、`sql/154` 这类文件名已并入 DDL 领域文件 |
| ER / 流程图 | `docs/10-ER关系图/`、`docs/12-部分流程图/` | powerdesigner 源 + 导出图 |
| 设计文档 | `docs/00-开发文档/` | 5 份 docx（需求/概要/详细/业务架构/用户需求） |
| 施工手册 | `施工手册/` | 方案蓝图、联调记录、`环境凭据.md`（凭据在这里，**不在** `workspace/`） |
| 一次性脚本 | `workspace/` | 白名单不入库，全是历史验证/修复脚本 |

- **只有一个 Spring Boot 进程**：`his-web`（`com.his.HisApplication`，8080）。`his-ms-*` 是同一进程的库模块，**不各自启动、没有独立端口**。
- 模块名带 `ms-` 前缀，包名不带：`his-ms-pharmacy` → `com.his.pharmacy`，`his-ms-medicaltech` → `com.his.medicaltech`，`his-ms-platform` → `com.his.platform`。
- 公共层 `his-core-common` = `com.his.common.{base,util,utils,constant,enums,exception,support,validation,config,entity,vo,jackson,mq}`；跨模块契约 `his-core-spi` = `com.his.spi.{service,vo,dto}`。
- **已删除，别再找、别再照抄调用方式**：`docs/sql/`、`run_8080.cmd`、`run8080.log`、`workspace/环境凭据.md`、`workspace/_gen_ddl_by_domain.mjs`、`_check_comment_coverage.mjs`、`_check_enum_label_api_gate.mjs`、`_check_enum_zero_ref.mjs`、`_check_dict_type_gate.mjs`、`_scan_eq_call_super.mjs`、`_scan_uninjected_fields.mjs`、`_scan_dep_field_names.py`、`_gate_entity_audit_columns.mjs`、`_gate_entity_base_match.mjs`、`_verify_entity_audit_columns.mjs`、`_verify_vo_narrow.mjs`、`_verify_view_split_ui.mjs`、`_probe_strip_default_safety.py`、`src/components/his/ModulePage.vue`。现存可跑门禁只有 6 个，见 §20。

---

## 1. 前后端交互与 RESTful 规范

- **方法**：只允许 `POST`（创建/复杂查询）、`GET`（取数，禁止复杂参数）、`DELETE`。
- **URL 命名**（驼峰）：新增/修改 `xxxUpsert`；单条 `getById`；明细（含扩展信息）`getDetailById`；删除 `deleteById`；分页
  `listPage`；下拉 `selectList`；懒加载下拉 `selectListPage`。
- **入参**：一律实体接收。新增/修改 `xxxUpsertDTO`，分页 `xxxPageQueryDTO`（继承 PageParam，见 §7），查询 `xxxQueryDTO`。必填校验用
  `@NotBlank`/`@NotNull` 等注解。
- **出参**：详情 `xxxDetailVO`；列表 `xxxListVO`（或直接 `List<xxxVO>`）；下拉 `xxxSelectListVO`（与接口末段同名口径，禁止
  `XxxSelectVO`）；基本信息 `xxxVO`。
- **枚举/字典**：能做成枚举的做成枚举（性别等）；能存 redis 的（标签等）存 redis 直接用。
- **Long 出参序列化**：Controller 返回给前端的类里主键 id 必须防 JS 丢精度：
  ```java
  @JsonSerialize(using = ToStringSerializer.class)
  private Long id;
  ```
- **分层依赖**：业务处理全在 service；Controller 只依赖 service，禁止直接依赖 mapper。A 依赖 B 只能调 B 的 service，禁止调 B
  的 mapper、禁止复用 B 的 entity/DTO 当契约。
- **表/列注释只写「是什么」**：`COMMENT` = 名词头 +（必要时）码值枚举，如 `状态（1-启用 0-停用）`
  。禁止举例、跨表引用、口径说明、踩坑警告——这些放代码注释或本文件。全库结构基线在 `docs/01-初始化DDL/`（01–24 共 24 个领域文件，约 410 张表）。
- **状态码**：200 成功 / 201 创建 / 400 校验失败 / 401·403 权限 / 500 服务端异常。
- **业务码走 HTTP 200 的响应体，`code` 才是业务结果**：`BusinessException(code, msg)` 经
  `GlobalExceptionHandler#handleBusinessException`（`com.his.common.exception`）兜成 `200 + {"code":<业务码>,"message":...}`（方法上没有
  `@ResponseStatus`，别按 4xx 预期写前端）。前端 `request.js` 把 `res.code` 挂到 `err.code`，所以**判业务码用 `err.code`，不解析 message 文本**。
  - `409` = **需要二次确认才能继续**，码值唯一出处 `SubmitVetoConst.QC_CONFIRM_CODE`（his-core-common）。三处在用：
    门诊结诊定稿预检、住院文书提交、住院文书归档——都是"临床规则否决项命中，等操作者拍板"。这类请求必须带
    `{silent: true}`（否则全局 toast 与页面弹框说同一件事两遍），确认后带 `forceSubmit` 重发同一体；
    前端统一走 `src/lib/emrSubmit.js#handleEmrSubmitVeto`，不要各页自己认 409。
  - 新增「要用户拍板」的业务码前先想清楚：只有「服务端知道、界面还要解释」的才配独立码，其余一律 400 + message。
- **响应结构**：统一 `{ "code": 200, "message": "success", "data": {} }`。
- **主键入参一律 `Long`，禁止手写 `parseId(String)` 转换层**：
    - `ToStringSerializer` 只管**出参**；**入参**侧 Jackson 自己能把 `"1857..."` 反序列化成 Long。
      手写转换只有两个下场：① 正则 `\d{1,20}` + `parseLong` 失败返 `null` 不报错 → 下游 `selectById(null)`
      报「数据不存在」，掩盖真因；② 正则放行 20 位、parseLong 只吃 19 位，夹缝抛 `NumberFormatException` 兜成 500。
    - 正确形态：DTO `@NotNull private Long id` + Controller `@RequestParam Long id`，非法值自动 400。
    - 出参不动（保持 String id 或 ToStringSerializer）；同族：主键 `List<String>` + `IN (${ids})` 拼接改 `List<Long>` +
      `<foreach>`。
    - 仅解析**内部裸 SQL 行数据**（Map 里 CAST AS CHAR 的列）可留工具方法，名 `parseRowId`。
    - 判据：`grep -rn "parseId\|parseRowId\|\\d{1,20}" --include=*.java source/back_end` 只允许命中内部行数据那一处。

## 2. 前端界面规范（source/front）

- **`src/components/his/ModulePage.vue` 已删除**（原演示硬编码壳），全仓零引用。任何页面都必须真实接口驱动，禁止再造同类演示壳。
- **页面必须真实数据驱动**：`src/api/xxx.js` → 页面渲染 → 操作回写后端。禁止 mock / 写死数组 / 前端自造统计数字。
- **`el-dialog` 默认允许点遮罩关闭**，禁止 `:close-on-click-modal="false"`（详情类弹框点外必须能关）。仅表单类弹框在用户明确要求防误关时豁免，且必须注释写明原因。
- **主页面只留「查询卡 + 表格卡 + 打开弹框」**，新增/修改/详情拆到模块同级独立组件（`views/patients/` 除外）：
    - 命名 = 主视图去 `View` + 角色：`views/departments/DepartmentsEdit.vue` / `DepartmentsDetail.vue`，与主视图同目录。禁止
      `Dialog` 后缀、禁止 `views/<module>/components/`；同类弹框多时加业务限定（`RxReviewBatchEdit.vue`）。
    - `xxxEdit.vue` 同时承载新增与修改（`row` 空走新增）；字段/布局确实不同才另开 `xxxAdd.vue`。
    - 逻辑跟着弹框走：表单 state、rules、提交、提示全在子组件；父页面只 `v-model` 控显隐 + `@saved="loadData"`。
    - 组件契约统一 `modelValue` prop + `update:modelValue` emit（参照 `components/his/PatientDetailDialog.vue`，全仓禁 `defineModel`）。
    - 详情组件自己按 id 取数（`props: {modelValue, id}`）；父页面最多传当前行防闪白。
    - 列表列也用的字典/树由页面加载一次以 prop 下传，禁止两个子组件各拉一遍；仅表单用的下拉随子组件自加载。
    - 不拆例外：`ElMessageBox.confirm` 式无表单确认、<40 行纯动作弹框（作废/扫码/补录）留页面。
    - **搬动就是搬动**：Tailwind 类、`@click.stop`、`v-perm` 码、注释逐字跟着走；禁止改接口入参/字段名/顺手补字段。
    - 机械判据：`node workspace/_check_view_split_gate.mjs` 必须 `GATE PASS`（豁免清单 `workspace/_view_split_exemptions.json`）。
      当前 PASS（891 个文件）；剩余 8 条 W1「点遮罩被禁」是存量警告，只提醒不判失败。
      浏览器验收要自己写脚本（原 `_verify_view_split_ui.mjs` 已删）：弹框必须出现（判可见用 `getBoundingClientRect().height > 0`，
      **不能用 display!==none**——关闭的弹框仍留 DOM）、编辑/详情字段有真实值、控制台 0 报错。
- **表格行点击开详情时，操作列按钮必须 `@click.stop`**；行详情弹框只读（`el-form :disabled` + 无确定键），编辑走独立按钮。
- **表格操作列一律 `components/his/OpCell.vue`，「更多」不能常驻**：动作枚举成数组 `const opActions = (row) => [{label,icon,type,show,on,...}]`（第二列 `opActions2`），模板只写
  `<OpCell :actions="opActions(row)"/>`（页面负责 `@click.stop` 的旧写法由组件吸收）。组件按**该行真实可用动作**收口：`show !== false` 的 ≤3 个**全部内联**、
  **>3 个才出「更多」**（前 3 内联 + 下拉，下拉首项自动 `divided`，`danger` 走红字），0 个就整格空白——**禁止无条件挂 `<el-dropdown>` 更多**（老写法：`更多` 常驻、
  里面只塞 1 个条目，甚至条目全被 `v-perm` 藏掉变成空下拉）。内联/下拉分界是可调参数 `OpCell.max`（默认 3），按页需要改 `max`，不要回退成手写 `v-if` 链。
  权限判据用 `hasPerm('code')` 写进 `show`（与 `v-perm` 同源、fail-closed），只读动作（详情/查看/查看报告）排在数组最前，避免被挤进下拉。
  机械判据：`node workspace/_check_op_more_gate.mjs` 必须 `GATE PASS`（操作列里残留手写「更多」下拉即 FAIL，同时打印「操作列 N 个 / 走 OpCell M 个」）。
  运行时校验：每行「有更多 → 内联恰好 3；无更多 → 内联 ≤3」，脚本 `workspace/_verify_opcell_ui.mjs`（playwright-core + Edge，需前后端在跑；AI 用 §20 自有端口，勿占 8080/3000）。
- **复用优先级**：① `src/components/his/` 骨架与业务组件（38 个）② 同一表单第 2 次出现抽共用组件（带 `mode` 区分角色）③ 页面私有实现。
- **选患者一律 `components/his/PatientSelect.vue`**（`v-model` + `@select`），禁止手写 el-select 搜索；预约场景用 `AppointmentPatientSelect.vue`。
- **筛选条件 >3~4 个用 `.query-grid-wrap` + `.query-grid`**（口径见 `style.css`，参照 `views/today-visits/TodayVisitsView.vue`）：每条件固定
  240px（70 标签 + 170 控件）按剩余宽度换行，日期区间挂 `.is-daterange`（312px）。**禁止 `1fr` 等分拉伸**（两字下拉撑到 250px+
  用户判「太宽」），也禁止写死 `!w-xx`（截断日期区间）。查询/重置放栅格外 `.query-grid-ops`，靠右对齐首行。
- **分页只有两个旋钮（`src/lib/pagination.js`）**：`PAGE_SIZES = [10,20,50,100]`、`DEFAULT_PAGE_SIZE = 10`。页面禁止
  `:page-sizes="[10,20,50]"` 字面量与 `pageSize: 20` 默认值字面量。例外：一次性抓全量（下拉候选 200、统计 100、只要 total 的
  1）不是分页查询，保持原值；小程序另有口径。
- **弹层（popper）样式写全局 `src/style.css`**：popper teleport 到 body，组件 scoped `:deep(.xxx)` 带 `[data-v-x]` 前缀在
  body 下**静默失效**。下拉加宽配 `:fit-input-width="false"`。
- **`el-option`/`el-radio` 的 `value` 禁绑 `null`/`undefined`**（EP 必填 prop + `el-radio` 的 nil 会被当「没传 value」退回废弃
  `label`）。「不限/全部/自动判定」用非 nil 哨兵（`'ALL'` / `-1`），只在发请求前一行映射回契约值，回显把 null 归一成哨兵。HTTP
  出参形状必须逐字不变（抓包核对）。
- **行数不可控的可编辑表格必须分页**（参照 `components/his/EmployeePostTable.vue`），**不加搜索/过滤框**。行内改/删用行对象全局下标
  `__index`，禁 `$index`（分页后是页内序号，会改错行）。「一人只该有一条」的开关用 `el-checkbox`（radio 无法取消勾选），保存前用
  `lib/employeePost.js` 的 `checkPosts` 拦「一条都没勾」。只读列表同样截断渲染。
- **深色底 `el-icon` 禁 Tailwind 透明度色**：EP `.el-icon{color:var(--color)}` 与 `text-white/70` 同特异性后加载会盖掉。容器兜
  `color:#fff` + `:deep(svg){fill:#fff}` 或用纯色。
- **API 层函数签名是前后端稳定契约**：后端改造只改 `src/api/*.js` 内部实现，导出名与入参形状不变。
- `request.js` 强耦合 `{code,message,data}` → **SSE/流式接口用原生 `fetch`**，不复用 axios 实例。
- **401 与 403 两条路**：401 = 清 token 回登录；403 = 只弹提示，**绝不清 token**。
- 主题只动 `src/style.css` + 布局骨架（`components/his/DashboardLayout.vue` / `Sidebar.vue` / `Header.vue`），612 个业务视图不逐个改；主色 `#1269B5`、辅色 `#0E9488`，基调稳重克制。
- 前端验证用 playwright-core + Edge 真浏览器，**必须断言真实接口数据**，控制台零报错。依赖不在 `source/front/package.json`：
  脚本一律 `import pkg from '../.workbuddy/node_modules/playwright-core/index.js'`（`.workbuddy` 不入库，换机器先 `npm i playwright-core`）。
- **变量必须先声明后使用；就地 `catch (e) {}` 只允许吞「后端已提示」的接口异常**：写进 `catch` 的本地异常（TDZ `ReferenceError` 等）零报错，功能整段静默失效——挂号收款弹框就因 `if (data.insuranceWarning)` 写在 `const data = res.data` 之前炸了两天，页面照旧提示「挂号成功」但不弹缴费窗。catch 里必须留 `console.error`。判据：`node workspace/_scan_tdz_use_before_decl.mjs` → `TDZ 命中 = 0`（覆盖 `.vue` 的 `<script setup>` 与 miniapp；脚本自带 self-test）。
- **界面文案只写「状态 + 动作」，禁止解释（去 AI 腔）**：`hint` / `ElMessage` / 空态 / 按钮旁注一律 ≤30 字，只说「现在是什么、下一步点什么」。下面三类一句都不要，**搬进代码注释**：① 解释历史成因（「催办发出时它还是草稿」「这条待办是当时的快照」）；② 解释内部流转与归口（「归档由病案管理科在病案管理执行」「这里不再跳转」「字段与后端口径一致」）；③ 自证清白（「仅关本人名下这条待办，不改业务单据」「操作已留痕」「别让人以为页面坏了」）。
  - 括号只留单位与格式（`次/分`、`（yyyy-MM-dd）`、`ICD-10`）。**括号里跟一句解释是重灾区**：「（可能已被作废或删除）」「（不知道给的什么药是不能接受的）」「（取消是一个临床决定，必须有人负责）」——解释性从句进注释，toast 只留主句。
  - 对照（`components/his/EmrTodoHandle.vue`）：`该病历已提交定稿（催办发出时它还是草稿）。归档由病案管理科在病案管理执行，这里不再跳转。` → `该病历已提交定稿，直接办结即可。`；权限类只说缺什么 → `本文书由「张医生」书写，当前账号只能查看。`；动作旁注 ≤12 字 → `仅办结本条待办。`
  - 判据：`grep -rnE "ElMessage\.(success|warning|info|error)\('[^']*（[^）]{4,}" --include=*.vue source/front/src` —— 存量 **101** 条（多为解释性括号），按页顺手收敛、新代码禁新增，降到 0 转硬门禁；`hint` / 空态 / 按钮旁注同口径人工核。

## 3. 数据与 SQL 铁律

- **`LocalDateTime`/`LocalDate` 入参必须宽进**：DTO 加 `@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")`（LocalDate 用
  `yyyy-MM-dd`）。声明后 Jackson 只认空格分隔，前端传 ISO `T` 会 400 且零堆栈。两侧对齐：`el-date-picker` 的 `value-format` 传
  `yyyy-MM-dd HH:mm:ss`，**不传** `toISOString()`。
- **日期字符串边界**：`datetime_col <= 'yyyy-MM-dd'` 会滤掉当天全部时点。按日过滤必须补 `endDate + ' 23:59:59'`（或
  `< DATE_ADD(endDate, INTERVAL 1 DAY)`）。
- **mysql2 出参**：DATETIME 是 JS `Date` 对象，`String(v).slice(0,16)` 得到 `"Wed Sep..."`。要文本用 SQL `DATE_FORMAT`
  别名或脚本 `d2str()`。BIGINT 一律字符串化（Java `ToStringSerializer`；Node `supportBigNumbers + bigNumberStrings` 双开）。
- **裸 SQL（尤其跨模块 `@Select`）先 `information_schema.COLUMNS` 对列名再写**：select 不存在的列编译不报错，运行时
  `Unknown column` 兜成 500，与业务失败零区别。
- **注解 SQL 里用动态标签（`<if>`/`<foreach>`/`<where>`/`<set>`）必须让整串以 `<script>` 开头**：MyBatis 只在字符串
  **起始**是 `<script>` 时才解析标签，否则标签文本原样进 SQL，而 `<foreach>` 里的 `#{d}` 会被当成裸参数名——分页 count
  阶段先炸 `BindingException: Parameter 'd' not found`，接口 500 且零业务线索。
  常量拼接同理：`@Select(PROJECTION + """...""")` 的 `<script>` 必须在 `PROJECTION` 的第一个字面量里，写在后面那段不算。
  判据：`node workspace/_check_script_less_dynamic_sql.mjs` → `GATE PASS`（已含同文件常量展开，不误报）。
- **写库的「原因/异常」文本先截到列宽**：原始异常拼进 `VARCHAR(500)` 会 `Data too long`，「记账失败」升级 500。`NOT NULL` 无默认列传
  null 整条 insert 失败，写 gateway/biller 先确认必填列有值。
  **这类字段禁止在 DTO 加 `@Size(max = 列宽)`**：入参 400 抢在服务端截断前，把「粘贴长说明」变成请求失败。必填靠 `@NotBlank`
  ，长度靠截断。
- **新写接口的入参格式先探后端 pattern 再写验证脚本**：断言 `code !== 200` 前确认失败原因是业务校验而非格式解析（看
  message 是否「请求体格式不正确」），否则假 PASS。
- **唯一键不含 `del_flag` 的表，整体替换/删除必须物理删**：`BaseEntity.del_flag` 带 `@TableLogic`，`remove()`
  一律软删，留下的行占着 `UNIQUE KEY`，「先清再插」必 `Duplicate entry`。给 Mapper 加显式 `@Delete("DELETE FROM ...")` 的
  `purgeXxx` 并注释写明撞哪个键。纯配置/关联表没有留档价值，不为「能回滚」舍不得物理删。建表二选一：唯一键带 `del_flag`，或 SQL
  注释写死「本表删除走物理删」。
- **`INSERT ... VALUES (...) AS new ON DUPLICATE KEY UPDATE` 里旧值列必须带表名限定**：裸列名命中新旧两行报 `ambiguous`
  ，且只在命中唯一键（走更新分支）时才报——新增月份好好的，已入账月份就炸。写 `IF(表名.col = 2, 表名.col, new.col)`。

## 4. 分层职责与包结构（后端）

### 4.1 包路径：`com.his.<模块>.<分层>[/impl].Xxx.java`，层级到此为止

- 分层目录**必须**直接挂模块根下（`com.his.pharmacy.controller` ✅）；分层下除 `service/impl` 外禁任何目录；模块与分层间禁业务子域。
- 现行分层目录（名字逐字用）：`controller` `entity` `dto` `vo` `mapper` `service`(实现进 `service/impl`) `support`
  `spi`（跨模块端口实现）`trigger`（定时/超时触发）`consumer`（MQ 消费）`config` `constant` `util`。`filter`/`interceptor`
  只 platform 一处（`SignCaCallback*Filter`、`OperLogInterceptor`），新代码不要再开。
- **现存 4 处例外，禁新增同类**：`com.his.charge.settle.*`（医保结算整层子域，7 层齐全）、`com.his.ai.rag`（向量检索实现簇）、
  `com.his.clinical.event`（就诊提交事件）、`com.his.platform.utils`（与 `util` 并存）。新代码一律 `util`。
- **`enums` 不是模块分层目录**：全仓枚举唯一落点 `his-core-common/.../common/enums`（见 §6）。
- **service 一律「接口 + Impl」**：`XxxService` 在 `service/`，`XxxServiceImpl` 在 `service/impl/`。没有第三种形态。
- 「模块太大该再切一刀」= 拆 Maven 模块，不是建三层包。判据按实体维度与数据流（同一实体维度被切断就不拆）。
- **改包名必须同步的连带项**（漏一处 = 运行期 `ClassNotFound`/`Invalid bound statement`）：① 全部 import 与代码体内全限定名；②
  `mapper/*.xml` 的 namespace/resultType/parameterType；③ `@MapperScan`/`typeAliasesPackage`/`logging.level.com.his.*`
  字符串配置；④ **mapper `@Select` 注解文本与 XML 里的 OGNL 静态引用**（`${@com.his.xxx...}` 这种是字符串，编译期零信号）。
  **mapper 注解 SQL 禁任何 `${}` 插值承载码值，一律参数绑定**（心电/放射工作台曾残留旧包名全限定名）。
- **挪包验收只认 `mvn -o -DskipTests clean package` + 真启动**：增量编译不清 target 旧 class，新旧同名 Controller 直接
  `ConflictingBeanDefinitionException` 炸在启动。`mapper-locations` 必须 `classpath*:`（多模块 jar 各有一份 mapper/，单
  `classpath:` 只扫最前的）。
- **改包绝不顺带改 URL**：`@RequestMapping` 是前后端契约，包结构是内部事务。

### 4.2 五类各守其位

| 类型           | 唯一职责                                   | 禁止                         |
|--------------|----------------------------------------|----------------------------|
| `entity`     | 映射表（`@TableName`/`@TableField`）、字段与列对齐 | 承载查询条件、挂展示字段、内嵌业务方法        |
| `dto`        | 入参 + 校验注解                              | 持有 entity、被当作出参回传          |
| `vo`         | 出参                                     | 被前端传回来当入参                  |
| `service`    | 业务逻辑、数据范围收口、entity↔DTO/VO 转换、事务        | 被 Controller 绕过直接组合 Mapper |
| `controller` | 接 DTO → 调 service → 包统一响应              | 任何逻辑                       |

- **entity 不出 Controller**：签名只能是 `@RequestBody xxxDTO` → `Result<xxxVO/listVO/IPage<xxxVO>>`。entity 直接透出 =
  把列名当 API 契约；entity 当入参 = 绕过全部校验。
- **Controller 出参禁 `Map<String,Object>` / `Result<Object>`**（Map 的 key 是隐式契约：拼错不报错只渲染空白、Swagger 退化
  `{}`）。「SQL 结果没有对应实体」就建 `XxxStatVO`/`XxxCountVO`/`XxxTrendVO`/`XxxSnapshotVO`，Mapper 直接返回 VO，中间 Map
  转换全删。真动态结构用 `List<ColumnVO> + List<RowVO>` 有类型形状。判据：
  `grep -l "Result<Map\|Result<Object" **/controller/*.java` 为空（**当前已清零**）。
  保留豁免（逐条有据）：① `WorkbenchDataVO.data`（`Map<String,Object>`，前端按 key 索引 + 卡片注册表，真动态）；②
  `OperationQaCapabilityImpl.queryForList`（SELECT 列由模型现场决定）；③ `PromptTemplate.render` 占位符（`BeanUtil.beanToMap`
  反射字段名）；④ `JwtUtils` claims（jjwt API 形状）。配套：SQL 列别名与 VO 字段名逐字一致；DATETIME 给 `LocalDateTime` 不再
  DATE_FORMAT（小程序出参 `yyyy-MM-dd HH:mm:ss` 文本字段例外）。
- **Controller 禁任何处理逻辑**：不写 if/else 业务判断、不聚合、不 new entity、不注入 Mapper。方法体只允许「取 DTO → 调一个
  service 方法 → 返回 Result」。判据：`grep -l "^import com\.his\..*\.mapper\." **/controller/*.java` 为空。
- **跨模块只走 service / spi**，禁止调 B 的 mapper、禁止复用 B 的 entity/DTO。
- **合并/共用 VO 只并「类型」，绝不并「查询宽度」**：窄接口只填本页渲染的列（合法形态 = 一个类多个 mapper 方法 + 私有 `toXxxVO`
  ，参照 `StaffScheduleServiceImpl`）。禁止为共用类动另一侧查询逻辑。**判据：下拉/列表出参有 `xxxText` 而页面不显示 = 白跑查询
  **（实锤：`CssdTemplateServiceImpl.selectList` 每行跑一次 dictCache 只为一个不渲染的字段）。共用类间搬字段禁
  `BeanUtils.copyProperties`（源 VO 加列时窄接口无声变宽），用显式 setter。验收 = 实测响应 key 集（`_verify_vo_narrow.mjs`
  已删，自己 curl 对 key）。窄接口外泄 null key 时三个选项让用户定，不许自拍。

### 4.3 入参校验唯一归属地 = DTO 注解

- service 禁写 `if (dto.getXxx() == null) throw new BusinessException("xxx不能为空")`——与 `@NotNull` 是同一件事写两遍，必然漂移，且
  **有注解没 `@Valid` 时注解一句都不生效**，service 那份成了遮羞布。做法：注解声明 + Controller
  `@RequestBody @Valid xxxDTO`（GlobalExceptionHandler 兜 400 + message）。
- **三类必须留 service**（注释标明类别）：① 条件必填（upsert 按 id 分支）——收口用 DTO `@AssertTrue`；② 非 web 入口（跨模块
  SPI、内部指令、trigger，Bean Validation 不跑）；③ 业务规则（状态机、码值合法性、关联存在性、临床取值范围）。
- **DTO 对象本身禁判空兜底**：`@RequestBody` 默认 required=true，缺 body 已是 400；`required = false` 是唯一活口，等于「空
  body 静默变默认分页查询」，把漏传 bug 洗成「能用」。默认值由 `PageParam` getter 夹取提供。判据：
  ```bash
  grep -rnE "\w+\s+\w+\s*=\s*\w+\s*(==|!=)\s*null\s*\?" --include=*.java source/back_end        # 三元兜底
  grep -rn -A2 "if (\w+ == null) {" --include=*.java source/back_end | grep "new [A-Za-z]*DTO"  # 块内重建
  grep -rn "RequestBody(required" --include=*.java source/back_end                              # 活口
  ```
- **GET/`@RequestParam` 不做必填装饰**：默认已必填，不补 `if (x == null) throw`；分页收口在 `PageParam` 的 getter 夹取。
- **三条绑定路各有各的异常**（选错 = 校验静默失效）：① `@RequestBody @Valid` → `MethodArgumentNotValidException`（已接）；②
  GET 对象参数 `@Valid XxxPageQueryDTO` → `BindException`（已接）——`@Valid` 挂参数上才级联字段；③ 标量参数上的约束注解（
  `@RequestParam @NotBlank`）**不要写**：`GlobalExceptionHandler` 没接 `HandlerMethodValidationException`/
  `ConstraintViolationException`，兜成 500。全仓 `@Validated` 已清零，只用 `@Valid`。判据：
  `grep -rn "@Validated" --include=*Controller.java source/back_end` 为空。
- **DTO 主键字段是 `String` 的当 Bug 查**：
  `grep -rnE "private String [a-zA-Z]*[iI]d;" --include=*DTO.java source/back_end` 应为空。豁免：外部厂商报文（
  `OpenAiChatResponseDTO.id`）、`openid`、前端自取 `sessionId`、审计 `targetId`。
- **`@PreAuthorize` 一律标方法**（见 §8），类级注解是历史遗留，见 §21。

## 5. 模块依赖：跨模块只走 his-core-spi 端口，模块内强制依赖

- **跨模块访问唯一形态**：契约（接口 + 跨域 VO/DTO）放 `his-core-spi`（`com.his.spi.{service,vo,dto}`），实现类放**表的宿主模块**
  `com.his.<模块>.spi`（10 个模块有 spi 包）。`spi` 只用于「端口」这一个用途；其余角色包照样禁用。
- **角色包黑名单**（模块根与分层目录都不许出现）：
  `gateway` `capability` `provider` `rule` `evidence` `client` `llm` `prompt` `sign` `qc` `audit`。一律删除，内容按 §4.1 归位。
- **禁跨模块 import `entity`/`mapper`**：跨域出参一律 `XxxBriefVO`/`XxxListVO`，实体→VO 的转换只在宿主模块的 spi
  实现里发生。判据：按模块 `grep -rhoE "import com\.his\.[a-z]+\.(entity|mapper)\." <模块>/src/main/java`
  ，命中只允许是本模块自己。
- **端口实现必须是叶子**：`com.his.<模块>.spi` 的适配器只许依赖本模块 mapper
  与无跨模块依赖的 support，**不许注入本模块的编排 Service**。`@RequiredArgsConstructor` 是构造器注入，适配器一牵编排服务，调用方就跟着拖入整张服务图——实测把「无依赖的
  mapper 边」换成「编排 facade 边」，当场造出 7 个 Bean 环，`sqlSessionFactory` 起不来、应用直接启动失败。
- **一个模块按聚合切多个端口**：取数端口（如 `RegistFacadeService`：mapper 级读 + 诊室级联改写，实现只注入
  mapper）与编排端口（`AppointFacadeService`：建单/退号/退款）、`QueueFacadeService`（签到/我的排队）分开放；*
  *纯读取方一律依赖取数端口**。端口登记清单在 `workspace/_port_manifest.md`。
- **模块内跨类调用写死依赖**：A 需要 B → `@Resource private BService bService;`；禁「接口定义在 A、实现在 B」的 SPI
  反转（跨模块的端口不算反转），禁 `List<XxxProvider>` / `ObjectProvider` 策略收集器注入，禁运行期
  `ApplicationContext.getBean()`。理由：间接层抹掉「谁调谁」，Spring 注入失败报启动期 `NoSuchBeanDefinition`，与业务错误隔一整个进程。
    - ⚠ 现存唯一豁免（§4.2 Map 豁免①同一处）：`WorkbenchServiceImpl` 注入 `List<WorkbenchMetricService>`（契约在
      `his-core-spi`，7 个实现方 = `DeptVisitRankMetricService`/`HospitalTodayMetricService`/`MyClinicalTodayMetricService`/
      `WardNursingTodayMetricService`/`WeekVisitTrendMetricService`/`MyNoticeMetricService`/`MyTodoMetricService`，前端卡片注册表是真动态结构）。
      除它以外新代码一律直接依赖。
- **循环依赖唯一解法是改依赖方向**：纯读取被编排端口牵住 → 拆叶子取数端口；两边都要写同一状态 → 写入归一到表的宿主；或抽第三个
  `XxxService` 放真正拥有事实的模块。禁 `@Lazy`、禁事件替代调用。
  判据（启动前静态扫）：`python workspace/_scan_bean_cycles.py` → `TOTAL cycles: 0`。
- **外部渠道/医保/支付收口**：统一具体 `XxxChannelService`（调用方直接依赖具体类），联调期模拟在该 service
  内部按配置分支。不要「接口 + Mock 实现」两层。

## 6. 码值与枚举（一列一枚举，唯一落点）

### 6.1 铁律

- **码值 = 某一列的取值**（状态/类型/标志/级别/来源/结果），全部枚举化。禁 `private static final int RS_DRAFT = 1` 常量壳、禁
  `entity.setXxx(2)` / `Objects.equals(1, e.getXxx())` / `.eq(::getXxx, 0)` 裸数字（`@Select`/XML SQL 文本除外）。
- **一列一枚举**：同一含义全仓只许一个枚举；同名字段不同含义是两个枚举，各带业务主语（`BedWaitStatusEnum`/
  `BedAllocateStatusEnum`）。**禁**按表名造 `BizXxxStatusEnum`、**禁**无主语 `StatusEnum`/`TypeEnum`。
- **唯一落点 `his-core-common/src/main/java/com/his/common/enums`**（当前 474 个 `*Enum.java`）：模块里禁开 `com.his.<模块>.enums`
  包。理由是「新建前 grep 一个目录就是全量清单」，防同含义重复建。⚠ `his-core-common` 的 pom 不依赖任何 `his-ms-*`，枚举只能引用
  common 内部；要带判定逻辑就把逻辑一起上提。判据：
  ```bash
  find source/back_end -type d -name enums -not -path "*/target/*" -not -path "*/his-core-common/*"   # 必须为空
  find source/back_end -name "*Enum.java" -not -path "*/target/*" -not -path "*/his-core-common/*" | wc -l   # 必须 0
  ```
- **枚举还是字典**：① 变化小、后端拿码值做判断的封闭集合 → 枚举；② 操作员后台维护的 → 字典
  `DictCacheService.getDicDataLabel(DictTypeConst.XXX, code)`。字典权威在 Java 枚举，改码值必须同步 DDL 列注释与 `sys_dict_data.sql`。
- **撞同义枚举留「拿码值做业务判断」的当主**（改它 = 改数据口径）。合并前逐字核对码值与文案。公共兜底档（`UNKNOWN(0)`）不是业务码值，
  `isValid`/`getLabel` 都要排除。
- **码值形状相同含义不同不许合并**（`EmergencyTriageLevelEnum` 急诊 I~IV vs `TriageLevelEnum` 门诊四档）。
- **常量壳 + 私有文案 switch 是同一反模式的两半，一次收掉**：新建枚举 + 业务推导（红黄绿区/优先级/时限）留 support 调枚举。
- **文案差异不产生新枚举**：复用枚举，label 为唯一文案来源；确有措辞差异放调用侧局部常量，仍调枚举兜底。
- **枚举化只换表达不换语义**：`getCode()` 与被替换值逐字相等；Java 码值与库注释不一致以 Java 现有值为准（改码值 =
  独立的、单独拍板的一步）。
- **0/1 三兄弟按列注释含义选**：`是否xxx` → `YesOrNoEnum`（YES=1）；启用停用 → `EnableStatusEnum`；删除标志 → `DelFlagEnum`。
- **技术阈值不是码值**，继续 `static final int`：列宽、小数位、条数上限、时间窗、分数、加密参数。判据：*
  *是「某列能取的值」就枚举，是「多大/多少条」就留常量。**
- **零引用枚举必须删**：文件名去后缀全仓 grep 不到（排除自身）即删，不留「备着将来用」。⚠ 重名子串坑：删/改必须 `\b<完整类名>\b`
  全字匹配（`LabAbnormalFlagEnum` vs `UltrasoundAbnormalFlagEnum`）。原 `_check_enum_zero_ref.mjs` 已删，用
  `grep -rl "\bXxxEnum\b" --include=*.java source/back_end | grep -v XxxEnum.java` 自查；删完 `mvn -o -DskipTests clean install` 兜底。

### 6.2 码值→文案映射必须进枚举

- 任何翻译文案的 `switch`/`Map`/`getOrDefault + 未知(code)`（无论叫 `XxxLabels`/`XxxTexts`/`XxxItems` 还是内联 switch、实体
  `getXxxText`）都是反模式，必须下沉枚举或字典。**严禁集中式文案壳类**（已全删 12 个，禁止再建——哪怕自称「唯一映射处」）。
  唯一例外：含临床判定/计算口径的 `support` 类可保留业务计算，但**不得承载码值→文案映射**，且不得写 `未知(code)` 兜底。
- **禁 `static final Map<Integer,String>` 承载码值文案**——与壳类是同一错误的两种皮（编译期不校验、拿不到
  fromCode/isValid）。保留 4 个注册表：`TransfusionCheckItems`/`OperationCheckItems`/`SafetyCheckItems`/
  `FollowupAdverseItems`（核查项集合+勾稽逻辑，非纯映射）。判据：
  `grep -rn "static final Map<Integer, String>" --include=*.java source/back_end` 为 0。

### 6.3 枚举唯一模板与三方法口径

```java
@Getter
public enum XxxEnum {
    A(1, "甲"), B(2, "乙");
    private final int code;
    private final String label;
    XxxEnum(int code, String label) { this.code = code; this.label = label; }

    public static XxxEnum fromCode(Integer code) {
        if (null == code) { return null; }
        for (XxxEnum item : values()) { if (item.code == code) { return item; } }
        return null;
    }
    /** 展示：合法→label；null/脏值→StringUtils.EMPTY（或 javadoc 声明的缺省文案），绝不返回 null */
    public static String getLabel(Integer code) {
        XxxEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }
    /** 调用方自带缺省文案。⚠ 形参名全仓一律 defaultValue（判据按此名 grep） */
    public static String getLabel(Integer code, String defaultValue) {
        XxxEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }
    /** 异常/审计/合规：null/脏值→未知(n)，保留原始码值便于排查。绝不喂前端展示 */
    public static String getLabelOrUnknown(Integer code) {
        XxxEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
    // 仅在真有调用点（注册表校验、service 拿码值分支）时才写 isValid
}
```

- 展示口径标准名是 `getLabel`（2026-10-17 由 `getText` 全量更名；`getText`/`labelOf`/`textOf`/`descOf`/`whitelistText` 已作废）。
  字符串码值枚举比较写 `code.equals(item.code)`（`Integer` 字段用 `==` 是比引用，>127 恒不等）。
- `getLabel` 的 null/脏值出 `StringUtils.EMPTY`（lang3），**禁 netty `StringUtil.EMPTY_STRING`**（传递依赖，pom
  一改就编译失败）。个别枚举显式声明缺省文案（`SysGenderEnum` null→「未知」、麻醉/输血 null→「—」、`EmergencyTriageLevelEnum`
  null→「未定级」）必须在 javadoc 写明。
- **getLabelOrUnknown 禁空壳**：方法体必须真查枚举（`fromCode(code)` + 返回实例文案字段），别只匹配一种写法。
- **报错文案不枚举合法取值清单**：禁 `throw new BusinessException("只允许 " + XxxEnum.whitelistText())`
  ，一律「xx取值不合法」（清单跟着枚举漂移，操作员看下拉才有正确答案）。
- 无展示 API 的枚举（`DelFlagEnum` 等）属正常，不补方法（补了就是零引用死代码）。
- 机械判据（原 `_check_enum_label_api_gate.mjs` 已删，用下面四条 grep 代替）：
  ```bash
  grep -rn "private final String text" --include=*Enum.java source/back_end | grep -v /target/   # 必须 0
  grep -rnE "getByCode|\bofCode\(|static \w+ parse\(" --include=*Enum.java source/back_end | grep -v /target/   # 必须 0
  grep -rl "public static String getLabel(" source/back_end/his-core-common/src/main/java/com/his/common/enums | xargs grep -L "String defaultValue"
  # 第三条唯一命中 OperationSafetyCheckItemEnum 是复合键枚举（阶段×码值），刻意豁免
  grep -rnE "set[A-Z]\w*\(\s*[0-9]+\s*\)|Objects\.equals\(\s*[0-9]+," --include=*.java source/back_end   # 裸码值，必须 0
  ```

### 6.4 权威枚举表（同一含义全仓只许这一个）

| 含义          | 权威枚举与码值                                     | 已删除副本                                                |
|-------------|---------------------------------------------|------------------------------------------------------|
| 启用/停用       | `EnableStatusEnum` 0-禁用 1-启用                | `OperationRoomStatusEnum`、`SurveyTemplateStatusEnum` |
| 正常/异常（结果判定） | `TreatmentRecordStatusEnum` 0-异常 1-正常       | `MaintainResultEnum`                                 |
| 通过/不通过      | `CheckResultEnum` 0-不通过 1-通过                | `DaySurgeryEvalResultEnum`                           |
| 合格/不合格      | `QualifiedResultEnum` 1-合格 2-不合格            | `CssdCheckResultEnum`、`MeteringResultEnum`           |
| 错误级别        | `ClinicalRuleErrorLevelEnum` 1-提示 2-警告 3-严重 | `QualitySeverity`                                    |
| 是否删除        | `DelFlagEnum` 0-正常 1-已删除                    | 禁止再造                                                 |
| 男/女         | `SysGenderEnum` 1-男 2-女 9-未知                | 禁止再造                                                 |
| 是/否         | `YesOrNoEnum` 1-是 0-否                       | 禁止再造                                                 |

- `0-异常 1-正常` 与 `0-正常 1-异常` 是两个方向不许并：`sys_oper_log.status`、审计「0-成功 1-失败」沿用各自列注释与字典孪生，不指
  `TreatmentRecordStatusEnum`。并反了 = 历史行整体洗反。
- **先查后建**：新增映射前先 grep `his-core-common/enums` 全量清单，有则复用；警惕同名不同口径（欠费管控费用大类 vs
  `PaymentItemTypeEnum` 码值错位）。
- **改名/合并同步三处**：Java 枚举、宿主列 COMMENT（`docs/01-初始化DDL/NN-<领域>.sql`）、字典行
  （`docs/02-铺底基础数据/01-系统基础（组织·用户·岗位·权限·参数·字典）/sys_dict_data.sql`）。动前先数库里落在废弃档位的行。
- **签名文案例外**：进被签规范化文本（CanonicalText）的措辞不得随枚举 label 漂移；差异在调用侧注释说明。

## 7. 分页 DTO 与参数治理

- **命名固定 `xxxPageQueryDTO`（语序 `PageQuery`），禁止 `xxxQueryPageDTO`/任何 `QueryPage` 拼写**：含内部类
  `XxxDTO.QueryPage` → `XxxDTO.PageQuery`、变量 `queryPageDTO` → `pageQueryDTO`。判据：
  `grep -rn "QueryPage" --include=*.java source/back_end`（排除 target）为 0。
- **分页查询 DTO 一律 `extends com.his.common.base.PageParam`**，禁自己声明 `pageNum/pageSize`（两套默认值 +
  `@EqualsAndHashCode` 漏 callSuper）。正确写法：
  ```java
  @Data
  @EqualsAndHashCode(callSuper = true)
  public class XxxPageQueryDTO extends PageParam implements Serializable { ... }
  ```
- **一个 DTO 一个文件**，文件名 = 类名，带 `DTO` 后缀（VO 同理）。禁 `public static class` 内部类（import 带外部类前缀、Swagger
  看不全、无法跨模块复用）。DTO 不留死代码：定义了无引用的直接删。
- **`@Data`/`@EqualsAndHashCode` 落在有父类的类型必须 `callSuper = true`**：`callSuper=false` 把告警闭嘴同时让父类字段不参与
  equals/hashCode。原 `_scan_eq_call_super.mjs` 已删，判据改为：
  `grep -rn "@EqualsAndHashCode(callSuper = false)" --include=*.java source/back_end` 为 0。
- **`PageParam` 已加越界夹取（getter 层）**：`getPageNum()` <1 归 1；`getPageSize()` <1 归默认、非导出模式夹到
  `MAX_PAGE_SIZE=200`。用 getter 夹取而不是 `@Min/@Max` 打 400（导出要一次拉 5000 行）。*
  *导出绕过通道 `forExport(int maxRows)`**（`exportMode` transient+@JsonIgnore），新写导出必须走它，别拿外部入参 pageSize
  当上限（现有：`RxReviewServiceImpl.itemExportCsv`、`SysLogServiceImpl.exportCsv`）。⚠ `pageNum/pageSize` 是原始 `int`
  ，直接读字段拿不到夹取，必须走 getter。
- ⚠ `Integer`→`int` 迁移会让兜底代码编译失败且**增量编译掩盖**：分页 DTO 改造一律以 `clean install` 为准。
- **分页只走 MyBatis-Plus，禁手搓 `selectCount` + `last("LIMIT offset,size")`**：
    - 单体查询（单 `BaseMapper` 宿主）：`Page<Entity> paged = page(new Page<>(pageNum, pageSize), wrapper);`
      （impl 必须挂 `ServiceImpl<Mapper, Entity>`），出参取 `paged.getTotal()/getPages()/getRecords()`。
    - 自定义 SQL：Mapper 方法首参用 `com.baomidou.mybatisplus.core.metadata.IPage<T>`，SQL 里**不写 `LIMIT`**、不传
      `offset/size`，`PaginationInnerInterceptor` 自动套 count + limit。首参是 IPage 才会被拦截，返回 `IPage<T>` 或
      `List<T>` 均可。
    - 手写 `countXxx` 与分页查询同源时直接删；`.last("LIMIT 1")` 只用于 `selectOne` 取单行，不在此列。
    - 判据：`grep -rnE 'last\("LIMIT " *\+ *\(.*\* ?(size|pageSize)' --include=*.java source/back_end` 为 0。
- **`XxxServiceImpl` 必须 `extends ServiceImpl<XxxMapper, Xxx>`，接口 `XxxService` 不 `extends IService<T>`**：
  impl 才有 `page/saveBatch/lambdaQuery` 等基类能力；接口保持业务方法，避免 entity 随 `IService` 公开方法漏进 Controller
  契约（§4.2）。多 mapper 的聚合门面（`XxxFacadeServiceImpl`）无单一宿主，可不挂。
- **码值范围校验走 Bean Validation，禁 service 手写 containsKey 抛异常**（两处副本必漂移 + 绕过 Controller 时失效）：
    - 码值区间连续 → `@Min(1) @Max(3)`；
    - 不连续或来自枚举/字典 → `@AllowedValues(values = {"1","2","9"}, message = "...")`（`his-core-common/validation`，292
      个文件在用；`separator` 默认 `,` 可拆串逐元素校验，null/空串放行，必填另加 `@NotNull`）。
    - ⚠ `values` 字面量是枚举码值的第二份副本，无机械判据查一致性，**改枚举必顺手改注解**。
    - **为什么不能一律 @Min/@Max**：`DeathPlaceEnum`/`DischargeWayEnum` 是 1-5,9（6/7/8 不存在）；`SysGenderEnum`
      1,2,9——不连续集合只能逐个列进 `@AllowedValues`。口径：**先看码值连不连续**。
    - service 只留跨字段业务规则与三类豁免（§4.3）；单字段码值合法性一律注解。
    - `isValid` 现状：只有少数枚举真有调用点——新写枚举只在真有调用点时补 isValid，不为凑模板空写。
- **字典类型编码唯一来源 `com.his.common.constant.DictTypeConst`**（当前 79 个常量）：调用点禁写字典类型字面量，一律
  `DictTypeConst.XXX`。常量名 = 编码去 `his_`/`sys_` 前缀大写（`his_prepay_type` → `PREPAY_TYPE`），机械可逆。私有
  `static final String DICT_XXX = "his_xxx"` 禁止。只收代码真用到的，库里操作员自取的那批类型**不许抄进来**（副本冒充全量 =
  第二个真相）。`getDicDataLabel` 取不到返回**空串**（与枚举 getLabel 同口径）；写错键名零报错、整列空白，这是它最危险的地方。
  **`biz_<模块>_<XxxEnum>` 形状的键名 = 历次「枚举治理」批量替换留下的假键**，遇到陌生键名按序判：查库有没有 → 有则核对码值文案
  逐字一致 → 无则按 §6 选枚举/字典 → 新建枚举码值取宿主列注释原文。改完回头删死依赖（不再出现 `dictCacheService.` 调用就删字段与
  import）。判据（原 `_check_dict_type_gate.mjs` 已删，用四条 grep）：
  ```bash
  grep -rn "getDicDataLabel(\"" --include=*.java source/back_end      # 必须 0
  grep -rn "getDictDataByType(\"" --include=*.java source/back_end    # 必须 0
  grep -rn "static final String DICT_" --include=*.java source/back_end  # 只允许 DICT_CACHE_PREFIX
  grep -rnE '"(biz|sys)_[a-z]+_[A-Za-z]+Enum"' --include=*.java source/back_end   # 必须 0
  ```

## 8. 鉴权与敏感数据

- **登录名（`sys_user.user_name`）= 姓名全拼，全库不带数字后缀**：唯一出处在
  `his-ms-platform/.../utils/PinyinNameUtil#toUserNameBase`（pinyin4j，姓氏多音字纠正曾/单/解/仇/区/查/朴/覃/缪/尉…，名字多音字纠正
  瞿 qu / 柏 bai / 晟 cheng，`ü`→`v`，只留 `[a-z0-9]`，截 16 位给后缀留位）＋ `SysUserServiceImpl#uniqueUserName`（base 已被占时
  按 +1/+2 兜底，仅防止运行期 500，不是造数方案）。登录名前端只读、由后端生成。
  **造数与铺底禁止再按工号拼，也禁止用 `名字1`/`名字2` 区分同音员工**：同音撞车（2435 账号里 19 组，如 何/贺秀英、江/姜惠兰、
  黎/李志远）一律**改其中一人的姓名**（同姓换名，取「拼音 base 全库唯一、性别倾向匹配」的名字），账号随姓名全拼走。
  历史按工号生成过 791 个 `e90001` 式账号，596 号增量 SQL 一次性改为拼音并顺带改掉 21 个姓名（19 同音 + 3 单字名改双字 +
  2 个 `药师-` 前缀脏名），幂等重放 0 行。快照表 `sys_user_name_bak_20261221`（791）、`sys_user_name_rename2_bak_20261221`（19）、
  `sys_employee_name_fix3_bak_20261221`（5）；
  `sys_login_log`/`sys_audit_log` 里的旧登录名是审计留档，不跟着改。
  验收口径：全库 `toUserNameBase(real_name) == user_name`（唯一豁免 `admin`），同音分组数 = 账号数。
  **登录页「测试账号」凭据是前端快照，改名/改账号必须跟着重导**：`source/front/src/views/login/credAccounts.js` 由
  `node workspace/_gen_login_cred_accounts.mjs` 从 dev 库导出（2421 行/一行一岗位），忘了重跑就是「库里叫 jiangwenyan、
  弹框里还写着 jianghuilan1」；姓名出现新汉字还要同步首拼字典 `source/front/src/lib/pinyinData.js`
  （`workspace/_gen_pinyin_dict.java`，缺字则该人按首拼搜不到）。登录框 placeholder 与校验提示统一「请输入姓名全拼」。

### 8.1 权限

- **`@PreAuthorize` 一律标方法**：类级注解**静默覆盖**所有没写自己注解的方法（历史事故：`/system/menu/userMenus` 被类级罩住 →
  非 admin 全 403，现象「切角色被踢回登录页」）。只要求登录的公共接口写 `@PreAuthorize("isAuthenticated()")`（也在方法上）。
  存量类级注解见 §21，**新代码不再新增**。
- **401/403 分流**：401 清 token 回登录；403 只弹提示绝不清 token（一个越权请求把人踢出登录是事故）。
- **审批动作不进业务菜单，一律走「统一待办」，且待办内办完不跳路由**：审批人是终审人，不是业务操作者。他需要的是「在待办里看清这张单」，
  不需要「拥有这个模块」。做法：待办行点「单据」→ 弹框内嵌**只读详情**（`UnifiedTodoView` 的 `FLOW_BIZ_DETAIL` 覆盖 7 条流程：
  `views/refund/RefundDetail`、`views/pharmacy/PurchaseOrderDetail`、`views/checkup/CheckupPackageDetail`、
  `views/price/PriceChangeDetail`、`views/pharmacy/DrugInboundDetail`、`views/medical-record/ArchiveBorrowDetail`、
  `views/equipment/DeviceRentalDetail`），详情底部通过 `#actions` 插槽放 `views/todos/TodoBizActions`（通过/驳回），
  处置弹框仍在同一页弹出。**`FLOW_BIZ_ROUTE` 与 `router.push` 兜底已删（595）**——审批人没有业务菜单，跳页会被守卫弹回工作台；
  详情页里也不许挂「编辑/去办理」的跳页入口（体检套餐详情传 `readonly`）。
  单据详情接口用 `@PreAuthorize("hasAnyAuthority('<清单码>','workflow:biz:read')")`
  放行，`workflow:biz:read` 是给审批节点的**隐藏按钮码**（menu id `5780000000000000001`，`is_visible=0`；授给
  `sys_flow_node.permission_flag` 里出现的全部岗位，579 已补齐 4/5/13/15/18/27/39/48），
  业务页菜单本身从审批角色授权里整片删掉（578、595 号增量 SQL）。这样侧栏不会因「要看单」长出壳目录——菜单即权限。
  新流程接审批前先问两句：审批人是否真需要在该模块里干活？这段审批动作是不是只该有一个入口（待办）？
  页内审批按钮与待办并存 = 同一状态两处可改，撤按钮不撤页面（595 撤了 role 39 的 `asset:deviceRental:approve`）。
- **业务待办（非审批）同样「不给页面、只给隐藏按钮码」，并且消息必须自带患者身份**（581 号，急诊分诊升级为样本）：
  科主任在排班表上是当班医生、会收到急诊升级的待办，但**没有也不会授**「急诊医生工作站」页面（`/emergency-doctor`）。
  ① 消息 `payload` 必须带 `patientId`（String，19 位雪花不许走 JSON 数字）/`patientName`/`emergencyNo`，
  前端 `messageCatalog.js` 的 `PAYLOAD_KEYS` 才会渲染 chips、`GOTO_TARGETS.queryFromPayload` 才能让深链按**患者**落地——
  `payload=null` 的待办点「处理」只能落到一张与本人无关的默认队列，就是「点了处理，人找不到」。
  ② 岗位需要「就地办完」时授**隐藏按钮码**而非页面：581 给 role 27 授 `opd:emergencyDoctor:edit`（menu 29607，
  `is_visible=0`），弹框内「接诊该患者」直接调 `/emergency/updateStatus`，`MessageProcessDialog` 再用菜单树
  （`loadMenuTree`，与 `guard.js` 同一口径）判断「前往 X」按钮要不要出现，进不去的角色只留就地动作 + 一句说明。
  ③ **状态推进必须收口待办**：`EmergencyServiceImpl#closeEmergencyTodos` 在 `updateStatus`/`admit` 后按新状态关
  `emg-wait`/`emg-reeval-up`（已接手 → PROCESSED）、`emg-reeval`、`emg-obs`（非留观即关），否则患者早转住院、
  消息还在催「请立即评估处置优先级」。存量假待办用增量 SQL 按 `biz_emergency.emergency_status` 对齐一次性收口（581 共 692 行）。
  ④ 历史消息 `payload=null` 时前端按**固定标题/正文格式**兜底解析（`急诊分诊升级：{患者}（{前} → {后}）` + 正文里的
  `急诊 {号}`/`MEWS n 分`），解析不到的行整行不显示，别渲染一排「—」。改这些文案前先想想谁在解析它。
- **审批层级按「金额/风险」分档，别把日常小单压到院领导**（579 号，580 号再收口）：院领导只签**大额资金与全院口径**，业务科室与财务科
  在自己的环节终审即完。现行矩阵——退款**只到财务科**（收费处复核 → 财务科审批 → 结束，无金额分档、不到院领导；退费是账务动作
  不是战略决策，单笔多大都不上）、采购 `totalAmount > 50000`（**药事复核（药师 `role:10016@@role:10024`）→ 院领导**，582 号改的；
  原先挂「科室审批（科主任 `role:10037`）」是错配——`canHandle` 只认 `user:`/`role:`，没有科室维度，任何科主任都能审任何科室品类，
  催办还按角色池全量发，实测把药库的 6 张采购单催到了急诊科主任身上。钱在 5 万以内的采购到药事复核为止）、调价 `approvalLevel > 1`（超 5% 幅度，
  财务科初审 → 院领导）、体检套餐 `isNew == 1 或 discountAmount > 2000`（财务科审核 → 院领导）；病案借阅、设备租借、
  药品入库、病历内涵复核**一律不到院领导**。谁终审按岗位真实归口定：钱的事到财务科为止是默认答案，院领导只在
  「这笔钱要院级背书」时才进流程。`sys_flow_skip.condition_expr` 只能写
  `变量 运算符 字面量`（不支持 `&&`/`||`，多条件拆成多行 COND 按 `sort_no` 取首个命中），改阈值**只改条件串，别加节点**。
- **审批节点必须有时限与催办，否则「时限」那列永远是「无时限」**（580 号）：`sys_flow_node.timeout_hours` 定节点处理时限
  （审批节点默认 24 小时），`createTasks` 按它写 `biz_flow_task.due_time`，统一待办「时限」列据此显示「剩 X / 超时 X」并标红。
  催办两条路都走站内信 `BizTypeEnum.FLOW_TASK`（**通知型**：`handle_status=NULL`，真正待办在统一待办里，别发第二份待办型消息）：
  ① `POST /workflow/runtime/urge` 手动催办，仅**流程发起人或当前待办人**可点，同一人同一待办 4 小时判重；
  ② `FlowTaskOverdueRemindTrigger` 每 5 分钟扫一次超时待办，**按「收件人 + 流程 + 节点」归组成一条**（12 张入库单给同一药师
  只发 1 条），每张单 24 小时最多提醒一次，只有真发出去才盖 `remind_time`。清 `/todos` 那 21 条积压前先想清楚：
  这是「每人一条」的正常提醒，不是把 21 张单乘 18 个候选人的刷屏。
  判重键取**组内首张单的 id**，所以组必须先按「due_time 升序、同刻按 id」排死——排序不稳会让同一组每轮换一个首张单，
  判重键跟着漂移，13:10 发过、13:25 又发一遍（实测踩过，两条只差 biz_id）。payload 里 `count`/`overdueHours` 的值**自带单位**
  （`"6 张单"`/`"20 小时"`），因为收件箱摘要只渲染值不渲染键，光给数字读不出是什么。
- **提醒也要闭环：业务事实一终结，提醒就消项**（583/584 号）：`closeTodoByBiz` 现在干两件事——待办型
  `PENDING → 终态`、通知型（`handle_status=NULL`）置已读，两条都顺手把 `read_status` 落 1。不这么做的下场实测：
  38 份病历早已归档，「超期未归档」还天天催，积 152 条；急诊升级早接诊了，提醒仍标未读，502 条消息挂 691 个未读。
  **任何「业务已完成」的分支都要调一次 `closeTodoByBiz`**，只改业务状态不关提醒 = 让操作员对着办完的事反复确认。
- **按权限码圈接收人，必须排除「有查看权但不该接这类待办」的角色**（583 号）：`qc:recordQc:list`（病历质控）同时授给了
  科主任——他确实要看本科室质控台，但 L3 院级催办的语义是「交质控/医务纳入考核」，不排除就会把**全院**长期未提交病历
  天天压到每个科主任身上（实测三个急诊科主任各 36 条）。查看权 ≠ 接办权；`sys_employee_post` 的 NOT EXISTS 排除可叠加
  （两次调用取交集，别为多角色去改 spi 签名）。
- **审批完必须能回看，不许「处理完就从系统里消失」**：统一待办有「已办」页签（`scope=DONE`），数据源是
  `GET /workflow/runtime/listMyHandled`——取 `biz_flow_his_task` 里 `approver_id=当前人` 且 `action∈(PASS,REJECT)` 的轨迹
  （**不要**改读 `biz_flow_task`：那里的行还挂着别人的候选、撤回会翻 CANCELED，且终态只留一行）。流程名按页内实例
  `selectBatchIds` 一次捞齐、实例已清理时退回 `sys_flow_definition.flow_name`（定义名优先，实例上的 `flow_name` 是建单快照，
  历史补数数据可能只存了编码），再退回 `flowCode`；已办行只给「单据」不给通过/驳回，时间列取 `handleTime`、表头写「处理时间」。
  为审批裁菜单时，这一条是配套项：菜单撤了、待办清了，没有已办就等于把审批痕迹一起删了。
- **审批人必须看得见自己在哪一步、签完交给谁**（586 号，无 SQL，纯接口）：`GET /workflow/runtime/getRoute?instanceId=`
  沿 `START` 正向推导整条链——网关按实例 `variableJson` 走 `pickByCondition` 算**实际**分支，AUTO/GATEWAY 透明通过；
  每节点给 `state`（FINISHED/CURRENT/WAITING/UNREACHED）、签字人、意见、候选处理人。顶层 `nextNodeName/nextHandlers`
  取**当前节点之后**第一个审批节点（不能取当前节点，否则每个审批人看到的都是"下一步还是我"），后面没有审批节点时
  `endingAfterSubmit=true`，前端写「签完即结束」——不写这句，审批人会以为还得等谁。前端
  `components/his/FlowRouteBar.vue` 挂在「通过/驳回」处置框顶部，已办行给「流转」按钮走 `FlowRouteDialog` 只读回看。
  节点名取签字当时快照（`biz_flow_his_task.node_name`），配置后来改名也不会把历史洗成新名；实例被清理（历史补数单据）
  返回 `null`，前端落「未取到流转记录」，不报 500。
- **改节点名/审批人必须回填运行中快照**（585 号）：`biz_flow_instance.node_name` 与 `biz_flow_task.node_name` 是流转
  那一刻的副本，只改 `sys_flow_node` 会出现「药师打开自己的单子，上面写着科室审批（科主任）」。改名后跑 585 那种
  `UPDATE ... JOIN sys_flow_node ... WHERE flow_status='RUNNING'` 的语句对齐；已终结实例是历史留档，保持原样不动。
- **流程行的操作按页签分工，催办只属于「我发起」**（587 号，接口 `listMyStarted`）：待办 = 单据/通过/驳回；已办 = 单据/流转；
  我发起 = 单据/催办/流转。**待办行不给催办**——那是我自己要签的字，催自己是荒谬；发起人要催的是「我的单压在谁手上」，
  数据源是 `biz_flow_instance.started_by_user_id=当前人`，每行带上当前 PENDING 任务的 `taskId`（`urge` 按 taskId 找人），
  没有 PENDING 任务（已通过/驳回）就不给催办。单据详情里的「通过/驳回」动作条也只在待办页签挂（`bizTask = isTodo ? task : null`），
  已办与我发起一律只读。处置框标题写「审批意见」不写「审批通过」——标题是这步在干什么，不是结果；签完的提示要带去向
  （「已通过，流转至院领导审批」/「已通过，流程结束」），一句「已通过」等于没说。
- **「已办」不做独立页签，只是待办表的另一种办理状态**（588 号）：页签固定「待办 / 待阅 / 我发起 / 全部消息」，待办页签内
  `todoState=PENDING|DONE`（`isDone = scope==='TODO' && todoState==='DONE'`）。签过的单还在同一张表里，只是筛选换一下，
  不必在两个入口之间找；点「待办」页签时若停在已处理，自动退回待办理（页签点的是身份，不是上次的筛选）。
- **「处理人」一列要给全名单，不能只给「前 5 个 + 等 N 人」**（588 号）：审批节点的候选是岗位池（实测 18 个药师都能办），
  一句话被列宽一截只剩两个人名，审批人看不出「到底谁该办」、发起人也说不出「在催谁」。`FlowTaskVO.handlerNames`
  给全量姓名数组，列表显示「首个 等 N 人」，悬浮出整份名单，催办 title 写「催办给 首个 等 N 人」；同一 `assignee_expr`
  在页内只解析一次（缓存 map），别每行查一遍员工。
- **审批节点写谁就是「谁能签这张单」，不是「发给谁」，而或签只建 1 条待办**（589 号）：`node_ratio=0` 时 `createTasks`
  只 insert 一条 `biz_flow_task`，`assignee_expr` 记整个表达式，池内 N 人都在待办里看到同一条，谁先签谁生效
  （`passTask` 一条 UPDATE，后来者报「待办已被处理」）；**不会给 N 人各发一条消息**（待办是查出来的，不是推的），
  只有催办会按 `receiversOf` 推给池内全员。所以审批人表达式必须落**责任岗**：采购曾配 `role:10016@@role:10024`
  = 16 个发药调剂岗 + 2 个临床药师共 18 人抢签，调剂岗职责里根本没有采购审核，589 收到 `role:10024`。
  判断口径：审批是责任不是值班，池子只留给值守型复核（收费处复核、发药双签）；「执行岗/调剂岗」不能进审批池。
- **改审批人必须回填 PENDING 任务的 `assignee_expr`**（589，与 585 同一坑）：任务行是建单快照，只改 `sys_flow_node`
  的话，存量待办仍按旧表达式圈人（实测改完节点，9 张单还是 18 人可见）。两条 UPDATE 一起跑，跑完按
  「换个池内账号登录看 `listMyTasks`」验收，别只看定义表。
- **流程设计器的节点类型一律读 `props.data`，且样式类按类型名拼**（590 号，纯前端）：`WorkflowNode.vue` 曾用
  `useNode()` 的 `node.value.data.nodeType`，节点首次挂载时那份 data 还没同步，`?? 1` 兜底把**全部节点**画成审批节点——
  开始/结束带「或签」、条件网关「金额分档」看着就是个多出来的审批步骤（用户直接质问「金额分档为什么是审批节点」）。
  Vue Flow 传进来的 `props.data` 是准的（`data.label` 标题一直对），类型判定走 props。同时模板拼的 class 是
  `wf-node-${nodeType}`（`wf-node-0/1/2/4`），CSS 写的是 `.wf-node-start/-approval/-auto/-gateway/-end`，全对不上，
  圆的开始、琥珀菱形网关一个都没生效——类型 class 必须按名字映射。
  视觉口径：审批节点＝蓝色实线框 + 「或签/会签」标签；**条件网关＝菱形**（110×110 方块 rotate 45°，四个顶点正好对齐
  左右 Handle）。**画布上不写条件表达式**：所有流转线同为灰线，条件线只标一个词——`是` / `否则` / `驳回`，普通流转不标字；
  条件表达式、目标节点在**点开菱形后的右侧面板**里逐条列出（`条件 → 目标`，点一条改一条）。
  理由：节点挨得近时 `totalAmount > 50000` 这类串会被节点压掉一半，同源同目标的多条条件线（体检套餐 `isNew == 1` 与
  `discountAmount > 2000` 都去院领导，引擎条件串不支持 `||` 只能拆行）更是直接叠成一坨；画布要读的是流程形状，
  细节留给面板。
  两条配套规则：① **判断框必须两个出口**——「是」类条件走右侧顶点（默认 source handle），`DEFAULT`（否则）走
  **下顶点**（`id="gw-bottom"` 的 source handle，`assignGatewayHandles` 在载入时按条件类型分配）；没有 DEFAULT 时
  第一条走右、其余走下。全从右侧同一个顶点出，画出来就是一根线劈两半，看不出哪条对应哪个判断结果。
  ② **边 id 必须带序号**（`e-${源}-${目标}-${类型}-${index}`），只拼 源-目标-类型 时同源同目标的多条
  COND 会撞成一条、丢线；③ **载入时若网关的多个流出目标排在同一行，自动把第二支起的目标及其下游子树下移 150**
  （`spreadGatewayBranches`，按目标去重、只改内存坐标、保存才落库），否则两条分支在画面上重合，看着像「只有一个分支」。
  ④ **判断「多分支」看的是去向数，不是线数，且真多分支一个标签都不标**：`distinctTargetsOf(source) > 2` 才算路由网关
  （意图识别三支）；体检套餐两条 COND 线都去院领导，按线数判断会把它当路由网关、标签被换成 `== 1`。路由网关每条线走到
  不同节点，节点名（报告解读回答/挂号指引回答/通用回答）已经说明去哪，再挂 `ANSWER_REGISTRATION` 会横过来压在菱形上。
  **这不是「美化」**：分不清审批节点和条件节点，运维就会把网关当成一个要配审批人的步骤，也看不出「多少钱以上找院领导」。
- **「一键美化」= 分层 + 重心排序 + 列内居中，且默认载入就是美化后的版式**（590 号，纯前端 + 一次批量落库）：
  `autoLayout` 早先是「按深度分列、每列从 y=60 往下堆、同列顺序沿用脏坐标」，画出来是一排横线加节点重叠，用户判「根本美化不了」。
  现算法：① 尺寸按类型定（菱形 110×110 / 起止 78×78 / 其它 180×96，优先实测 dimensions）；② 深度用 **BFS 最短距离**，
  不能用最长路径——最长路径会把「否则→结束」推到下一列，兜底线又横穿审批节点；③ 同列按上游平均行号（重心法）排序、
  `DEFAULT` 边加 0.9 偏置压到下方；④ 列宽列高 + `GAP_X=96/GAP_Y=44/TOP=80`，列内围绕同一中轴线垂直居中，
  最后 `fitView({padding:0.12})`。
  **版式要落库，不能只活在前端**：默认载入读的是 `sys_flow_node.coordinate`，不重排数据就等于「每次进来还得手点一下」。
  批量落库脚本 `workspace/_relayout_all_flows.cjs` 复刻同一算法直连 MySQL，只 update `coordinate`（不动 status/version）；
  已跑 41 个节点 / 10 个流程。新增或改流程后要重跑一次，判据：打开设计器**不点美化**就是分层菱形版式。
- **审批节点名只写「谁审」，条件不进名字**（590 号 SQL）：`院领导审批（新套餐/大额让利）`、`院领导审批（超过 5% 幅度）`
  把触发条件抄进了节点名，阈值一改名字就过期（580 号调过一次），画布上还让人以为是另一类审批人。条件只存在于网关的
  COND 线上；两个流程的 `APPROVE_VP` 已统一为「院领导审批」，按 585 口径同时回填了 RUNNING 实例与 PENDING 任务的
  `node_name` 快照。
- **按钮级权限用 `v-perm`**（数据源 `src/lib/perm.js` ← `/auth/info` 的 permissions = `sys_menu.menu_type=3` 按钮码）：
  `v-perm="'opd:appointments:add'"` 或数组任一命中；tab/区块级显隐用 `v-if="hasPerm(...)"`（指令移除节点对 el-tabs 不友好）。
    - **码必须逐字取自 `sys_menu`**：库里没有的码 = 任何角色拿不到 = 按钮永久消失。接线前跑对齐核对（前端引用的码 100% 在
      `menu_type=3` 里）。
    - **新增/修改后端是同一 `xxxUpsert`、同一 `:add` 权限**：前端「编辑」按钮挂 `:add` 是正确的，不要凭空造 `:edit` 码。
    - 降级口径全仓统一 **fail-closed（不显示）**：权限集合没到/拉取失败，一律按无权限处理 —— 按钮/入口/卡片默认不渲染，挂载即移出，确认持有该码才插回；删掉的节点留注释占位并订阅集合变化（切角色组件实例不重建时真删的按钮回不来）。`lib/perm.js`（按钮）与 `lib/permission.js`（页面入口，导出 `hasPermission`/`hasAnyPermission`/`permissionsResolved`）同一口径；路由守卫 `router/guard.js` 同样不静默放行：菜单拉不到或为空只放行首页与 `meta.standalone/legacy` 页，其余挡回首页并提示。严禁写成「先默认显示、再按后端校验隐藏」。
    - 未判定 ≠ 判定为无权：需要区分时用 `permissionsResolved`，未判定时什么都不渲染，别先闪一句「未开通权限」。
- **按钮码铺底**：`docs/02-铺底基础数据/01-系统基础（组织·用户·岗位·权限·参数·字典）/sys_menu.sql` + `sys_role_menu.sql`
  ：凡被授某页面的角色自动获该页全部按钮码，接线当下行为中性。开关在「角色管理→菜单权限」，前端隐藏 + 后端 403 同时生效。
- **铺底 SQL 的 `sys_menu` id 段必须与同期文件错开，守卫三道键判重，跑完必须回查**：dev 库多会话共用，
  `INSERT ... WHERE NOT EXISTS` 撞别人占的 id 是**静默跳过 0 行**，后果「按钮码任何角色拿不到 = 写操作永久 403」。守卫写
  `NOT EXISTS (id OR menu_key OR permission)`、id 基数用本文件专属段，跑完
  `SELECT id, permission FROM sys_menu WHERE id IN (...)` 回查，再清 `his:perm:role:*` 缓存（TTL 10 分钟）。
- **通用参照数据不配权限码**（科室/角色/字典/药品/ICD 等 `selectList`）：跨岗位复用，挂了 hasAuthority 就「下拉空掉、页面像崩了」。口径统一
  `@PreAuthorize("isAuthenticated()")`。权限码只留给本页面独有业务数据（如 `/pharmacy/wardDispense/candidates`）。
- **字典类数据随 `/auth/info` 一次带回**：判据——某接口唯一用途是「把我自己的编码翻译成名字」，就该并进 `/auth/info`（返回
  `roleNames`），不留在页面挂载时请求。

### 8.2 敏感字段脱敏（手机号/身份证/邮箱/医保卡号）

- **脱敏只能在后端做，前端不许有任何遮码实现**：前端 mask = 没遮（明文仍在响应体）。展示接口出参就打码，页面只渲染
  `xxxMasked`。`src/lib/patientField.js` 的 mask 函数已删除，别抄回来（哪怕 `|| maskIdCard(p.idCard)` 兜底也算，且会渲染期报
  not defined）。
- **口径统一 `his-core-common/util/SensitiveMaskUtil`**（maskPhone/maskIdCard/maskEmail/maskMiddle）：保留前 N 后
  M、星数=被遮位数、总长不变。禁止各页/各 Controller 再抄（抄了就漂移成两副面孔）。
- **按「调用用途」不按 URL 决定遮不遮**：**编辑回显**（表单数据源，如 `/patient/getById`）必须明文——表单是回填后整对象
  upsert，回显星号会把真号洗成星号（不可逆损坏）。纯展示详情（`getDetailById`）照样脱敏。「本人看自己」另开只读接口（userId 取自
  token、不收参数）。
- **脱敏要成对**：明文置 null + 另给 `xxxMasked`；改了哪个字段的出参就回头确认所有读它的页面换成 xxxMasked、编辑入口是否走
  getById 补全量。漏一处的现象是**整列空白**（比显示明文更难发现）。

## 9. 收费四层铁律（`docs/01-初始化DDL/19-收费四层（记账·结算·支付·票据）.sql`，碰钱全按这条链）

| 层       | 表                                                                                  | 只回答               | 唯一写入方                                         |
|---------|------------------------------------------------------------------------------------|-------------------|-----------------------------------------------|
| L1 记账   | `biz_fee_record`                                                                   | 谁该付多少、来自哪张临床单据    | `FeeRecordService`（his-ms-charge）            |
| L2 结算   | `biz_settlement_bill` + `_item`                                                    | 合计、优惠/医保 split/应缴 | `SettlementBillService`                       |
| L3 支付   | `biz_payment_txn`                                      | 真金白银进出            | `PaymentService`       |
| L4 票据对账 | `biz_invoice`、`biz_cashier_settlement`、`biz_day_settlement`、`biz_pay_channel_bill` | 账实相符              | `InvoiceService` / `FinanceSettlementService` |

- **L1 记账行不可修改，错账只能红冲**：金额列写入后禁 UPDATE；冲正 = 负数行（`orig_fee_id` 指原行，原行不动）。只有整行冲完才把原行和名下负行一起置
  4-已红冲（不置会让负行单独留在待结算、净额算成负数），原行 `orig_fee_id` 指向最后一笔负行。禁「红冲原行 +
  新记剩余行」拆行（剩余行不是临床发生的费用，且会破坏幂等判重）。
- **L2 优惠与医保 split 分列**：`discount_amount` 只放院内优惠；统筹 `pool_amount`、个账 `account_amount`、自付
  `self_amount` 各一列。统筹塞优惠列 → 读取侧只能猜、现金清点多出差额。
- **统筹不是支付方式**：`PaymentMethodEnum` 没有「统筹」（后付给医保局，走账单 pool_amount + 报盘）；`4-医保个账` 才是真实收款流水。
- **L3 一笔钱一行、收退同表带符号**：`direction` 1-收 2-退，`amount` 收正退负，日结 SUM 即净额。付清由
  `SUM(成功收款) >= payable_amount` 现算，禁「点按钮翻状态」。流水永不删、金额永不 UPDATE，冲正翻 `txn_status=2` 另起反向流水。
- **L4 对账事实只能来自 L3**：班结/日结/渠道勾对聚合源是 `biz_payment_txn`；渠道对账勾 `local_txn_no ↔ channel_txn_no`
  （旧口径勾 charge_no 方向就是错的）。
- **临床状态不得依赖支付状态**：签到/发药/执行读账单 `bill_status`（或「有未结账单」），绝不读收费单状态列——否则免收、0
  元单、后付费全要在支付层造假。
- **`encounter_type` 不是 `visit_type`**：收费域 encounter（1-门诊 2-住院）；`visit_type` 已是初诊/复诊；`biz_visit` 是另一张表。
- **字典权威在 Java 枚举**（无启动期自检）：`FeeStatusEnum`/`BillStatusEnum`/`PayDirectionEnum`/`PayTxnStatusEnum`/
  `TxnSourceEnum`/`FeeSourceTypeEnum`/`BillTypeEnum`/`EncounterTypeEnum` 在
  `his-core-common/enums`，改码值同步 19 号领域文件的字典段。
- 旧表 `biz_charge_info`/`biz_charge_detail`/`biz_refund_info`/`biz_refund_detail`/`biz_prepay`/`biz_fund_account`（及 `_txn`）已退役；*
  *新代码禁写旧表**、禁顺手加列。`biz_refund_apply` 保留（红冲前置审批单，非资金事实）。
- **退费对账闸（药品↔收费）**：`PaymentServiceImpl.refund`/`closeBill`/`RefundApplyServiceImpl`/`SourceAdvanceServiceImpl` 发起前
  必须过 `assertDrugReturnedForRefund` → `assertNoDrugPendingReturn`（经 `DispensingFacadeService`，只认 `dispensing_status=2`
  即拒退）。**退费只退钱、绝不替药师办退药**：`revertPrescriptionDetail`（`EmrFacadeService`）只把 1-待发药取消为 4-已取消，
  已发药/已退药行不动。不为「跑通」放宽闸。

## 10. 药品库存两层库位与三级逆向链（`docs/01-初始化DDL/17-药房药库（…）.sql`）

| 级 | 场景         | 单据                                   | 流水类型（`DrugStockChangeTypeEnum`） |
|---|------------|--------------------------------------|---------------------------------|
| ① | 患者退药       | `biz_drug_dispensing` 置 3-已退药        | 3 退药回库（正，落药房）                   |
| ② | 药房退药库/药库下拨 | `biz_drug_transfer` + `_item`        | 7 调拨出（负）+ 8 调拨入（正）              |
| ③ | 供应商退货      | `biz_drug_supplier_return` + `_item` | 9 退货出库（负）                       |

- **`biz_drug_stock.stock_room` 是库位唯一事实**（`StockRoomEnum` 1-药库 2-药房）：发药/锁库/退药回库/FEFO 只在药房侧；
  `biz_drug_stock_log` 不存 stock_room，看库位 JOIN 批次表（冗余到流水会漂移）。
- **药进药房只有调拨单一条路**；供应商退货只能退药库批次（药库批次挂 supplier_id、药房批次不挂）。
- **调拨一张单出两行流水合计 0**：按单据捞（`selectBySource`）不按批次捞。状态机 1待发出→2待接收→3已完成/4已作废；退货
  1待退货→2已退货/3已作废。
- **成本随货走、同批号按到货额加权**（`PharmacyService.addStockToRoom`：`cost = totalAmount / quantity`）。
- **库存写入收口在 `PharmacyService`**；跨模块只读走 `his-core-spi` 的 `StockFacadeService`。
- **`stock_room` 与单据表族删除走物理删**（唯一键不含 del_flag，见各 Mapper `purgeXxx`）；明细删除同样禁软删。
- **退费对账闸**见 §9 末条（`DispensingFacadeService.assertNoDrugPendingReturn`）。

## 11. 岗位（角色×科室）= 身份唯一口径（`01-系统基础（…）.sql`）

- **身份 = 一行岗位**（`sys_employee_post`：employee_id + role_id + dept_id，唯一键 `uk_emp_role_dept`）。顶栏只有「切换岗位」一个入口；
  `/auth/switchRole`、`/auth/switchDept` 已删，不要复活。
- **`sys_employee_role` 镜像表已删**：鉴权直读 `sys_employee_post`，不复活镜像。`sys_employee.dept_id/dept_name`
  是主岗位快照，唯一写入方 `EmployeePostService.replacePosts`（his-ms-platform）。
- **岗位状态是派生值**：`postStatus`（1-在职 2-已失效）由 expireDate 现算。不落列、不建定时任务——「已失效」唯一事实来源是
  `expire_date`。
- **硬不变量：每人恰一条 `is_primary=1`**（主岗位是**人**的定位 = 人事主科室）。写入归一在 `replacePosts`
  （多勾只认第一条，没勾把第一条提上去）。非主岗位登录落点由 `resolvePrimaryPost` 现算：该角色下与主岗位同科室优先，没有退该角色第一条。
- **`dept_id NOT NULL`**：「全院岗位」用 NULL 表达已否决——与 `sys_role.data_scope=1` 重复、JWT 表达不出、受限角色挂空科室会让
  `DeptScopeGuard.allowedDeptIds()` 兜底返回 null = 不收口 = 看全院（越权）。
- **`posts` 的 null 与 `[]` 是两件事**：null = 保留原样；[] = 显式清空。医生名册只传 `{id, status}` 时把 null 当空列表 =
  物理删光所有岗位（本表无 del_flag）。
- **切换一律 fail-closed**：`/auth/switchPost` 必须 roleCode + deptId 且岗位行存在，否则拒发 token 并写审计。数据范围随岗位收口（
  `deptIdsOfEmployee` 按**当前角色**取），前端不传科室参数、不给「全部科室」开关。
- **配置入口只有两处**（系统管理→用户管理/员工档案），共用 `components/his/EmployeePostTable.vue` + `lib/employeePost.js`；别处要配岗位接同一套。

### 11.1 护理排班三级链（病区编制 → 片区审核 → 护理部备案）

- **审核权唯一落点 = 片区/大科节点**：`sys_department.nursing_auditor_id` 只配在「有下级」的节点上，配到末级科室不生效——后端 `resolveNursingAuditorId`
  沿 `parent_id` 上溯（含本级、上限 32 层、`visited` 防环）取第一个非空值。前端 `views/departments/DepartmentsEdit.vue` 同口径：末级科室不给下拉。角色 30/`10040`
  科护士长 `data_scope=4`（本部门及以下，`DeptScopeServiceImpl.expandWithDescendants` BFS 展开片区子树）。
- **三角色分离 + 自审闸**：护士长(10) 编制提交、科护士长(30) 审核发布、护理部(29) 备案/退回，权限码互不重叠；`assertNotSelfAudit`
  拒「提交人自己审核发布」（编制人定位不到的历史行放行、admin 10012 豁免）。
- **备案是与行发布态正交的周维度**：`biz_nurse_schedule_filing.filing_status` 0-待备案 1-已备案 2-已退回，挂 `(unit_type, ward_id, week_start)`
  （表在 `07-预约挂号·排班·分诊·叫号.sql`）。**在岗口径永远只有 `publish_status IN (2,4)`，禁止掺备案态**——否则护理部不备案就等于全病区没人上班。审核发布即生效，备案只是留痕闸。
- **退回才动行**：备案退回把该周生效行整批打回 0-草稿（当场不计在岗），护士长重排后重新整周提交；已退回周不许直接再备案。
- **本表唯一键不含 `del_flag`**：业务只 upsert，清理走物理删（`purgeXxx`）。留痕码 12-备案 13-备案退回（字典 `his_nurse_schedule_change_type` 与枚举 label 逐字一致）。

## 12. 操作人取值

- **`UserUtils` 只有一个方法 `getCurrentUser()`**（`com.his.common.utils`）。不新增 `getCurrentEmployeeId()`/`getCurrentEmployeeName()`/
  `requireOperatorName()` 封装——同语义两个出口必漂移。要操作人直接链式取：
  ```java
  entity.setCreateBy(UserUtils.getCurrentUser().getRealName());   // 姓名
  row.setOperatorId(UserUtils.getCurrentUser().getEmployeeId());  // 员工ID
  ```
- **姓名口径只有 `CurrentUser.realName`**（登录时无条件填充，缺员工档当场拒登录）。禁回落 `employeeName`/`username`——
  `username` 是账号拼音，混进操作人列会让按人名检索直接漏。
- **禁塞默认值**：`"system"`/`"未知操作人"`/`"系统"`/`String.valueOf(empId)`/`try-catch-return-null` 全禁。取不到就是**报错**
  （NPE 兜 500，或自己抛 BusinessException），不继续执行。塞假值 = 「谁干的」被藏进库，零报错。
- **无登录态入口豁免**：唯一合法做法是 `SystemOperatorContext.bindSystemTask()`（`com.his.common.support`）包住整段，并按能力起名。
  现存 13 个常量（新加须在此登记）：

  | 常量 | 所在类 | 触发 |
|---|---|---|
  | `system:dayEndSettle` | `DayEndSettleServiceImpl` | `DayEndSettleTrigger`（cron 00:10 + 懒触发） |
  | `system:examNoShow` | `ExamAppointmentServiceImpl` | `ExamNoShowTrigger` 每 10 分钟 |
  | `system:autoFollowup` | `FollowupTaskServiceImpl` | `DischargeFollowupTrigger` 每 10 分钟 |
  | `system:qcAutoRescan` | `QualityControlServiceImpl` | `QcAutoRescanTrigger` 每 10 分钟 |
  | `system:robotDispatch` | `RobotDispatchQueueTask` | `@Scheduled` 每 10 秒补派待调度机器人任务单 |
  | `system:robotTimeout` / `system:robotReconcile` | `RobotOrderTimeoutTask` / `RobotDispatchServiceImpl` | 机器人超时与孤儿任务对账 |
  | `system:autoResolve` / `system:timeoutArchive` | `IotAlarmAutoResolveTask` | 物联网告警自动销警/超时归档 |
  | `system:infoFlow` | `IotEventServiceImpl` | 物联网事件流转处理人 |
  | `system:iotSterilize` | `CssdBatchLockServiceImpl` | 灭菌批量锁定 |
  | `system:deviceSim` | `MedicalTechServiceImpl` | simlab 回调（无登录态，`SystemOperatorContext.bindSystemTask()`） |
  | `system:auditArchive` | `AuditTableMaintainTask` | 审计分区归档 |

  这些都是「显式传参」或「trigger 内 bindSystemTask」，**不是**方法内判空回落。人工派车仍取当前登录人，与自动派车共用
  `doAssign`。⚠ 改 trigger 链路前用调用图查清会不会取当前人，别凭方法名猜。
- **旁路审计特例**（不抛异常，也不塞假名字）：`FieldChangeRecorderImpl`/`PriceServiceImpl`/
  `SysLogServiceImpl`/`AiAuditServiceImpl` 取不到登录态留空/null（能看出「这条没操作人」）。⚠ 取操作人的行在 try 块内会被吞成
  warn——挪到 try 外或明确接受丢失。
- **`OperLogInterceptor` 是唯一例外**：`sys_oper_log` 的 `create_by`/`create_by_id`/`update_by`/`update_by_id` 全是 `NOT NULL`，
  而 `MyBatisPlusConfig` 的填充处理器取不到当前用户直接 return，匿名入口（`/emr/signCert/caCallback` 等 CA / 渠道回调）的日志必被
  `Column 'create_by_id' cannot be null` 拒写——业务早已成功却查不到痕迹。故匿名请求的 `oper_id`/`oper_name` 与审计四列一律归属
  种子超管（`SYSTEM_OPERATOR_ID=1`，姓名「管理员」）；业务写账的操作人仍走各自链路的 `SystemOperatorContext`，不在此处冒充。
- 判据：
  `grep -rnE '"system"|"未知操作人"|"系统操作"|getCurrentEmployeeName\(\)|getCurrentEmployeeId\(\)' --include=*.java source/back_end`
  只允许命中上表常量、`ChannelEnum.SYSTEM`、`AiMessageDTO.ROLE_SYSTEM`、`OperLogInterceptor.SYSTEM_OPERATOR_NAME`（匿名入口的日志归属，
  不代表具体操作人）、`OperLogInterceptor.resolveTitle` 的 `return "系统"`（操作模块标题，非操作人）。

## 13. 工具三件套与通用收口（TextUtil / NumUtil / TimeUtil）

- **三个收口点**（`his-core-common/util`，禁第四个同名工具、禁 service/support 私有副本——同名不同实现是本体危害：`nz` 有的返 int
  有的返 long、`cut` 有的返 null 有的返 ""）：

  | 类 | 只管 | 方法 |
|---|---|---|
  | `TextUtil` | 空白清洗与截断、判空布尔 | `hasText`（反向 `!hasText`，**不提供 isBlank 第二语义**）/ trim / trimToNull / trimToEmpty / nullToEmpty / blankToDefault / cut(v,max) / cut(v,max,blank) / cutToNull / ellipsis / requireTrimmed |
  | `NumUtil` | null 兜底、金额舍入、数量文本 | `orZero(Integer/Long/BigDecimal)` / `orDefault`（**只有 (Integer,Integer) 一个重载**，分页原始 int 就地拆箱）/ `scale(v,位数)` / `plain(v)`（null→null 是刻意的：签名要区分「没有值」和「0」；展示用 `plain(orZero(v))`） |
  | `TimeUtil` | 归一到秒与日边界、时长 | `toSeconds` / `nowSeconds` / `dayStart` / `dayEnd` / `minutesBetween` / `elapsedMinutes` / `elapsedHours` |

- 禁私有副本名单（出现即违规）：
  `trimToNull|tr|trim|safe|defaultStr|nullToDash|nvl|nz|nzAmount|nzInt|cut|clip|truncate|plain|scale|requireText|now|atStart|atEnd|dayStart|dayEnd|minutesBetween|hoursBetween|isText|isBlank|notBlank|firstNonBlank`。
- **判空布尔只有 `hasText`**，行内 `x != null && !x.isBlank()` 禁（一律 `!TextUtil.hasText(x)`）。外部库谓词（Spring
  `StringUtils.hasText`/hutool `StrUtil.isBlank`）算散落第二套口径，一律走 TextUtil——同一实现 ≠ 同一口径，两套拼写并存时改判空规则没有可
  grep 的落点。唯一豁免 `ClinicalTextMatcher.isBlank`（除空白还剥「—」「/」占位符，临床语义）；`x == null || x.isEmpty()`（不收全空白）与
  hasText 语义不同，逐处确认才动。
- **禁 StringTrimmerEditor / DTO Jackson trim 注解**：① 只作用于表单绑定，`@RequestBody` JSON 不查 PropertyEditor；②
  `emptyAsNull=true` 把「传空串清空」变成 null，MP `updateById` 跳过 null 列 = 静默改掉更新语义；③ HV `@Normalized`
  只在校验器里归一，字段值不变。⚠ 现存 `his-web/config/GlobalBindingConfig` 仍注册 `StringTrimmerEditor(true)`，属未收口项（§21）。
- **不自造时间截断**：全库 datetime 列精度全为 0，MySQL 自动四舍五入，Java 再截是重复劳动且掩盖「实体没配
  fill」的真问题。正确顺序：① 查实体 `@TableField(fill = INSERT/INSERT_UPDATE)`（填充统一入口 `his-web/config/MyBatisPlusConfig`）→ 加注解后
  service 不用 setUpdateTime。② 唯一允许截秒的场景：落库回读比较/签名/哈希/防重放/幂等键——收口 `TimeUtil`。③ 单纯记时间直接 `LocalDateTime.now()`。
- **时间格式化只认 `DateFormats` 常量**（`his-core-common/util/DateFormats.java`），禁任何地方 `DateTimeFormatter.ofPattern(` / 私有
  formatter 常量。常量按四组：`DATE`/`DATETIME`/`DATETIME_MINUTE`/`TIME_MINUTE`（可读）、`COMPACT_DATE`/
  `COMPACT_DATETIME`/`COMPACT_DATETIME_MS`（单号/键/目录名专用，**禁用于展示**）、`ISO_DATETIME`（仅医保/TSA 报文带 T）、
  `STRICT_COMPACT_DATE`（`uuuuMMdd`+STRICT，**仅**身份证出生日期解析——STRICT 才能把 `0230110` 当场判非法；别处解析走
  `LocalDate.parse`）。`DateFormats` 管渲染形状、`TimeUtil` 管归一秒，不造第三个门面。判据：
  ```bash
  grep -rl "DateTimeFormatter.ofPattern(" --include=*.java source/back_end    # 只允许 DateFormats.java
  grep -rl "static final DateTimeFormatter" --include=*.java source/back_end  # 只允许 DateFormats.java
  grep -rn "truncatedTo" --include=*.java source/back_end                     # 只允许 TimeUtil.java
  grep -rnE "StringUtils\.(hasText|isBlank|isNotBlank)|StrUtil\.(is)?Blank" --include=*.java source/back_end
  grep -rnE "\.atStartOfDay\(\)|\.atTime\(23, *59, *59\)|\.atTime\(LocalTime\.MAX\)" --include=*.java source/back_end   # 只允许 TimeUtil.java
  ```
  ⚠ `.atTime(LocalTime.MAX)` 当 `.le(右边界)` 在 DATETIME(0) 列上会被 MySQL 四舍五入进次日，「查某一天」多捞一行且零报错。
  `atTime(8,0)` 这类业务时刻不是日边界，不并。
- **纯转发的私有文案壳直接删**：`statusText(s){ return XxxEnum.getLabel(s); }` 内联；自带缺省写 `getLabel(s, "—")`
  不加第三层壳。例外：喂 CanonicalText 签名的 `statusText` 是哈希输入，禁动。
- **含业务语义的不算副本**（PDF escape、数字转文本临床判据、按列名拼提示）：判据——**方法体抄到另一模块还成立吗？成立进三件套，不成立留着。**
- **依赖字段名 = 被注入类型首字母小写全称**：`@Resource`/`@Autowired`/`@RequiredArgsConstructor final` 字段一律
  `dictCacheService`/`sysUserService`。禁功能别名（`dictText`/`store`）、禁省前缀短名（`filmMapper`）。同类型禁注入两次（出现即合并，不写
  `xxx2` 避重名）。`@RequiredArgsConstructor` 类里依赖字段**必须 final**——非 final 无注解 = 容器不注入，启动通过、第一次调用才
  NPE（实测 22 个类全是 `DictCacheService`，字典翻译一调就 500）。判据：
  `grep -rn "private [A-Z][A-Za-z]*Service [a-z]" --include=*.java source/back_end` 逐条核名字（原 `_scan_uninjected_fields.mjs`、
  `_scan_dep_field_names.py` 已删）。
- **无参构造一律 Lombok**：工具/常量类 `@NoArgsConstructor(access = AccessLevel.PRIVATE)`；POJO/DTO/VO 普通
  `@NoArgsConstructor`；嵌套类注解落内层。**类上已有 `@NoArgsConstructor` 再手写空构造 = 重复构造，编译直接报错**
  （签名只看类名+参数表，访问修饰符不区分）。Spring Bean 类禁手写空构造；枚举不在此列。判据：
  `grep -rnE "\b(private|protected|public)\s+[A-Z][\w$]*\s*\(\s*\)\s*\{\s*\}" --include=*.java source/back_end`。
- **尚未收口的一族（下一步，不是豁免）**：私有「日期文本→LocalDate」解析多处（parseDate/parseDateTime 四种子口径互不等价），并成
  TimeUtil 方法 = 替所有人选容错度，**必须先定口径再动，不许批量替换**。

## 14. 注释规范：契约注释必写，AI 味注释禁写

### 14.1 三层契约注释（controller / service 接口 / entity / dto / vo 必写）

- **类头 JavaDoc = 「这是什么」**：一句话点明类在业务里的角色，主语必须是真实身份。
    - Controller：`/** 床位分配控制器：等床队列登记、跨科调配与退回的接口入口。 */`
    - Service 接口：`/** 床位中心服务：等床队列与全院床位状态的业务收口。 */`
    - entity：`/** 患者档案：一名患者一行，就诊身份的事实来源。 */`
    - DTO：`/** 床位分配入参：把等床队列中的患者落到指定床位。 */`
    - VO：`/** 等床队列列表行：护士站床位表格的出参。 */`
- **方法 JavaDoc = 「干什么」+「用在哪个业务场景」，两句缺一不可**（Controller 与 Service 接口方法逐个写）：
    - 场景写**页面 / 流程 / 触发时机**，例如 `用于住院护士站「床位中心」查询卡`、`收银台收款确认后写流水时调用`。
    - **禁写代码调用方**（`调用方：XxxController#method`、URL、行号）——调用链一变整行过期，是腐烂注释。
    - **拿不准就降级**：`src/api/*.js` 有封装函数但 `views/**` 没有页面 import（半接线）→ 写业务流程节点，不写页面名。
    - 参数/返回值有非显然口径（可空语义、单位、时区、码值来源、幂等键）才补 `@param`/`@return`；显然的不写。
- **entity / DTO / VO 每个字段一句「是什么」**：码值字段带码值含义（`状态（1-在职 2-已失效）`，去 `his-core-common/enums` 核宿主枚举，
  查不到就只写语义、不许猜码值）、金额字段带单位、时间字段区分口径（计划/实际/登记）。挂 `BaseEntity` 的 7 个公共列不重复写（见 §16）。
- **`xxxText` / `xxxLabel` 这类码值→文案镜像字段**只写「××文案（由枚举 label 渲染）」，**不复述码值清单**——清单归枚举，抄进字段注释就是第二份真相。
- **注释只答「是什么 / 干什么 / 用在哪」，不答「怎么实现」**：步骤解说（`// 1.校验 2.落库`）依旧禁。

### 14.2 一份注释只写一次

- **接口写、实现不写**：`XxxServiceImpl` 实现 `XxxService` 时，方法注释全留接口，Impl 的 `@Override` 方法**不挂
  JavaDoc**（两份必然漂移）。Impl 里只留「为什么这么写」的 WHY 行内注释。
- 覆写父类/接口的 `@Override` 一律不重抄注释。
- Controller 方法注释与 Service 方法注释**不算重复**：一个讲页面入口，一个讲能力本身，各写各的场景。

### 14.3 仍然禁止的 AI 味

- **注释禁表名/库结构线索**（`biz_xxx`/`sys_xxx`、列名、SQL 片段、information_schema 口径）。`@TableName`/`@Select`
  代码本身里的表名不算。结构归属 DDL 与 `docs/01-初始化DDL/`。判据：`grep -E "(//|\*+ ).*\b(biz|sys)_[a-z_]{3,}" --include=*.java` 为 0。
- **复述型壳**（「xxx 服务实现类」「构造器注入」「get/set 方法」）、**生成体头**（@author/@since 模板、`// =====`
  分隔线）、**占位**（TODO/FIXME/「后续可扩展」）。**删注释只删注释，不顺带改代码**。
- **零信息量注释**：`/** 获取列表 */ List<X> listPage()`——重写为 §14.1 的「干什么 + 场景」两句，不许留壳。

### 14.4 该留的 WHY 注释

删掉后下一个读者会做出「错误但看起来合理」的改动才留——隐藏约束、幂等/并发口径、为什么物理删、workaround。WHY 与 §14.1
的场景注释可以同一段共存，WHY 排在场景之后。

### 14.5 机械判据

```bash
grep -E "(//|\*+ ).*\b(biz|sys)_[a-z_]{3,}" --include=*.java -rn source/back_end   # 注释里的表名，必须 0
```
- 原 `workspace/_check_comment_coverage.mjs`（五层缺口）、`_build_field_glossary.mjs`（字段名词典）**已删除**；现在靠人工抽查
  controller / service 接口 / entity / dto / vo 的类头、方法头、字段头，采到「复述型壳、`调用方：`、TODO、
  @author/@since」就改。

## 15. 数据库默认值铁律

- **铁律两半**：① **只有「姓名/操作人」一族 NOT NULL 列禁 `DEFAULT`**——列名 `name`、`*_name`、`*_by`
  与 `create_by`/`update_by`/`create_by_id`/`update_by_id`。理由是这些列一旦带默认值，漏填就被静默洗成
  空串/0，「谁做的、叫什么」再也查不回来；去掉默认后漏填报 `1364`（fail loud）。② `del_flag` 必须
  `tinyint NOT NULL DEFAULT '0'`（可空+默认同样违规）。
- **其余 `NOT NULL` 列的 `DEFAULT` 是刻意保留的**（状态位/数量/金额/`create_time DEFAULT (now())` 等业务初值），**不要再批量
  DROP DEFAULT**——那是一条会改变 insert 成败的口径，2026-10-23 已由用户明确否决旧铁律。要单独收某一列，按列逐处拍板。
- **`create_time`/`update_time`**：DB 上保留 `DEFAULT (now())` 作兜底，但代码侧仍必须由 `BaseEntity` fill 注解 +
  `MyBatisPlusConfig` 写（历史库里 create_time 有大量不带默认，不能指望 DB）。
- **`DEFAULT NULL` 一律删**：`NOT NULL DEFAULT NULL` 自相矛盾；可空列上是冗余噪音，基线统一不写。
- 判据：`python workspace/_reorg_docs_baseline.py verify` → 结论行「基线违规 = 0，行数不通过 = 0，内容不通过 = 0」。⚠ 它会连 dev 库、
  在临时库 `hn_biz_his_baseline_chk` 里把 01+02 全量回放再逐表比对 CRC32，**跑完自动删临时库**——属于写操作，跑前自己确认。初始化路径：
  `python workspace/_reorg_docs_baseline.py import --schema <库名>`。`sys_user` 的 `last_login_time`/`last_login_ip`/`login_count`
  是登录态，比对里按 `VOLATILE_COLS` 豁免。
- **活库残留**：dev 库仍有相当数量非 `del_flag` 的 `NOT NULL DEFAULT` 列（旧口径留下的），其中姓名/操作人那一族是新口径下的真违规，
  收敛脚本已生成但未执行：`docs/01-初始化DDL/99-活库对齐_姓名与操作人剥DEFAULT.sql`。执行前先确认 insert 路径都给这些列赋了值
  （原安全探针 `_probe_strip_default_safety.py` 已删，自己 grep `@TableField(fill`）。
- **fail-loud 后续**：insert 路径必须真给「无默认的 NOT NULL 列」赋值。排班域初值统一在
  `BizClinicSourceServiceImpl.initNewScheduleRow`（addSchedule 与模板生成共用）。

## 16. 业务实体挂 BaseEntity

- **`com.his.common.base.BaseEntity` = 7 个公共列唯一声明处**（id + createBy/createTime + updateBy/updateTime +
  createById/updateById，全带 fill）。新建实体 = `extends BaseEntity` + `@EqualsAndHashCode(callSuper = true)`，不再自己写那
  7 个字段（同名并存会让 MP 表信息出错）。
- **唯一例外：主键列不叫 `id`**（`sys_patient_tag.tag_id`、`biz_referral.referral_id`、`sys_message.message_id`、
  `sys_supplier.supplier_id`、`biz_visit`/`biz_admission`/`sys_bed` 等约 15 个）——禁挂基类（基类 id 列在库里不存在），改为实体自带审计字段，
  **每个字段必须带 fill 注解**（`SysPatientTag` 实锤：字段声明了但没 fill，INSERT 依旧漏列 500——判据查注解不查字段名）。
- **危害 = 整条 INSERT 报 1364**：`create_by_id`/`update_by_id` 在数百张表 NOT NULL 无默认，实体没字段 → 列省略 →
  500「系统内部错误」与业务失败零区别。
- 判据（原三道脚本已删，用两条 grep + 真打接口）：
  ```bash
  grep -rln "private Long createById" --include=*.java source/back_end   # 除 BaseEntity 外逐个确认带 @TableField(fill=...)
  grep -rln "extends BaseEntity" --include=*.java source/back_end        # 与实体总数对账
  ```
  再加一道真打：新建/修改一条业务数据，回库看 `create_by_id` 是否落值。

## 17. 批量操作一律「一次请求」

- **一次动作要落多条数据（批量排班/多本证书/批量授权）→ 前端只发一个请求**，展开（人×日）、查重、逐条校验、落库全在一个
  `@Transactional(rollbackFor = Exception.class)` 方法。前端 for 循环调单条 mutation 接口一律算 Bug：① 第 N 条失败前 N-1
  条已各自提交（半成品回滚不掉）；② N 次往返 N 份独立事务，中间别人读到不一致（批量排班撞号源闸就是这么漏的）；③ 进度条掩盖少落。
- **接口形态**：`XxxBatchUpsertDTO` = 批头字段 + `@Valid @NotEmpty @Size(max = 50) List<XxxUpsertDTO> items`（嵌套必须
  @Valid 才级联）。Service `batchUpsert` **自调用**单条 `upsert(item)`（同 bean 同事务），批头归属覆盖条目（
  `item.setEmployeeId(batchDTO.getEmployeeId())`）。报错带条目归属：`"第 " + (i+1) + " 本证书（编号 xxx）：" + e.getMessage()`
  。出参 `XxxBatchResultVO`（created/skipped/message），幂等复刻用 created/skipped 表达跳过，不改覆盖写。
- URL 照 §1：`/schedule/batchUpsert`、`/schedule/replicate`、`/system/employee/qualification/qualificationBatchUpsert`。
- **单条用户动作不算批量**（点一行删除/切一个开关 = 一次一条，是对的）。判据是「一次动作是否要落多条」。
- 机械判据：`node workspace/_scan_frontend_batch_loops.mjs` → `本次改动 0 命中`（存量 15 处见 §21）。它抓「循环/并发 + 写接口」，
  抓不到「拆成两次不同接口顺序发」，新批量页面人工确认：hook XHR 记 URL，保存一次写请求恰好 1 条、控制台 0 报错、回库核对条数。

## 18. 请求幂等与防重提交

**三个概念正交**：防重提交管「人别多点」（前端 loading，可绕过）；请求幂等管「请求别多生效」（服务端 requestId +
永久标记）；分布式锁管「代码别多跑」。防重挡不住重放、幂等挡不住并发、锁管不了重放——三者配齐。

- **碰钱的写操作一律接幂等键，用「幂等键模式」不是「锁模式」**：`SET key NX EX ttl`（`IdempotentGuardService.tryAcquire/release`，
  契约在 `his-core-spi`，实现在 `his-ms-platform`）。**成功不释放**（key 留到 TTL，同 requestId 重放直接拒）；*
  *仅业务失败时释放**。锁模式（成功也释放）防不住双击重放。
- **幂等键放业务校验之前**：tryAcquire 失败直接拒。Redis 不可用降级放行记 warn（防重组件故障绝不阻断收款）。
- **校验与开关归属**：① 字段必填 = DTO 注解；② 业务判断 = DTO 业务方法（`BillPayDTO.idempotentRequested()`）；③ 长度治理 =
  DTO getter 统一截断（`TextUtil.cut(…,64)`），不加 `@Size`、service 不重复截。
- **内部 SPI 调用不校验字段、幂等按需关闭**：患者端/扫码回调/住院账户不传 requestId → 幂等关闭（防重在上层状态机/乐观锁）。*
  *必须关闭**——多个内部调用方先后入账同一账单会拼出同一个 `"billId:null"` key 互相误拦。
- **并发互斥用 DB 行锁 `SELECT ... FOR UPDATE`**（事务内），不引 Redisson。
- 判据：service 里 `TextUtil.cut(.*requestId` 应为 0。

## 19. 凭据分流：登录口令可入库，环境口令一律不入库

| 类别     | 例子                                      | 落点                                          | 入库 |
|--------|-----------------------------------------|---------------------------------------------|----|
| 系统登录账号 | `sys_user` 约 500 行铺底账号（口令统一 123456）   | 登录页「测试账号」弹窗（`views/login/LoginView.vue` `credRows` 前端写死） | ✅  |
| 环境凭据   | MySQL/Redis/Gitea/JWT secret/支付私钥/工具链口令 | `施工手册/环境凭据.md` + `application-dev.yml`      | ❌  |

- **`application.yml` 与 `config/domain/*.yml` 只放占位**：`${HIS_DB_PASSWORD:}` 等。真值落 `application-dev.yml`
  （.gitignore 按路径精确排除）。⚠ 优先级实测：dev 文件**能**覆盖 `spring.config.import` 进来的领域片段，凭据落 dev 文件即可；
  **不存在 `application-local.yml`**（没 import，写了不加载）。
- `.gitignore` 白名单模式，`workspace/`、`施工手册/` 天然不入库；`docs/` 放行。⚠ 排除规则别写 `*凭据*.md`
  （误伤可入库的测试账号文档），按文件名精确匹配。
- **运行时产物只认 `his.upload.base-dir`**（`UploadProperties`，`his-core-common/config`）：影像与各 PDF 落
  `<base-dir>/uploads/<业务子目录>`，dev=`source/cslk-data`、pro=`/app/cslk-data`（compose 挂宿主 `./cslk-data`）。
  相对访问路径 `uploads/xxx` 同时是库里的 `file_url` 与 `/uploads/**` 的 URL 前缀，改落点不许动这两个字符串。判据：
  `grep -rn "user.dir" --include=*.java source/back_end`（排除 target）为空——写死 `user.dir` 会随启动方式换目录。
- **医保国密证书**：配置项 `his.insurance.crypto.*` 与 `.gitignore` 里 `!source/cslk-data/crypto/` 例外都还在，但
  `source/cslk-data/crypto/` 目录**当前已不在仓库**（dev 的 crypto 路径指向 `<base-dir>/crypto`）。要开国密联调得自备
  `root-ca.pem`/`sub-ca.pem`/`hisins-cert.pem`/`hisins-public.pem`/`hisins-private.pem` 五个文件；缺文件由
  `InsuranceProperties` 的启动闸直接拒。⚠ 签名私钥只许进联调/演示环境，生产单独换发。
- **提交前必扫**：
  ```bash
  git grep --cached -n -I -E "Feng123456!|his-system-jwt-secret|laochai:" -- .
  ```
  无输出才干净。⚠ `--cached` 必须排在模式串之前（放后面被当 revision，`fatal: unable to resolve revision`，闸没跑）。
- **改了凭据配置必须重启实测**：起自己的后端实例（端口约定见 §20，勿占 8080）→ 探 `/api/auth/info`（期望 401）→ `POST /auth/login` + `POST /system/dict/refreshCache`
  （证明 DB 口令与 Redis 口令都真读到了）。

## 20. 本机验证环境与重启约定

- **后端 8080 = `workspace/_run/his-backend.jar`（或 IDEA Run `com.his.HisApplication`）在跑的常驻实例**，同进程另开
  actuator `18080`（`application.yml` 的 `management.server.port: ${HIS_MGMT_PORT:18080}`，**18080 不是空闲端口，是 HIS 自己的**）。
  历史上那个 `run_8080.cmd` 托管的独立实例**已废弃、文件已删**；要命令行重启就自己拼 `<各模块 target/classes>` classpath，别指望脚本。
- 前端 3000 = vite dev（`source/front`，`npm run dev`）；前端文件热更新。
- **本机是「一个端口一条命」的多项目共存环境，AI 一律不得抢占、不得停掉、"先借后还"**。同一层级的兄弟项目各自常驻一套前后端
  （见下表），任何一个数字被 AI 抢走 = 用户那边某个项目当场打不开。规则三条：
  1. **启动前先探**：`Get-NetTCPConnection -LocalPort <p> -State Listen` 有输出就换号，不假设"看着像空的"。
  2. **只用自己的号段**：后端 `18200–18299`、前端 `13200–13299`，从 +0 顺延；连续探 10 个都占着就停下问用户，别硬挤。
  3. **测完就还**：进程退出 + `Get-NetTCPConnection -LocalPort <p> -State Listen` 无输出 + 临时 log/pid 删掉；
     `npm run dev` 会拉子 node 进程，按端口反查 pid 后整树 `Stop-Process -Id <pid> -Force`，别只杀父进程。
     同一任务内多次重启沿用自己那个号；任务结束仍占着端口 = 任务未完成。
- **「撞端口」只有一个正确反应：换到自己号段**。2026-12-23 早实况（5 次启动 3 次违规，别再重演）：`8080 already in use`
  → 停掉占用者抢 8080 → 撞 `8099`（chaipay 的）→ 换 `8111` 起成功但 `18080` 被占。三条硬规则：
  1. **`--server.port=182xx` 必须同时给 `--management.server.port=182xx+1`**。只写主端口时 actuator 走 `application.yml` 默认
     `18080`，主端口挑个「看着没人用的」8111 也照样顶掉 cslk 自己的管理端口。
  2. **任何登记端口报 already in use，不许查谁占的、不许停它**，直接 `182xx+1` 重来；连续两次撞端口就停下问用户。
     也禁止换 `8111`/`8099` 这类「表里没写但兄弟项目在用」的号——表未列 ≠ 空闲。
  3. **起实例前先收拾自己上一轮**：`netstat -ano | findstr :182` 反查 pid 先停掉，别叠进程；`mvn clean install` 会清空
     `his-web/target`（连带 `his-backend.jar`），跑完不论成败都要自己确认 jar/端口/临时 log 收干净。
  4. **停进程会触发链式启动，停完必须立刻复查端口**：`mvn … ; java -jar …` 这类多语句链被 `Stop-Process` 打断后仍会往下走——实测
     停掉 mvn 一分钟后冒出 `java -jar his-backend.jar`（无端口参数 → 直接占 8080+18080，抢的还是用户的）。所以「我停 A」不能变成
     「B 占了用户的端口」：每停一个进程就 `netstat` 复查登记号段，溅出来的实例一并收掉再继续。
- **启动命令**（端口写命令上，不进 `vite.config.js` / `application-*.yml` 默认值）：
  ```powershell
  # 后端
  java -jar <…>/his-backend.jar --spring.profiles.active=dev --server.port=18200 --management.server.port=18201
  # 前端：VITE_API_TARGET 不设就退回 8080，等于借了用户的实例
  $env:VITE_API_TARGET='http://localhost:18200'; npm run dev -- --port 13200 --strictPort
  ```
- **本项目涉及的全部端口一律禁占、禁停（不只 8080；前端、后端、依赖实例、容器、本机工具都算）**。下表是唯一清单，任何一行探到
  LISTENING 就换号走人，不许查是谁占的、更不许停：

  | 类别 | 端口 | 出处 |
  |---|---|---|
  | **cslk 自己（用户常驻三件套）** | **8080** 后端、**18080** actuator（`HIS_MGMT_PORT`）、**3000** 前端 | `his-web/…/application.yml` `server.port` + `management.server.port`；`source/front/vite.config.js` `server.port` |
  | 本项目要调的兄弟实例（停一个 = 本项目当场断链） | 8091 MIG `/mig`、8092 SSL `/ssl`、8099 chaipay `/openapi/chaipay`（回调还打回 8080）、18082 simlab | `application-dev.yml` 各 `base-url` / `gateway-url` / `notify-url` |
  | 本项目依赖的中间件 | 3306 MySQL、6379 Redis、1883 EMQX、6041 TDengine(REST)、9876 RocketMQ NameServer、19530 Milvus(gRPC)、11434 LLM(`192.168.0.101`) | `application-dev.yml`、`config/domain/his-ai.yml` |
  | 部署 / 容器宿主端口 | 8009 his-backend 容器、3100 his-front 容器、8012 csssl CA（pro profile `host.docker.internal:8012`） | `docker/docker-compose.yml`、`application-pro.yml`、`施工手册/…/部署手册.md` §2 端口占用表 |
  | 兄弟项目常驻（一端口一条命，逐项见下） | 见下表 | 各仓库 `application.yml` / `vite.config.js` / `docker-compose.yml` 实读 |
  | 本机工具 | mphelper 4018/12900、Weixin 8011/14013-14023、WorkBuddy 18488、IDEA 调试 6189 | 本机已登记 |

- **平级项目端口（2026-12-23 从各仓库配置实读，同样禁占禁停）**：范围只到 `E:\work_source\his_cslk\` 下的平级目录，
  **`E:\work_source\` 那一层（yupi / medlens / xzyl / hn_biz_mes / flycheck…）不属本机验证范围，不要扫、不要列**。
  **改端口前先 grep 对方仓库，别照本表抄死**：

  | 项目 | 后端 | 前端 | 容器宿主（docker-compose） |
  |---|---|---|---|
  | `cslk`（本项目） | 8080 + actuator 18080 | 3000 | 8009 / 3100 |
  | `csmis` 医保局端 | 8090 | 3100 | 8010 / 3200 |
  | `csmig` 医保前置 | 8091 | 5174 | 8011 / 3300 |
  | `csssl` CA/SSL 网关 | 8092 | 5175 | 8012 / 3400 |
  | `cssimlab` 仿真实验室 | 18082 | 3200 | — |
  | `cshsui` | —（纯前端） | 3211 | — |
  | `chaipay` 支付 | 8099 | 5176 / 5177（商户端，`vite --port 5177`，preview 4177） | — |
  | `chai_bank` | 8096 | 5179 | — |
  | `csa-fault` 医保基金监管 | 18090 | 3101 | 3102 |

  ⚠ `3200` 同时是 cssimlab 前端与 csmis 容器宿主端口，别再往里挤第三个用途。**AI 唯一可用号段：后端 `18200–18299`、
  前端 `13200–13299`**，且必须与上表任何一行都不冲突。表里没写的数字也要先探再用（探不到 ≠ 永久空闲）。
  反例：`8111` 主端口「看着无害」顶掉了本项目 18080；`8099` 当成空闲，其实是 chaipay。
- **外部依赖都在 `192.168.88.132`**：MySQL 3306、Redis、EMQX 1883、TDengine 6041（REST）、Milvus 19530、RocketMQ 9876。
- dev 库：`192.168.88.132:3306/hn_biz_his`，账号口令见 `施工手册/环境凭据.md`（pymysql 只读/执行均可）。
- **现存可跑门禁只有 6 个**（其余门禁脚本已删，别再找）：
  ```bash
  node workspace/_check_view_split_gate.mjs          # 视图拆分，GATE PASS
  node workspace/_check_script_less_dynamic_sql.mjs  # GATE PASS
  node workspace/_scan_tdz_use_before_decl.mjs       # TDZ 命中 = 0
  node workspace/_scan_frontend_batch_loops.mjs      # 本次改动 0 命中
  node workspace/_check_op_more_gate.mjs             # 操作列「更多」收口（OpCell），GATE PASS
  python workspace/_scan_bean_cycles.py              # TOTAL cycles: 0
  ```
- `workspace/node_modules` 只装了 `mysql2`；浏览器脚本靠 `../.workbuddy/node_modules/playwright-core`（`.workbuddy` 不入库）。

## 21. 审计流水表：append-only + 分区 + 归档（`docs/01-初始化DDL/02-日志与审计.sql`）

- **审计表只有 INSERT，没有 UPDATE / DELETE / 逻辑删**：`sys_oper_log`、`sys_field_change_log` 及今后同类。
  它们要能自证"没被改过"，软删等于给篡改留了后门。因此：
    - **实体禁声明 `delFlag` + 禁 `@TableLogic`**。全局配置 `mybatis-plus.global-config.db-config.logic-delete-field: delFlag`
      按"实体上有没有这个属性"生效，属性一加就自动软删，代码里看不出来；
    - 需要"作废"就用状态列另记一行，不改审计行本身；
    - 清除历史只有一条合法路径：**归档导出 + 台账 + DROP PARTITION**，禁 `DELETE FROM`（会锁表、也说不清删了什么）。
- **按月 RANGE 分区，键是业务时间**（`oper_time` / `change_time`），不是 `id`、不是 `create_time`：
    - MySQL 要求所有唯一键都含分区列 → 主键是 `(id, 业务时间)`；`id` 仍由雪花生成、全局唯一，`selectById` 不受影响；
    - **`p_hist` 必须存在**（吸收历史行，否则 ALTER 报 1526）；**`pmax` 必须存在**（分区维护漏跑时新数据兜底落这里）；
    - 分区表不允许外键，建表时就别加。
- **分区维护任务 `AuditTableMaintainTask`（his-ms-platform/support）**：每月 1 号预建未来 3 个月分区。**新增审计表必须同时登记进
  `AUDIT_TABLES` 与 `KEEP_MONTHS`**，漏登记 = 永不预建 = 数据全落 pmax = 按时间归档永远挑不出（零报错、静默丢账）。
- **热层保留期**：`sys_oper_log` 12 个月、`sys_field_change_log` 36 个月。病历类 15/30 年（电子病历应用管理规范第
  19 条）由归档文件 + `sys_audit_archive_index` 承担，不指望 MySQL 热层存 30 年。
- **归档口径**：整分区 `SELECT * FROM t PARTITION (p)` 流式导出 CSV.gz（**必须 `setFetchSize(Integer.MIN_VALUE)`**，
  MySQL 驱动默认整结果集进堆）→ 算 sha256 + 行数 → 写 `sys_audit_archive_index` → 校验文件存在且非空 → `DROP PARTITION`。
  台账已有记录但文件缺失时**拒绝删分区**。开关 `his.audit.archive.enabled` 默认 false，归档目录纳入备份后再打开。
- **追踪号串联**：`trace_id` 与 `TraceIdFilter`（`his-web/support`）写进 MDC 的 `traceId` 同值。字段留痕表与接口日志表都填，
  审计查询靠它把"这次保存改的字段"和"那条接口日志"对上号。
- 判据：
  ```bash
  grep -rn "getDelFlag\|setDelFlag\|@TableLogic" --include=SysOperLog.java --include=SysFieldChangeLog.java source/back_end   # 必须 0
  grep -rn "DELETE FROM sys_oper_log\|DELETE FROM sys_field_change_log" --include=*.java --include=*.xml source/back_end   # 必须 0
  ```
  ```sql
  -- 分区是否还在（期望两表各数十个，且 p_hist / pmax 都在）
  SELECT TABLE_NAME, COUNT(*) FROM information_schema.PARTITIONS
   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN ('sys_oper_log','sys_field_change_log')
     AND PARTITION_NAME IS NOT NULL GROUP BY TABLE_NAME;
  ```

## 22. 现存偏差与未收口项（知道就好，别照抄、也别顺手"修"）

| 项 | 现状 | 处理口径 |
|---|---|---|
| 类级 `@PreAuthorize` | 127 / 266 个 Controller 挂在类上（§8.1 禁） | 新代码写方法级；存量收口单独排期，别在业务改动里顺手加/删 |
| `GlobalBindingConfig` | 仍注册 `StringTrimmerEditor(true)`（§13 禁） | 已知冲突项，删除前先确认没有业务依赖「空串→null」 |
| 视图拆分门禁 | PASS（891 个文件）；存量 8 条 W1「点遮罩被禁」 | W1 只提醒不判失败；新增详情弹框别再写 `:close-on-click-modal="false"` |
| 批量循环 | `_scan_frontend_batch_loops.mjs` 存量 15 处（StaffScheduleBatchEdit、SurgeryAiSuggest、TriageView 等） | GATE 只判本次改动；碰到这几处按 §17 一次请求改 |
| 小程序 baseUrl | `app.js` = `http://192.168.42.1:8080`，`utils/request.js` = `http://localhost:8080/api`，两个真相 | 换环境必漏改一处；收口成单一常量是待办 |
| 业务子域包 | `com.his.charge.settle.*`（医保结算，7 层齐全） | 禁新增同类；再大就拆 Maven 模块 |
| `util` / `utils` | `his-ms-platform` 用 `utils`，其余用 `util` | 新代码一律 `util` |
| 国密证书目录 | `source/cslk-data/crypto` 不存在，`.gitignore` 例外还在 | 开国密联调前先补五个 PEM（见 §19） |

---

## 附录 A：历史修复结论（只留教训，文件与行号已过期）

- mapper 注解 SQL 里的码值**只能参数绑定**，禁 `${}` 插值（否则挪包/改枚举时编译期零信号，运行期才炸）。
- Controller 瘦身要彻底：收 DTO → 调 service → 包 Result；版本号计算、状态迁移、缓存失效全下沉 service。
- 造测试数据必须引用主数据真实主键（曾自造短 ID，科室收口后工作台恒空）。
- 前端 `catch` 里必须留 `console.error`；TDZ 类错误会被整段吞掉。
- 项目结构改造（1900+ 文件挪包、his-system 拆成 his-ms-*）只认 `clean package` + 真启动，增量编译会留旧 class。

