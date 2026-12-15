package gr.bibles.oldtestament.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import gr.bibles.oldtestament.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val sha256Url: String?
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val progressPercent: Int) : UpdateState
    data class ReadyToInstall(val apkFile: File) : UpdateState
    data class Error(val message: String) : UpdateState
}

class AppUpdater(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    fun checkForUpdate(repoSlug: String): Flow<UpdateState> = flow {
        val cleanRepo = repoSlug.trim().removePrefix("https://github.com/").trim('/')
        if (cleanRepo.isBlank() || !cleanRepo.contains('/')) {
            emit(UpdateState.Error("Δεν έχει οριστεί έγκυρο GitHub repository (μορφή: owner/repo)."))
            return@flow
        }

        emit(UpdateState.Checking)
        val req = Request.Builder()
            .url("https://api.github.com/repos/$cleanRepo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "OldTestamentAndroid/${BuildConfig.VERSION_NAME}")
            .build()

        val response = client.newCall(req).execute()
        response.use { resp ->
            if (resp.code == 404) {
                emit(UpdateState.Error("Δεν βρέθηκε δημοσιευμένο release στο $cleanRepo."))
                return@flow
            }
            if (!resp.isSuccessful) {
                emit(UpdateState.Error("Αποτυχία ελέγχου (HTTP ${resp.code})."))
                return@flow
            }

            val bodyStr = resp.body?.string().orEmpty()
            val json = JSONObject(bodyStr)
            val tagName = json.optString("tag_name", "")
            val remoteVersion = tagName.removePrefix("v").removePrefix("V").trim()
            val releaseNotes = json.optString("body", "").trim()
            val assets = json.optJSONArray("assets")

            var apkUrl: String? = null
            var apkName = "update.apk"
            var apkSize = 0L
            var shaUrl: String? = null

            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && apkUrl == null) {
                        apkUrl = url
                        apkName = name
                        apkSize = asset.optLong("size", 0L)
                    } else if (name.endsWith(".sha256", ignoreCase = true)) {
                        shaUrl = url
                    }
                }
            }

            if (apkUrl.isNullOrBlank()) {
                emit(UpdateState.Error("Το τελευταίο release ($tagName) δεν περιέχει αρχείο APK."))
                return@flow
            }

            if (isNewerVersion(remoteVersion, BuildConfig.VERSION_NAME)) {
                emit(
                    UpdateState.Available(
                        ReleaseInfo(
                            tagName = tagName,
                            versionName = remoteVersion,
                            releaseNotes = releaseNotes,
                            apkDownloadUrl = apkUrl,
                            apkFileName = apkName,
                            apkSizeBytes = apkSize,
                            sha256Url = shaUrl
                        )
                    )
                )
            } else {
                emit(UpdateState.UpToDate)
            }
        }
    }.flowOn(Dispatchers.IO)

    fun downloadAndVerify(release: ReleaseInfo): Flow<UpdateState> = flow {
        emit(UpdateState.Downloading(0))

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(updatesDir, "update.apk")
        if (apkFile.exists()) apkFile.delete()

        val expectedSha = release.sha256Url?.let { fetchExpectedSha256(it, release.apkFileName) }

        val req = Request.Builder()
            .url(release.apkDownloadUrl)
            .header("User-Agent", "OldTestamentAndroid/${BuildConfig.VERSION_NAME}")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                emit(UpdateState.Error("Αποτυχία λήψης APK (HTTP ${resp.code})."))
                return@flow
            }
            val body = resp.body ?: run {
                emit(UpdateState.Error("Κενή απόκριση κατά τη λήψη APK."))
                return@flow
            }
            val total = body.contentLength().takeIf { it > 0 } ?: release.apkSizeBytes
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastPercent = -1

            body.byteStream().use { input ->
                apkFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPercent) {
                                lastPercent = pct
                                emit(UpdateState.Downloading(pct))
                            }
                        }
                    }
                }
            }

            if (expectedSha != null) {
                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    apkFile.delete()
                    emit(UpdateState.Error("Αποτυχία επαλήθευσης ακεραιότητας (SHA-256 mismatch)."))
                    return@flow
                }
            }
        }

        emit(UpdateState.ReadyToInstall(apkFile))
    }.flowOn(Dispatchers.IO)

    private fun fetchExpectedSha256(url: String, targetFileName: String): String? {
        return runCatching {
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val text = resp.body?.string().orEmpty()
                val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
                val matchingLine = lines.firstOrNull { it.contains(targetFileName) } ?: lines.firstOrNull()
                matchingLine?.split(Regex("\\s+"))?.firstOrNull()?.takeIf { it.length == 64 }
            }
        }.getOrNull()
    }

    fun installApk(apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }

        val sessionLaunched = runCatching {
            val packageInstaller = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setAppPackageName(context.packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }
            val sessionId = packageInstaller.createSession(params)
            val session = packageInstaller.openSession(sessionId)
            session.use { activeSession ->
                activeSession.openWrite("base.apk", 0, apkFile.length()).use { out ->
                    apkFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                    activeSession.fsync(out)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_MUTABLE
                    } else {
                        0
                    }
                val callbackIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    Intent(context, UpdateInstallReceiver::class.java),
                    flags
                )
                activeSession.commit(callbackIntent.intentSender)
            }
            true
        }.getOrDefault(false)

        if (sessionLaunched) return true

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }

    companion object {
        fun isNewerVersion(remote: String, current: String): Boolean {
            val rParts = remote.split('.', '-', '+').mapNotNull { it.toIntOrNull() }
            val cParts = current.split('.', '-', '+').mapNotNull { it.toIntOrNull() }
            val maxLen = maxOf(rParts.size, cParts.size)
            for (i in 0 until maxLen) {
                val r = rParts.getOrElse(i) { 0 }
                val c = cParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        }
    }
}
