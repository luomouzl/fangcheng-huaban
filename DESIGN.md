# 方程画板 FuncGraph —— 全局设计规范（总规划，实现必须遵守）

面向中学生的安卓可视化方程计算器。输入公式 → 本地解析 → 自动判断 2D / 3D → **用户点「生成」后才渲染**。
内置常用计算器，支持「中文关键词 → 数学公式」，公式可复制粘贴，并有「符号编号」兼容模式。
全部本地计算，**不联网、不申请任何权限**。

---

## 1. 技术栈（版本固定，已在 CI 验证可编译，不要改）

- Kotlin 2.0.21 + Jetpack Compose（BOM 2024.10.01）+ Material3
- AGP 8.5.2，Gradle 8.7（CI 安装，仓库**不放** gradle wrapper），JDK 17
- compileSdk 34 / targetSdk 34 / minSdk 24
- 仓库源：settings.gradle.kts 里先放阿里云镜像，再放 google()/mavenCentral()/gradlePluginPortal()
- 依赖只允许：compose ui/foundation/material3/animation/material-icons-extended、activity-compose、
  lifecycle-runtime-compose、lifecycle-viewmodel-compose、core-ktx、
  `androidx.compose.material3:material3-window-size-class`、junit:4.13.2（单元测试）。
  **不要**引入任何第三方图表 / 3D / 数学库，全部自己写。
- 3D 用原生 OpenGL ES 2.0（GLSurfaceView 包在 AndroidView 里）。
- gradle.properties 必须含 `android.overridePathCheck=true`（本地路径有中文）。
- release 构建：`isMinifyEnabled = true`、`isShrinkResources = true`，签名用 `app/release.jks`
  （alias `funcgraph`，store/key 密码 `funcgraph123`，CI 会自动生成该文件，build.gradle 直接引用即可）。
- applicationId / namespace：`com.funcgraph.app`；versionCode 1，versionName "1.0.0"。
- 应用名：**方程画板**。

## 2. 包结构

```
com.funcgraph.app
├── MainActivity.kt            单 Activity，edge-to-edge
├── FuncGraphApp.kt            根 Composable：自适应导航 + 主题
├── ui/theme/                  Color.kt Theme.kt Type.kt Shape.kt
├── ui/components/             通用组件（GradientCard、PillButton、MathKeyboard、CuteLoader、SymbolBar…）
├── ui/screens/graph/          可视化页（GraphScreen、GraphViewModel）
├── ui/screens/calc/           计算器页（CalcScreen、CalcViewModel）
├── ui/screens/convert/        中文转公式页（ConvertScreen）
├── ui/screens/settings/       设置 / 关于（含复制模式开关、角度制开关、主题）
├── math/                      纯 Kotlin，不依赖 Android（方便单元测试）
│   ├── Lexer.kt Parser.kt Ast.kt Evaluator.kt   表达式解析与求值
│   ├── Compiler.kt            AST → 快速求值闭包（避免每个点重复遍历树）
│   ├── Classifier.kt          自动识别 2D / 3D 及图形类型
│   ├── ChineseConverter.kt    中文关键词 → 公式
│   ├── SymbolCodec.kt         符号 ↔ 编号 互转
│   └── NumberFormat.kt        结果格式化（去尾零、科学计数、分数近似可选）
├── plot2d/                    2D 采样 + Canvas 绘制（Plot2D.kt、Sampler2D.kt、MarchingSquares.kt）
└── plot3d/                    3D 网格生成 + GL 渲染（MeshBuilder.kt、MarchingCubes.kt、SurfaceRenderer.kt、Graph3DView.kt）
```

`math/` 下必须有 JUnit 单元测试（app/src/test），覆盖：解析、隐式乘法、自动识别、中文转换、符号编号往返。

## 3. 表达式引擎（math/）

- 支持：`+ - * / ^`、括号、一元负号、`!` 阶乘、`%`（计算器里作百分号）、
  显示符号 `× ÷ − · √ ∛ π ² ³ ≤ ≥ ≠ θ`（Lexer 统一归一化，比如 `x²`→`x^2`，`√x`/`√(x)`→`sqrt(x)`）。
- **隐式乘法**：`2x`、`3(x+1)`、`(x+1)(x-1)`、`2sin x`、`xy`（拆成 x*y）、`2π`。
- 函数：sin cos tan asin acos atan sinh cosh tanh sqrt cbrt abs ln log(以10为底) log2 exp floor ceil round sign，
  以及 `log(底,真数)` 两参形式、`max/min`。函数名后可不带括号：`sin x`。
- 常量：pi/π、e。变量：x y z t（t 预留，暂未使用）。
- 计算器模式支持角度制/弧度制切换；**作图一律弧度制**。
- Parser 报错要给中文友好提示和出错位置（例如「第 5 个字符附近括号没配对哦」）。
- Compiler 把 AST 编译成 `(DoubleArray vars) -> Double` 的闭包树，常量折叠。作图时只用编译结果。

## 4. 2D / 3D 自动识别（Classifier）

输入可以是多行或用 `;` 分隔的多个式子，每个式子单独识别，所有式子同为 2D 才画在同一张 2D 图里；
出现任何 3D 式子则整体走 3D（多个曲面同屏，最多 3 个）。

| 输入形态 | 结果 |
|---|---|
| 只有 x 的表达式，如 `x^2-2x+1` | 2D 显函数 y=f(x) |
| `y = f(x)` / `f(x) = y` | 2D 显函数 |
| `x = 常数` | 2D 竖直线 |
| 只含 x,y 的等式，如 `x^2+y^2=4` | 2D 隐函数曲线（Marching Squares） |
| 不含 `=`、含 x 和 y 的表达式，如 `x^2+y^2`、`sin(x)cos(y)` | 3D 曲面 z=f(x,y) |
| `z = f(x,y)` | 3D 曲面 |
| 含 z 的其它等式，如 `x^2+y^2+z^2=9` | 3D 隐曲面（Marching Cubes） |
| 纯数字、无变量 | 不作图，提示「这是个算式，去计算器算吧」并提供一键跳转 |

识别结果在输入框下方用小标签实时显示（只做识别，不渲染）：「📈 2D 函数」「⭕ 2D 曲线」「🧊 3D 曲面」。

## 5. 「点击生成」原则 + 性能

- **任何**图形（2D、3D、示例缩略图）都不实时渲染，只在用户点「生成」按钮后才计算和绘制。
  输入改动后，旧图保留但上方出现半透明提示条「公式已修改，点生成更新」。
- 生成计算全部在 `Dispatchers.Default` 协程里做，可取消（再次点生成或离开页面就 cancel 旧任务）。
- 2D：采样点数 = 画布宽度像素 / 2（上限 1200），对相邻点差值过大处做断点处理（tan、1/x 不连线）。
  拖动/缩放时只重新采样可视区，节流到每帧最多一次；Path 对象复用。
  隐函数用 Marching Squares，网格 120×120（平板 180×180）。
- 3D：曲面网格 默认 64×64（低性能模式 40×40），隐曲面 Marching Cubes 40³（低性能 28³）。
  顶点、法线、颜色放 FloatBuffer 一次上传 VBO；`RENDERMODE_WHEN_DIRTY`，只有手势时 requestRender。
  离开 3D 页面时 onPause GLSurfaceView 并释放 VBO。
- 3D 页面（GLSurfaceView）本身也是懒创建：第一次生成 3D 时才加入组合树。
- 「示例公式库」「帮助说明」等内容做成可折叠卡片，点开才加载。
- 设置里提供「省电/低性能模式」开关，降低网格密度、关闭部分动画。
- Compose：状态放 ViewModel，列表用 key，昂贵计算 remember/derivedStateOf，避免整页重组。

## 6. 2D 图形交互

- 单指拖动平移，双指缩放，双击恢复默认视野（x ∈ [-10,10]，y 按画布比例）。
- 网格 + 坐标轴 + 刻度数字（自动步长 1/2/5×10ⁿ）。
- 多条曲线用调色板颜色依次着色，图例在左上角小胶囊里。
- 长按曲线显示该点坐标气泡（吸附到最近曲线）。
- 右上角小按钮：重置视野、保存为图片（保存到 Pictures/方程画板，用 MediaStore，Android 10 以下跳过此功能即可，不申请权限）。

## 7. 3D 图形交互

- 单指拖动旋转（轨迹球式，绕 X/Y 轴），双指缩放，双击复位。可选「自动旋转」开关（默认关）。
- 画出 3 根彩色坐标轴（X 粉、Y 薄荷、Z 天蓝）+ 底面浅色网格。
- 曲面按高度做渐变着色（紫 → 粉 → 桃 → 薄荷），简单方向光 + 环境光，双面光照。
- 定义域 x,y ∈ [-5,5]，z 自动按数据范围缩放并裁剪极端值（取 2%–98% 分位）。

## 8. 可爱的 3D 加载动画（CuteLoader）

只在生成 3D 时显示（2D 很快，只显示细进度条）。纯 Compose Canvas 绘制，不用图片资源：
- 主角「小方」：一个圆角立方体（等距视角画三个面，紫/粉/薄荷），有一双会眨眼的圆眼睛和红晕腮红。
- 动画：小方上下弹跳（带挤压-拉伸），落地时脚下阴影变大变小；周围 3 颗小星星环绕旋转、闪烁。
- 下方文案轮播（每 1.2 秒换一句，带淡入）：「正在搭积木…」「给曲面抹点颜色…」「小方努力计算中 (๑•̀ㅂ•́)و✧」「马上就好～」。
- 底部显示真实进度百分比（网格生成按行汇报进度）。
- 低性能模式下仅保留弹跳，不画星星。

## 9. 计算器（独立页面，与作图互不影响，各自 ViewModel 和状态）

- 上方显示区：表达式（可横向滚动）+ 大号结果（实时预览结果，按 = 确认并进历史）。
- 键盘两种模式（切换按钮）：
  - 基础：C、⌫、( )、%、÷、7-9、×、4-6、−、1-3、+、±、0、.、=
  - 科学：sin cos tan ln log √ x² xʸ π e ! 1/x，以及 DEG/RAD 切换
- 平板宽屏时基础+科学键盘并排一次显示。
- 历史记录（最近 50 条，存 SharedPreferences），点一条回填。
- 结果显示格式：去多余尾零，超大/超小用科学计数，可点结果复制。
- 「拿去作图」按钮：当表达式含 x 时可一键带到作图页（作图页不会自动生成，仍需点生成）。

## 10. 中文关键词 → 公式（ConvertScreen，计算器页也有入口）

规则式本地转换，不联网。示例（都要有单元测试）：

| 中文 | 公式 |
|---|---|
| x的平方加3x减2 | x²+3x−2 |
| 根号2乘3 | √2×3 |
| 二分之一加三分之一 | 1/2+1/3 |
| 三的四次方 | 3^4 |
| y等于x的立方减x | y=x³−x |
| sin三十度 / 正弦30度 | sin(30°) → 计算器按角度算 |
| 派乘以半径的平方 | π×r² |
| 负五的绝对值 | \|−5\| 即 abs(−5) |
| 十二点五除以五 | 12.5÷5 |
| x平方加y平方等于九 | x²+y²=9 |

关键词词典至少包括：加/加上/减/减去/乘/乘以/除/除以/等于/大于/小于/大于等于/小于等于/不等于/
平方/立方/N次方/开方/根号/立方根/几分之几/的绝对值/倒数/百分之N/正弦/余弦/正切/sin/cos/tan/对数/
自然对数/派/圆周率/左括号/右括号/括号…括号/点（小数点）/负/中文数字（零一二两三…十百千万亿、廿）。
页面：上方输入框，下方实时显示转换结果（这个是轻量文本转换，可以实时），按钮「复制」「送去计算」「送去作图」。
下面放一排「关键词提示」小胶囊，点了插入到输入框。

## 11. 复制粘贴与符号编号（SymbolCodec）

公式里的特殊符号定义统一编号，格式 `#` + 两位字母代码 + `#`，例如：

| 符号 | 编号 | 符号 | 编号 |
|---|---|---|---|
| π | #PI# | √ | #SQ# |
| ² | #P2# | ³ | #P3# |
| × | #MU# | ÷ | #DV# |
| − | #MI# | ≤ | #LE# |
| ≥ | #GE# | ≠ | #NE# |
| ° | #DG# | θ | #TH# |
| ∛ | #CR# | · | #DT# |

- 复制时：先用 `Paint().hasGlyph(symbol)` 检测当前设备字体是否能显示公式里的所有特殊符号。
  - 全都支持 → 直接复制符号版，Toast「已复制」。
  - 有不支持的 → 弹出**对话框**：「你的手机可能显示不了这些符号：√ ²…  要改用编号复制吗？编号像 #SQ#2，粘贴回方程画板会自动变回符号。」按钮「用编号复制」「仍然复制符号」，附「编号对照表」可展开查看。
  - 设置里有「总是用编号复制」开关；开了就直接复制编号版并 Toast 说明。
- 粘贴/输入时：所有公式输入框监听文本变化，一旦出现 `#XX#` 编号立即替换成对应符号（光标位置保持正确）。
  也兼容大小写和全角 `＃`。
- 设置页提供完整「符号编号对照表」。

## 12. 自适应：手机 / 平板

- 用 `calculateWindowSizeClass(activity)` 判定：
  - Compact（手机竖屏）：底部导航栏 4 个 tab（作图、计算器、中文转公式、设置），页面单列。
  - Medium（大屏手机横屏 / 小平板）：左侧 NavigationRail；作图页上下分栏改为左右分栏。
  - Expanded（平板）：NavigationRail + 作图页左侧输入面板（固定 360dp）/ 右侧大画布；计算器页键盘双栏。
- 所有尺寸用 dp，文字随系统字号，最小触控 48dp。横竖屏切换状态不丢（ViewModel + rememberSaveable）。
- 2D/3D 画布在平板上占满右侧并保持实时比例，手机上画布高度 = 宽度 × 0.9，可点「全屏」按钮进全屏查看。

## 13. 视觉风格（审美规范，严格执行）

关键词：**奶油糖果 + 轻玻璃感 + 圆润**，干净明亮，有一点点可爱但不幼稚。

### 色板（Color.kt）
| 名称 | 浅色模式 | 深色模式 |
|---|---|---|
| Primary 葡萄紫 | #7C5CFF | #A08BFF |
| Secondary 薄荷 | #2EC4A0 | #5FE0BE |
| Tertiary 蜜桃粉 | #FF7A9C | #FF9DB6 |
| Accent 天空蓝 | #4DA8FF | #7CC0FF |
| Accent 柠檬黄 | #FFC94D | #FFD777 |
| Background | #F7F5FF | #12111C |
| Surface（卡片） | #FFFFFF（带 80% 不透明） | #1C1A2B |
| SurfaceVariant | #EEEAFE | #262338 |
| OnBackground 主文字 | #1E1B33 | #EDEBFA |
| 次要文字 | #6E6A86 | #A6A2BF |

- 曲线调色板顺序：葡萄紫、蜜桃粉、薄荷、天空蓝、柠檬黄（深色模式用对应亮色）。
- 背景：页面顶部有一块极淡的径向渐变光斑（紫→透明，右上角；粉→透明，左下角），营造通透感。
- 跟随系统深浅色，设置里可手动切换（跟随系统 / 浅色 / 深色）。**不用** Android 12 动态取色，保持品牌色。

### 形状与层次
- 卡片圆角 24dp，按钮圆角 16dp（胶囊按钮全圆角），输入框圆角 20dp。
- 卡片：Surface 色 + 1dp 描边（primary 8% 透明度）+ 很柔的阴影（elevation 2dp 左右），不要厚重阴影。
- 主按钮「生成」：紫→粉 横向渐变胶囊，白色粗体文字，左侧小魔法棒图标，按下时缩放到 0.96 的弹性动画。
- 计算器按键：圆角方块，数字键 SurfaceVariant，运算符键薄荷浅底+薄荷字，等号键紫粉渐变，C 键蜜桃浅底。按下有轻微缩放+触感反馈（HapticFeedback）。

### 字体与排版
- 系统默认字体；标题 SemiBold；公式和计算结果用 `FontFamily.Monospace` 以外的数字等宽（`fontFeatureSettings = "tnum"`）。
- 页面大标题 26sp，左上角，带一个小 emoji 或图标点缀（作图 ✏️、计算器 🧮、中文转公式 🀄 换成图标也行）。
- 计算结果数字 44sp（平板 56sp），自动缩小以适应宽度。

### 动效
- 页面切换：淡入 + 轻微上移（200ms）。
- 识别标签出现：弹性缩放。
- 底部导航选中项：胶囊指示器 + 图标轻跳。
- 所有动画尊重低性能模式（关掉非必要动画）。

### 作图页布局（手机）
1. 顶部标题「方程画板」+ 右侧示例库按钮（💡）
2. 公式输入卡片：多行输入框 + 识别标签 + 上方一排符号快捷栏（x y z ² ³ √ π ^ ( ) sin cos = ;）可横向滑动
3. 「生成」大按钮 + 次要按钮「复制公式」「清空」
4. 画布卡片（未生成时显示空状态插画：用 Canvas 画一个小方 + 「输入公式，点生成看看它长什么样～」）
5. 示例库：底部弹出 ModalBottomSheet，分类：一次函数、二次函数、三角函数、圆与椭圆、3D 曲面、3D 球体，点示例只填入输入框，不自动生成。

## 14. 质量要求

- 不允许任何崩溃：解析错误、除零、NaN/Infinity、超大网格都要兜底；生成失败显示友好提示卡片。
- 所有用户可见文字为简体中文，集中放 strings.xml（可以直接写在 Kotlin 里的少量动态文案除外）。
- 代码注释用中文，关键函数写简短说明。
- 应用图标：自适应图标（vector drawable），紫粉渐变底 + 白色函数曲线和小方眼睛，不用位图。

## 15. v1.1 交互升级（对标 Desmos / GeoGebra，已实现）

- **数学键盘**（ui/components/FormulaKeypad.kt）：作图输入框获得焦点时弹出应用自带键盘，系统键盘被 `NoSoftKeyboard` 拦截；
  「123 / 函数」两页，右上角可切换系统键盘（ABC）或收起；右下角渐变「生成」键直接出图。计算器算式框同样不弹系统键盘。
  手机上键盘打开时隐藏底部导航；横屏矮屏（高度 < 520dp）按键调矮到 34dp。
- **手机布局**：画布固定在上方（键盘打开时占 34% 高度，否则 46%），输入区在下方滚动；平板/横屏为左输入右画布。
- **参数滑块**：公式里的 a b c k m n h 是参数（math/Ast.kt `Parameters`，变量槽位 6–12），按书写顺序生成滑块（-10…10，步长 0.1）。
  2D 拖动实时重画（便宜），3D 松手后重新生成并保留视角。
- **关键点**（plot2d/KeyPoints.kt）：对 y=f(x) 自动找零点、最高/最低点、与 y 轴交点、两线交点（含 x=c 竖线），
  画布上画白心彩边圆点，点击圆点或下方标签显示坐标气泡；随平移缩放重新计算。
- **显示美化**（math/Pretty.kt）：图例和坐标用 x²、√、−、· 显示；坐标去浮点误差，最多 4 位小数。
- **3D 加载动画最短展示 0.9 秒**（省电模式或同一公式重新生成时不等待），进度条按时间平滑增长、只增不减。
- 半透明卡片不加阴影（阴影会透出灰边和白块），只用 1dp 主色描边。
