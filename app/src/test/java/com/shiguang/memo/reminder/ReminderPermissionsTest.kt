package com.shiguang.memo.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 提醒送达相关纯逻辑的回归测试。
 * 不碰 Context / Android 运行时，只测品牌识别、厂商排障文案与自检结果筛选。
 */
class ReminderPermissionsTest {

    private fun item(
        key: String,
        ok: Boolean,
        severity: CheckSeverity = CheckSeverity.CRITICAL
    ) = PermissionCheck(
        key = key,
        title = key,
        detail = "",
        ok = ok,
        severity = severity,
        fixLabel = "去开启"
    )

    /* ---------- 厂商品牌识别 ---------- */

    @Test
    fun brandsAreRecognizedFromManufacturerOrBrand() {
        assertEquals(OemBrand.XIAOMI, OemGuide.brandOf("Xiaomi", "Redmi"))
        assertEquals(OemBrand.XIAOMI, OemGuide.brandOf("unknown", "POCO"))
        assertEquals(OemBrand.XIAOMI, OemGuide.brandOf("Xiaomi", ""))
        assertEquals(OemBrand.HUAWEI, OemGuide.brandOf("HUAWEI", "Honor"))
        assertEquals(OemBrand.HUAWEI, OemGuide.brandOf("unknown", "harmony"))
        assertEquals(OemBrand.OPPO, OemGuide.brandOf("OPPO", ""))
        assertEquals(OemBrand.OPPO, OemGuide.brandOf("realme", ""))
        assertEquals(OemBrand.VIVO, OemGuide.brandOf("vivo", "iQOO"))
        assertEquals(OemBrand.SAMSUNG, OemGuide.brandOf("samsung", ""))
        assertEquals(OemBrand.GENERIC, OemGuide.brandOf("Google", "Pixel"))
        assertEquals(OemBrand.GENERIC, OemGuide.brandOf("", ""))
    }

    @Test
    fun onePlusWinsOverGenericColorOsMatch() {
        // 一加现在用 ColorOS，但优先识别成 ONEPLUS，给出对应步骤
        assertEquals(OemBrand.ONEPLUS, OemGuide.brandOf("OnePlus", "coloros"))
    }

    @Test
    fun brandDetectionIsCaseInsensitive() {
        assertEquals(OemBrand.XIAOMI, OemGuide.brandOf("XIAOMI", "MIUI"))
        assertEquals(OemBrand.SAMSUNG, OemGuide.brandOf("SamSung", ""))
    }

    /* ---------- 厂商排障步骤 ---------- */

    @Test
    fun everyBrandHasSpecificAndCommonSteps() {
        OemBrand.entries.forEach { brand ->
            val steps = OemGuide.steps(brand)
            assertTrue("$brand 应至少有 5 条步骤", steps.size >= 5)
            assertTrue("$brand 步骤不能为空", steps.all { it.isNotBlank() })
            assertTrue(
                "$brand 必须包含电池优化白名单说明",
                steps.any { it.contains("电池优化白名单") }
            )
            assertTrue(
                "$brand 必须提醒不要强行停止",
                steps.any { it.contains("强行停止") }
            )
        }
    }

    @Test
    fun labelCoversAllBrands() {
        OemBrand.entries.forEach {
            assertTrue(OemGuide.brandLabel(it).isNotBlank())
        }
    }

    /* ---------- 自检结果筛选 ---------- */

    @Test
    fun onlyCriticalFailuresBlockReminders() {
        val items = listOf(
            item("notifications", ok = false),
            item("channel", ok = true),
            item("full_screen", ok = false, severity = CheckSeverity.RECOMMEND),
            item("autostart", ok = true, severity = CheckSeverity.INFO),
            item("battery", ok = false)
        )
        val blocking = ReminderHealth.blockingOf(items)
        assertEquals(listOf("notifications", "battery"), blocking.map { it.key })
    }

    @Test
    fun allReadyMeansNoBlockingIssues() {
        val items = listOf(
            item("notifications", ok = true),
            item("channel", ok = true),
            item("exact_alarm", ok = true)
        )
        assertTrue(ReminderHealth.blockingOf(items).isEmpty())
    }

    @Test
    fun infoItemsNeverBlockEvenWhenMarkedNotOk() {
        val items = listOf(item("autostart", ok = false, severity = CheckSeverity.INFO))
        assertTrue(ReminderHealth.blockingOf(items).isEmpty())
    }

    @Test
    fun recommendItemsDoNotBlockButAreStillVisible() {
        val items = listOf(item("full_screen", ok = false, severity = CheckSeverity.RECOMMEND))
        assertTrue(ReminderHealth.blockingOf(items).isEmpty())
        assertFalse(items.single().ok)
    }

    @Test
    fun blockingOfEmptyListIsEmpty() {
        assertTrue(ReminderHealth.blockingOf(emptyList()).isEmpty())
    }
}
