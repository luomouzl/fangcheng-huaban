package com.funcgraph.app.examples

import com.funcgraph.app.math.SymbolCodec

/**
 * 示例库：纯 Kotlin 数据，方便单元测试逐条检查都能解析、能作图。
 * title 是给学生看的名字，tags 是搜索用的同义词（比如「抛物线」「开口」），
 * viewWidth 不为空时，生成该示例用这个 x 方向视野宽度（默认 20），小图形不会小到看不清。
 */
data class Example(
    val title: String,
    val formula: String,
    val category: String,
    val tags: String = "",
    val viewWidth: Double? = null
)

object ExampleLibrary {
    const val LINEAR = "一次函数"
    const val QUADRATIC = "二次函数"
    const val INVERSE = "反比例与幂函数"
    const val EXPONENTIAL = "指数与对数"
    const val TRIG = "三角函数"
    const val CONIC = "圆与圆锥曲线"
    const val EXPLORE = "参数探究"
    const val FUN = "趣味图形"
    const val SURFACE = "3D 曲面"
    const val SOLID = "3D 立体"

    val categories = listOf(LINEAR, QUADRATIC, INVERSE, EXPONENTIAL, TRIG, CONIC, EXPLORE, FUN, SURFACE, SOLID)

    val all: List<Example> = listOf(
        // 一次函数（初二）
        Example("正比例函数", "y=2x", LINEAR, "正比例 直线 过原点 初二"),
        Example("一次函数", "y=2x+1", LINEAR, "直线 斜率 截距 初二"),
        Example("k<0 时递减", "y=−x+3", LINEAR, "直线 递减 斜率为负"),
        Example("两直线交点", "y=2x+1; y=−x+4", LINEAR, "交点 二元一次方程组 联立"),
        Example("平行直线", "y=2x; y=2x+3; y=2x−2", LINEAR, "平行 斜率相同"),
        Example("互相垂直", "y=2x; y=−0.5x+3", LINEAR, "垂直 斜率乘积 -1"),
        Example("竖直线和水平线", "x=3; y=2", LINEAR, "竖线 横线 平行于坐标轴"),
        Example("一次函数与竖线", "y=−x+3; x=2", LINEAR, "交点 竖线"),

        // 二次函数（初三）
        Example("最简单的抛物线", "y=x²", QUADRATIC, "抛物线 开口向上 顶点 原点 初三"),
        Example("一般式", "y=x²−2x−3", QUADRATIC, "抛物线 零点 根 顶点 对称轴 一般式"),
        Example("开口向下", "y=−x²+4", QUADRATIC, "抛物线 开口向下 最大值"),
        Example("交点式", "y=(x−1)(x−5)", QUADRATIC, "抛物线 两根式 交点式 零点"),
        Example("开口大小比较", "y=x²; y=2x²; y=0.5x²", QUADRATIC, "抛物线 开口 宽窄 a 的作用"),
        Example("抛物线与直线", "y=x²−4; y=x+2", QUADRATIC, "交点 联立 一元二次方程"),
        Example("没有实数根", "y=x²+2x+3", QUADRATIC, "判别式 小于 0 无实根"),
        Example("平移", "y=x²; y=(x−3)²; y=x²+2", QUADRATIC, "平移 左加右减 上加下减"),

        // 反比例与幂函数
        Example("反比例函数", "y=6/x", INVERSE, "双曲线 反比例 初二 渐近线"),
        Example("k<0 的反比例", "y=−6/x", INVERSE, "双曲线 二四象限"),
        Example("反比例与直线", "y=4/x; y=x", INVERSE, "交点 双曲线 直线"),
        Example("平方根函数", "y=√x", INVERSE, "根号 幂函数 定义域"),
        Example("立方函数", "y=x³", INVERSE, "三次 幂函数 奇函数"),
        Example("三次函数", "y=x³−3x", INVERSE, "极值 最高点 最低点 三次"),
        Example("绝对值函数", "y=|x|", INVERSE, "绝对值 V 字形 偶函数"),
        Example("绝对值平移", "y=|x−2|+1", INVERSE, "绝对值 平移 最低点"),

        // 指数与对数（高一）
        Example("指数增长", "y=2^x", EXPONENTIAL, "指数 增长 高一"),
        Example("指数衰减", "y=0.5^x", EXPONENTIAL, "指数 衰减 半衰期"),
        Example("自然指数", "y=e^x", EXPONENTIAL, "e 指数 自然常数"),
        Example("自然对数", "y=ln x", EXPONENTIAL, "对数 ln 定义域"),
        Example("常用对数", "y=log(x)", EXPONENTIAL, "对数 lg log10"),
        Example("互为反函数", "y=2^x; y=log2(x); y=x", EXPONENTIAL, "反函数 关于 y=x 对称"),
        Example("阻尼振动", "y=e^(−0.2x)·sin(3x)", EXPONENTIAL, "衰减 振动 物理 弹簧"),

        // 三角函数（初三 / 高一）
        Example("正弦曲线", "y=sin x", TRIG, "正弦 sin 波 周期"),
        Example("正弦与余弦", "y=sin x; y=cos x", TRIG, "余弦 cos 相位 平移"),
        Example("正切曲线", "y=tan x", TRIG, "正切 tan 渐近线"),
        Example("振幅变大", "y=sin x; y=3sin x", TRIG, "振幅 A"),
        Example("周期变短", "y=sin x; y=sin(2x)", TRIG, "周期 ω 频率"),
        Example("相位平移", "y=sin x; y=sin(x−π/3)", TRIG, "相位 φ 平移"),
        Example("辅助角公式", "y=sin x+cos x", TRIG, "合并 √2 sin(x+π/4)"),
        Example("锯齿波（傅里叶）", "y=sin x+sin(2x)/2+sin(3x)/3+sin(4x)/4", TRIG, "傅里叶 叠加 锯齿"),

        // 圆与圆锥曲线（初三 / 高二）
        Example("圆", "x²+y²=9", CONIC, "圆 半径 圆心 原点"),
        Example("不在原点的圆", "(x−2)²+(y+1)²=4", CONIC, "圆 标准方程 圆心"),
        Example("椭圆", "x²/9+y²/4=1", CONIC, "椭圆 长轴 短轴 高二"),
        Example("双曲线", "x²/4−y²/9=1", CONIC, "双曲线 渐近线 高二"),
        Example("抛物线（横向）", "y²=4x", CONIC, "抛物线 焦点 准线"),
        Example("圆与直线", "x²+y²=25; y=x+1", CONIC, "交点 相交 相切 相离"),
        Example("同心圆", "x²+y²=4; x²+y²=9; x²+y²=16", CONIC, "同心圆 半径"),

        // 参数探究（拖动滑块看变化）
        Example("k 和 b 的作用", "y=kx+b", EXPLORE, "滑块 斜率 截距 一次函数 参数"),
        Example("顶点式", "y=a(x−h)²+k", EXPLORE, "滑块 顶点 抛物线 平移 参数"),
        Example("一般式 abc", "y=ax²+bx+c", EXPLORE, "滑块 判别式 开口 二次 参数"),
        Example("反比例 k", "y=k/x", EXPLORE, "滑块 反比例 双曲线 参数"),
        Example("正弦型函数", "y=a·sin(b·x+c)", EXPLORE, "滑块 振幅 周期 相位 参数"),
        Example("指数底数", "y=a^x", EXPLORE, "滑块 指数 底数 参数"),
        Example("移动的圆", "(x−a)²+(y−b)²=4", EXPLORE, "滑块 圆心 参数"),
        Example("椭圆形状", "x²/a²+y²/b²=1", EXPLORE, "滑块 椭圆 长短轴 参数"),

        // 趣味图形
        Example("爱心", "(x²+y²−1)³=x²y³", FUN, "心形 爱心 表白 趣味", viewWidth = 4.0),
        Example("四叶草", "(x²+y²)³=4x²y²", FUN, "玫瑰线 四叶 花 趣味", viewWidth = 3.0),
        Example("无穷符号（双纽线）", "(x²+y²)²=2(x²−y²)", FUN, "双纽线 无穷 8 字 趣味", viewWidth = 4.0),
        Example("星形线", "abs(x)^(2/3)+abs(y)^(2/3)=1", FUN, "星星 星形 趣味", viewWidth = 3.0),
        Example("笛卡尔叶形线", "x³+y³=3xy", FUN, "叶子 笛卡尔 趣味", viewWidth = 8.0),
        Example("方波", "y=sign(sin x)", FUN, "方波 电路 信号 趣味"),
        Example("楼梯", "y=floor(x)", FUN, "取整 台阶 楼梯 趣味"),
        Example("锯齿", "y=x−floor(x)", FUN, "小数部分 锯齿 趣味"),
        Example("心电图", "y=sin(5x)·e^(−x²/4)·3", FUN, "波包 心跳 趣味"),

        // 3D 曲面
        Example("马鞍面", "z=x²−y²", SURFACE, "马鞍 薯片 双曲抛物面 3D"),
        Example("碗（抛物面）", "z=(x²+y²)/4", SURFACE, "碗 抛物面 3D"),
        Example("鸡蛋托", "sin(x)cos(y)", SURFACE, "波浪 鸡蛋托 3D"),
        Example("水波涟漪", "z=2cos(√(x²+y²))", SURFACE, "涟漪 水波 同心 3D"),
        Example("山峰", "z=4e^(−(x²+y²)/4)", SURFACE, "山 高斯 钟形 3D"),
        Example("圆锥面", "z=√(x²+y²)", SURFACE, "圆锥 漏斗 3D"),
        Example("波浪面", "z=sin(x)+cos(y)", SURFACE, "波浪 海面 3D"),
        Example("会动的曲面", "z=a·sin(x)+b·cos(y)", SURFACE, "滑块 参数 3D 波浪"),

        // 3D 立体
        Example("球", "x²+y²+z²=9", SOLID, "球 球面 3D"),
        Example("椭球", "x²/16+y²/4+z²/9=1", SOLID, "椭球 鸡蛋 3D"),
        Example("甜甜圈（圆环）", "(√(x²+y²)−3)²+z²=1", SOLID, "圆环 甜甜圈 救生圈 环面 3D"),
        Example("单叶双曲面", "x²+y²−z²=1", SOLID, "双曲面 冷却塔 3D"),
        Example("双叶双曲面", "x²+y²−z²=−1", SOLID, "双曲面 两片 3D"),
        Example("圆锥（两头）", "x²+y²=z²", SOLID, "圆锥 沙漏 3D"),
        Example("两个球", "x²+y²+z²=4; (x−3)²+y²+z²=4", SOLID, "两个球 相交 3D")
    )

    /** 搜索：标题、分类、关键词、公式都能匹配；x^2 也能搜到 x²，空格和大小写忽略。 */
    fun search(query: String, category: String? = null): List<Example> {
        val words = normalize(query).split(' ').filter { it.isNotEmpty() }
        return all.filter { example ->
            (category == null || example.category == category) && words.all { word ->
                val haystack = normalize("${example.title} ${example.category} ${example.tags} ${example.formula}")
                haystack.replace(" ", "").contains(word)
            }
        }
    }

    private fun normalize(text: String): String = SymbolCodec.decode(text).lowercase()
        .replace("²", "^2").replace("³", "^3").replace('−', '-').replace('×', '*').replace('·', '*')
        .replace("　", " ").replace(Regex("\\s+"), " ").trim()
}
