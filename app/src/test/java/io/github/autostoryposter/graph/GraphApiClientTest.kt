package io.github.autostoryposter.graph

import io.github.autostoryposter.data.model.RunResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GraphApiClientTest {
    private val client = GraphApiClient()

    @Test
    fun testUrl_containsUserIdAndFields() {
        val url = client.testUrl("17841400000000000")
        assertEquals("graph.facebook.com", url.host)
        assertTrue(url.encodedPath.endsWith("/17841400000000000"))
        assertEquals("id,username", url.queryParameter("fields"))
    }

    @Test
    fun testUrl_hasNoToken() {
        val url = client.testUrl("123")
        assertFalse(url.toString().contains("access_token"))
    }

    @Test
    fun authHeader_isBearer() = assertEquals("Bearer abc", GraphApiClient.authHeader("abc"))

    @Test
    fun publisherWithoutMediaHost_needsManual() = runTest {
        val r = InstagramGraphApiPublisher(mediaHost = null).publish(listOf(File("x.mp4")), testMode = false)
        assertEquals(RunResult.NEEDS_MANUAL, r.result)
    }
}
