package io.github.yashkasera.alohomora.stall

import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import co.touchlab.kermit.Logger
import io.github.yashkasera.alohomora.ActivityTracker
import io.github.yashkasera.alohomora.AlohomoraImpl

internal actual fun syncStallWatchdog() = AndroidStallWatchdog.sync()

internal object AndroidStallWatchdog {
    private const val DEBUGGER_POLL_MILLIS = 1_000L
    private var thread: Thread? = null
    private val foreground = Object()

    fun onForeground() = synchronized(foreground) { foreground.notifyAll() }

    private fun awaitForeground() = synchronized(foreground) {
        while (ActivityTracker.isInBackground) foreground.wait()
    }

    @Synchronized
    fun sync() {
        val running = thread
        if (StallWatchdogConfig.enabled && running == null) {
            thread = Thread(::loop, "Alohomora-StallWatchdog").apply {
                isDaemon = true
                start()
            }
        } else if (!StallWatchdogConfig.enabled && running != null) {
            running.interrupt()
            thread = null
        }
    }

    private fun loop() {
        // uptimeMillis stops in deep sleep, so a sleeping device never reads as a stall.
        val watchdog = StallWatchdog(
            probe = AndroidMainThreadProbe,
            clock = SystemClock::uptimeMillis,
            thresholdMillis = { StallWatchdogConfig.thresholdMillis },
            report = AlohomoraImpl::recordStall,
        )
        val self = Thread.currentThread()
        while (!self.isInterrupted) {
            try {
                // Each wake costs about as much as the step itself, so a paused watchdog parks. The
                // first step after it resumes sees a gap over the threshold and abandons.
                when {
                    ActivityTracker.isInBackground -> awaitForeground()
                    Debug.isDebuggerConnected() -> Thread.sleep(DEBUGGER_POLL_MILLIS)
                    else -> {
                        watchdog.step()
                        Thread.sleep(StallWatchdog.TICK_MILLIS)
                    }
                }
            } catch (e: InterruptedException) {
                return
            } catch (e: Exception) {
                Logger.d { "[Alohomora] Stall watchdog step failed: ${e.message}" }
            }
        }
    }
}

private object AndroidMainThreadProbe : MainThreadProbe {
    private const val MAX_FRAMES = 60
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun post(ping: () -> Unit) {
        mainHandler.post(ping)
    }

    override fun sampleStack(): List<String>? =
        Looper.getMainLooper().thread.stackTrace
            .take(MAX_FRAMES)
            .map(StackTraceElement::toString)
            .takeIf { it.isNotEmpty() }

    override fun screenName(): String? = ActivityTracker.currentActivity?.javaClass?.simpleName

    override fun isPaused(): Boolean =
        Debug.isDebuggerConnected() || Debug.waitingForDebugger() || ActivityTracker.isInBackground
}
