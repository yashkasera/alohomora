package io.github.yashkasera.alohomora.desktop.data.adb

internal interface AdbCommandRunner {
    /** Runs a command to completion, subject to a timeout. */
    fun run(args: List<String>): AdbCommandResult

    /** [run] with its own timeout, for bugreport, install and pull, which outlast the default. */
    fun run(args: List<String>, timeoutSeconds: Long): AdbCommandResult = run(args)

    /**
     * Starts a command without waiting for it to finish.
     *
     * Required for `shell screenrecord`, which runs until it is signalled. Routing it through
     * [run] meant it never returned: originally that parked an IO thread with an undrained
     * pipe for the whole recording, and once [run] gained a timeout it would instead kill the
     * recording partway through.
     *
     * @return null on success, or an error message.
     */
    fun runDetached(args: List<String>): String?
}
