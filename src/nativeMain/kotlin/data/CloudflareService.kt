package data

import config.Config
import data.model.*
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*

interface CloudflareService {
    suspend fun verifyToken(): TokenDto
    suspend fun getZones(): ZoneListDto
    suspend fun getDnsRecords(model: DnsRecordListRequestDto): DnsRecordListDto
    suspend fun updateDnsRecord(model: DnsRecordDto): DnsRecordUpdateDto
}

class CloudflareServiceImpl(
    private val httpClient: HttpClient,
    private val cloudflareApiKey: String,
) : CloudflareService {
    companion object {
        private const val BASE_URL = "https://api.cloudflare.com/client/v4"
        private const val ZONES_PER_PAGE = 50
        private const val MAX_ZONE_PAGES = 100
    }

    override suspend fun verifyToken(): TokenDto {
        return httpClient.get("$BASE_URL/user/tokens/verify") {
            headers {
                append(Config.HEADER_AUTHORIZATION, "Bearer $cloudflareApiKey")
            }
        }.body()
    }

    override suspend fun getZones(): ZoneListDto {
        val allZones = mutableListOf<ZoneDto>()
        var page = 1
        var totalPages = 1
        var lastResponse: ZoneListDto? = null

        while (page <= totalPages && page <= MAX_ZONE_PAGES) {
            val response: ZoneListDto = httpClient.get("$BASE_URL/zones") {
                parameter("per_page", ZONES_PER_PAGE)
                parameter("status", "active")
                if (page > 1) {
                    parameter("page", page)
                }
                headers {
                    append(Config.HEADER_AUTHORIZATION, "Bearer $cloudflareApiKey")
                }
            }.body()

            lastResponse = response
            if (!response.success) {
                return response
            }
            allZones += response.result
            totalPages = response.resultInfo?.totalPages?.coerceAtLeast(1) ?: 1
            page++
        }

        return ZoneListDto(
            success = lastResponse?.success ?: true,
            result = allZones,
            resultInfo = lastResponse?.resultInfo,
            errors = lastResponse?.errors ?: emptyList(),
        )
    }

    override suspend fun getDnsRecords(model: DnsRecordListRequestDto): DnsRecordListDto {
        return httpClient.get("$BASE_URL/zones/${model.zoneId}/dns_records") {
            parameter("type", model.type.name)
            parameter("name", model.name)
            headers {
                append(Config.HEADER_AUTHORIZATION, "Bearer $cloudflareApiKey")
            }
        }.body()
    }

    override suspend fun updateDnsRecord(model: DnsRecordDto): DnsRecordUpdateDto {
        return httpClient.patch("$BASE_URL/zones/${model.zoneId}/dns_records/${model.id}") {
            headers {
                append(Config.HEADER_AUTHORIZATION, "Bearer $cloudflareApiKey")
            }
            contentType(ContentType.Application.Json)
            setBody(model.toDnsRecordUpdateRequestDto())
        }.body()
    }
}
