package com.zoozy.link.core.billing

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class PurchaseProcessorTest {

    private class FakeOperations : BillingOperations {
        var consumeSucceeds = true
        var acknowledgeSucceeds = true
        val consumed = mutableListOf<String>()
        val acknowledged = mutableListOf<String>()
        override suspend fun consume(purchaseToken: String): Boolean {
            if (consumeSucceeds) consumed += purchaseToken
            return consumeSucceeds
        }
        override suspend fun acknowledge(purchaseToken: String): Boolean {
            if (acknowledgeSucceeds) acknowledged += purchaseToken
            return acknowledgeSucceeds
        }
    }

    private class FakeStore : EntitlementStore {
        val states = mutableMapOf<String, PurchaseRecordState>()
        val credited = mutableMapOf<String, ProductGrant>()
        val entitlements = mutableMapOf<String, Boolean>()
        override suspend fun stateOf(purchaseToken: String) = states[purchaseToken]
        override suspend fun recordState(purchase: VerifiablePurchase, productId: String, state: PurchaseRecordState) {
            states[purchase.purchaseToken] = state
        }
        override suspend fun grantConsumable(purchase: VerifiablePurchase, productId: String, grant: ProductGrant): Boolean {
            if (purchase.purchaseToken in credited) return false
            credited[purchase.purchaseToken] = grant
            states[purchase.purchaseToken] = PurchaseRecordState.GRANTED
            return true
        }
        override suspend fun setEntitlement(productId: String, active: Boolean, purchaseToken: String?) {
            entitlements[productId] = active
        }
        override suspend fun activeEntitlements() = entitlements.filterValues { it }.keys
    }

    private val ops = FakeOperations()
    private val store = FakeStore()
    private val alwaysValid = PurchaseVerifier { VerificationResult.Valid }

    private fun purchase(
        product: String,
        token: String = "token-$product",
        status: PurchaseStatus = PurchaseStatus.PURCHASED,
        acknowledged: Boolean = false,
        json: String = "{}",
        signature: String = "sig",
    ) = VerifiablePurchase(listOf(product), token, "order-$token", status, acknowledged, json, signature, 1, 0)

    @Test
    fun consumableIsCreditedOnceThenConsumed() = runTest {
        val processor = PurchaseProcessor(ops, alwaysValid, store)
        val p = purchase(BillingProducts.COIN_1500)
        assertThat(processor.process(p)).isEqualTo(ProcessResult.Granted(BillingProducts.COIN_1500))
        assertThat(store.credited[p.purchaseToken]!!.coins).isEqualTo(1500)
        assertThat(ops.consumed).containsExactly(p.purchaseToken)
        assertThat(store.states[p.purchaseToken]).isEqualTo(PurchaseRecordState.COMPLETED)
        // Duplicate callback (e.g. listener + restore) never grants twice.
        assertThat(processor.process(p)).isEqualTo(ProcessResult.AlreadyProcessed(BillingProducts.COIN_1500))
        assertThat(store.credited).hasSize(1)
    }

    @Test
    fun failedConsumeKeepsCreditAndRetriesWithoutDoubleGrant() = runTest {
        val processor = PurchaseProcessor(ops, alwaysValid, store)
        val p = purchase(BillingProducts.HINT_BUNDLE)
        ops.consumeSucceeds = false
        assertThat(processor.process(p)).isEqualTo(ProcessResult.Granted(BillingProducts.HINT_BUNDLE))
        assertThat(store.states[p.purchaseToken]).isEqualTo(PurchaseRecordState.GRANTED)
        ops.consumeSucceeds = true
        assertThat(processor.process(p)).isEqualTo(ProcessResult.AlreadyProcessed(BillingProducts.HINT_BUNDLE))
        assertThat(ops.consumed).containsExactly(p.purchaseToken)
        assertThat(store.credited[p.purchaseToken]).isEqualTo(ProductGrant(hints = 15, shuffles = 10))
    }

    @Test
    fun nothingIsGrantedWhenVerificationFails() = runTest {
        val processor = PurchaseProcessor(ops, PurchaseVerifier { VerificationResult.Invalid("forged") }, store)
        val p = purchase(BillingProducts.COIN_5000)
        assertThat(processor.process(p)).isInstanceOf(ProcessResult.Rejected::class.java)
        assertThat(store.credited).isEmpty()
        assertThat(ops.consumed).isEmpty()
        assertThat(store.states[p.purchaseToken]).isEqualTo(PurchaseRecordState.REJECTED)
    }

    @Test
    fun unavailableVerificationRetriesLater() = runTest {
        val processor = PurchaseProcessor(ops, PurchaseVerifier { VerificationResult.Unavailable("offline") }, store)
        val result = processor.process(purchase(BillingProducts.PREMIUM_UNLOCK))
        assertThat(result).isInstanceOf(ProcessResult.RetryLater::class.java)
        assertThat(store.entitlements).isEmpty()
        assertThat(ops.acknowledged).isEmpty()
    }

    @Test
    fun pendingPurchaseIsRecordedButNotGranted() = runTest {
        val processor = PurchaseProcessor(ops, alwaysValid, store)
        val pending = purchase(BillingProducts.COIN_500, status = PurchaseStatus.PENDING)
        assertThat(processor.process(pending)).isEqualTo(ProcessResult.Pending(BillingProducts.COIN_500))
        assertThat(store.states[pending.purchaseToken]).isEqualTo(PurchaseRecordState.PENDING)
        assertThat(store.credited).isEmpty()
        // Later Play reports the same token as purchased.
        assertThat(processor.process(pending.copy(status = PurchaseStatus.PURCHASED))).isEqualTo(ProcessResult.Granted(BillingProducts.COIN_500))
        assertThat(store.credited[pending.purchaseToken]!!.coins).isEqualTo(500)
    }

    @Test
    fun nonConsumableActivatesOnlyAfterAcknowledgement() = runTest {
        val processor = PurchaseProcessor(ops, alwaysValid, store)
        val p = purchase(BillingProducts.PREMIUM_UNLOCK)
        ops.acknowledgeSucceeds = false
        assertThat(processor.process(p)).isInstanceOf(ProcessResult.RetryLater::class.java)
        assertThat(store.entitlements[BillingProducts.PREMIUM_UNLOCK]).isNull()
        ops.acknowledgeSucceeds = true
        assertThat(processor.process(p)).isEqualTo(ProcessResult.Granted(BillingProducts.PREMIUM_UNLOCK))
        assertThat(store.entitlements[BillingProducts.PREMIUM_UNLOCK]).isTrue()
        assertThat(ops.consumed).isEmpty()
    }

    @Test
    fun alreadyAcknowledgedPurchaseIsNotAcknowledgedAgain() = runTest {
        val processor = PurchaseProcessor(ops, alwaysValid, store)
        processor.process(purchase(BillingProducts.THEME_BUNDLE, acknowledged = true))
        assertThat(ops.acknowledged).isEmpty()
        assertThat(store.entitlements[BillingProducts.THEME_BUNDLE]).isTrue()
    }

    @Test
    fun restoreRevokesRefundedEntitlements() = runTest {
        val processor = PurchaseProcessor(ops, alwaysValid, store)
        processor.process(purchase(BillingProducts.PREMIUM_UNLOCK))
        processor.process(purchase(BillingProducts.THEME_BUNDLE))
        // Theme bundle was refunded: Play only reports premium now.
        processor.reconcile(listOf(purchase(BillingProducts.PREMIUM_UNLOCK, acknowledged = true)))
        assertThat(store.entitlements[BillingProducts.PREMIUM_UNLOCK]).isTrue()
        assertThat(store.entitlements[BillingProducts.THEME_BUNDLE]).isFalse()
    }

    @Test
    fun restoreRecoversEntitlementOnNewInstall() = runTest {
        val processor = PurchaseProcessor(ops, alwaysValid, store)
        processor.reconcile(listOf(purchase(BillingProducts.PREMIUM_UNLOCK, acknowledged = true)))
        assertThat(store.entitlements[BillingProducts.PREMIUM_UNLOCK]).isTrue()
    }

    @Test
    fun unknownProductsAreIgnored() = runTest {
        val processor = PurchaseProcessor(ops, alwaysValid, store)
        assertThat(processor.process(purchase("mystery"))).isInstanceOf(ProcessResult.UnknownProduct::class.java)
        assertThat(store.states).isEmpty()
    }

    @Test
    fun signatureVerifierAcceptsGenuineAndRejectsTampered() = runTest {
        val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val json = """{"orderId":"GPA.1","productId":"coin_500","purchaseToken":"abc"}"""
        val sig = Signature.getInstance("SHA1withRSA").run {
            initSign(keys.private)
            update(json.toByteArray())
            Base64.getEncoder().encodeToString(sign())
        }
        val verifier = SignatureVerifier(Base64.getEncoder().encodeToString(keys.public.encoded))
        assertThat(verifier.isConfigured).isTrue()
        assertThat(verifier.verify(purchase(BillingProducts.COIN_500, json = json, signature = sig))).isEqualTo(VerificationResult.Valid)
        val tampered = json.replace("coin_500", "coin_5000")
        assertThat(verifier.verify(purchase(BillingProducts.COIN_500, json = tampered, signature = sig))).isInstanceOf(VerificationResult.Invalid::class.java)
        assertThat(SignatureVerifier("").verify(purchase(BillingProducts.COIN_500))).isInstanceOf(VerificationResult.Invalid::class.java)
    }

    @Test
    fun remoteVerifierInterpretsServerResponses() = runTest {
        val ok = RemoteVerifier("https://example.invalid/verify", "com.zoozy.link") { _, body ->
            assertThat(body).contains("\"purchaseToken\":\"token-coin_500\"")
            200 to """{"valid": true}"""
        }
        assertThat(ok.verify(purchase(BillingProducts.COIN_500))).isEqualTo(VerificationResult.Valid)
        val bad = RemoteVerifier("u", "p") { _, _ -> 200 to """{"valid":false}""" }
        assertThat(bad.verify(purchase(BillingProducts.COIN_500))).isInstanceOf(VerificationResult.Invalid::class.java)
        val down = RemoteVerifier("u", "p") { _, _ -> 503 to "" }
        assertThat(down.verify(purchase(BillingProducts.COIN_500))).isInstanceOf(VerificationResult.Unavailable::class.java)
        val offline = RemoteVerifier("u", "p") { _, _ -> throw java.io.IOException("no network") }
        assertThat(offline.verify(purchase(BillingProducts.COIN_500))).isInstanceOf(VerificationResult.Unavailable::class.java)
    }

    @Test
    fun compositeVerifierRequiresAll() = runTest {
        val composite = CompositeVerifier(listOf(alwaysValid, PurchaseVerifier { VerificationResult.Invalid("no") }))
        assertThat(composite.verify(purchase(BillingProducts.COIN_500))).isInstanceOf(VerificationResult.Invalid::class.java)
        assertThat(CompositeVerifier(emptyList()).verify(purchase(BillingProducts.COIN_500))).isInstanceOf(VerificationResult.Invalid::class.java)
    }
}
