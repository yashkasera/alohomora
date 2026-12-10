package io.github.yashkasera.alohomora

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import io.github.yashkasera.alohomora.stall.AndroidStallWatchdog
import java.lang.ref.WeakReference

internal data class ActivityEvent(
    val activityName: String,
    val timestamp: Long,
    val state: ActivityState,
    val intentSnapshot: IntentSnapshot? = null,
    val taskId: Int? = null,
)

internal enum class ActivityState {
    CREATED,
    STARTED,
    RESUMED,
    PAUSED,
    STOPPED,
    DESTROYED
}

internal data class IntentSnapshot(
    val action: String?,
    val data: String?,
    val categories: Set<String>?,
    val flags: Int,
    val extras: Map<String, String>,
)

internal object ActivityTracker : Application.ActivityLifecycleCallbacks {

    // Bounded: this runs for the whole process lifetime, and a copy-on-write list copied itself on
    // the main thread for every lifecycle callback.
    private const val MAX_EVENTS = 500
    private val _events = ArrayDeque<ActivityEvent>()
    val events: List<ActivityEvent>
        get() = synchronized(_events) { _events.toList() }

    /**
     * The Activity currently in the foreground, or null when the app is backgrounded.
     *
     * Weak so the tracker never keeps a destroyed Activity (and its whole view tree) alive. Used
     * to overlay the connection-request sheet on whatever the developer is looking at; when this
     * is null there is nothing to overlay and Android 10+ forbids starting an Activity from the
     * background, so the caller must fall back to a notification.
     */
    @Volatile
    private var currentActivityRef: WeakReference<Activity>? = null

    val currentActivity: Activity?
        get() = currentActivityRef?.get()?.takeUnless { it.isFinishing || it.isDestroyed }

    /**
     * Application context, captured at startup.
     *
     * Needed for the notification fallback, which by definition runs when there is no Activity
     * to borrow a context from.
     */
    @Volatile
    var applicationContext: Context? = null
        private set

    // Main-thread writes only, so plain increments on volatile fields are safe.
    @Volatile
    private var startedActivities = 0

    @Volatile
    private var everStarted = false

    private var changingConfigurations = false

    // Before the first Activity the app is cold-starting, which counts as foreground.
    val isInBackground: Boolean
        get() = everStarted && startedActivities == 0

    val hasStartedActivity: Boolean
        get() = startedActivities > 0

    fun attach(application: Application) {
        applicationContext = application.applicationContext
        application.registerActivityLifecycleCallbacks(this)
    }

    private fun record(
        activity: Activity,
        state: ActivityState,
        includeIntent: Boolean = false,
    ) {
        val event = ActivityEvent(
            activityName = activity::class.java.name,
            timestamp = System.currentTimeMillis(),
            state = state,
            // An intent from another app (UPI, deeplinks) can carry a Parcelable this process cannot
            // load. Unparcelling it here threw inside the host's onCreate, so a failure drops the snapshot.
            intentSnapshot = if (includeIntent) runCatching { activity.intent?.toSnapshot() }.getOrNull() else null,
            taskId = activity.taskId,
        )
        synchronized(_events) {
            _events.addLast(event)
            if (_events.size > MAX_EVENTS) _events.removeFirst()
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        record(
            activity = activity,
            state = ActivityState.CREATED,
            includeIntent = true,
        )
    }

    override fun onActivityStarted(activity: Activity) {
        everStarted = true
        if (changingConfigurations) changingConfigurations = false else startedActivities++
        AndroidStallWatchdog.onForeground()
        AndroidShakeToOpen.sync()
        record(activity, ActivityState.STARTED)
    }

    override fun onActivityResumed(activity: Activity) {
        currentActivityRef = WeakReference(activity)
        record(activity, ActivityState.RESUMED)
    }

    override fun onActivityPaused(activity: Activity) {
        // Cleared only if this is still the tracked Activity: during A -> B the ordering is
        // B.onResume then A.onPause, so clearing unconditionally would drop the reference to B.
        if (currentActivity === activity) currentActivityRef = null
        record(activity, ActivityState.PAUSED)
    }

    override fun onActivityStopped(activity: Activity) {
        // A rotation stops and restarts the Activity; counting the gap as background would pause the
        // stall watchdog exactly while the main thread recreates the screen.
        if (activity.isChangingConfigurations) {
            changingConfigurations = true
        } else {
            startedActivities = (startedActivities - 1).coerceAtLeast(0)
        }
        AndroidShakeToOpen.sync()
        record(activity, ActivityState.STOPPED)
    }

    override fun onActivitySaveInstanceState(
        activity: Activity,
        outState: Bundle,
    ) {
        // intentionally ignored
    }

    override fun onActivityDestroyed(activity: Activity) {
        record(activity, ActivityState.DESTROYED)
    }

    fun clear() {
        synchronized(_events) { _events.clear() }
    }
}

private fun Intent.toSnapshot(): IntentSnapshot {
    // getExtras() returns a fresh copy on every call, so it is read once.
    val bundle = extras
    @Suppress("DEPRECATION")
    val extraTypes = bundle?.keySet()?.associateWith { key ->
        runCatching { bundle.get(key)?.let { it::class.java.simpleName } ?: "null" }
            .getOrDefault("unreadable")
    } ?: emptyMap()
    return IntentSnapshot(
        action = action,
        data = dataString,
        categories = categories,
        flags = flags,
        extras = extraTypes,
    )
}
