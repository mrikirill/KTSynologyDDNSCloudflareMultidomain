import data.CloudflareServiceImpl
import data.model.*
import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CloudflareServiceTest {

    private var lastPatchBody: String = ""

    private val mockEngine = MockEngine { request ->
        when (request.url.fullPath) {
            "/client/v4/user/tokens/verify" -> respond(
                content = """
                    {
                      "errors": [],
                      "messages": [],
                      "success": true,
                      "result": {
                        "id": "ed17574386854bf78a67040be0a770b0",
                        "status": "active"
                      }
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )

            "/client/v4/zones?per_page=50&status=active" -> respond(
                content = """
                    {
                      "errors": [],
                      "messages": [],
                      "success": true,
                      "result_info": {
                        "count": 1,
                        "page": 1,
                        "per_page": 50,
                        "total_count": 2,
                        "total_pages": 2
                      },
                      "result": [
                        { "id": "mock-zone-id", "name": "osome.dev" }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )

            "/client/v4/zones?per_page=50&status=active&page=2" -> respond(
                content = """
                    {
                      "errors": [],
                      "messages": [],
                      "success": true,
                      "result_info": {
                        "count": 1,
                        "page": 2,
                        "per_page": 50,
                        "total_count": 2,
                        "total_pages": 2
                      },
                      "result": [
                        { "id": "second-zone-id", "name": "second.dev" }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )

            "/client/v4/zones/mock-zone-id/dns_records?type=A&name=osome.dev",
            "/client/v4/zones/mock-zone-id/dns_records?type=A&name=*.osome.dev",
            "/client/v4/zones/mock-zone-id/dns_records?type=A&name=%2A.osome.dev" -> respond(
                content = """
                    {
                      "result": [
                        {
                          "id": "mock-dns-record-id",
                          "zone_id": "mock-zone-id",
                          "name": "${request.url.parameters["name"]}",
                          "type": "A",
                          "content": "1.2.3.4",
                          "proxied": true,
                          "ttl": 1
                        }
                      ],
                      "success": true,
                      "errors": []
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )

            "/client/v4/zones/mock-zone-id/dns_records/mock-dns-record-id" -> {
                lastPatchBody = request.body.toByteArray().decodeToString()
                respond(
                    content = """{"errors": [], "messages": [], "success": true}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }

            else -> respondBadRequest()
        }
    }

    private val client = HttpClient(mockEngine) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    private val service = CloudflareServiceImpl(client, "cloudflareApiKey")

    @Test
    fun `verifyToken returns active token`() = runBlocking {
        val result = service.verifyToken()
        assertTrue(result.success)
        assertEquals(TokenStatus.ACTIVE, result.result?.status)
    }

    @Test
    fun `getZones paginates across multiple pages`() = runBlocking {
        val result = service.getZones()
        assertTrue(result.success)
        assertEquals(2, result.result.size)
        assertEquals("osome.dev", result.result[0].name)
        assertEquals("second.dev", result.result[1].name)
    }

    @Test
    fun `getDnsRecords returns records for standard and wildcard names`() = runBlocking {
        val standard = service.getDnsRecords(
            DnsRecordListRequestDto(zoneId = "mock-zone-id", type = DnsRecordTypeEnumDto.A, name = "osome.dev"),
        )
        assertEquals(1, standard.result.size)
        assertEquals("osome.dev", standard.result.first().name)

        val wildcard = service.getDnsRecords(
            DnsRecordListRequestDto(zoneId = "mock-zone-id", type = DnsRecordTypeEnumDto.A, name = "*.osome.dev"),
        )
        assertEquals(1, wildcard.result.size)
        assertEquals("*.osome.dev", wildcard.result.first().name)
    }

    @Test
    fun `updateDnsRecord sends PATCH without redundant id in body`() = runBlocking {
        val record = DnsRecordDto(
            id = "mock-dns-record-id",
            zoneId = "mock-zone-id",
            type = DnsRecordTypeEnumDto.A,
            name = "osome.dev",
            content = "4.4.4.4",
            proxied = true,
            ttl = 1,
        )
        val result = service.updateDnsRecord(record)
        assertTrue(result.success)
        assertTrue(lastPatchBody.contains("\"content\":\"4.4.4.4\""))
        assertFalse(lastPatchBody.contains("\"id\""), "PATCH body should not contain redundant id field: $lastPatchBody")
    }
}
