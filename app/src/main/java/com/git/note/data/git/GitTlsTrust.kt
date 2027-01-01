package com.git.note.data.git

import java.io.ByteArrayInputStream
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * HTTPS 自签证书支持。
 *
 * 仅把用户显式提供的证书加入信任列表，并与系统默认信任列表取并集；
 * 不做「信任所有证书」的降级，也不关闭域名校验（HostnameVerifier 保持系统默认）。
 */
object GitTlsTrust {

    private const val MAX_CERT_LENGTH = 64 * 1024
    private const val BEGIN_CERT = "-----BEGIN CERTIFICATE-----"

    /** 已应用到 JVM 的证书内容；null 表示当前使用系统默认配置。 */
    @Volatile
    private var appliedPem: String? = null

    /**
     * 校验并整理用户输入的 PEM 证书。为空时返回空字符串。
     */
    fun normalize(pem: String): String {
        val trimmed = pem.trim().replace("\r\n", "\n")
        if (trimmed.isEmpty()) return ""
        if (trimmed.length > MAX_CERT_LENGTH) {
            throw GitException("证书内容过大（最多 64 KB）")
        }
        val normalized = if (trimmed.contains(BEGIN_CERT)) {
            trimmed
        } else {
            "$BEGIN_CERT\n$trimmed\n-----END CERTIFICATE-----"
        }
        parseCertificates(normalized)
        return normalized
    }

    /**
     * 将证书应用到 JGit 的 HTTPS 连接。空字符串会恢复到系统默认信任配置。
     */
    @Synchronized
    fun apply(pem: String?) {
        val raw = pem?.trim().orEmpty()
        val normalized = if (raw.isEmpty()) "" else normalize(raw)
        if (appliedPem == normalized) return
        if (normalized.isEmpty()) {
            if (appliedPem != null) {
                HttpsURLConnection.setDefaultSSLSocketFactory(
                    SSLContext.getDefault().socketFactory
                )
                appliedPem = null
            }
            return
        }
        val certs = parseCertificates(normalized)
        val customKeyStore = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null)
            certs.forEachIndexed { index, cert ->
                setCertificateEntry("git-note-custom-$index", cert)
            }
        }
        val customTrustManager = trustManager(customKeyStore)
        val systemTrustManager = trustManager(null)
        val combined = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                throw CertificateException("不支持客户端证书校验")
            }

            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                try {
                    customTrustManager.checkServerTrusted(chain, authType)
                } catch (_: Exception) {
                    systemTrustManager.checkServerTrusted(chain, authType)
                }
            }

            override fun getAcceptedIssuers(): Array<X509Certificate> =
                (customTrustManager.acceptedIssuers + systemTrustManager.acceptedIssuers)
                    .distinctBy { it.encoded.contentToString() }
                    .toTypedArray()
        }
        val context = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(combined), SecureRandom())
        }
        HttpsURLConnection.setDefaultSSLSocketFactory(context.socketFactory)
        appliedPem = normalized
    }

    private fun trustManager(keyStore: KeyStore?): X509TrustManager {
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        factory.init(keyStore)
        return factory.trustManagers
            .filterIsInstance<X509TrustManager>()
            .firstOrNull()
            ?: throw GitException("无法初始化 HTTPS 证书校验")
    }

    private fun parseCertificates(pem: String): List<X509Certificate> {
        return try {
            val factory = CertificateFactory.getInstance("X.509")
            val certs = factory
                .generateCertificates(ByteArrayInputStream(pem.toByteArray(Charsets.UTF_8)))
                .filterIsInstance<X509Certificate>()
            if (certs.isEmpty()) {
                throw GitException("证书内容为空或不是有效的 X.509 证书")
            }
            certs
        } catch (e: GitException) {
            throw e
        } catch (e: Exception) {
            throw GitException("证书格式不正确，请粘贴 PEM 格式的 X.509 证书", e)
        }
    }
}
