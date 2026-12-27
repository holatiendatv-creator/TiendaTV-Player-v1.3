package com.tiendatv.player.data.network

import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.player.SecureDnsMode
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

object NetworkModule {
    @Volatile
    var secureDnsMode: SecureDnsMode = SecureDnsMode.AUTO

    private val dohBootstrapClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    private val cloudflareDoh: Dns by lazy {
        DnsOverHttps.Builder()
            .client(dohBootstrapClient)
            .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("1.1.1.1"),
                InetAddress.getByName("1.0.0.1")
            )
            .includeIPv6(false)
            .build()
    }

    private val googleDoh: Dns by lazy {
        DnsOverHttps.Builder()
            .client(dohBootstrapClient)
            .url("https://dns.google/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("8.8.8.8"),
                InetAddress.getByName("8.8.4.4")
            )
            .includeIPv6(false)
            .build()
    }

    private val adguardDoh: Dns by lazy {
        DnsOverHttps.Builder()
            .client(dohBootstrapClient)
            .url("https://dns.adguard-dns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("94.140.140.140"),
                InetAddress.getByName("94.140.141.141")
            )
            .includeIPv6(false)
            .build()
    }

    private fun preferIpv4(all: List<InetAddress>): List<InetAddress> {
        val v4 = all.filterIsInstance<Inet4Address>()
        return if (v4.isNotEmpty()) v4 + all.filterNot { it is Inet4Address } else all
    }

    /**
     * Secure DNS (DoH) + IPv4-preferred DNS resolver:
     * - AUTO: uses device DNS first and automatically falls back to Cloudflare 1.1.1.1 -> Google 8.8.8.8
     *   if the ISP blocks or fails to resolve the IPTV domain.
     * - CLOUDFLARE / GOOGLE / ADGUARD: resolves over encrypted DNS-over-HTTPS (with safe fallback to system DNS).
     */
    private val ipv4PreferredDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val mode = secureDnsMode
            val primaryResolver: Dns = when (mode) {
                SecureDnsMode.CLOUDFLARE -> cloudflareDoh
                SecureDnsMode.GOOGLE -> googleDoh
                SecureDnsMode.ADGUARD -> adguardDoh
                SecureDnsMode.AUTO -> Dns.SYSTEM
            }
            val primary = runCatching { primaryResolver.lookup(hostname) }.getOrNull()
            if (!primary.isNullOrEmpty()) {
                return preferIpv4(primary)
            }
            // Fallback chain so blocked ISP DNS or unreachable DoH never breaks playback
            val fallbacks = when (mode) {
                SecureDnsMode.AUTO -> listOf(cloudflareDoh, googleDoh)
                else -> listOf(Dns.SYSTEM, cloudflareDoh, googleDoh)
            }
            for (fb in fallbacks) {
                val res = runCatching { fb.lookup(hostname) }.getOrNull()
                if (!res.isNullOrEmpty()) {
                    return preferIpv4(res)
                }
            }
            throw UnknownHostException("Unable to resolve host: $hostname")
        }
    }

    /** Client tuned for API requests and large streaming JSON/M3U catalog downloads. */
    val apiClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(ipv4PreferredDns)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", AppConfig.USER_AGENT)
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    /**
     * IPTV media-only permissive TLS helper:
     * Many Xtream edge redirect nodes and alternate ports (:8880, :8443) serve self-signed or
     * IP-mismatched certificates, which otherwise trigger OkHttpDataSource ExecutionException loops.
     * Applied ONLY to media stream clients (never to apiClient or DoH).
     */
    private fun OkHttpClient.Builder.applyIptvMediaSsl(): OkHttpClient.Builder {
        runCatching {
            val trustAll = object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
            val sslCtx = SSLContext.getInstance("TLS")
            sslCtx.init(null, arrayOf(trustAll), SecureRandom())
            sslSocketFactory(sslCtx.socketFactory, trustAll)
            hostnameVerifier { _, _ -> true }
        }
        return this
    }

    /**
     * Client tuned for Live TV IPTV streaming (.ts & HLS .m3u8):
     * - IPv4-first Secure DNS + HTTP/1.1 + IPTV-compatible TLS for edge redirects
     * - Compact connection pool so single-connection IPTV accounts never hit connection-limit throttling
     */
    val streamClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(ipv4PreferredDns)
            .applyIptvMediaSsl()
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(3, 15, TimeUnit.SECONDS))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(14, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", AppConfig.STREAM_USER_AGENT)
                    .header("Accept", "*/*")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    /**
     * Client tuned for Movies & Series VOD streaming:
     * - Short 10s idle keep-alive so nginx never hands back half-closed stale TCP sockets
     * - 25s read timeout prevents false ExecutionExceptions during deep buffer refills, while
     *   TiendaPlayerController's 10s buffer-growth watchdog catches genuinely frozen sockets
     */
    val vodStreamClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(ipv4PreferredDns)
            .applyIptvMediaSsl()
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(2, 10, TimeUnit.SECONDS))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", AppConfig.STREAM_USER_AGENT)
                    .header("Accept", "*/*")
                    .build()
                chain.proceed(req)
            }
            .build()
    }
}
