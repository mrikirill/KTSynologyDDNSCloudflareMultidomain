import cli.CliAction
import cli.CliParser
import config.BuildConfig
import config.Config
import data.CloudflareServiceImpl
import data.IpifyServiceImpl
import domain.CloudflareDDNSController
import domain.SynologyException
import domain.SynologyOutput
import io.ktor.client.*
import io.ktor.client.engine.curl.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import platform.posix.getenv
import system.StderrDebugLogger
import system.SystemInfo
import system.TempCaBundle

/**
 * Synology DDNS native agent for Cloudflare.
 *
 * From /etc.defaults/ddns_provider.conf:
 *   Parameters passed by Synology: ($1=username/hostnames, $2=password/token, $3=hostname, $4=ip)
 *   Status codes printed to stdout: good, nochg, nohost, abuse, notfqdn, badauth, 911, badagent, badresolv, badconn, badparam
 */
@OptIn(ExperimentalForeignApi::class)
fun main(args: Array<String>) = runBlocking {
    val envToken = getenv(Config.ENV_CLOUDFLARE_API_TOKEN)?.toKString()

    when (val action = CliParser.parse(args, envToken)) {
        is CliAction.ShowVersion -> {
            println(CliParser.versionText())
            return@runBlocking
        }

        is CliAction.ShowHelp -> {
            println(CliParser.helpText())
            return@runBlocking
        }

        is CliAction.Invalid -> {
            val logger = StderrDebugLogger(action.debug)
            logger.debug("Agent version: ${BuildConfig.APP_VERSION}")
            logger.debug("System: ${SystemInfo.describe()}")
            logger.debug(action.reason)
            println(SynologyOutput.BAD_PARAMS)
            return@runBlocking
        }

        is CliAction.Run -> {
            val logger = StderrDebugLogger(action.debug)
            logger.debug("Debug mode enabled (version ${BuildConfig.APP_VERSION})")
            logger.debug("System: ${SystemInfo.describe()}")
            logger.debug("Hostnames: ${action.hostnames}")
            logger.debug("Token source: ${if (!envToken.isNullOrBlank() && action.apiToken == envToken.trim()) Config.ENV_CLOUDFLARE_API_TOKEN else "CLI argument"} (****)")

            val tempCaBundle = TempCaBundle.create(logger = logger)
            val httpClient = HttpClient(Curl) {
                expectSuccess = true
                engine {
                    if (tempCaBundle != null) {
                        caInfo = tempCaBundle.path
                        logger.debug("CA bundle: ${tempCaBundle.path}")
                    } else {
                        logger.debug("WARNING: Failed to write CA bundle to temp file, TLS verification may fail")
                    }
                }
                install(DefaultRequest) {
                    header(HttpHeaders.UserAgent, Config.USER_AGENT)
                }
                install(HttpTimeout) {
                    requestTimeoutMillis = Config.REQUEST_TIMEOUT_MILLIS
                    connectTimeoutMillis = Config.CONNECT_TIMEOUT_MILLIS
                }
                install(ContentNegotiation) {
                    json(Json {
                        ignoreUnknownKeys = true
                    })
                }
            }

            try {
                val ipifyService = IpifyServiceImpl(httpClient)

                val ipv4 = action.ipv4 ?: try {
                    logger.debug("Fetching IPv4 address from ipify...")
                    val detectedIp = ipifyService.getIpV4().ip.trim()
                    logger.debug("IPv4 address: $detectedIp")
                    detectedIp
                } catch (e: Exception) {
                    logger.debug("Failed to fetch IPv4: ${e::class.simpleName} - ${e.message}")
                    println(SynologyOutput.BAD_CONN)
                    return@runBlocking
                }

                logger.debug("IPv4: $ipv4")

                val ipv6 = try {
                    logger.debug("Fetching IPv6 address from ipify...")
                    val detectedIp = ipifyService.getIpV6().ip.trim()
                    logger.debug("IPv6 address: $detectedIp")
                    detectedIp
                } catch (e: Exception) {
                    logger.debug("IPv6 not available: ${e::class.simpleName} - ${e.message}")
                    null
                }

                val controller = CloudflareDDNSController(
                    cloudflareService = CloudflareServiceImpl(
                        httpClient = httpClient,
                        cloudflareApiKey = action.apiToken,
                    ),
                    ipv4 = ipv4,
                    ipv6 = ipv6,
                    hostnameList = action.hostnames,
                    logger = logger,
                )

                try {
                    logger.debug("Step 1/4: Verifying Cloudflare API token...")
                    controller.verifyToken()
                    logger.debug("Step 1/4: Token verified successfully")

                    logger.debug("Step 2/4: Matching hostnames with Cloudflare zones...")
                    controller.matchHostnamesWithZones()
                    logger.debug("Step 2/4: Matched ${controller.getDnsRecordListRequest().size} DNS record request(s)")

                    logger.debug("Step 3/4: Fetching existing DNS records...")
                    controller.setDnsRecords()
                    logger.debug(
                        "Step 3/4: Found ${controller.getDnsRecordList().size} DNS record(s) " +
                            "(${controller.getRecordsPendingUpdate().size} need update)",
                    )

                    logger.debug("Step 4/4: Updating DNS records...")
                    val status = controller.updateDnsRecords()
                    logger.debug("Step 4/4: Finished with status '$status'")
                    println(status)
                } catch (e: SynologyException) {
                    e.detail?.let { logger.debug(it) }
                    println(e.message)
                } catch (e: Exception) {
                    logger.debug("Unexpected error: ${e::class.simpleName} - ${e.message}")
                    val message = e.message.orEmpty()
                    if (message.contains("SSL", ignoreCase = true) || message.contains("certificate", ignoreCase = true)) {
                        logger.debug("TLS verification failed. Hint: Ensure CA certificates are installed or check network TLS interception")
                        println(SynologyOutput.BAD_CONN)
                    } else {
                        println(SynologyOutput.UNKNOWN_ERROR)
                    }
                }
            } finally {
                httpClient.close()
                tempCaBundle?.close()
            }
        }
    }
}
