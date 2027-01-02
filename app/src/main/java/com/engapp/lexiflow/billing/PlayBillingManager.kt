package com.engapp.lexiflow.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.engapp.lexiflow.data.local.SettingsStore
import com.engapp.lexiflow.domain.TrialAndProPolicy
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BillingUiState(
    val isConnected: Boolean = false,
    val isPurchasing: Boolean = false,
    val isRestoring: Boolean = false,
    val isPendingPurchase: Boolean = false,
    val formattedPrice: String = "",
    val productLoaded: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

class PlayBillingManager(
    context: Context,
    private val settingsStore: SettingsStore
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> })
    private val _state = MutableStateFlow(BillingUiState())
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    @Volatile
    private var proProductDetails: ProductDetails? = null
    @Volatile
    private var reconnectAttempt = 0
    @Volatile
    private var connecting = false
    @Volatile
    private var lastLang: AppLang = AppLang.PL

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            _state.update { it.copy(isConnected = true) }
            scope.launch {
                queryProProductDetails()
                refreshPurchasesInternal(userInitiated = false, lang = lastLang)
            }
            return
        }
        if (connecting) return
        connecting = true
        try {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    connecting = false
                    if (result.responseCode == BillingResponseCode.OK) {
                        reconnectAttempt = 0
                        _state.update { it.copy(isConnected = true) }
                        scope.launch {
                            queryProProductDetails()
                            refreshPurchasesInternal(userInitiated = false, lang = lastLang)
                        }
                    } else {
                        _state.update { it.copy(isConnected = false) }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    connecting = false
                    _state.update { it.copy(isConnected = false) }
                    scheduleReconnect()
                }
            })
        } catch (_: Throwable) {
            connecting = false
            _state.update { it.copy(isConnected = false) }
        }
    }

    private fun scheduleReconnect() {
        val attempt = reconnectAttempt
        if (attempt >= 3) return
        reconnectAttempt = attempt + 1
        val delayMs = (2_000L shl attempt).coerceAtMost(8_000L)
        scope.launch {
            delay(delayMs)
            if (!billingClient.isReady && !connecting) {
                startConnection()
            }
        }
    }

    private suspend fun queryProProductDetails() {
        if (!billingClient.isReady) return
        try {
            val product = QueryProductDetailsParams.Product.newBuilder()
                .setProductId(TrialAndProPolicy.PRO_PRODUCT_ID)
                .setProductType(ProductType.INAPP)
                .build()
            val params = QueryProductDetailsParams.newBuilder()
                .setProductList(listOf(product))
                .build()
            val result = billingClient.queryProductDetails(params)
            if (result.billingResult.responseCode == BillingResponseCode.OK) {
                val details = result.productDetailsList?.firstOrNull {
                    it.productId == TrialAndProPolicy.PRO_PRODUCT_ID
                }
                proProductDetails = details
                val price = details?.oneTimePurchaseOfferDetailsList
                    ?.firstOrNull()
                    ?.formattedPrice
                    .orEmpty()
                _state.update {
                    it.copy(
                        formattedPrice = price,
                        productLoaded = details != null
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Keep graceful fallback price label when Play Store is unavailable
        }
    }

    fun refreshPurchases(userInitiated: Boolean = false, lang: AppLang = AppLang.PL) {
        lastLang = lang
        if (!billingClient.isReady) {
            if (userInitiated) {
                _state.update {
                    it.copy(
                        isRestoring = false,
                        statusMessage = lang.pick(
                            "Nie udało się połączyć z Google Play. Sprawdź połączenie z internetem i spróbuj ponownie.",
                            "Could not connect to Google Play. Check your internet connection and try again."
                        ),
                        isError = true
                    )
                }
            }
            startConnection()
            return
        }
        scope.launch {
            refreshPurchasesInternal(userInitiated = userInitiated, lang = lang)
        }
    }

    private suspend fun refreshPurchasesInternal(userInitiated: Boolean, lang: AppLang) {
        if (userInitiated) {
            _state.update { it.copy(isRestoring = true, statusMessage = null, isError = false) }
        }
        try {
            val params = QueryPurchasesParams.newBuilder()
                .setProductType(ProductType.INAPP)
                .build()
            val res = billingClient.queryPurchasesAsync(params)
            if (res.billingResult.responseCode != BillingResponseCode.OK) {
                // Never revoke local entitlement when offline or Play returns a transient error
                if (userInitiated) {
                    _state.update {
                        it.copy(
                            isRestoring = false,
                            statusMessage = lang.pick(
                                "Nie udało się sprawdzić zakupów w Google Play (kod ${res.billingResult.responseCode}).",
                                "Could not check Google Play purchases (code ${res.billingResult.responseCode})."
                            ),
                            isError = true
                        )
                    }
                }
                return
            }
            val matching = res.purchasesList.filter { p ->
                @Suppress("DEPRECATION")
                val ids = p.products
                TrialAndProPolicy.PRO_PRODUCT_ID in ids
            }
            val purchased = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            val pending = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PENDING }

            if (purchased != null) {
                acknowledgeIfNeeded(purchased)
                settingsStore.setProUnlocked(true)
                _state.update {
                    it.copy(
                        isRestoring = false,
                        isPurchasing = false,
                        isPendingPurchase = false,
                        statusMessage = if (userInitiated) {
                            lang.pick("Przywrócono zakup LexiFlow Pro! ✓", "LexiFlow Pro purchase restored! ✓")
                        } else it.statusMessage,
                        isError = false
                    )
                }
            } else if (pending != null) {
                _state.update {
                    it.copy(
                        isRestoring = false,
                        isPurchasing = false,
                        isPendingPurchase = true,
                        statusMessage = lang.pick(
                            "Płatność w Google Play oczekuje na potwierdzenie.",
                            "Your Google Play payment is pending confirmation."
                        ),
                        isError = false
                    )
                }
            } else {
                // Confirmed OK response from Google Play with zero owned Pro purchase
                settingsStore.setProUnlocked(false)
                _state.update {
                    it.copy(
                        isRestoring = false,
                        isPendingPurchase = false,
                        statusMessage = if (userInitiated) {
                            lang.pick(
                                "Nie znaleziono wcześniejszego zakupu na tym koncie Google.",
                                "No previous Pro purchase was found on this Google account."
                            )
                        } else it.statusMessage,
                        isError = userInitiated
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            if (userInitiated) {
                _state.update {
                    it.copy(
                        isRestoring = false,
                        statusMessage = lang.pick(
                            "Wystąpił błąd podczas przywracania zakupu.",
                            "An error occurred while restoring your purchase."
                        ),
                        isError = true
                    )
                }
            }
        }
    }

    fun launchPurchaseFlow(activity: Activity, lang: AppLang = AppLang.PL) {
        lastLang = lang
        if (!billingClient.isReady) {
            startConnection()
            _state.update {
                it.copy(
                    isPurchasing = false,
                    statusMessage = lang.pick(
                        "Łączenie z Google Play... Spróbuj ponownie za chwilę.",
                        "Connecting to Google Play... Please try again in a moment."
                    ),
                    isError = false
                )
            }
            return
        }
        val details = proProductDetails
        if (details == null) {
            _state.update { it.copy(isPurchasing = true, statusMessage = null, isError = false) }
            scope.launch {
                queryProProductDetails()
                if (proProductDetails == null) {
                    _state.update {
                        it.copy(
                            isPurchasing = false,
                            statusMessage = lang.pick(
                                "Produkt zakupu (${TrialAndProPolicy.PRO_PRODUCT_ID}) nie jest jeszcze aktywny w Google Play Console.",
                                "The Google Play product (${TrialAndProPolicy.PRO_PRODUCT_ID}) is not active in Play Console yet."
                            ),
                            isError = false
                        )
                    }
                } else {
                    launchBillingFlowInternal(activity, proProductDetails!!, lang)
                }
            }
            return
        }
        launchBillingFlowInternal(activity, details, lang)
    }

    private fun launchBillingFlowInternal(
        activity: Activity,
        details: ProductDetails,
        lang: AppLang
    ) {
        _state.update { it.copy(isPurchasing = true, statusMessage = null, isError = false) }
        val offerToken = details.oneTimePurchaseOfferDetailsList
            ?.firstOrNull()
            ?.offerToken
        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        if (!offerToken.isNullOrBlank()) {
            productParamsBuilder.setOfferToken(offerToken)
        }
        val productParams = productParamsBuilder.build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingResponseCode.OK) {
            _state.update {
                it.copy(
                    isPurchasing = false,
                    statusMessage = lang.pick(
                        "Nie udało się otworzyć płatności Google Play (kod ${result.responseCode}).",
                        "Could not open Google Play checkout (code ${result.responseCode})."
                    ),
                    isError = true
                )
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        val lang = lastLang
        when (result.responseCode) {
            BillingResponseCode.OK -> {
                val matching = purchases.orEmpty().filter {
                    @Suppress("DEPRECATION")
                    val ids = it.products
                    TrialAndProPolicy.PRO_PRODUCT_ID in ids
                }
                if (matching.isEmpty()) {
                    _state.update { it.copy(isPurchasing = false) }
                    return
                }
                scope.launch {
                    val purchased = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                    val pending = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PENDING }
                    when {
                        purchased != null -> {
                            acknowledgeIfNeeded(purchased)
                            settingsStore.setProUnlocked(true)
                            _state.update {
                                it.copy(
                                    isPurchasing = false,
                                    isPendingPurchase = false,
                                    statusMessage = lang.pick(
                                        "Dziękujemy! LexiFlow Pro jest teraz odblokowane na zawsze. ✓",
                                        "Thank you! LexiFlow Pro is now unlocked forever. ✓"
                                    ),
                                    isError = false
                                )
                            }
                        }
                        pending != null -> {
                            _state.update {
                                it.copy(
                                    isPurchasing = false,
                                    isPendingPurchase = true,
                                    statusMessage = lang.pick(
                                        "Płatność oczekuje na zaksięgowanie w Google Play.",
                                        "Your payment is pending settlement in Google Play."
                                    ),
                                    isError = false
                                )
                            }
                        }
                        else -> _state.update { it.copy(isPurchasing = false) }
                    }
                }
            }
            BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _state.update { it.copy(isPurchasing = false) }
                refreshPurchases(userInitiated = true, lang = lang)
            }
            BillingResponseCode.USER_CANCELED -> {
                _state.update { it.copy(isPurchasing = false) }
            }
            else -> {
                _state.update {
                    it.copy(
                        isPurchasing = false,
                        statusMessage = lang.pick(
                            "Płatność nie powiodła się (kod ${result.responseCode}).",
                            "Payment did not complete (code ${result.responseCode})."
                        ),
                        isError = true
                    )
                }
            }
        }
    }

    private suspend fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        try {
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.acknowledgePurchase(params)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Play will retry on the next queryPurchasesAsync session
        }
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null, isError = false) }
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
        _state.update { it.copy(isConnected = false) }
    }
}
