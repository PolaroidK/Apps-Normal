package de.solvex.kontaktkur.verbindung

import android.annotation.SuppressLint
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Base64
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager

/**
 * Vertraut ausschließlich dem Serverzertifikat, dessen SHA-256-Fingerabdruck (DER, base64url ohne Auffüllung) aus
 * dem QR-Code stammt. Zertifizierungsstellen und Hostnamen spielen keine Rolle: Der PC hat ein selbst
 * ausgestelltes Zertifikat, und seine Adresse im WLAN kann wechseln.
 */
@SuppressLint("CustomX509TrustManager")
class FingerabdruckPruefung(private val erwartet: String) : X509TrustManager {
    override fun checkServerTrusted(kette: Array<out X509Certificate>?, authTyp: String?) {
        val zertifikat = kette?.firstOrNull() ?: throw CertificateException("Der PC hat kein Zertifikat gesendet.")
        if (!MessageDigest.isEqual(fingerabdruck(zertifikat.encoded).toByteArray(), erwartet.toByteArray())) {
            throw CertificateException("Das Zertifikat des PCs passt nicht zur Kopplung.")
        }
    }

    override fun checkClientTrusted(kette: Array<out X509Certificate>?, authTyp: String?) =
        throw CertificateException("Die App nimmt keine Verbindungen an.")

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

    fun socketFactory(): SSLSocketFactory = SSLContext.getInstance("TLSv1.3").apply { init(null, arrayOf(this@FingerabdruckPruefung), null) }.socketFactory

    companion object {
        fun fingerabdruck(der: ByteArray): String =
            Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(der))
    }
}
