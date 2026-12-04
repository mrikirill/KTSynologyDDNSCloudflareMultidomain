package system

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.write

interface Logger {
    fun debug(message: String)
}

object NoOpLogger : Logger {
    override fun debug(message: String) = Unit
}

class StderrDebugLogger(private val enabled: Boolean) : Logger {
    @OptIn(ExperimentalForeignApi::class)
    override fun debug(message: String) {
        if (!enabled) return
        val bytes = "[DEBUG] $message\n".encodeToByteArray()
        bytes.usePinned { pinned ->
            write(2, pinned.addressOf(0), bytes.size.convert())
        }
    }
}
