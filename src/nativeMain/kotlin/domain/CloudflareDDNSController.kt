package domain

import data.CloudflareService
import data.model.*
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import system.Logger
import system.NoOpLogger

class CloudflareDDNSController(
    private val cloudflareService: CloudflareService,
    private val ipv4: String,
    private val ipv6: String?,
    private val hostnameList: String,
    private val logger: Logger = NoOpLogger,
) {
    private val dnsRecordListRequest: MutableList<DnsRecordListRequestDto> = mutableListOf()
    private val dnsRecordList: MutableList<DnsRecordDto> = mutableListOf()
    private val recordsPendingUpdate: MutableList<DnsRecordDto> = mutableListOf()
    private val dnsRecordUpdateList: MutableList<DnsRecordUpdateDto> = mutableListOf()

    suspend fun verifyToken() {
        try {
            val response = cloudflareService.verifyToken()
            val token = response.result
            if (!response.success || token == null) {
                val errorDetails = formatErrors(response.errors)
                throw SynologyException(
                    SynologyOutput.AUTH_FAILED,
                    "Token verification rejected by Cloudflare${if (errorDetails.isNotEmpty()) ": $errorDetails" else ""}",
                )
            }
            if (token.status != TokenStatus.ACTIVE) {
                throw SynologyException(
                    SynologyOutput.AUTH_FAILED,
                    "Token status is ${token.status}, expected ACTIVE",
                )
            }
        } catch (e: SynologyException) {
            throw e
        } catch (e: ClientRequestException) {
            throw SynologyException(
                SynologyOutput.AUTH_FAILED,
                "Token verification failed with HTTP ${e.response.status.value}: ${e.message}",
            )
        } catch (e: ServerResponseException) {
            throw SynologyException(
                SynologyOutput.DDNS_FAILED,
                "Cloudflare server error during token verification: ${e.response.status.value} - ${e.message}",
            )
        } catch (e: Exception) {
            throw SynologyException(
                SynologyOutput.BAD_CONN,
                "Connection failed during token verification: ${e::class.simpleName} - ${e.message}",
            )
        }
    }

    suspend fun matchHostnamesWithZones() {
        try {
            val hostnames = extractHostnameList(hostnameList)
            if (hostnames.isEmpty()) {
                throw SynologyException(SynologyOutput.NO_HOSTNAME, "Hostname list is empty")
            }

            hostnames.forEach { hostname ->
                if (!isHostnameFQDN(hostname)) {
                    throw SynologyException(
                        SynologyOutput.HOSTNAME_INCORRECT,
                        "Hostname '$hostname' is not a fully-qualified domain name",
                    )
                }
            }

            val zonesResponse = cloudflareService.getZones()
            if (!zonesResponse.success) {
                val errorDetails = formatErrors(zonesResponse.errors)
                throw SynologyException(
                    SynologyOutput.AUTH_FAILED,
                    "Failed to list Cloudflare zones${if (errorDetails.isNotEmpty()) ": $errorDetails" else ""}",
                )
            }

            hostnames.forEach { hostname ->
                val matchedZone = findBestMatchingZone(hostname, zonesResponse.result)
                if (matchedZone == null) {
                    logger.debug("No active Cloudflare zone matched hostname '$hostname' — skipping")
                } else {
                    logger.debug("Matched hostname '$hostname' to zone '${matchedZone.name}' (${matchedZone.id})")
                    dnsRecordListRequest += DnsRecordListRequestDto(
                        zoneId = matchedZone.id,
                        name = hostname,
                        type = DnsRecordTypeEnumDto.A,
                    )
                    ipv6?.let {
                        dnsRecordListRequest += DnsRecordListRequestDto(
                            zoneId = matchedZone.id,
                            name = hostname,
                            type = DnsRecordTypeEnumDto.AAAA,
                        )
                    }
                }
            }

            if (dnsRecordListRequest.isEmpty()) {
                throw SynologyException(
                    SynologyOutput.NO_HOSTNAME,
                    "No matching zones found for hostnames: ${hostnames.joinToString(", ")}",
                )
            }
        } catch (e: SynologyException) {
            throw e
        } catch (e: ClientRequestException) {
            throw SynologyException(
                SynologyOutput.AUTH_FAILED,
                "Failed to fetch zones with HTTP ${e.response.status.value}: ${e.message}",
            )
        } catch (e: ServerResponseException) {
            throw SynologyException(
                SynologyOutput.DDNS_FAILED,
                "Cloudflare server error while fetching zones: ${e.response.status.value} - ${e.message}",
            )
        } catch (e: Exception) {
            throw SynologyException(
                SynologyOutput.BAD_CONN,
                "Connection error while fetching zones: ${e::class.simpleName} - ${e.message}",
            )
        }
    }

    suspend fun setDnsRecords() {
        val errors = mutableListOf<String>()
        dnsRecordListRequest.forEach { dnsRecordRequest ->
            try {
                val dnsRecords = cloudflareService.getDnsRecords(dnsRecordRequest)
                if (!dnsRecords.success) {
                    val msg = "Cloudflare error fetching ${dnsRecordRequest.name} (${dnsRecordRequest.type}): ${formatErrors(dnsRecords.errors)}"
                    logger.debug(msg)
                    errors += msg
                    return@forEach
                }

                if (dnsRecords.result.isNotEmpty()) {
                    val existingRecord = dnsRecords.result.first()
                    val targetIp = when (dnsRecordRequest.type) {
                        DnsRecordTypeEnumDto.A -> ipv4
                        DnsRecordTypeEnumDto.AAAA -> ipv6
                    }

                    if (targetIp != null) {
                        val updatedRecord = existingRecord.copy(
                            content = targetIp,
                            zoneId = dnsRecordRequest.zoneId,
                        )
                        dnsRecordList += updatedRecord

                        if (existingRecord.content.trim().equals(targetIp.trim(), ignoreCase = true)) {
                            logger.debug("Record ${existingRecord.name} (${existingRecord.type}) already points to $targetIp — no update needed")
                        } else {
                            logger.debug("Record ${existingRecord.name} (${existingRecord.type}) changed: ${existingRecord.content} -> $targetIp")
                            recordsPendingUpdate += updatedRecord
                        }
                    }
                } else {
                    logger.debug("No existing ${dnsRecordRequest.type} record found in Cloudflare for ${dnsRecordRequest.name}")
                }
            } catch (e: Exception) {
                val msg = "Failed to get DNS record for ${dnsRecordRequest.name} (${dnsRecordRequest.type}): ${e::class.simpleName} - ${e.message}"
                logger.debug(msg)
                errors += msg
            }
        }

        if (dnsRecordList.isEmpty()) {
            throw SynologyException(
                SynologyOutput.DDNS_FAILED,
                "No DNS records could be retrieved. Errors: ${errors.joinToString("; ")}",
            )
        }
    }

    suspend fun updateDnsRecords(): String {
        if (recordsPendingUpdate.isEmpty()) {
            logger.debug("All ${dnsRecordList.size} matched DNS record(s) are already up to date")
            return SynologyOutput.NO_CHANGE
        }

        val errors = mutableListOf<String>()
        recordsPendingUpdate.forEach { dnsRecord ->
            try {
                val res = cloudflareService.updateDnsRecord(dnsRecord)
                if (res.success) {
                    logger.debug("Updated ${dnsRecord.name} (${dnsRecord.type}) -> ${dnsRecord.content}")
                    dnsRecordUpdateList += res
                } else {
                    val msg = "Cloudflare rejected update for ${dnsRecord.name} (${dnsRecord.type}): ${formatErrors(res.errors)}"
                    logger.debug(msg)
                    errors += msg
                }
            } catch (e: Exception) {
                val msg = "Failed to update DNS record ${dnsRecord.name} (${dnsRecord.type}): ${e::class.simpleName} - ${e.message}"
                logger.debug(msg)
                errors += msg
            }
        }

        if (dnsRecordUpdateList.isEmpty()) {
            throw SynologyException(
                SynologyOutput.BAD_HTTP_REQUEST,
                "No DNS records could be updated. Errors: ${errors.joinToString("; ")}",
            )
        }

        if (errors.isNotEmpty()) {
            logger.debug("Completed with partial errors (${dnsRecordUpdateList.size}/${recordsPendingUpdate.size} updated): ${errors.joinToString("; ")}")
        }
        return SynologyOutput.SUCCESS
    }

    internal fun isHostnameFQDN(hostname: String): Boolean {
        val normalized = hostname.trim().lowercase().removeSuffix(".")
        if (normalized.isEmpty() || normalized.length > 253) return false

        val withoutWildcard = if (normalized.startsWith("*.")) {
            normalized.removePrefix("*.")
        } else {
            normalized
        }

        val labels = withoutWildcard.split(".")
        if (labels.size < 2) return false

        return labels.all { label ->
            label.isNotEmpty() &&
                label.length <= 63 &&
                !label.startsWith("-") &&
                !label.endsWith("-") &&
                label.all { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '-' }
        }
    }

    private fun extractHostnameList(raw: String): List<String> {
        return raw.split("|")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .map { if (it.length > 1) it.removeSuffix(".") else it }
            .distinct()
    }

    private fun findBestMatchingZone(hostname: String, zones: List<ZoneDto>): ZoneDto? {
        val normalizedHost = hostname.trim().lowercase().removeSuffix(".")
        return zones
            .filter { zone ->
                val normalizedZone = zone.name.trim().lowercase().removeSuffix(".")
                normalizedZone.isNotEmpty() &&
                    (normalizedHost == normalizedZone || normalizedHost.endsWith(".$normalizedZone"))
            }
            .maxByOrNull { it.name.trim().removeSuffix(".").length }
    }

    private fun formatErrors(errors: List<CloudflareErrorDto>): String {
        return errors.joinToString(", ") { "[${it.code}] ${it.message}" }
    }

    fun getDnsRecordListRequest(): List<DnsRecordListRequestDto> = dnsRecordListRequest

    fun getDnsRecordList(): List<DnsRecordDto> = dnsRecordList

    fun getRecordsPendingUpdate(): List<DnsRecordDto> = recordsPendingUpdate
}
