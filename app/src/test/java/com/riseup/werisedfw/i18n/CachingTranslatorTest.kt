package com.riseup.werisedfw.i18n

import com.riseup.werisedfw.data.Category
import com.riseup.werisedfw.data.Service
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CachingTranslatorTest {

    private class FakeStore : TranslationStore {
        private val data = mutableMapOf<String, String>()
        var getCalls = 0
        var putCalls = 0

        override suspend fun get(key: String): String? {
            getCalls++
            return data[key]
        }

        override suspend fun put(entry: TranslationCacheEntry) {
            putCalls++
            data[entry.cacheKey] = entry.translated
        }
    }

    private class FakeTranslator(
        private val handler: (String, String) -> String = { text, lang -> "[$lang]$text" },
        private val prepareHandler: (String) -> Boolean = { true },
    ) : Translator {
        var prepareCalls = 0
        var translateCalls = 0

        override fun isConfigured(): Boolean = true

        override suspend fun prepare(targetLangCode: String): Boolean {
            prepareCalls++
            return prepareHandler(targetLangCode)
        }

        override suspend fun translate(text: String, targetLangCode: String): String {
            translateCalls++
            return handler(text, targetLangCode)
        }
    }

    @Test
    fun englishShortCircuitsWithoutTouchingStoreOrUpstream() = runBlocking {
        val store = FakeStore()
        val upstream = FakeTranslator()
        val caching = CachingTranslator(store, upstream, Dispatchers.Unconfined)

        assertEquals("Hello", caching.translateField("Hello", "en"))
        assertEquals(0, store.getCalls)
        assertEquals(0, upstream.translateCalls)
    }

    @Test
    fun cacheMissStoresAndSubsequentHitSkipsUpstream() = runBlocking {
        val store = FakeStore()
        val upstream = FakeTranslator()
        val caching = CachingTranslator(store, upstream, Dispatchers.Unconfined)

        val first = caching.translateField("Food Bank", "es")
        val second = caching.translateField("Food Bank", "es")

        assertEquals("[es]Food Bank", first)
        assertEquals("[es]Food Bank", second)
        assertEquals(1, upstream.translateCalls)
        assertEquals(1, store.putCalls)
    }

    @Test
    fun translateService_preservesStreetAddressAndTranslatesConfidentialPlaceholder() = runBlocking {
        val store = FakeStore()
        val upstream = FakeTranslator()
        val caching = CachingTranslator(store, upstream, Dispatchers.Unconfined)

        val streetService = Service(
            id = "s1",
            name = "Food Pantry",
            category = Category.FOOD,
            address = "123 Main St, Dallas, TX 75201",
            phone = null,
            hours = "ALL 00:00-23:59",
            latitude = 32.78,
            longitude = -96.80,
            faithBased = false,
            blurb = "Free groceries",
        )
        val translatedStreet = caching.translateService(streetService, "es")
        assertEquals("[es]Food Pantry", translatedStreet.name)
        assertEquals("123 Main St, Dallas, TX 75201", translatedStreet.address)
        assertEquals("[es]Free groceries", translatedStreet.blurb)

        val confidentialService = streetService.copy(
            id = "s2",
            address = "Confidential — call first",
        )
        val translatedConfidential = caching.translateService(confidentialService, "es")
        assertEquals("[es]Confidential — call first", translatedConfidential.address)

        val missingAddressService = streetService.copy(
            id = "s3",
            address = "Address not listed — call first",
        )
        val translatedMissing = caching.translateService(missingAddressService, "es")
        assertEquals("[es]Address not listed — call first", translatedMissing.address)
    }

    @Test
    fun cancellationException_propagates() {
        val store = FakeStore()
        val upstream = FakeTranslator(handler = { _, _ -> throw CancellationException("cancelled") })
        val caching = CachingTranslator(store, upstream, Dispatchers.Unconfined)

        assertThrows(CancellationException::class.java) {
            runBlocking {
                caching.translateField("Hello", "es")
            }
        }
    }

    @Test
    fun translateService_whenPrepareFails_usesCacheAndSkipsUpstream() = runBlocking {
        val store = FakeStore()
        store.put(
            TranslationCacheEntry(
                cacheKey = cacheKey("es", "Food Pantry"),
                langCode = "es",
                sourceHash = "Food Pantry".hashCode(),
                translated = "Despensa",
            ),
        )
        val upstream = FakeTranslator(prepareHandler = { false })
        val caching = CachingTranslator(store, upstream, Dispatchers.Unconfined)

        val service = Service(
            id = "s1",
            name = "Food Pantry",
            category = Category.FOOD,
            address = "123 Main St, Dallas, TX 75201",
            phone = null,
            hours = "ALL 00:00-23:59",
            latitude = 32.78,
            longitude = -96.80,
            faithBased = false,
            blurb = "Free groceries",
        )

        val translated = caching.translateService(service, "es")
        assertEquals("Despensa", translated.name)
        assertEquals("Free groceries", translated.blurb)
        assertEquals(1, upstream.prepareCalls)
        assertEquals(0, upstream.translateCalls)
    }

    @Test
    fun batchTranslate_checksPrepareOnceAcrossServices() = runBlocking {
        val store = FakeStore()
        val upstream = FakeTranslator(prepareHandler = { false })
        val caching = CachingTranslator(store, upstream, Dispatchers.Unconfined)

        val s1 = Service(
            id = "s1",
            name = "Food Pantry",
            category = Category.FOOD,
            address = "123 Main St, Dallas, TX 75201",
            phone = null,
            hours = "ALL 00:00-23:59",
            latitude = 32.78,
            longitude = -96.80,
            faithBased = false,
            blurb = "Free groceries",
        )
        val s2 = s1.copy(id = "s2", name = "Warm Shelter", category = Category.SHELTER, blurb = "Overnight beds")

        val ready = caching.prepare("es")
        val results = listOf(s1, s2).map { caching.translateService(it, "es", allowUpstream = ready) }

        assertEquals(listOf("Food Pantry", "Warm Shelter"), results.map { it.name })
        assertEquals(1, upstream.prepareCalls)
        assertEquals(0, upstream.translateCalls)
    }

    @Test
    fun prepare_cancellationExceptionPropagates() {
        val store = FakeStore()
        val upstream = FakeTranslator(prepareHandler = { throw CancellationException("cancelled") })
        val caching = CachingTranslator(store, upstream, Dispatchers.Unconfined)

        assertThrows(CancellationException::class.java) {
            runBlocking {
                caching.prepare("es")
            }
        }
    }
}
