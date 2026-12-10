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
    private var thread: Thread? = null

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
                watchdog.step()
                Thread.sleep(StallWatchdog.TICK_MILLIS)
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
