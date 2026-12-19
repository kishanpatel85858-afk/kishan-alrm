package com.example.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.data.local.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BillingUiState(
    val isConnected: Boolean = false,
    val availableProducts: List<ProductDetails> = emptyList(),
    val hasActiveSubscription: Boolean = false,
    val statusMessage: String = "Connecting to Google Play Billing...",
    val isLoading: Boolean = false
)

class BillingManager(
    private val context: Context,
    private val settingsDataStore: SettingsDataStore
) : PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(BillingUiState())
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .build()

    fun connectAndQuery() {
        if (billingClient.isReady) {
            querySubscriptions()
            restorePurchases()
            return
        }
        _state.value = _state.value.copy(isLoading = true)
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _state.value = _state.value.copy(
                        isConnected = true,
                        isLoading = false,
                        statusMessage = "Connected to Google Play Billing"
                    )
                    querySubscriptions()
                    restorePurchases()
                } else {
                    _state.value = _state.value.copy(
                        isConnected = false,
                        isLoading = false,
                        statusMessage = "Play Billing unavailable (${result.debugMessage.ifBlank { "Store not configured" }}). Use Developer Testing Mode below to test Pro features."
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.value = _state.value.copy(
                    isConnected = false,
                    isLoading = false,
                    statusMessage = "Play Billing disconnected"
                )
            }
        })
    }

    private fun querySubscriptions() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_PRO_MONTHLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_PRO_YEARLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                _state.value = _state.value.copy(
                    availableProducts = productDetailsList,
                    statusMessage = if (productDetailsList.isEmpty()) {
                        "No Play Console SKUs found for this test build. Enable Developer Testing Mode to evaluate Pro."
                    } else {
                        "Subscriptions ready"
                    }
                )
            }
        }
    }

    fun launchSubscriptionFlow(activity: Activity, productId: String) {
        val productDetails = _state.value.availableProducts.firstOrNull { it.productId == productId }
        if (productDetails == null) {
            _state.value = _state.value.copy(
                statusMessage = "SKU '$productId' is not registered in Play Console for this debug package. Use Developer Testing Mode below."
            )
            return
        }
        val offerToken = productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken ?: run {
            _state.value = _state.value.copy(statusMessage = "No subscription offer token available.")
            return
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(productDetails)
                        .setOfferToken(offerToken)
                        .build()
                )
            )
            .build()

        billingClient.launchBillingFlow(activity, flowParams)
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            connectAndQuery()
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                handlePurchases(purchases)
                _state.value = _state.value.copy(
                    statusMessage = if (purchases.any { it.purchaseState == Purchase.PurchaseState.PURCHASED }) {
                        "Pro subscription restored!"
                    } else {
                        "No active Play Store subscriptions found."
                    }
                )
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: List<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases != null) handlePurchases(purchases)
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.value = _state.value.copy(statusMessage = "Purchase cancelled")
            }
            else -> {
                _state.value = _state.value.copy(
                    statusMessage = "Billing response: ${billingResult.debugMessage.ifBlank { billingResult.responseCode.toString() }}"
                )
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        var active = false
        for (purchase in purchases) {
            if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                active = true
                if (!purchase.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient.acknowledgePurchase(ackParams) { }
                }
            }
        }
        _state.value = _state.value.copy(hasActiveSubscription = active)
        scope.launch {
            settingsDataStore.setPlaySubscription(active)
        }
    }

    companion object {
        const val PRODUCT_PRO_MONTHLY = "kishan_alarm_pro_monthly"
        const val PRODUCT_PRO_YEARLY = "kishan_alarm_pro_yearly"
    }
}
