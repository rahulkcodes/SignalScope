package com.signalscope.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Looper
import android.telephony.CellInfo
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.PhoneStateListener
import android.telephony.SignalStrength
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.core.app.ActivityCompat
import com.signalscope.app.util.SignalConverter
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Wraps subscription-specific TelephonyManager and CellInfo APIs into live
 * cellular signal snapshots.
 *
 * Notes on realism:
 * - Exact tower GPS location, IMEI, and ICCID are NOT exposed by public
 *   Android APIs on modern OS versions (privacy-restricted since Android 10+).
 *   We surface what's actually available: PCI, cell ID, TAC/EARFCN, band,
 *   MCC/MNC, and relative signal -- and we say so rather than fake numbers.
 * - TelephonyCallback (API 31+) replaces the deprecated PhoneStateListener;
 *   we use the modern API with a listener fallback for API 26-30 per the
 *   minSdk in this project.
 */
class SignalRepository(private val context: Context) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private class SimSession(
        var subscriptionInfo: SubscriptionInfo,
        var slotNumber: Int,
        val telephonyManager: TelephonyManager
    ) {
        var signalStrength: SignalStrength? = null
        var dataNetworkType: Int? = null
        var displayInfo: TelephonyDisplayInfo? = null
        var telephonyCallback: TelephonyCallback? = null
        var phoneStateListener: PhoneStateListener? = null
    }

    private fun hasPermission(perm: String) =
        ActivityCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun observeSignal(): Flow<SignalReading> = callbackFlow {
        val defaultTelephonyManager = telephonyManager
        if (defaultTelephonyManager == null) {
            close(UnsupportedOperationException("Cellular telephony is unavailable on this device."))
            return@callbackFlow
        }
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) {
            close(SecurityException("READ_PHONE_STATE not granted"))
            return@callbackFlow
        }

        fun emitFromStrength(signalStrength: SignalStrength?) {
            val reading = buildReading(signalStrength, defaultTelephonyManager)
            trySend(reading)
        }

        // Push current state immediately so the UI isn't blank on start.
        emitFromStrength(defaultTelephonyManager.signalStrength)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val callback = object : TelephonyCallback(), TelephonyCallback.SignalStrengthsListener {
                override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                    emitFromStrength(signalStrength)
                }
            }
            defaultTelephonyManager.registerTelephonyCallback(context.mainExecutor, callback)
            awaitClose { defaultTelephonyManager.unregisterTelephonyCallback(callback) }
        } else {
            @Suppress("DEPRECATION")
            val listener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onSignalStrengthsChanged(signalStrength: SignalStrength?) {
                    emitFromStrength(signalStrength)
                }
            }
            @Suppress("DEPRECATION")
            defaultTelephonyManager.listen(listener, PhoneStateListener.LISTEN_SIGNAL_STRENGTHS)
            awaitClose {
                @Suppress("DEPRECATION")
                defaultTelephonyManager.listen(listener, PhoneStateListener.LISTEN_NONE)
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun readCurrentSignal(): SignalReading = withContext(Dispatchers.IO) {
        val defaultTelephonyManager = telephonyManager
            ?: throw UnsupportedOperationException("Cellular telephony is unavailable on this device.")
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) {
            throw SecurityException("READ_PHONE_STATE not granted")
        }
        buildReading(defaultTelephonyManager.signalStrength, defaultTelephonyManager)
    }

    @SuppressLint("MissingPermission")
    suspend fun readCurrentSimSlots(): List<SimSlotReading> = withContext(Dispatchers.IO) {
        val defaultTelephonyManager = telephonyManager
            ?: throw UnsupportedOperationException("Cellular telephony is unavailable on this device.")
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) {
            throw SecurityException("READ_PHONE_STATE not granted")
        }

        val subscriptionManager =
            context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
        val activeSubscriptions = subscriptionManager.activeSubscriptionInfoList.orEmpty()
            .sortedBy { if (it.simSlotIndex >= 0) it.simSlotIndex else Int.MAX_VALUE }
            .take(MAX_VISIBLE_SIM_SLOTS)
        val maxActiveSlot = activeSubscriptions
            .map { it.simSlotIndex }
            .filter { it in 0 until MAX_VISIBLE_SIM_SLOTS }
            .maxOrNull()
            ?.plus(1)
            ?: 1
        val slotCount = maxOf(
            1,
            defaultTelephonyManager.phoneCount.coerceAtMost(MAX_VISIBLE_SIM_SLOTS),
            maxActiveSlot,
            activeSubscriptions.size
        )
        val states = mutableMapOf<Int, SimSlotReading>()
        val occupiedSlots = mutableSetOf<Int>()

        activeSubscriptions.forEachIndexed { index, info ->
            val slot = info.simSlotIndex.takeIf { it in 0 until MAX_VISIBLE_SIM_SLOTS }
                ?: index.coerceAtMost(MAX_VISIBLE_SIM_SLOTS - 1)
            if (!occupiedSlots.add(slot)) return@forEachIndexed

            val subscriptionTelephonyManager =
                defaultTelephonyManager.createForSubscriptionId(info.subscriptionId)
            val reading = try {
                buildReading(subscriptionTelephonyManager.signalStrength, subscriptionTelephonyManager)
            } catch (_: SecurityException) {
                null
            }
            val hasMeasurement = reading?.let {
                it.dbm != null || it.rsrp != null || it.rssi != null || it.signalPercent > 0
            } == true
            states[slot] = SimSlotReading(
                slotNumber = slot + 1,
                isActive = true,
                carrierName = reading?.carrierName?.takeUnless { it == "Unknown" }
                    ?: info.carrierName?.toString()?.takeIf { it.isNotBlank() },
                isDefaultDataSubscription =
                    info.subscriptionId == SubscriptionManager.getDefaultDataSubscriptionId(),
                reading = reading,
                statusMessage = when {
                    reading == null -> "Android restricts access to this SIM's signal details."
                    !hasMeasurement -> "Android has not exposed a separate signal reading for this SIM."
                    else -> "Active"
                }
            )
        }

        (0 until slotCount).map { slot ->
            states[slot] ?: SimSlotReading(
                slotNumber = slot + 1,
                isActive = false,
                carrierName = null,
                isDefaultDataSubscription = false,
                reading = null,
                statusMessage = "No active subscription in this SIM slot."
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun observeSimSlots(): Flow<List<SimSlotReading>> = callbackFlow {
        val defaultTelephonyManager = telephonyManager
        if (defaultTelephonyManager == null) {
            close(UnsupportedOperationException("Cellular telephony is unavailable on this device."))
            return@callbackFlow
        }
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) {
            close(SecurityException("READ_PHONE_STATE not granted"))
            return@callbackFlow
        }

        val subscriptionManager =
            context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
        val sessions = mutableMapOf<Int, SimSession>()
        val slotStates = mutableMapOf<Int, SimSlotReading>()
        val isClosed = AtomicBoolean(false)
        var slotCount = defaultTelephonyManager.phoneCount.coerceIn(1, MAX_VISIBLE_SIM_SLOTS)

        fun publishSlots() {
            if (isClosed.get()) return
            val result = (0 until slotCount).map { slot ->
                slotStates[slot] ?: SimSlotReading(
                    slotNumber = slot + 1,
                    isActive = false,
                    carrierName = null,
                    isDefaultDataSubscription = false,
                    reading = null,
                    statusMessage = "No active subscription in this SIM slot."
                )
            }
            trySend(result)
        }

        fun emitSession(session: SimSession) {
            if (sessions[session.subscriptionInfo.subscriptionId] !== session) return
            val reading = try {
                buildReading(
                    session.signalStrength ?: session.telephonyManager.signalStrength,
                    session.telephonyManager,
                    session.dataNetworkType,
                    session.displayInfo
                )
            } catch (_: SecurityException) {
                null
            }
            val hasMeasurement = reading?.let {
                it.dbm != null || it.rsrp != null || it.rssi != null || it.signalPercent > 0
            } == true
            val slot = session.slotNumber
            slotStates[slot] = SimSlotReading(
                slotNumber = slot + 1,
                isActive = true,
                carrierName = reading?.carrierName?.takeUnless { it == "Unknown" }
                    ?: session.subscriptionInfo.carrierName?.toString()?.takeIf { it.isNotBlank() },
                isDefaultDataSubscription =
                    session.subscriptionInfo.subscriptionId == SubscriptionManager.getDefaultDataSubscriptionId(),
                reading = reading,
                statusMessage = when {
                    reading == null -> "Android restricts access to this SIM's signal details."
                    !hasMeasurement -> "Android has not exposed a separate signal reading for this SIM."
                    else -> "Active"
                }
            )
            publishSlots()
        }

        fun unregisterSession(session: SimSession) {
            session.telephonyCallback?.let {
                runCatching { session.telephonyManager.unregisterTelephonyCallback(it) }
            }
            session.phoneStateListener?.let {
                @Suppress("DEPRECATION")
                session.telephonyManager.listen(it, PhoneStateListener.LISTEN_NONE)
            }
        }

        fun createSession(info: SubscriptionInfo, slotNumber: Int): SimSession {
            val subscriptionTelephonyManager =
                defaultTelephonyManager.createForSubscriptionId(info.subscriptionId)
            val session = SimSession(info, slotNumber, subscriptionTelephonyManager)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val callback = object : TelephonyCallback(),
                    TelephonyCallback.SignalStrengthsListener,
                    TelephonyCallback.DataConnectionStateListener,
                    TelephonyCallback.DisplayInfoListener {
                    override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                        session.signalStrength = signalStrength
                        emitSession(session)
                    }

                    override fun onDataConnectionStateChanged(state: Int, networkType: Int) {
                        session.dataNetworkType = networkType
                        emitSession(session)
                    }

                    override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                        session.displayInfo = telephonyDisplayInfo
                        emitSession(session)
                    }
                }
                session.telephonyCallback = callback
                subscriptionTelephonyManager.registerTelephonyCallback(context.mainExecutor, callback)
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onSignalStrengthsChanged(signalStrength: SignalStrength?) {
                        session.signalStrength = signalStrength
                        emitSession(session)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onDataConnectionStateChanged(state: Int, networkType: Int) {
                        session.dataNetworkType = networkType
                        emitSession(session)
                    }

                    @Suppress("DEPRECATION")
                    override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                        session.displayInfo = telephonyDisplayInfo
                        emitSession(session)
                    }
                }
                session.phoneStateListener = listener
                var eventMask =
                    PhoneStateListener.LISTEN_SIGNAL_STRENGTHS or PhoneStateListener.LISTEN_DATA_CONNECTION_STATE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    eventMask = eventMask or PhoneStateListener.LISTEN_DISPLAY_INFO_CHANGED
                }
                @Suppress("DEPRECATION")
                subscriptionTelephonyManager.listen(listener, eventMask)
            }

            return session
        }

        fun publishRestrictedSlots() {
            sessions.values.forEach(::unregisterSession)
            sessions.clear()
            slotStates.clear()
            for (slot in 0 until slotCount) {
                slotStates[slot] = SimSlotReading(
                    slotNumber = slot + 1,
                    isActive = false,
                    carrierName = null,
                    isDefaultDataSubscription = false,
                    reading = null,
                    statusMessage = "Android restricts access to SIM subscription information."
                )
            }
            publishSlots()
        }

        fun synchronizeSubscriptions() {
            if (isClosed.get()) return
            try {
                val activeSubscriptions =
                    subscriptionManager.activeSubscriptionInfoList.orEmpty()
                        .sortedBy { if (it.simSlotIndex >= 0) it.simSlotIndex else Int.MAX_VALUE }
                        .take(MAX_VISIBLE_SIM_SLOTS)
                val maxActiveSlot = activeSubscriptions
                    .map { it.simSlotIndex }
                    .filter { it in 0 until MAX_VISIBLE_SIM_SLOTS }
                    .maxOrNull()
                    ?.plus(1)
                    ?: 1
                slotCount = maxOf(
                    1,
                    defaultTelephonyManager.phoneCount.coerceAtMost(MAX_VISIBLE_SIM_SLOTS),
                    maxActiveSlot,
                    activeSubscriptions.size
                )

                val activeIds = activeSubscriptions.map { it.subscriptionId }.toSet()
                sessions.keys.filterNot(activeIds::contains).toList().forEach { subscriptionId ->
                    sessions.remove(subscriptionId)?.let {
                        unregisterSession(it)
                        slotStates.remove(it.slotNumber)
                    }
                }

                val occupiedSlots = mutableSetOf<Int>()
                activeSubscriptions.forEachIndexed { index, info ->
                    val slot = info.simSlotIndex.takeIf { it in 0 until MAX_VISIBLE_SIM_SLOTS }
                        ?: index.coerceAtMost(MAX_VISIBLE_SIM_SLOTS - 1)
                    if (!occupiedSlots.add(slot)) return@forEachIndexed

                    val existing = sessions[info.subscriptionId]
                    if (existing != null) {
                        existing.subscriptionInfo = info
                        existing.slotNumber = slot
                        emitSession(existing)
                    } else {
                        try {
                            val session = createSession(info, slot)
                            sessions[info.subscriptionId] = session
                            emitSession(session)
                        } catch (_: SecurityException) {
                            slotStates[slot] = SimSlotReading(
                                slotNumber = slot + 1,
                                isActive = true,
                                carrierName = info.carrierName?.toString(),
                                isDefaultDataSubscription =
                                    info.subscriptionId == SubscriptionManager.getDefaultDataSubscriptionId(),
                                reading = null,
                                statusMessage = "Android restricts access to this SIM's signal details."
                            )
                        }
                    }
                }
                publishSlots()
            } catch (_: SecurityException) {
                publishRestrictedSlots()
            }
        }

        val subscriptionListener = object : SubscriptionManager.OnSubscriptionsChangedListener() {
            override fun onSubscriptionsChanged() {
                context.mainExecutor.execute(::synchronizeSubscriptions)
            }
        }
        @Suppress("DEPRECATION")
        subscriptionManager.addOnSubscriptionsChangedListener(subscriptionListener)
        synchronizeSubscriptions()

        awaitClose {
            isClosed.set(true)
            @Suppress("DEPRECATION")
            subscriptionManager.removeOnSubscriptionsChangedListener(subscriptionListener)
            sessions.values.forEach(::unregisterSession)
            sessions.clear()
        }
    }

    private fun Int?.availableRadioMetric(): Int? =
        this?.takeIf { it != CellInfo.UNAVAILABLE && it != Int.MIN_VALUE }

    @SuppressLint("MissingPermission")
    private fun buildReading(
        signalStrength: SignalStrength?,
        telephonyManager: TelephonyManager,
        reportedNetworkType: Int? = null,
        displayInfo: TelephonyDisplayInfo? = null
    ): SignalReading {
        val networkType = readableNetworkType(telephonyManager, reportedNetworkType, displayInfo)
        val carrier = runCatching { telephonyManager.networkOperatorName }
            .getOrNull()
            ?.ifBlank { "Unknown" }
            ?: "Unknown"
        val roaming = runCatching { telephonyManager.isNetworkRoaming }.getOrDefault(false)

        var dbm: Int? = null
        var rsrp: Int? = null
        var rsrq: Int? = null
        var sinr: Int? = null
        var cqi: Int? = null
        var rssi: Int? = null
        var signalLevel: Int? = null

        signalStrength?.let { ss ->
            signalLevel = ss.level.takeIf { it in 1..4 }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val strengths = ss.cellSignalStrengths
                dbm = strengths
                    .maxByOrNull { it.level }
                    ?.dbm
                    .availableRadioMetric()

                for (css in strengths) {
                    if (css is CellSignalStrengthLte) {
                        rsrp = css.rsrp.availableRadioMetric()
                        rsrq = css.rsrq.availableRadioMetric()
                        rssi = runCatching { css.rssi }.getOrNull().availableRadioMetric()
                        sinr = runCatching { css.rssnr }.getOrNull().availableRadioMetric()
                        cqi = runCatching { css.cqi }.getOrNull().availableRadioMetric()
                    } else if (css is CellSignalStrengthNr) {
                        rsrp = css.ssRsrp.availableRadioMetric()
                        rsrq = css.ssRsrq.availableRadioMetric()
                        sinr = css.ssSinr.availableRadioMetric()
                    }
                }
            }
        }

        val percent = rsrp?.let(SignalConverter::rsrpToPercent)
            ?: dbm?.let(SignalConverter::dbmToPercent)
            ?: signalLevel?.times(25)
            ?: 0

        var pci: Int? = null
        var earfcn: Int? = null
        var tac: Int? = null
        var cellId: Long? = null
        var bandNumber: Int? = null
        var mcc: String? = null
        var mnc: String? = null

        if (hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            val cellInfos = runCatching { telephonyManager.allCellInfo }.getOrNull()
            val primary = cellInfos?.firstOrNull { it.isRegistered }
            when (primary) {
                is CellInfoLte -> {
                    val id = primary.cellIdentity
                    pci = id.pci.availableRadioMetric()
                    earfcn = id.earfcn.availableRadioMetric()
                    tac = id.tac.availableRadioMetric()
                    cellId = id.ci.availableRadioMetric()?.toLong()
                    mcc = runCatching { id.mccString }.getOrNull()
                    mnc = runCatching { id.mncString }.getOrNull()
                    // Rough EARFCN -> band mapping for common LTE bands; not exhaustive.
                    bandNumber = earfcn?.let { SignalConverter.lteBandForEarfcn(it) }
                }
                is CellInfoNr -> {
                    val id = primary.cellIdentity as? android.telephony.CellIdentityNr
                    pci = id?.pci.availableRadioMetric()
                    tac = id?.tac.availableRadioMetric()
                    mcc = id?.let { runCatching { it.mccString }.getOrNull() }
                    mnc = id?.let { runCatching { it.mncString }.getOrNull() }
                }
                else -> { /* Unregistered / restricted / no cell info exposed */ }
            }
        }

        return SignalReading(
            timestampMs = System.currentTimeMillis(),
            carrierName = carrier,
            networkType = networkType,
            dbm = dbm,
            signalPercent = percent,
            rssi = rssi,
            rsrp = rsrp,
            rsrq = rsrq,
            sinr = sinr,
            cqi = cqi,
            pci = pci,
            earfcn = earfcn,
            tac = tac,
            cellId = cellId,
            bandNumber = bandNumber,
            mcc = mcc,
            mnc = mnc,
            roaming = roaming
        )
    }

    @SuppressLint("MissingPermission")
    private fun readableNetworkType(
        telephonyManager: TelephonyManager,
        reportedNetworkType: Int? = null,
        displayInfo: TelephonyDisplayInfo? = null
    ): String {
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) return "Unknown"
        val overrideType = displayInfo?.overrideNetworkType
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA
        ) {
            return "5G NSA"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED
        ) {
            return "5G NR"
        }
        val type = reportedNetworkType
            ?: runCatching { telephonyManager.dataNetworkType }
                .getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
        return when (type) {
            TelephonyManager.NETWORK_TYPE_GPRS,
            TelephonyManager.NETWORK_TYPE_EDGE,
            TelephonyManager.NETWORK_TYPE_CDMA,
            TelephonyManager.NETWORK_TYPE_1xRTT,
            TelephonyManager.NETWORK_TYPE_IDEN,
            TelephonyManager.NETWORK_TYPE_GSM -> "2G"
            TelephonyManager.NETWORK_TYPE_UMTS, TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_HSDPA, TelephonyManager.NETWORK_TYPE_HSUPA,
            TelephonyManager.NETWORK_TYPE_EVDO_0, TelephonyManager.NETWORK_TYPE_EVDO_A,
            TelephonyManager.NETWORK_TYPE_EVDO_B, TelephonyManager.NETWORK_TYPE_EHRPD,
            TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_TD_SCDMA -> "3G"
            TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
            TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
            else -> "Unknown"
        }
    }

    private companion object {
        const val MAX_VISIBLE_SIM_SLOTS = 2
    }

}
