package cli

import config.BuildConfig
import config.Config

sealed class CliAction {
    data object ShowVersion : CliAction()
    data object ShowHelp : CliAction()
    data class Run(
        val hostnames: String,
        val apiToken: String,
        val ipv4: String?,
        val debug: Boolean,
    ) : CliAction()

    data class Invalid(
        val reason: String,
        val debug: Boolean,
    ) : CliAction()
}

object CliParser {
    fun parse(args: Array<String>, envToken: String? = null): CliAction {
        if (args.any { it == "--help" || it == "-h" }) {
            return CliAction.ShowHelp
        }
        if (args.any { it == "--version" || it == "-v" }) {
            return CliAction.ShowVersion
        }

        val debug = args.any { it == "--debug" }
        val positional = args.filter { it != "--debug" }
        val normalizedEnvToken = envToken?.trim()?.takeIf { it.isNotEmpty() }

        return when {
            positional.size >= 4 -> {
                val hostnames = positional[0].trim()
                val token = positional[1].trim().ifEmpty { normalizedEnvToken.orEmpty() }
                val ip = positional[3].trim()
                if (token.isEmpty()) {
                    CliAction.Invalid("Cloudflare API token is empty", debug)
                } else if (!isValidIpv4(ip)) {
                    CliAction.Invalid("Invalid IPv4 address: '$ip'", debug)
                } else {
                    CliAction.Run(hostnames = hostnames, apiToken = token, ipv4 = ip, debug = debug)
                }
            }

            positional.size == 2 -> {
                val hostnames = positional[0].trim()
                val token = positional[1].trim().ifEmpty { normalizedEnvToken.orEmpty() }
                if (token.isEmpty()) {
                    CliAction.Invalid("Cloudflare API token is empty", debug)
                } else {
                    CliAction.Run(hostnames = hostnames, apiToken = token, ipv4 = null, debug = debug)
                }
            }

            positional.size == 1 && normalizedEnvToken != null -> {
                CliAction.Run(
                    hostnames = positional[0].trim(),
                    apiToken = normalizedEnvToken,
                    ipv4 = null,
                    debug = debug,
                )
            }

            else -> CliAction.Invalid(
                "Invalid number of arguments: ${positional.size} (expected 2 or 4, or 1 with ${Config.ENV_CLOUDFLARE_API_TOKEN})",
                debug,
            )
        }
    }

    fun isValidIpv4(ip: String): Boolean {
        val parts = ip.split(".")
        if (parts.size != 4) return false
        return parts.all { part ->
            if (part.isEmpty() || part.length > 3) return false
            if (part.length > 1 && part.startsWith("0")) return false
            val num = part.toIntOrNull() ?: return false
            num in 0..255
        }
    }

    fun versionText(): String = "KTSynologyDDNSCloudflareMultidomain ${BuildConfig.APP_VERSION}"

    fun helpText(): String = """
        ${versionText()}
        Native Cloudflare DDNS agent for Synology DSM and SRM (multi-domain, subdomain, wildcard, IPv4/IPv6).

        Usage:
          Synology DDNS (4 args):
            KTSynologyDDNSCloudflareMultidomain.kexe "<hostnames>" "<api_token>" "<unused>" "<ipv4>" [--debug]

          Task Scheduler / Standalone (2 args, auto-detects IPv4 & IPv6):
            KTSynologyDDNSCloudflareMultidomain.kexe "<hostnames>" "<api_token>" [--debug]

          Task Scheduler with env var (${Config.ENV_CLOUDFLARE_API_TOKEN}):
            ${Config.ENV_CLOUDFLARE_API_TOKEN}="<api_token>" KTSynologyDDNSCloudflareMultidomain.kexe "<hostnames>" [--debug]

        Options:
          --debug           Print verbose diagnostic logs to stderr (token masked)
          -v, --version     Print agent version and exit
          -h, --help        Show this help message and exit

        Hostnames:
          Separate multiple hostnames with '|', e.g. "example.com|vpn.example.com|*.example.com"
    """.trimIndent()
}
