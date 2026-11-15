package com.shiguang.memo.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** 针对「导入不可信文件」的防御性测试：覆盖导入会先清空本机数据，误放行代价很大 */
class BackupCodecValidationTest {

    private fun expectRejected(json: String) {
        try {
            BackupCodec.decode(json)
            fail("应该拒绝这份文件：$json")
        } catch (e: BackupException) {
            assertTrue(e.message!!.isNotBlank())
        }
    }

    @Test
    fun `a foreign app cannot pass by faking only the format field`() {
        expectRejected("""{"app":"com.other.app","format":"shiguang-memo-backup","notes":[]}""")
    }

    @Test
    fun `a foreign format cannot pass by faking only the app field`() {
        expectRejected("""{"app":"com.shiguang.memo","format":"some-other-backup","notes":[]}""")
    }

    @Test
    fun `a file with neither identifier is rejected`() {
        expectRejected("""{"notes":[]}""")
        expectRejected("""{"app":"","format":"","notes":[]}""")
    }

    @Test
    fun `old backups missing one identifier are still accepted`() {
        val onlyFormat = BackupCodec.decode(
            """{"format":"shiguang-memo-backup","notes":[{"id":"a","title":"旧"}]}"""
        )
        assertEquals("旧", onlyFormat.notes[0].note.title)
        val onlyApp = BackupCodec.decode(
            """{"app":"com.shiguang.memo","notes":[]}"""
        )
        assertTrue(onlyApp.notes.isEmpty())
    }

    @Test
    fun `notes key present but not an array is rejected`() {
        expectRejected("""{"app":"com.shiguang.memo","format":"shiguang-memo-backup","notes":null}""")
        expectRejected("""{"app":"com.shiguang.memo","format":"shiguang-memo-backup","notes":{}}""")
        expectRejected("""{"app":"com.shiguang.memo","format":"shiguang-memo-backup","notes":"oops"}""")
    }

    @Test
    fun `invalid or oversized schema versions are rejected`() {
        val prefix = """"app":"com.shiguang.memo","format":"shiguang-memo-backup","""
        expectRejected("""{${prefix}"schemaVersion":-1,"notes":[]}""")
        expectRejected("""{${prefix}"schemaVersion":0,"notes":[]}""")
        expectRejected("""{${prefix}"schemaVersion":9999999999999,"notes":[]}""")
    }

    @Test
    fun `numeric string schema versions still parse`() {
        val decoded = BackupCodec.decode(
            """{"app":"com.shiguang.memo","format":"shiguang-memo-backup","schemaVersion":"2","notes":[]}"""
        )
        assertEquals(2, decoded.schemaVersion)
        val broken = BackupCodec.decode(
            """{"app":"com.shiguang.memo","format":"shiguang-memo-backup","schemaVersion":"abc","notes":[]}"""
        )
        assertEquals(1, broken.schemaVersion)
    }

    @Test
    fun `an empty but well formed backup is allowed for merge`() {
        val decoded = BackupCodec.decode(
            """{"app":"com.shiguang.memo","format":"shiguang-memo-backup","schemaVersion":3,"notes":[]}"""
        )
        assertTrue(decoded.notes.isEmpty())
        assertTrue(decoded.categories.isEmpty())
    }
}
