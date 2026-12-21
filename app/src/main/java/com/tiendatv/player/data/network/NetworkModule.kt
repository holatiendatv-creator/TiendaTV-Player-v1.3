package com.tiendatv.player.data.network

import com.tiendatv.player.config.AppConfig
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

object NetworkModule {
    /**
     * IPv4-preferred DNS resolver: avoids 2-4s broken IPv6 fallback hangs common on
     * Firestick, Android TV boxes, and residential ISP routers.
     */
    private val ipv4PreferredDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = Dns.SYSTEM.lookup(hostname)
            val v4 = all.filterIsInstance<Inet4Address>()
            return if (v4.isNotEmpty()) v4 + all.filterNot { it is Inet4Address } else all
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
     * Client tuned for Live TV IPTV streaming (.ts & HLS .m3u8):
     * - IPv4-first DNS + HTTP/1.1 (avoids HTTP/2 stalling on Xtream/nginx IPTV edge servers)
     * - Compact connection pool so single-connection IPTV accounts never hit connection-limit throttling
     */
    val streamClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(ipv4PreferredDns)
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
     * - Warm connection pooling for instant Skip Intro, +/-10s seeks, and Next Episode transitions
     * - 30s read timeout so paused VOD buffer refills never trip false ExecutionExceptions while hung sockets still recover
     */
    val vodStreamClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(ipv4PreferredDns)
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(4, 30, TimeUnit.SECONDS))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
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
