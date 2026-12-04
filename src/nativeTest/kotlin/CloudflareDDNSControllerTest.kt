import data.CloudflareServiceImpl
import data.model.DnsRecordTypeEnumDto
import domain.CloudflareDDNSController
import domain.SynologyException
import domain.SynologyOutput
import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import system.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CloudflareDDNSControllerTest {
    private var patchRequestsCount = 0

    private fun createClient(
        tokenStatus: String = "active",
        verifyHttpStatus: HttpStatusCode = HttpStatusCode.OK,
        zonesJson: String? = null,
    ): HttpClient {
        patchRequestsCount = 0
        val engine = MockEngine { request ->
            when (request.url.fullPath) {
                "/client/v4/user/tokens/verify" -> {
                    if (verifyHttpStatus != HttpStatusCode.OK) {
                        respondError(verifyHttpStatus)
                    } else if (request.headers[HttpHeaders.Authorization] == "Bearer cloudflareApiKey") {
                        respond(
                            content = """
                                {
                                  "errors": [],
                                  "messages": [],
                                  "success": true,
                                  "result": {
                                    "id": "ed17574386854bf78a67040be0a770b0",
                                    "status": "$tokenStatus"
                                  }
                                }
                            """.trimIndent(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    } else {
                        respondError(HttpStatusCode.Unauthorized)
                    }
                }

                "/client/v4/zones?per_page=50&status=active" -> respond(
                    content = zonesJson ?: """
                        {
                          "errors": [],
                          "messages": [],
                          "success": true,
                          "result_info": {
                            "count": 2,
                            "page": 1,
                            "per_page": 50,
                            "total_count": 2,
                            "total_pages": 1
                          },
                          "result": [
                            { "id": "mock-zone-id", "name": "osome.dev" },
                            { "id": "sub-zone-id", "name": "sub.osome.dev" }
                          ]
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )

                "/client/v4/zones/mock-zone-id/dns_records?type=A&name=osome.dev" -> respond(
                    content = """
                        {
                          "result": [
                            {
                              "id": "mock-dns-record-id",
                              "zone_id": "mock-zone-id",
                              "name": "osome.dev",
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

                "/client/v4/zones/mock-zone-id/dns_records?type=A&name=fail.osome.dev" -> respond(
                    content = """
                        {
                          "result": [
                            {
                              "id": "fail-dns-record-id",
                              "zone_id": "mock-zone-id",
                              "name": "fail.osome.dev",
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

                "/client/v4/zones/mock-zone-id/dns_records?type=AAAA&name=osome.dev" -> respond(
                    content = """
                        {
                          "result": [
                            {
                              "id": "mock-dns-record-aaaa-id",
                              "zone_id": "mock-zone-id",
                              "name": "osome.dev",
                              "type": "AAAA",
                              "content": "2a00:1450:400f:80d::200e",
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

                "/client/v4/zones/mock-zone-id/dns_records/mock-dns-record-id",
                "/client/v4/zones/mock-zone-id/dns_records/mock-dns-record-aaaa-id" -> {
                    patchRequestsCount++
                    respond(
                        content = """{"errors": [], "messages": [], "success": true}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                "/client/v4/zones/mock-zone-id/dns_records/fail-dns-record-id" -> {
                    patchRequestsCount++
                    respond(
                        content = """
                            {
                              "errors": [{"code": 1038, "message": "Update failed"}],
                              "messages": [],
                              "success": false,
                              "result": null
                            }
                        """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                else -> respond(
                    content = """{"result": [], "success": true, "errors": []}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }

        return HttpClient(engine) {
            expectSuccess = true
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }
    }

    private val cloudflareService = CloudflareServiceImpl(createClient(), "cloudflareApiKey")

    @Test
    fun `invalid API token throws AUTH_FAILED`() = runBlocking {
        val service = CloudflareServiceImpl(createClient(), "invalidKey")
        val controller = CloudflareDDNSController(service, ipv4 = "1.2.3.4", ipv6 = null, hostnameList = "example.com")
        val exception = assertFailsWith<SynologyException> { controller.verifyToken() }
        assertEquals(SynologyOutput.AUTH_FAILED, exception.message)
    }

    @Test
    fun `expired API token throws AUTH_FAILED`() = runBlocking {
        val service = CloudflareServiceImpl(createClient(tokenStatus = "expired"), "cloudflareApiKey")
        val controller = CloudflareDDNSController(service, ipv4 = "1.2.3.4", ipv6 = null, hostnameList = "osome.dev")
        val exception = assertFailsWith<SynologyException> { controller.verifyToken() }
        assertEquals(SynologyOutput.AUTH_FAILED, exception.message)
    }

    @Test
    fun `500 server error during token verification throws DDNS_FAILED`() = runBlocking {
        val service = CloudflareServiceImpl(
            createClient(verifyHttpStatus = HttpStatusCode.InternalServerError),
            "cloudflareApiKey",
        )
        val controller = CloudflareDDNSController(service, ipv4 = "1.2.3.4", ipv6 = null, hostnameList = "osome.dev")
        val exception = assertFailsWith<SynologyException> { controller.verifyToken() }
        assertEquals(SynologyOutput.DDNS_FAILED, exception.message)
    }

    @Test
    fun `matches 3 of 4 hostnames without IPv6`() = runBlocking {
        val controller = CloudflareDDNSController(
            cloudflareService = cloudflareService,
            ipv6 = null,
            hostnameList = "osome.dev|api.osome.dev|*.osome.dev|example.com",
            ipv4 = "1.2.3.4",
        )
        controller.verifyToken()
        controller.matchHostnamesWithZones()
        assertEquals(3, controller.getDnsRecordListRequest().size)
    }

    @Test
    fun `matches 6 requests for 3 matched hostnames with IPv6`() = runBlocking {
        val controller = CloudflareDDNSController(
            cloudflareService = cloudflareService,
            ipv6 = "2a00:1450:400f:80d::200e",
            hostnameList = "osome.dev|api.osome.dev|*.osome.dev|example.com",
            ipv4 = "1.2.3.4",
        )
        controller.verifyToken()
        controller.matchHostnamesWithZones()
        assertEquals(6, controller.getDnsRecordListRequest().size)
    }

    @Test
    fun `substring lookalike domain does not match wrong zone`() = runBlocking {
        val controller = CloudflareDDNSController(
            cloudflareService = cloudflareService,
            ipv6 = null,
            hostnameList = "notosome.dev|myosome.dev",
            ipv4 = "1.2.3.4",
        )
        controller.verifyToken()
        val exception = assertFailsWith<SynologyException> {
            controller.matchHostnamesWithZones()
        }
        assertEquals(SynologyOutput.NO_HOSTNAME, exception.message)
    }

    @Test
    fun `nested zone prefers most specific matching zone`() = runBlocking {
        val controller = CloudflareDDNSController(
            cloudflareService = cloudflareService,
            ipv6 = null,
            hostnameList = "api.sub.osome.dev|osome.dev",
            ipv4 = "1.2.3.4",
        )
        controller.verifyToken()
        controller.matchHostnamesWithZones()
        val requests = controller.getDnsRecordListRequest()
        assertEquals(2, requests.size)
        assertEquals("sub-zone-id", requests.first { it.name == "api.sub.osome.dev" }.zoneId)
        assertEquals("mock-zone-id", requests.first { it.name == "osome.dev" }.zoneId)
    }

    @Test
    fun `normalizes uppercase hostnames whitespace trailing pipes and duplicates`() = runBlocking {
        val controller = CloudflareDDNSController(
            cloudflareService = cloudflareService,
            ipv6 = null,
            hostnameList = " OSOME.DEV. | osome.dev | ",
            ipv4 = "1.2.3.4",
        )
        controller.verifyToken()
        controller.matchHostnamesWithZones()
        assertEquals(1, controller.getDnsRecordListRequest().size)
        assertEquals("osome.dev", controller.getDnsRecordListRequest().first().name)
    }

    @Test
    fun `unchanged IPv4 and IPv6 returns NO_CHANGE with zero PATCH requests`() = runBlocking {
        val service = CloudflareServiceImpl(createClient(), "cloudflareApiKey")
        val controller = CloudflareDDNSController(
            cloudflareService = service,
            ipv4 = "1.2.3.4",
            ipv6 = "2a00:1450:400f:80d::200e",
            hostnameList = "osome.dev",
        )
        controller.verifyToken()
        controller.matchHostnamesWithZones()
        controller.setDnsRecords()
        assertEquals(2, controller.getDnsRecordList().size)
        assertEquals(0, controller.getRecordsPendingUpdate().size)

        val status = controller.updateDnsRecords()
        assertEquals(SynologyOutput.NO_CHANGE, status)
        assertEquals(0, patchRequestsCount)
    }

    @Test
    fun `changed IPv4 updates only changed record and returns SUCCESS`() = runBlocking {
        val service = CloudflareServiceImpl(createClient(), "cloudflareApiKey")
        val controller = CloudflareDDNSController(
            cloudflareService = service,
            ipv4 = "5.6.7.8",
            ipv6 = "2a00:1450:400f:80d::200e",
            hostnameList = "osome.dev",
        )
        controller.verifyToken()
        controller.matchHostnamesWithZones()
        controller.setDnsRecords()
        assertEquals(2, controller.getDnsRecordList().size)
        assertEquals(1, controller.getRecordsPendingUpdate().size)
        assertEquals(DnsRecordTypeEnumDto.A, controller.getRecordsPendingUpdate().first().type)
        assertEquals("5.6.7.8", controller.getRecordsPendingUpdate().first().content)

        val status = controller.updateDnsRecords()
        assertEquals(SynologyOutput.SUCCESS, status)
        assertEquals(1, patchRequestsCount)
    }

    @Test
    fun `zero matched DNS records throws DDNS_FAILED`() = runBlocking {
        val controller = CloudflareDDNSController(
            cloudflareService = cloudflareService,
            ipv6 = null,
            hostnameList = "api.osome.dev|*.osome.dev|example.com",
            ipv4 = "1.2.3.4",
        )
        controller.verifyToken()
        controller.matchHostnamesWithZones()
        val exception = assertFailsWith<SynologyException> {
            controller.setDnsRecords()
        }
        assertEquals(SynologyOutput.DDNS_FAILED, exception.message)
    }

    @Test
    fun `empty hostname list throws NO_HOSTNAME`() = runBlocking {
        val controller = CloudflareDDNSController(cloudflareService, ipv4 = "1.2.3.4", ipv6 = null, hostnameList = " | ")
        val exception = assertFailsWith<SynologyException> {
            controller.matchHostnamesWithZones()
        }
        assertEquals(SynologyOutput.NO_HOSTNAME, exception.message)
    }

    @Test
    fun `invalid FQDNs throw HOSTNAME_INCORRECT`() = runBlocking {
        val invalidHosts = listOf("invalidhostname", ".", "..", "-bad.com", "bad-.com", "foo bar.com", "*.com")
        invalidHosts.forEach { badHost ->
            val controller = CloudflareDDNSController(cloudflareService, ipv4 = "1.2.3.4", ipv6 = null, hostnameList = badHost)
            val exception = assertFailsWith<SynologyException> {
                controller.matchHostnamesWithZones()
            }
            assertEquals(SynologyOutput.HOSTNAME_INCORRECT, exception.message, "Expected HOSTNAME_INCORRECT for '$badHost'")
        }
    }

    @Test
    fun `valid FQDNs including wildcards pass validation`() {
        val controller = CloudflareDDNSController(cloudflareService, ipv4 = "1.2.3.4", ipv6 = null, hostnameList = "")
        assertTrue(controller.isHostnameFQDN("osome.dev"))
        assertTrue(controller.isHostnameFQDN("sub.my-domain.com.au"))
        assertTrue(controller.isHostnameFQDN("*.osome.dev"))
        assertTrue(controller.isHostnameFQDN("*.sub.osome.dev"))
        assertFalse(controller.isHostnameFQDN("*.*.osome.dev"))
        assertFalse(controller.isHostnameFQDN("sub.*.osome.dev"))
    }

    @Test
    fun `failing DNS record update throws BAD_HTTP_REQUEST and logs Cloudflare error`() = runBlocking {
        val logs = mutableListOf<String>()
        val logger = object : Logger {
            override fun debug(message: String) {
                logs += message
            }
        }
        val service = CloudflareServiceImpl(createClient(), "cloudflareApiKey")
        val controller = CloudflareDDNSController(
            cloudflareService = service,
            ipv6 = null,
            hostnameList = "fail.osome.dev",
            ipv4 = "9.9.9.9",
            logger = logger,
        )
        controller.verifyToken()
        controller.matchHostnamesWithZones()
        controller.setDnsRecords()
        val exception = assertFailsWith<SynologyException> {
            controller.updateDnsRecords()
        }
        assertEquals(SynologyOutput.BAD_HTTP_REQUEST, exception.message)
        assertTrue(logs.any { it.contains("1038") }, "Expected Cloudflare error code 1038 in debug logs: $logs")
    }
}
