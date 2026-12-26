# 档案管理工作台设计系统

产品定位、用户和产品原则见[项目总规格](../SPEC.md)；本文只维护 Element Plus 当前设计系统。

## 设计目标

目标是“清晰的档案工作台”。

Archive Management 的设计系统服务于长期、高频、可审计的档案业务操作。它以 Element Plus 的企业级产品语言为主线，强调稳定结构、明确状态和可预期反馈，而不是营销展示、装饰叙事或炫技视觉。

PC 端是高密度工作台：侧边菜单、多页签、表格、筛选、动态表单和详情区是主要表达。

系统明确拒绝营销落地页、宣传站、深色炫技后台、大面积渐变、玻璃拟态、装饰卡片、插画堆叠和品牌 hero。组件外观优先交给 Element Plus，不另起一套平行组件库。

主要特征：

- 克制、可信、清晰、务实。
- 信息密度服务业务操作，不服务视觉展示。
- 页面首屏直接进入筛选、表格、表单、详情、待办或配置内容。
- Web 入口共享品牌色、字体和登录能力。

## 色彩

色彩是低噪声的企业后台调色板：浅灰蓝工作区、白色内容表面、蓝色关键动作、深色正文。

### 主色

- **Archive Blue** (#1f5eff): 用于主按钮、当前选中态、关键数量和需要立即识别的状态。它不应用作大面积背景。
- **Element Blue** (#409eff): 保留给 Element Plus 默认组件状态和图标兼容场景，避免在局部覆盖组件库状态色。

### 语义状态色（WCAG 2.2 AA）

所有语义状态色均通过 `:root` 中的 Element Plus CSS 变量统一覆盖，在 `#ffffff`、`#f5f7fb` 以及对应 Element Plus `light-9` 浅色底面上均满足 WCAG 2.2 SC 1.4.3 正文至少 `4.5:1` 对比度要求：

- **Info** (`--el-color-info`: `#4f5b6e`): 用于提示性 Alert、信息态标签、辅助图标与说明信息（在 `#ffffff`、`#f5f7fb`、`#f4f4f5` 上分别达到 `6.88:1`、`6.41:1`、`6.26:1`）。
- **Success** (`--el-color-success`: `#1f7a3e`): 用于成功状态标签、校验通过提示与 `.am-text-success`（在 `#ffffff`、`#f5f7fb`、`#f0f9eb` 上分别达到 `5.37:1`、`5.01:1`、`4.97:1`）。
- **Warning** (`--el-color-warning`: `#9a5b00`): 用于待处理、风险提醒与警告态反馈（在 `#ffffff`、`#f5f7fb`、`#fdf6ec` 上分别达到 `5.43:1`、`5.06:1`、`5.06:1`）。
- **Danger / Error** (`--el-color-danger` / `--el-color-error`: `#c92a2a`): 用于错误提示、危险操作与 `.am-form-error`（在 `#ffffff`、`#f5f7fb`、`#fef0f0` 上分别达到 `5.46:1`、`5.09:1`、`4.92:1`）。

### 中性色

- **Workbench Mist** (#f5f7fb): PC 内容区背景（`--el-fill-color-light`）。它负责把工作区和白色控件表面区分开。
- **Panel White** (#ffffff): 菜单、顶部栏、表格容器、表单区域和弹层表面。
- **Ink Text** (`--el-text-color-primary`: `#172033`): 主要文本和页面对象名（在 `#ffffff` 上达到 `16.27:1`）。
- **Regular Text** (`--el-text-color-regular`: `#3f4b5e`): 表格、表单和业务正文默认文字（在 `#ffffff`、`#f5f7fb` 上分别达到 `8.83:1`、`8.23:1`）。
- **Secondary Text** (`--el-text-color-secondary`: `#525f73`): 次要说明、描述信息和辅助标签（在 `#ffffff`、`#f5f7fb`、`#f4f4f5` 上分别达到 `6.48:1`、`6.04:1`、`5.89:1`）。
- **Secondary Slate / Placeholder** (`--el-text-color-placeholder`: `#596579`): 输入框占位文本和低层级辅助提示（在 `#ffffff`、`#f5f7fb` 上分别达到 `5.90:1`、`5.50:1`）。
- **Control Border** (`--el-border-color`: `#7c8799`): 输入框、下拉框、复选框、按钮等交互控件边框，满足 WCAG 2.2 SC 1.4.11 非文本边界至少 `3:1` 对比度要求（在 `#ffffff`、`#f5f7fb` 上分别达到 `3.63:1`、`3.39:1`）。
- **Light Border** (`--el-border-color-light`: `#cfd7e3`): 组件内部次级分隔线与轻量化容器边框。
- **Divider Blue Gray** (`#e6eaf2`): 侧边栏、顶部栏、页签区和信息块等非交互结构分隔线，与交互控件边框分离以保持克制的视觉层次。
- **Hover Wash** (#edf1f7): 低强度 hover 和轻量按钮反馈。

### 使用规则

蓝色只用于动作、选中、焦点指示器（`--el-color-primary` 在 `#ffffff` 上达到 `5.12:1`）和关键状态；普通容器、标题区和说明块不得为了强调而铺蓝色。

交互控件边框统一使用 `--el-border-color`（`#7c8799`）确保可辨识边界，布局壳层与装饰性分割线保留 `--el-border-color-light`（`#cfd7e3`）或 `#e6eaf2`，避免页面视觉过重。

内容区默认使用 `#f5f7fb` 背景和 `#ffffff` 表面；不要用渐变、玻璃拟态或大面积深色制造层次。

## 排版

**Display Font:** Inter with system fallbacks  
**Body Font:** Inter with system fallbacks  
**Label/Mono Font:** System sans-serif unless a component explicitly needs monospace

**Character:** 字体系统应像成熟后台一样稳定、清楚、低情绪。字号层级靠组件语义和信息密度控制，不做展示站式超大标题。

### 层级

- **Display** (600, 24-28px, 1.2): 只用于登录页等少量需要强化身份感的界面。
- **Headline** (600, 22px, 32px): 用于 PC 页面对象名，避免每个页面增加大段说明。
- **Title** (600, 16-18px, 1.4): 用于卡片、表格分组、详情面板和表单分组。
- **Body** (400, 14px, 1.5715): 用于表格、表单、描述列表和业务正文。
- **Label** (500, 12-14px, 0, normal case): 用于字段名、筛选标签、状态辅助信息。

### 使用规则

管理界面内不使用展示页级别的超大字号；页面身份由菜单、页签、面包屑和必要标题承担。

## 层次

系统以边界线、背景分层和组件库弹层阴影表达层级。常驻工作区表面尽量保持平，阴影只用于 Dialog、Drawer、Dropdown、Tooltip、Popover 等浮层或组件库已有状态。

### 阴影

- **Component Default Shadow** (`Element Plus default`): 弹层和浮动反馈使用组件库默认阴影，不额外重写。
- **Flat Surface** (`none`): 表格容器、筛选区和表单区默认无阴影，用边框和背景区分。

### 使用规则

工作区内容默认平铺，不用阴影堆叠卡片；只有浮层、明确边界的工具面板和重复项卡片可以获得视觉边界。

## 组件

组件应直接继承 Element Plus 的行为、状态和可访问性。自定义样式只负责布局、尺寸、滚动区域和必要间距。

### 按钮

- **Shape:** 默认 6px 圆角。
- **Primary:** `#1f5eff` 或 Element Plus CSS 变量 `--el-color-primary`，用于页面主动作和确认动作。
- **Hover / Focus:** 使用组件库默认状态；图标按钮必须有可访问名称。
- **其他按钮层级:** 按业务语义使用 Element Plus 公开的 default、plain、text 或 link 能力，不自绘新按钮类型。

### 标签与筛选

- **Style:** 状态和分类优先用 `Tag`；筛选型选择可用 `Segmented` 或 `Tabs`。
- **State:** selected / unselected 状态必须可见，不能只靠颜色表达。

### 容器

- **Corner Style:** 业务容器默认 6-8px。
- **Background:** 工作区 `#f5f7fb`，容器 `#ffffff`。
- **Shadow Strategy:** 默认无阴影，按 Elevation 规则处理。
- **Border:** 使用 `#e6eaf2` 或组件库 token。
- **Internal Padding:** 内容区 16px。

### 输入控件

- **Style:** 使用 `Form`、`Input`、`Select`、`DatePicker`、`InputNumber` 等组件库原生形态。
- **Focus:** 使用组件库默认 focus ring；禁止依赖或覆盖 Element Plus 及第三方组件的内部 DOM 类或结构，优先使用 CSS 变量、组件 props 和公开扩展点。
- **Error / Disabled:** 错误、禁用和提交中状态必须通过组件状态表达；复杂禁用原因补最小提示。

### 导航

PC 使用左侧 `Menu`、顶部用户区和多页签表达结构。

## 实施检查

### 应遵守

- **Do** 通过 Element Plus CSS 变量、组件属性和少量布局 CSS 控制主题。
- **Do** 让首屏直接呈现表格、筛选、表单、详情、状态面板或待办内容。
- **Do** 覆盖 Loading、Empty、Error、Disabled、Submitting 等状态。
- **Do** 保持 PC 管理界面高密度。
- **Do** 让图标按钮具备 `aria-label` 或可见文本。

### 应避免

- **Don't** 做成营销落地页、宣传站、深色炫技后台。
- **Don't** 使用大面积渐变、玻璃拟态、装饰卡片、插画堆叠或品牌 hero。
- **Don't** 依赖或覆盖 Element Plus 及第三方组件的内部 DOM 类或结构来改变基础视觉。
- **Don't** 为普通业务操作发明非标准表单、弹窗、滚动条或按钮形态。
- **Don't** 每个页面都放标题说明块、欢迎语、功能介绍或空洞引导文案。
