package com.alloy.chat.utils

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream

/**
 * 文件工具
 */
object FileUtils {

    /**
     * 从 Uri 读取文本
     */
    fun readTextFromUri(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader().readText()
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 从 Uri 读取字节
     */
    fun readBytesFromUri(context: Context, uri: Uri): ByteArray? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes()
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 获取文件 MIME 类型
     */
    fun getMimeType(context: Context, uri: Uri): String? {
        return context.contentResolver.getType(uri)
    }

    /**
     * 获取文件名
     */
    fun getFileName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) cursor.getString(nameIndex) else null
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 获取文件大小
     */
    fun getFileSize(context: Context, uri: Uri): Long? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (sizeIndex >= 0) cursor.getLong(sizeIndex) else null
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 保存文本到缓存
     */
    fun saveTextToCache(context: Context, text: String, fileName: String): File? {
        return try {
            val file = File(context.cacheDir, fileName)
            file.writeText(text)
            file
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 保存字节到缓存
     */
    fun saveBytesToCache(context: Context, bytes: ByteArray, fileName: String): File? {
        return try {
            val file = File(context.cacheDir, fileName)
            file.writeBytes(bytes)
            file
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 清理缓存目录
     */
    fun clearCache(context: Context) {
        context.cacheDir.listFiles()?.forEach { file ->
            file.deleteRecursively()
        }
    }

    /**
     * 获取文件扩展名
     */
    fun getExtension(fileName: String): String {
        return fileName.substringAfterLast('.', "")
    }

    /**
     * 检查文件是否为图片
     */
    fun isImageFile(fileName: String): Boolean {
        val ext = getExtension(fileName).lowercase()
        return ext in listOf("jpg", "jpeg", "png", "gif", "webp", "bmp")
    }

    /**
     * 检查文件是否为文档
     */
    fun isDocumentFile(fileName: String): Boolean {
        val ext = getExtension(fileName).lowercase()
        return ext in listOf("pdf", "doc", "docx", "txt", "md", "epub")
    }
}

/**
 * 网络工具
 */
object NetworkUtils {

    /**
     * 检查网络连接
     */
    fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as android.net.ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * 检查 WiFi 连接
     */
    fun isWiFiConnected(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as android.net.ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)
    }

    /**
     * 获取 IP 地址
     */
    fun getIPAddress(): String? {
        return try {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            for (intf in interfaces) {
                for (address in intf.inetAddresses) {
                    if (!address.isLoopbackAddress && address is java.net.Inet4Address) {
                        return address.hostAddress
                    }
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 文本工具扩展
 */
object TextUtils {

    /**
     * 截断文本
     */
    fun truncate(text: String, maxLength: Int, ellipsis: String = "..."): String {
        return if (text.length <= maxLength) {
            text
        } else {
            text.take(maxLength - ellipsis.length) + ellipsis
        }
    }

    /**
     * 高亮文本
     */
    fun highlight(text: String, query: String): String {
        if (query.isEmpty()) return text
        return text.replace(query, "**$query**", ignoreCase = true)
    }

    /**
     * 计算相似度（简单版）
     */
    fun similarity(a: String, b: String): Float {
        val longer = if (a.length > b.length) a else b
        val shorter = if (a.length > b.length) b else a

        if (longer.isEmpty()) return 1.0f

        val editDistance = levenshteinDistance(longer, shorter)
        return (longer.length - editDistance) / longer.length.toFloat()
    }

    /**
     * Levenshtein 距离
     */
    private fun levenshteinDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }

        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j

        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,      // 删除
                    dp[i][j - 1] + 1,      // 插入
                    dp[i - 1][j - 1] + cost // 替换
                )
            }
        }

        return dp[a.length][b.length]
    }

    /**
     * 提取关键词（简单版）
     */
    fun extractKeywords(text: String, maxCount: Int = 5): List<String> {
        // 移除标点符号
        val cleaned = text.replace("[^\\p{L}\\p{N}\\s]".toRegex(), " ")

        // 分词
        val words = cleaned.split("\\s+".toRegex())
            .filter { it.length > 2 }
            .map { it.lowercase() }

        // 统计频率
        val frequency = words.groupingBy { it }.eachCount()

        // 返回最高频的词
        return frequency.entries
            .sortedByDescending { it.value }
            .take(maxCount)
            .map { it.key }
    }

    /**
     * 移除 Markdown 标记
     */
    fun stripMarkdown(text: String): String {
        return text
            .replace("```[^`]*```".toRegex(), "") // 代码块
            .replace("`[^`]+`".toRegex(), "") // 行内代码
            .replace("\\*\\*([^*]+)\\*\\*".toRegex(), "$1") // 粗体
            .replace("\\*([^*]+)\\*".toRegex(), "$1") // 斜体
            .replace("\\[([^]]+)\\]\\([^)]+\\)".toRegex(), "$1") // 链接
            .replace("^#+\\s+".toRegex(RegexOption.MULTILINE), "") // 标题
            .replace("^>\\s+".toRegex(RegexOption.MULTILINE), "") // 引用
            .trim()
    }

    /**
     * 统计字数（中英文）
     */
    fun countWords(text: String): Int {
        val chineseChars = text.count { it.code in 0x4E00..0x9FA5 }
        val englishWords = text.split("\\s+".toRegex())
            .count { it.any { c -> c.isLetter() && c.code < 128 } }
        return chineseChars + englishWords
    }
}

/**
 * 验证工具
 */
object ValidationUtils {

    /**
     * 验证邮箱
     */
    fun isValidEmail(email: String): Boolean {
        return android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    }

    /**
     * 验证 URL
     */
    fun isValidUrl(url: String): Boolean {
        return android.util.Patterns.WEB_URL.matcher(url).matches()
    }

    /**
     * 验证手机号（简单版）
     */
    fun isValidPhone(phone: String): Boolean {
        return phone.matches("^1[3-9]\\d{9}$".toRegex())
    }

    /**
     * 验证 API Key 格式
     */
    fun isValidApiKey(key: String): Boolean {
        return key.length >= 20 && key.all { it.isLetterOrDigit() || it == '-' || it == '_' }
    }
}
