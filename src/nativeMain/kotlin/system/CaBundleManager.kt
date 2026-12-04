package system

import config.EMBEDDED_CA_BUNDLE
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import platform.posix.close
import platform.posix.getenv
import platform.posix.mkstemp
import platform.posix.unlink
import platform.posix.write

/**
 * Manages a secure, process-unique temporary file for the embedded Mozilla CA bundle.
 * Created with POSIX mkstemp (0600 permissions, symlink-safe) and removed on close().
 */
class TempCaBundle private constructor(val path: String) : AutoCloseable {
    private var closed = false

    override fun close() {
        if (!closed) {
            closed = true
            unlink(path)
        }
    }

    companion object {
        @OptIn(ExperimentalForeignApi::class)
        fun create(
            content: String = EMBEDDED_CA_BUNDLE,
            logger: Logger = NoOpLogger
        ): TempCaBundle? {
            val tmpDir = getenv("TMPDIR")
                ?.toKString()
                ?.trimEnd('/')
                ?.takeIf { it.isNotEmpty() }
                ?: "/tmp"

            val templateBytes = ("$tmpDir/ktor_cacert_XXXXXX").encodeToByteArray() + 0.toByte()
            var createdPath: String? = null
            val fd = templateBytes.usePinned { pinned ->
                val descriptor = mkstemp(pinned.addressOf(0))
                if (descriptor >= 0) {
                    createdPath = pinned.addressOf(0).toKString()
                }
                descriptor
            }

            if (fd < 0 || createdPath == null) {
                logger.debug("Failed to create secure temporary CA bundle file in $tmpDir")
                return null
            }

            val path = createdPath
            val bytes = content.encodeToByteArray()
            var writeSucceeded = false
            try {
                bytes.usePinned { pinned ->
                    var offset = 0
                    while (offset < bytes.size) {
                        val written = write(
                            fd,
                            pinned.addressOf(offset),
                            (bytes.size - offset).convert()
                        ).toInt()
                        if (written <= 0) {
                            logger.debug("Short/failed write to temporary CA bundle $path")
                            return@usePinned
                        }
                        offset += written
                    }
                    writeSucceeded = true
                }
            } finally {
                close(fd)
            }

            if (!writeSucceeded) {
                unlink(path)
                return null
            }

            logger.debug("Embedded CA bundle written to $path (${bytes.size} bytes)")
            return TempCaBundle(path)
        }
    }
}
