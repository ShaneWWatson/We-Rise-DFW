package com.riseup.werisedfw.i18n

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.riseup.werisedfw.AppConstants
import com.riseup.werisedfw.data.AppDatabase
import com.riseup.werisedfw.data.Service
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.google.mlkit.nl.translate.Translator as MlKitTranslatorClient

// ---------------------------------------------------------------------------
// Translator & cache interfaces
// ---------------------------------------------------------------------------

/**
 * Pluggable translation provider used by the rest of the app.
 *
 * The default implementation is [MlKitTranslator], which runs Google ML Kit
 * translation on-device after downloading each language model once.
 */
interface Translator {

    /** Translate [text] from English into [targetLangCode]. Returns the original on failure. */
    suspend fun translate(text: String, targetLangCode: String): String

    /** Whether translation can actually be performed (e.g. ML Kit available). */
    fun isConfigured(): Boolean

    /** Release any held resources. Safe to call repeatedly. */
    fun close() {}
}

/** Backing store for [CachingTranslator], abstracted for JVM unit testing. */
interface TranslationStore {
    suspend fun get(key: String): String?
    suspend fun put(entry: TranslationCacheEntry)
}

/** Room-backed [TranslationStore] delegating to [AppDatabase.translations]. */
class RoomTranslationStore(private val context: Context) : TranslationStore {
    override suspend fun get(key: String): String? =
        AppDatabase.get(context).translations().get(key)

    override suspend fun put(entry: TranslationCacheEntry) {
        AppDatabase.get(context).translations().put(entry)
    }
}

// ---------------------------------------------------------------------------
// ML Kit implementation
// ---------------------------------------------------------------------------

/**
 * On-device translator backed by Google ML Kit.
 *
 * The first translation into a given language triggers a one-time model
 * download (~10–30 MB). All subsequent translations run offline.
 */
class MlKitTranslator : Translator {

    private val clients = ConcurrentHashMap<String, MlKitTranslatorClient>()

    override fun isConfigured(): Boolean = true

    override suspend fun translate(text: String, targetLangCode: String): String {
        if (text.isBlank() || targetLangCode.equals("en", ignoreCase = true)) return text

        val targetTag = TranslateLanguage.fromLanguageTag(targetLangCode) ?: return text
        val client = clients.getOrPut(targetTag) {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(targetTag)
                .build()
            Translation.getClient(options)
        }

        return try {
            client.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            client.translate(text).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            text
        }
    }

    override fun close() {
        clients.values.forEach { runCatching { it.close() } }
        clients.clear()
    }
}

// ---------------------------------------------------------------------------
// Caching wrapper
// ---------------------------------------------------------------------------

/**
 * Wraps a [Translator] with a [TranslationStore] cache so a given
 * `(language, source-text)` pair only invokes the upstream translator once.
 */
class CachingTranslator(
    private val store: TranslationStore,
    private val upstream: Translator,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /**
     * Translates user-facing fields of [service].
     *
     * Real street addresses are kept untranslated so map directions remain accurate;
     * placeholder addresses (such as confidential shelter notices) are translated.
     */
    suspend fun translateService(service: Service, langCode: String): Service {
        if (langCode.equals("en", ignoreCase = true) || !upstream.isConfigured()) return service
        val translatedAddress = if (AppConstants.isNonNavigableAddress(service.address)) {
            translateField(service.address, langCode)
        } else {
            service.address
        }
        return service.copy(
            name = translateField(service.name, langCode),
            address = translatedAddress,
            blurb = translateField(service.blurb, langCode),
        )
    }

    /** Translate a single string, hitting the cache before the upstream provider. */
    suspend fun translateField(text: String, langCode: String): String {
        if (text.isBlank() ||
            langCode.equals("en", ignoreCase = true) ||
            !upstream.isConfigured()
        ) return text

        val key = cacheKey(langCode, text)
        val cached = withContext(ioDispatcher) { store.get(key) }
        if (cached != null) return cached

        val translated = upstream.translate(text, langCode)
        if (translated != text) {
            withContext(ioDispatcher) {
                store.put(TranslationCacheEntry(key, langCode, text.hashCode(), translated))
            }
        }
        return translated
    }
}

// ---------------------------------------------------------------------------
// Singleton accessor
// ---------------------------------------------------------------------------

/** Process-wide [CachingTranslator] backed by [MlKitTranslator]. */
object TranslatorFactory {

    @SuppressLint("StaticFieldLeak")
    @Volatile
    private var instance: CachingTranslator? = null

    /**
     * Returns the singleton [CachingTranslator], creating it on first call.
     *
     * @param context Any [Context]; the application context is used internally.
     */
    fun get(context: Context): CachingTranslator = instance ?: synchronized(this) {
        instance ?: CachingTranslator(
            store = RoomTranslationStore(context.applicationContext),
            upstream = MlKitTranslator(),
        ).also { instance = it }
    }
}

// ---------------------------------------------------------------------------
// Coroutine adapter for Google Tasks
// ---------------------------------------------------------------------------

/**
 * Bridges a Google Play Services [Task] into a coroutine. Avoids pulling in
 * `kotlinx-coroutines-play-services` for a single use.
 */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
        if (!cont.isActive) return@addOnCompleteListener
        if (task.isSuccessful) {
            @Suppress("UNCHECKED_CAST")
            cont.resume(task.result as T)
        } else if (task.isCanceled) {
            cont.cancel()
        } else {
            cont.resumeWithException(task.exception ?: RuntimeException("Task failed"))
        }
    }
}
