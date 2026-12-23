package com.zoozy.link.core.billing

import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

sealed interface VerificationResult {
    data object Valid : VerificationResult
    data class Invalid(val reason: String) : VerificationResult

    /** Verification could not be completed now (for example no network); retry later, grant nothing. */
    data class Unavailable(val reason: String) : VerificationResult
}

fun interface PurchaseVerifier {
    suspend fun verify(purchase: VerifiablePurchase): VerificationResult
}

/**
 * Verifies the RSA signature Google Play attaches to every purchase using the app's license key
 * (Play Console > Monetize > Monetization setup). This proves the purchase JSON came from Play and
 * was not forged on the device, without needing a server.
 */
class SignatureVerifier(base64PublicKey: String) : PurchaseVerifier {

    private val publicKey: PublicKey? = runCatching {
        val decoded = Base64.getDecoder().decode(base64PublicKey.trim())
        KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(decoded))
    }.getOrNull()

    val isConfigured: Boolean get() = publicKey != null

    override suspend fun verify(purchase: VerifiablePurchase): VerificationResult {
        val key = publicKey ?: return VerificationResult.Invalid("Play license key is not configured")
        if (purchase.originalJson.isBlank() || purchase.signature.isBlank()) {
            return VerificationResult.Invalid("Missing purchase signature")
        }
        return runCatching {
            val signatureBytes = Base64.getDecoder().decode(purchase.signature)
            val verifier = Signature.getInstance("SHA1withRSA")
            verifier.initVerify(key)
            verifier.update(purchase.originalJson.toByteArray(Charsets.UTF_8))
            if (verifier.verify(signatureBytes)) VerificationResult.Valid else VerificationResult.Invalid("Signature mismatch")
        }.getOrElse { VerificationResult.Invalid("Signature could not be decoded") }
    }
}

/**
 * Optional server verification. The backend should call the Google Play Developer API
 * (purchases.products.get) with the token and answer `{"valid": true}` only for purchased tokens.
 * See docs/BILLING.md for the contract.
 */
class RemoteVerifier(
    private val endpoint: String,
    private val packageName: String,
    private val transport: suspend (url: String, body: String) -> Pair<Int, String> = ::httpPost,
) : PurchaseVerifier {

    override suspend fun verify(purchase: VerifiablePurchase): VerificationResult {
        val body = buildString {
            append("{\"packageName\":\"").append(escape(packageName)).append("\",")
            append("\"productId\":\"").append(escape(purchase.productIds.firstOrNull().orEmpty())).append("\",")
            append("\"purchaseToken\":\"").append(escape(purchase.purchaseToken)).append("\"}")
        }
        val (code, response) = runCatching { transport(endpoint, body) }
            .getOrElse { return VerificationResult.Unavailable("Verification server unreachable") }
        return when {
            code in 500..599 || code == 429 -> VerificationResult.Unavailable("Verification server error $code")
            code != 200 -> VerificationResult.Invalid("Verification rejected ($code)")
            Regex("\"valid\"\\s*:\\s*true").containsMatchIn(response) -> VerificationResult.Valid
            else -> VerificationResult.Invalid("Server reported invalid purchase")
        }
    }

    private fun escape(value: String) = value.replace("\\", "\\\\").replace("\"", "\\\"")

    companion object {
        @Suppress("BlockingMethodInNonBlockingContext")
        suspend fun httpPost(url: String, body: String): Pair<Int, String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            try {
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                code to (stream?.bufferedReader()?.use { it.readText() } ?: "")
            } finally {
                connection.disconnect()
            }
        }
    }
}

/** Requires every configured verifier to accept the purchase. */
class CompositeVerifier(private val verifiers: List<PurchaseVerifier>) : PurchaseVerifier {
    override suspend fun verify(purchase: VerifiablePurchase): VerificationResult {
        if (verifiers.isEmpty()) return VerificationResult.Invalid("No verifier configured")
        for (verifier in verifiers) {
            val result = verifier.verify(purchase)
            if (result != VerificationResult.Valid) return result
        }
        return VerificationResult.Valid
    }
}
