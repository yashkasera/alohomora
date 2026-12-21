package io.github.yashkasera.alohomora.stall

// Not on iOS yet: it needs a main-queue probe and, for stacks, a Mach thread sampler.
internal actual fun syncStallWatchdog() = Unit
