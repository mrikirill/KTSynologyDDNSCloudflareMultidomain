package system

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import platform.posix.uname
import platform.posix.utsname

object SystemInfo {
    @OptIn(ExperimentalForeignApi::class)
    fun describe(): String = memScoped {
        val uts = alloc<utsname>()
        if (uname(uts.ptr) != 0) {
            return@memScoped "Unknown"
        }
        val os = uts.sysname.toKString().ifBlank { "Unknown" }
        val release = uts.release.toKString()
        val machine = uts.machine.toKString().ifBlank { "Unknown" }
        val arch = when (machine) {
            "x86_64", "amd64" -> "x86_64"
            "aarch64", "arm64" -> "ARM64"
            "armv7l" -> "ARM32"
            else -> machine
        }
        return@memScoped if (release.isNotBlank()) {
            "$os $release ($arch)"
        } else {
            "$os ($arch)"
        }
    }
}
