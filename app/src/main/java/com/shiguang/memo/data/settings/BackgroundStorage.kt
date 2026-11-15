package com.shiguang.memo.data.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * 自定义背景照片的存储。
 *
 * 选图后先按比例压缩到最长边 1600px 的 JPEG 再存进应用私有目录：
 * 1. 不依赖 content:// 的持久权限，重启、换机都不会失效；
 * 2. 体积可控（通常几百 KB），可以直接塞进备份文件一起带走；
 * 3. 备份/恢复走同一份文件，逻辑单一。
 */
object BackgroundStorage {

    private const val MAX_SIDE = 1600
    private const val JPEG_QUALITY = 82

    fun file(context: Context): File =
        File(File(context.filesDir, "backgrounds").apply { mkdirs() }, "background.jpg")

    /** 从相册选中的 Uri 压缩保存，返回私有文件绝对路径；失败返回 null */
    fun saveFromUri(context: Context, uri: Uri): String? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val longest = max(bounds.outWidth, bounds.outHeight)
            if (longest <= 0) return null
            val sample = ((longest + MAX_SIDE - 1) / MAX_SIDE).coerceAtLeast(1)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            val out = file(context)
            FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            bitmap.recycle()
            out.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    /** 备份用：把当前背景图读成 Base64 */
    fun encode(context: Context): String? = try {
        val f = file(context)
        if (!f.exists() || f.length() <= 0) null
        else Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }

    /** 恢复用：把 Base64 写回私有目录，返回绝对路径 */
    fun restore(context: Context, base64: String): String? {
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            if (bytes.isEmpty()) return null
            val out = file(context)
            FileOutputStream(out).use { it.write(bytes) }
            out.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun clear(context: Context) {
        runCatching { file(context).delete() }
    }
}
