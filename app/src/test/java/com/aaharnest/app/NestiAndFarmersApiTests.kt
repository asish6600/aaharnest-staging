package com.aaharnest.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aaharnest.app.data.StoreRepository
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
class NestiAndFarmersApiTests {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private var nextFarmerMode = "populated"

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

        server.createContext("/api/csrf") { ex ->
            ex.responseHeaders.add("Set-Cookie", "an_csrf=csrf_test_123; Path=/")
            val body = """{"ok":true}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }

        server.createContext("/api/support/chat/start") { ex ->
            val csrf = ex.requestHeaders.getFirst("X-CSRF-Token")
            val code = if (csrf == "csrf_test_123") 200 else 403
            val json = """
                {
                  "chat_id": "chat-abc-1",
                  "customer": {"name":"Asha","email":"asha@example.com","phone":"9861012345"},
                  "lang": "or",
                  "messages": [{"role":"assistant","text":"ନମସ୍କାର Asha","at":"2026-12-04T10:00:00Z"}],
                  "suggestions": ["ମୋ ଅର୍ଡର କେଉଁଠି?"]
                }
            """.trimIndent().toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(code, json.size.toLong())
            ex.responseBody.use { it.write(json) }
        }

        server.createContext("/api/support/chat/chat-abc-1/message") { ex ->
            val json = """
                {
                  "reply": "Koraput mandia flour is in stock.",
                  "intent": "PRODUCT",
                  "lang": "en",
                  "ticket": null,
                  "orders": [],
                  "recommended_products": [
                    {
                      "slug": "organic-ragi-flour",
                      "name": "Organic Ragi Flour",
                      "pack_size": "500 g",
                      "price": 120,
                      "in_stock": true
                    }
                  ],
                  "recommended_recipes": [
                    {
                      "slug": "mandia-peetha",
                      "title": "Mandia Peetha",
                      "meal_category": "Breakfast",
                      "summary": "Traditional Koraput millet flatbread."
                    }
                  ]
                }
            """.trimIndent().toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, json.size.toLong())
            ex.responseBody.use { it.write(json) }
        }

        server.createContext("/api/farmers") { ex ->
            when (nextFarmerMode) {
                "empty" -> {
                    val body = """{"farmers":[]}""".toByteArray()
                    ex.responseHeaders.add("Content-Type", "application/json")
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                "error" -> {
                    val body = """{"detail":"Service unavailable"}""".toByteArray()
                    ex.responseHeaders.add("Content-Type", "application/json")
                    ex.sendResponseHeaders(503, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                else -> {
                    val body = """
                        {
                          "farmers": [
                            {
                              "id": "farmer-ragi",
                              "name": "A millet-growing family in Koraput (illustrative)",
                              "region": "Koraput",
                              "district": "Koraput, Odisha",
                              "crop": "Millets",
                              "story": "Illustrative story — actual farmer stories coming soon.",
                              "image": "",
                              "grows": "Finger millet (Mandia)",
                              "how_we_work": "Direct seasonal procurement.",
                              "demo": true
                            }
                          ]
                        }
                    """.trimIndent().toByteArray()
                    ex.responseHeaders.add("Content-Type", "application/json")
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
            }
        }

        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}/"
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun nestiChatStartAndMessageRespectCsrfAndVerifiedRecommendations() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = StoreRepository(context)
        repo.updateBackendBaseUrl(baseUrl)

        val startRes = repo.startSupportChat("Asha", "asha@example.com", "9861012345", "or", true)
        assertTrue(startRes.isSuccess)
        val started = startRes.getOrNull()!!
        assertEquals("chat-abc-1", started.chatId)
        assertEquals("or", started.lang)
        assertEquals(1, started.messages.size)
        assertTrue(started.messages.first().recommendedProducts.isEmpty())

        val msgRes = repo.sendSupportChatMessage("chat-abc-1", "Tell me about millets", "en")
        assertTrue(msgRes.isSuccess)
        val msg = msgRes.getOrNull()!!
        assertNull(msg.ticket)
        assertEquals(1, msg.recommendedProducts.size)
        assertEquals("organic-ragi-flour", msg.recommendedProducts.first().slug)
        assertEquals(1, msg.recommendedRecipes.size)
        assertEquals("mandia-peetha", msg.recommendedRecipes.first().slug)
    }

    @Test
    fun farmersEndpointHandlesPopulatedEmptyAndUnavailableStates() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = StoreRepository(context)
        repo.updateBackendBaseUrl(baseUrl)

        nextFarmerMode = "populated"
        val populated = repo.fetchFarmers()
        assertTrue(populated.isSuccess)
        assertEquals(1, populated.getOrNull()?.size)
        assertTrue(populated.getOrNull()?.first()?.demo == true)

        nextFarmerMode = "empty"
        val empty = repo.fetchFarmers()
        assertTrue(empty.isSuccess)
        assertTrue(empty.getOrNull()?.isEmpty() == true)

        nextFarmerMode = "error"
        val err = repo.fetchFarmers()
        assertTrue(err.isFailure)
        assertNotNull(err.exceptionOrNull()?.message)
    }
}
