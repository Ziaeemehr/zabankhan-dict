package com.ziaee.zabankhan.dict

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class PackStatus(private val lang: LanguageSpec) {
    var main by mutableStateOf<DictionaryDownload?>(null)
    var definitions by mutableStateOf<DictionaryDownload?>(null)
    var progress by mutableStateOf<Float?>(null)
    var failure by mutableStateOf<Int?>(null)
    var queued by mutableStateOf(false)
    var job by mutableStateOf<Job?>(null)
    // The automatic copy from the Zabankhan app; the start page stays quiet about it.
    var adopting by mutableStateOf(false)

    val busy get() = job != null
    val hasDefinitions get() = lang.monolingualPackId != null
    val loaded get() = main != null && (!hasDefinitions || definitions != null)
    val bilingualReady get() = main?.complete == true
    val ready get() = lang.isOfflineReady(main, definitions)
    val canUpgrade get() = main?.let { it.complete && !it.supportsPersianSearch } == true
}

internal class OfflinePacks(private val dictionary: OwnDictionary, private val scope: CoroutineScope) {
    private val packs = Languages.learnable.associateWith(::PackStatus)
    // OwnDictionary holds one mutex across a complete download. Queue whole jobs, including native definitions.
    private val queue = Mutex()

    operator fun get(lang: LanguageSpec): PackStatus = packs.getValue(lang)

    suspend fun loadStatuses() {
        for ((lang, pack) in packs) {
            queue.withLock {
                if (!pack.loaded && !pack.busy) refresh(lang, pack, R.string.offline_failed)
            }
        }
    }

    fun adopt(lang: LanguageSpec) {
        val status = get(lang)
        if (status.ready || status.busy) return
        status.adopting = true
        run(lang, R.string.offline_failed) { pack ->
            if (!pack.loaded) refresh(lang, pack, R.string.offline_failed)
            if (!pack.ready) dictionary.adoptPeerPacks(lang, includeBilingual = !pack.bilingualReady) { done, total ->
                pack.progress = packProgress(0, 1, done, total)
            }
        }
    }

    fun download(lang: LanguageSpec, upgrade: Boolean = false) = run(lang, R.string.offline_failed) { pack ->
        if (!pack.loaded) refresh(lang, pack, R.string.offline_failed)
        val main = !pack.bilingualReady || upgrade
        val definitions = pack.hasDefinitions && pack.definitions?.complete != true
        val stages = if (main && definitions) 2 else 1
        if (main) dictionary.downloadAll(lang) { done, total ->
            pack.progress = packProgress(0, stages, done, total)
        }
        if (definitions) {
            val stage = if (main) 1 else 0
            dictionary.downloadAllMonolingual(lang) { done, total ->
                pack.progress = packProgress(stage, stages, done, total)
            }
        }
    }

    fun delete(lang: LanguageSpec) = run(lang, R.string.offline_delete_failed) { pack ->
        dictionary.delete(lang)
        if (pack.hasDefinitions) dictionary.deleteMonolingual(lang)
    }

    fun cancel(lang: LanguageSpec) {
        get(lang).job?.cancel()
    }

    private suspend fun refresh(lang: LanguageSpec, pack: PackStatus, error: Int) {
        try {
            pack.main = dictionary.status(lang)
            if (pack.hasDefinitions) pack.definitions = dictionary.monolingualStatus(lang)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            pack.failure = error
        }
    }

    private fun run(lang: LanguageSpec, error: Int, action: suspend (PackStatus) -> Unit) {
        val pack = get(lang)
        if (pack.busy) return
        pack.failure = null
        pack.queued = queue.isLocked
        pack.job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                queue.withLock {
                    pack.queued = false
                    try {
                        action(pack)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        pack.failure = error
                    } finally {
                        // Completed shards remain on disk when a job is cancelled.
                        withContext(NonCancellable) { refresh(lang, pack, error) }
                    }
                }
            } finally {
                pack.progress = null
                pack.queued = false
                pack.adopting = false
                pack.job = null
            }
        }
        pack.job?.start()
    }
}
