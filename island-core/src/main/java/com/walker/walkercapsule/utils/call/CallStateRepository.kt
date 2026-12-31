package com.walker.walkercapsule.utils.call

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.service.notification.StatusBarNotification
import android.media.AudioManager
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import com.walker.walkercapsule.IslandHost
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CallPhase { Ringing, Active }

data class CallSnapshot(
    val phase: CallPhase,
    val number: String?,
    val name: String?,
    val photo: Bitmap?,
    val incoming: Boolean,
    val startedAt: Long,
    val appName: String? = null,
    val appIcon: Bitmap? = null,
    val packageName: String? = null,
    val answerIntent: PendingIntent? = null,
    val endIntent: PendingIntent? = null,
    val contentIntent: PendingIntent? = null,
    val fromTelephony: Boolean = false,
    /** Answered almost immediately after ringing began: taken by an external answerer (Walker Call Answer), not the user. */
    val answeredExternally: Boolean = false,
    val extraActions: List<CallNotificationAction> = emptyList(),
    val allActions: List<CallNotificationAction> = emptyList(),
    val text: String? = null,
    val answerLabel: String? = null,
    val endLabel: String? = null,
)

object CallStateRepository {
    private val _state = MutableStateFlow<CallSnapshot?>(null)
    val state: StateFlow<CallSnapshot?> = _state.asStateFlow()

    private val notificationCalls = LinkedHashMap<String, NotificationCall>()
    private val activeSince = HashMap<String, Long>()
    // First ringing post per notification key (receipt time): the gap to
    // the notification's connect time is how externally answered calls
    // (Walker Call Answer, under ~1s) are told from human answers.
    private val ringingPostedAt = HashMap<String, Long>()

    private var telephony: CallSnapshot? = null
    private var ringingSinceMs = 0L

    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "call-state") }
    private val contactLookup by lazy { Executors.newSingleThreadExecutor { r -> Thread(r, "caller-lookup") } }

    // Only reported by hosts that provide PhoneCalls
    fun onCallStateChanged(context: Context, state: Int, number: String?) = worker.execute {
        telephony = telephonySnapshot(context, state, number, telephony)
        if (telephony == null) dropDialerNotificationCalls(context)
        publish()
        resolveContact()
    }

    private fun resolveContact() {
        val call = telephony ?: return
        val number = call.number ?: return
        val phone = IslandHost.current.extras.phoneCalls ?: return
        if (call.name != null && call.photo != null) return
        contactLookup.execute {
            val name = phone.callerName(number)
            val photo = phone.callerPhoto(number)
            worker.execute {
                val current = telephony?.takeIf { it.number == number } ?: return@execute
                telephony = current.copy(name = name ?: current.name, photo = photo ?: current.photo)
                publish()
            }
        }
    }

    private fun telephonySnapshot(context: Context, state: Int, number: String?, previous: CallSnapshot?): CallSnapshot? {
        val phase = when (state) {
            TelephonyManager.CALL_STATE_RINGING -> CallPhase.Ringing
            TelephonyManager.CALL_STATE_OFFHOOK -> CallPhase.Active
            else -> {
                ringingSinceMs = 0L
                return null
            }
        }
        val now = System.currentTimeMillis()
        if (phase == CallPhase.Ringing && previous?.phase != CallPhase.Ringing) ringingSinceMs = now
        // Walker Call Answer accepts within ~1s of ringing; a human answer
        // takes longer. Flag sub-2.5s answers so the UI stays silent for them.
        val answeredExternally = phase == CallPhase.Active && previous?.phase == CallPhase.Ringing &&
            ringingSinceMs > 0L && now - ringingSinceMs < 2500L
        if (phase == CallPhase.Active) ringingSinceMs = 0L
        val same = previous?.takeIf { number == null || it.number == number }
        return CallSnapshot(
            phase = phase,
            number = number ?: previous?.number,
            name = same?.name,
            photo = same?.photo,
            incoming = phase == CallPhase.Ringing || previous?.incoming == true,
            startedAt = same?.takeIf { it.phase == phase }?.startedAt ?: now,
            packageName = defaultDialer(context),
            fromTelephony = true,
            answeredExternally = answeredExternally,
        )
    }

    private fun defaultDialer(context: Context): String? =
        runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()

    private fun dropDialerNotificationCalls(context: Context) {
        val dialer = defaultDialer(context) ?: return
        drop(notificationCalls.values.filter { it.packageName == dialer }.map { it.key })
    }

    private fun drop(keys: List<String>) = keys.forEach {
        notificationCalls.remove(it)
        activeSince.remove(it)
        ringingPostedAt.remove(it)
    }

    fun onCallNotificationPosted(context: Context, sbn: StatusBarNotification) = worker.execute {
        val call = try {
            CallNotificationParser.parse(context, sbn)
        } catch (_: Exception) {
            null
        } ?: return@execute
        if (!call.ringing) {
            val notified = call.startedAt
            if (notified != null) activeSince[call.key] = notified else activeSince.putIfAbsent(call.key, System.currentTimeMillis())
        } else {
            ringingPostedAt.putIfAbsent(call.key, System.currentTimeMillis())
        }
        notificationCalls[call.key] = call
        publish()
    }

    fun onCallNotificationRemoved(key: String) = worker.execute {
        ringingPostedAt.remove(key)
        activeSince.remove(key)
        if (notificationCalls.remove(key) != null) publish()
    }

    // Null keys mean notifications can't be read right now
    fun reconcile(context: Context, notificationKeys: Set<String>?) = worker.execute {
        // Self-heal for calls answered outside the dialer (e.g. by Walker Call
        // Answer's shell daemon): their end event can miss both the telephony
        // callback and the dialer's notification removal, leaving a snapshot
        // counting forever. Telecom is authoritative: no call there, no call
        // here, whatever the snapshot sources still believe.
        val telecomIdle = try {
            context.getSystemService(TelecomManager::class.java)?.isInCall == false
        } catch (_: Exception) {
            false
        }
        // Backup heal when isInCall is unavailable (permission): an Active
        // snapshot older than 5s while the device audio mode is NORMAL is
        // stale too (externally answered calls drop the mode on this phone,
        // real calls hold MODE_IN_CALL until hangup).
        val staleByAudioMode = try {
            context.getSystemService(AudioManager::class.java)?.mode == AudioManager.MODE_NORMAL &&
                telephony?.let { it.phase == CallPhase.Active && System.currentTimeMillis() - it.startedAt > 5000L } == true
        } catch (_: Exception) {
            false
        }
        if ((telecomIdle || staleByAudioMode) && (telephony != null || notificationCalls.isNotEmpty())) {
            telephony = null
            notificationCalls.clear()
            activeSince.clear()
            publish()
            return@execute
        }
        val gone = if (notificationKeys == null) emptyList() else notificationCalls.keys.filter { it !in notificationKeys }
        drop(gone)
        val hungUp = telephony != null && IslandHost.current.extras.phoneCalls?.isIdle == true
        if (hungUp) {
            telephony = null
            dropDialerNotificationCalls(context)
        }
        if (hungUp || gone.isNotEmpty()) publish()
    }

    fun clearNotificationCalls() = worker.execute {
        notificationCalls.clear()
        activeSince.clear()
        ringingPostedAt.clear()
        publish()
    }

    // Start key of the ringing snapshot whose delayed publish is queued.
    private var ringingPublishScheduledFor = 0L

    private fun publish() {
        val fromNotification = notificationCalls.values
            .sortedWith(compareByDescending<NotificationCall> { it.ringing }.thenByDescending { it.postedAt })
            .firstOrNull()
        val snap = fromNotification?.let { merge(it, telephony) } ?: telephony
        // Hold a fresh ringing snapshot for 700ms: an externally answered
        // call (Walker Call Answer) goes active inside that window and is
        // suppressed by the plugin, so it never flashes; a normal call
        // still ringing at expiry publishes then. Recomputed on expiry.
        if (snap?.phase == CallPhase.Ringing) {
            val start = snap.startedAt
            val now = System.currentTimeMillis()
            if (now - start in 0..700) {
                if (ringingPublishScheduledFor != start) {
                    ringingPublishScheduledFor = start
                    worker.execute {
                        runCatching { Thread.sleep((start + 700 - System.currentTimeMillis()).coerceAtLeast(0L)) }
                        publish()
                    }
                }
                return
            }
        }
        _state.value = snap
    }

    private fun merge(call: NotificationCall, phone: CallSnapshot?): CallSnapshot {
        val phase = if (call.ringing) CallPhase.Ringing else CallPhase.Active
        return CallSnapshot(
            phase = phase,
            number = phone?.number,
            name = call.caller ?: phone?.name ?: phone?.number,
            photo = call.photo ?: phone?.photo,
            incoming = call.ringing || phone?.incoming == true,
            startedAt = activeSince[call.key] ?: phone?.startedAt ?: call.postedAt,
            appName = call.appName,
            appIcon = call.appIcon,
            packageName = call.packageName,
            answerIntent = call.answerIntent,
            endIntent = call.endIntent,
            contentIntent = call.contentIntent,
            fromTelephony = phone != null,
            // Notification path too: ringing post then active within 2.5s
            // of it is an external answer (this fork has no PhoneCalls
            // telephony provider, so notifications carry every call).
            answeredExternally = phone?.answeredExternally == true || run {
                val activeAt = call.startedAt ?: activeSince[call.key]
                val rungAt = ringingPostedAt[call.key]
                !call.ringing && activeAt != null && rungAt != null && (activeAt - rungAt) in -200..2500
            },
            extraActions = call.extraActions,
            allActions = call.allActions,
            text = call.text,
            answerLabel = call.answerLabel,
            endLabel = call.endLabel,
        )
    }
}
