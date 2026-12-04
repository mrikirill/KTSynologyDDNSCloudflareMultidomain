package config

object Config {
    const val REQUEST_TIMEOUT_MILLIS = 60_000L
    const val CONNECT_TIMEOUT_MILLIS = 15_000L
    const val IPV6_REQUEST_TIMEOUT_MILLIS = 10_000L
    const val IPV6_CONNECT_TIMEOUT_MILLIS = 5_000L
    const val HEADER_AUTHORIZATION = "Authorization"
    const val ENV_CLOUDFLARE_API_TOKEN = "CLOUDFLARE_API_TOKEN"
    val USER_AGENT: String = "KTSynologyDDNSCloudflareMultidomain/${BuildConfig.APP_VERSION}"
}
