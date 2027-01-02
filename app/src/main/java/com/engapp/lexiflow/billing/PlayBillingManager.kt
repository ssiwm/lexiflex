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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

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
    private val connecting = AtomicBoolean(false)
    @Volatile
    private var lastLang: AppLang = AppLang.PL
    @Volatile
    private var pendingAckRetry = false
    @Volatile
    private var purchaseFlowActive = false
    @Volatile
    private var ackInFlight = false
    private val purchaseMutex = Mutex()

    private sealed interface ProductQueryResult {
        data class Loaded(val details: ProductDetails) : ProductQueryResult
        data object NotFound : ProductQueryResult
        data class Error(val responseCode: Int) : ProductQueryResult
    }

    internal sealed interface AckResult {
        data object Ok : AckResult
        data class TransientError(val responseCode: Int) : AckResult
        data class PermanentError(val responseCode: Int) : AckResult
    }

    init {
        scope.launch {
            lastLang = SettingsStore.readCachedLang(appContext)
        }
    }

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
        if (!connecting.compareAndSet(false, true)) return
        try {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    connecting.set(false)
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
                    connecting.set(false)
                    purchaseFlowActive = false
                    _state.update { it.copy(isConnected = false, isPurchasing = false) }
                    scheduleReconnect()
                }
            })
        } catch (_: Throwable) {
            connecting.set(false)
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
            if (!billingClient.isReady && !connecting.get()) {
                startConnection()
            }
        }
    }

    private suspend fun queryProProductDetails(): ProductQueryResult {
        if (!billingClient.isReady) return ProductQueryResult.Error(BillingResponseCode.SERVICE_DISCONNECTED)
        return try {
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
                if (details != null) ProductQueryResult.Loaded(details) else ProductQueryResult.NotFound
            } else {
                ProductQueryResult.Error(result.billingResult.responseCode)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            ProductQueryResult.Error(BillingResponseCode.ERROR)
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

    private suspend fun refreshPurchasesInternal(userInitiated: Boolean, lang: AppLang) = purchaseMutex.withLock {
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
                _state.update {
                    it.copy(
                        isRestoring = false,
                        isPurchasing = if (purchaseFlowActive) it.isPurchasing else false,
                        statusMessage = if (userInitiated) {
                            lang.pick(
                                "Nie udało się sprawdzić zakupów w Google Play (kod ${res.billingResult.responseCode}).",
                                "Could not check Google Play purchases (code ${res.billingResult.responseCode})."
                            )
                        } else it.statusMessage,
                        isError = if (userInitiated) true else it.isError
                    )
                }
                return@withLock
            }
            val matching = res.purchasesList.filter { p ->
                @Suppress("DEPRECATION")
                val ids = p.products
                TrialAndProPolicy.PRO_PRODUCT_ID in ids
            }
            val purchased = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            val pending = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PENDING }

            if (purchased != null) {
                val ackResult = acknowledgeIfNeeded(purchased)
                pendingAckRetry = ackResult is AckResult.TransientError
                settingsStore.setProUnlocked(true)
                purchaseFlowActive = false
                _state.update {
                    it.copy(
                        isRestoring = false,
                        isPurchasing = false,
                        isPendingPurchase = false,
                        statusMessage = when {
                            ackResult is AckResult.TransientError -> lang.pick(
                                "Odblokowano LexiFlow Pro! Potwierdzenie w Google Play zostanie ponowione automatycznie po powrocie do sieci.",
                                "LexiFlow Pro unlocked! Google Play confirmation will retry automatically when back online."
                            )
                            ackResult is AckResult.PermanentError -> lang.pick(
                                "Odblokowano LexiFlow Pro, ale potwierdzenie zakupu w Google Play zwróciło błąd (kod ${ackResult.responseCode}). Skontaktuj się ze wsparciem.",
                                "LexiFlow Pro unlocked, but Google Play confirmation returned an error (code ${ackResult.responseCode}). Please contact support."
                            )
                            userInitiated -> lang.pick("Przywrócono zakup LexiFlow Pro! ✓", "LexiFlow Pro purchase restored! ✓")
                            else -> it.statusMessage
                        },
                        isError = ackResult is AckResult.PermanentError
                    )
                }
            } else if (pending != null) {
                purchaseFlowActive = false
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
                if (!ackInFlight) {
                    pendingAckRetry = false
                    settingsStore.setProUnlocked(false)
                }
                _state.update {
                    it.copy(
                        isRestoring = false,
                        isPurchasing = if (purchaseFlowActive) it.isPurchasing else false,
                        isPendingPurchase = false,
                        statusMessage = if (userInitiated) {
                            lang.pick(
                                "Nie znaleziono wcześniejszego zakupu na tym koncie Google.",
                                "No previous Pro purchase was found on this Google account."
                            )
                        } else it.statusMessage,
                        isError = if (userInitiated) true else it.isError
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            _state.update {
                it.copy(
                    isRestoring = false,
                    isPurchasing = if (purchaseFlowActive) it.isPurchasing else false,
                    statusMessage = if (userInitiated) {
                        lang.pick(
                            "Wystąpił błąd podczas przywracania zakupu.",
                            "An error occurred while restoring your purchase."
                        )
                    } else it.statusMessage,
                    isError = if (userInitiated) true else it.isError
                )
            }
        }
    }

    fun launchPurchaseFlow(activity: Activity, lang: AppLang = AppLang.PL) {
        lastLang = lang
        if (!billingClient.isReady) {
            reconnectAttempt = 0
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
            val activityRef = WeakReference(activity)
            _state.update { it.copy(isPurchasing = true, statusMessage = null, isError = false) }
            scope.launch {
                when (val q = queryProProductDetails()) {
                    is ProductQueryResult.Loaded -> {
                        withContext(Dispatchers.Main.immediate) {
                            val act = activityRef.get()
                            if (act == null || act.isFinishing || act.isDestroyed) {
                                purchaseFlowActive = false
                                _state.update { it.copy(isPurchasing = false) }
                            } else {
                                launchBillingFlowInternal(act, q.details, lang)
                            }
                        }
                    }
                    is ProductQueryResult.NotFound -> {
                        purchaseFlowActive = false
                        _state.update {
                            it.copy(
                                isPurchasing = false,
                                statusMessage = lang.pick(
                                    "Produkt zakupu jest chwilowo niedostępny w Google Play. Spróbuj ponownie później.",
                                    "This purchase is temporarily unavailable in Google Play. Please try again later."
                                ),
                                isError = true
                            )
                        }
                    }
                    is ProductQueryResult.Error -> {
                        purchaseFlowActive = false
                        _state.update {
                            it.copy(
                                isPurchasing = false,
                                statusMessage = lang.pick(
                                    "Nie udało się pobrać ceny z Google Play (kod ${q.responseCode}). Sprawdź połączenie i spróbuj ponownie.",
                                    "Could not load product details from Google Play (code ${q.responseCode}). Check your connection and try again."
                                ),
                                isError = true
                            )
                        }
                    }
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
        if (activity.isFinishing || activity.isDestroyed) {
            purchaseFlowActive = false
            _state.update { it.copy(isPurchasing = false) }
            return
        }
        purchaseFlowActive = true
        _state.update { it.copy(isPurchasing = true, statusMessage = null, isError = false) }
        try {
            val offers = details.oneTimePurchaseOfferDetailsList.orEmpty()
            val offerToken = (offers.firstOrNull { it.offerTags.isNullOrEmpty() } ?: offers.firstOrNull())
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
                purchaseFlowActive = false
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
        } catch (_: Throwable) {
            purchaseFlowActive = false
            _state.update {
                it.copy(
                    isPurchasing = false,
                    statusMessage = lang.pick(
                        "Nie udało się uruchomić płatności Google Play. Spróbuj ponownie.",
                        "Could not start Google Play checkout. Please try again."
                    ),
                    isError = true
                )
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        purchaseFlowActive = false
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
                    purchaseMutex.withLock {
                        val purchased = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                        val pending = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PENDING }
                        when {
                            purchased != null -> {
                                val ackResult = acknowledgeIfNeeded(purchased)
                                pendingAckRetry = ackResult is AckResult.TransientError
                                settingsStore.setProUnlocked(true)
                                _state.update {
                                    it.copy(
                                        isPurchasing = false,
                                        isPendingPurchase = false,
                                        statusMessage = when (ackResult) {
                                            is AckResult.Ok -> lang.pick(
                                                "Dziękujemy! LexiFlow Pro jest teraz odblokowane na zawsze. ✓",
                                                "Thank you! LexiFlow Pro is now unlocked forever. ✓"
                                            )
                                            is AckResult.TransientError -> lang.pick(
                                                "Zakup odebrany! Potwierdzenie w Google Play zostanie dokończone automatycznie po połączeniu z siecią.",
                                                "Purchase received! Google Play confirmation will finish automatically when back online."
                                            )
                                            is AckResult.PermanentError -> lang.pick(
                                                "Zakup odebrany, ale potwierdzenie w Google Play zwróciło błąd (kod ${ackResult.responseCode}). Skontaktuj się ze wsparciem.",
                                                "Purchase received, but Google Play confirmation returned an error (code ${ackResult.responseCode}). Please contact support."
                                            )
                                        },
                                        isError = ackResult is AckResult.PermanentError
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

    private suspend fun acknowledgeIfNeeded(purchase: Purchase): AckResult {
        if (purchase.isAcknowledged) return AckResult.Ok
        ackInFlight = true
        try {
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            val backoffMs = longArrayOf(0L, 500L, 1_500L)
            var lastCode = BillingResponseCode.ERROR
            for (attempt in backoffMs.indices) {
                if (backoffMs[attempt] > 0L) delay(backoffMs[attempt])
                try {
                    val ackResult = billingClient.acknowledgePurchase(params)
                    if (ackResult.responseCode == BillingResponseCode.OK) return AckResult.Ok
                    lastCode = ackResult.responseCode
                    if (!isTransientAckError(lastCode)) return AckResult.PermanentError(lastCode)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    lastCode = BillingResponseCode.ERROR
                }
            }
            return AckResult.TransientError(lastCode)
        } finally {
            ackInFlight = false
        }
    }

    internal companion object {
        fun isTransientAckError(responseCode: Int): Boolean =
            responseCode == BillingResponseCode.SERVICE_UNAVAILABLE ||
                responseCode == BillingResponseCode.SERVICE_DISCONNECTED ||
                responseCode == BillingResponseCode.NETWORK_ERROR ||
                responseCode == BillingResponseCode.ERROR
    }

    fun hasPendingAckRetry(): Boolean = pendingAckRetry

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null, isError = false) }
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
        _state.update { it.copy(isConnected = false) }
    }
}
