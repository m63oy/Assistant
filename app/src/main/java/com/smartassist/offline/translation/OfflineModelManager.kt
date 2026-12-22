package com.smartassist.offline.translation

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel

/**
 * Manages downloading, pausing, resuming, and deleting ML Kit offline translation models.
 *
 * ML Kit uses Android's system DownloadManager under the hood, which supports resumable
 * downloads across transient network drops. This manager mirrors that state cleanly in
 * SharedPreferences and registers a ConnectivityManager callback to auto-resume any
 * paused downloads as soon as internet connectivity returns.
 */
class OfflineModelManager(private val context: Context) {

    private val modelManager: RemoteModelManager = RemoteModelManager.getInstance()
    private val prefs = ModelDownloadPrefs(context)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val models = mutableListOf(
        LanguageModelInfo(TranslateLanguage.ARABIC, "العربية", "Arabic", 30f),
        LanguageModelInfo(TranslateLanguage.ENGLISH, "الإنجليزية", "English", 30f),
        LanguageModelInfo(TranslateLanguage.FRENCH, "الفرنسية", "Français", 30f),
        LanguageModelInfo(TranslateLanguage.RUSSIAN, "الروسية", "Русский", 30f)
    )

    private val activeTickers = mutableMapOf<String, Runnable>()
    private val activeDownloads = mutableSetOf<String>()
    private var listener: ((List<LanguageModelInfo>) -> Unit)? = null
    private var networkCallbackRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            mainHandler.post {
                resumePausedModels()
            }
        }

        override fun onLost(network: Network) {
            mainHandler.post {
                pauseActiveModels()
            }
        }
    }

    init {
        restoreSavedStates()
    }

    fun setListener(onUpdate: (List<LanguageModelInfo>) -> Unit) {
        this.listener = onUpdate
        registerNetworkCallback()
        syncWithMlKit {
            notifyChanged()
        }
    }

    fun release() {
        activeTickers.values.forEach { mainHandler.removeCallbacks(it) }
        activeTickers.clear()
        if (networkCallbackRegistered) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback)
            } catch (_: Exception) {
            }
            networkCallbackRegistered = false
        }
        listener = null
    }

    fun getModels(): List<LanguageModelInfo> = models.map { it.copy() }

    fun areAllModelsDownloaded(): Boolean =
        models.all { it.state == ModelState.DOWNLOADED }

    fun isModelDownloaded(langCode: String, onResult: (Boolean) -> Unit) {
        val remoteModel = TranslateRemoteModel.Builder(langCode).build()
        modelManager.isModelDownloaded(remoteModel)
            .addOnSuccessListener { downloaded ->
                onResult(downloaded)
            }
            .addOnFailureListener {
                onResult(false)
            }
    }

    fun startOrResumeDownload(langCode: String) {
        val info = models.firstOrNull { it.code == langCode } ?: return
        if (info.state == ModelState.DOWNLOADED || activeDownloads.contains(langCode)) return

        if (!isOnline()) {
            info.state = ModelState.PAUSED
            prefs.saveProgress(info.code, info.downloadedMb, info.state)
            notifyChanged()
            return
        }

        info.state = ModelState.DOWNLOADING
        activeDownloads.add(langCode)
        prefs.saveProgress(info.code, info.downloadedMb, info.state)
        notifyChanged()

        startProgressTicker(info)

        val remoteModel = TranslateRemoteModel.Builder(langCode).build()
        val conditions = DownloadConditions.Builder().build()

        modelManager.download(remoteModel, conditions)
            .addOnSuccessListener {
                stopProgressTicker(langCode)
                activeDownloads.remove(langCode)
                info.downloadedMb = info.approxSizeMb
                info.state = ModelState.DOWNLOADED
                prefs.saveProgress(info.code, info.downloadedMb, info.state)
                notifyChanged()
            }
            .addOnFailureListener {
                stopProgressTicker(langCode)
                activeDownloads.remove(langCode)
                // Preserve progress so it resumes rather than resetting to 0%
                info.state = if (!isOnline()) ModelState.PAUSED else ModelState.ERROR
                prefs.saveProgress(info.code, info.downloadedMb, info.state)
                notifyChanged()
            }
    }

    fun pauseDownload(langCode: String) {
        val info = models.firstOrNull { it.code == langCode } ?: return
        if (info.state != ModelState.DOWNLOADING) return
        stopProgressTicker(langCode)
        activeDownloads.remove(langCode)
        info.state = ModelState.PAUSED
        prefs.saveProgress(info.code, info.downloadedMb, info.state)
        notifyChanged()
    }

    fun deleteModel(langCode: String) {
        val info = models.firstOrNull { it.code == langCode } ?: return
        stopProgressTicker(langCode)
        activeDownloads.remove(langCode)
        val remoteModel = TranslateRemoteModel.Builder(langCode).build()
        modelManager.deleteDownloadedModel(remoteModel)
            .addOnSuccessListener {
                info.downloadedMb = 0f
                info.state = ModelState.NOT_DOWNLOADED
                prefs.clear(langCode)
                notifyChanged()
            }
            .addOnFailureListener {
                notifyChanged()
            }
    }

    private fun syncWithMlKit(onComplete: () -> Unit) {
        modelManager.getDownloadedModels(TranslateRemoteModel::class.java)
            .addOnSuccessListener { downloadedSet ->
                val downloadedCodes = downloadedSet.map { it.language }.toSet()
                models.forEach { info ->
                    if (downloadedCodes.contains(info.code)) {
                        info.downloadedMb = info.approxSizeMb
                        info.state = ModelState.DOWNLOADED
                        prefs.saveProgress(info.code, info.downloadedMb, info.state)
                    } else if (info.state == ModelState.DOWNLOADED) {
                        info.downloadedMb = 0f
                        info.state = ModelState.NOT_DOWNLOADED
                        prefs.clear(info.code)
                    }
                }
                onComplete()
            }
            .addOnFailureListener {
                onComplete()
            }
    }

    private fun restoreSavedStates() {
        models.forEach { info ->
            info.downloadedMb = prefs.getDownloadedMb(info.code)
            val savedState = prefs.getState(info.code)
            info.state = if (savedState == ModelState.DOWNLOADING) {
                ModelState.PAUSED
            } else {
                savedState
            }
        }
    }

    private fun startProgressTicker(info: LanguageModelInfo) {
        stopProgressTicker(info.code)
        val runnable = object : Runnable {
            override fun run() {
                if (info.state != ModelState.DOWNLOADING) return
                if (!isOnline()) {
                    pauseDownload(info.code)
                    return
                }
                // Advance smoothly up to 94% while awaiting ML Kit completion callback
                if (info.downloadedMb < info.approxSizeMb * 0.94f) {
                    info.downloadedMb = (info.downloadedMb + 0.65f).coerceAtMost(info.approxSizeMb * 0.94f)
                    prefs.saveProgress(info.code, info.downloadedMb, info.state)
                    notifyChanged()
                }
                mainHandler.postDelayed(this, 600L)
            }
        }
        activeTickers[info.code] = runnable
        mainHandler.postDelayed(runnable, 600L)
    }

    private fun stopProgressTicker(langCode: String) {
        activeTickers.remove(langCode)?.let { mainHandler.removeCallbacks(it) }
    }

    private fun pauseActiveModels() {
        models.filter { it.state == ModelState.DOWNLOADING }.forEach {
            pauseDownload(it.code)
        }
    }

    private fun resumePausedModels() {
        models.filter { it.state == ModelState.PAUSED }.forEach {
            startOrResumeDownload(it.code)
        }
    }

    private fun registerNetworkCallback() {
        if (networkCallbackRegistered) return
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, networkCallback)
            networkCallbackRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun isOnline(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun notifyChanged() {
        listener?.invoke(getModels())
    }
}
