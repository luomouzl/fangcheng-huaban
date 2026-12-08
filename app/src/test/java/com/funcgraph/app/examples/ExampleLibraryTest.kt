package com.funcgraph.app.examples

import com.funcgraph.app.math.Classifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleLibraryTest {
    @Test
    fun everyExampleParsesAndCanBePlotted() {
        assertTrue("示例数量应不少于 60 个", ExampleLibrary.all.size >= 60)
        for (example in ExampleLibrary.all) {
            val classification = try {
                Classifier.classify(example.formula)
            } catch (error: Exception) {
                throw AssertionError("示例「${example.title}」${example.formula} 解析失败：${error.message}", error)
            }
            assertTrue("示例「${example.title}」不能作图", classification.canPlot)
            val expect3D = example.category == ExampleLibrary.SURFACE || example.category == ExampleLibrary.SOLID
            assertEquals("示例「${example.title}」2D/3D 分类不对", expect3D, classification.is3D)
            assertTrue("示例「${example.title}」分类不存在", example.category in ExampleLibrary.categories)
        }
        // 同一分类里标题不重复（列表 key 用到）
        val keys = ExampleLibrary.all.map { "${it.category}|${it.title}" }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun parameterExamplesProduceSliders() {
        for (example in ExampleLibrary.all.filter { it.category == ExampleLibrary.EXPLORE }) {
            assertTrue("「${example.title}」应该有滑块", Classifier.classify(example.formula).parameters.isNotEmpty())
        }
    }

    @Test
    fun searchByTitleTagFormulaAndCategory() {
        assertTrue(ExampleLibrary.search("爱心").any { it.title == "爱心" })
        assertTrue(ExampleLibrary.search("甜甜圈").any { it.category == ExampleLibrary.SOLID })
        assertTrue(ExampleLibrary.search("抛物线").size >= 5)
        // x^2 能搜到 x²，空格忽略
        assertTrue(ExampleLibrary.search("y = x^2").any { it.formula == "y=x²" })
        // 多个词同时满足
        val both = ExampleLibrary.search("双曲线 反比例")
        assertTrue(both.size >= 3 && both.none { it.category == ExampleLibrary.TRIG })
        assertTrue(ExampleLibrary.search("", ExampleLibrary.TRIG).all { it.category == ExampleLibrary.TRIG })
        assertTrue(ExampleLibrary.search("完全不存在的词xyz").isEmpty())
    }
}
