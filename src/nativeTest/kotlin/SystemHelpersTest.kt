import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import platform.posix.F_OK
import platform.posix.access
import platform.posix.stat
import system.SystemInfo
import system.TempCaBundle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SystemHelpersTest {

    @OptIn(ExperimentalForeignApi::class)
    @Test
    fun `TempCaBundle creates 0600 file and removes it on close`() {
        val samplePem = "-----BEGIN CERTIFICATE-----\nTEST\n-----END CERTIFICATE-----\n"
        val bundle = TempCaBundle.create(content = samplePem)
        assertNotNull(bundle, "TempCaBundle.create() should succeed")

        val path = bundle.path
        assertEquals(0, access(path, F_OK), "Temp CA bundle file should exist before close()")

        memScoped {
            val st = alloc<stat>()
            assertEquals(0, stat(path, st.ptr), "stat() should succeed on temp CA bundle")
            assertEquals(samplePem.encodeToByteArray().size.toLong(), st.st_size)
            assertEquals(0x180, st.st_mode.toInt() and 0x1ff, "Temp CA bundle permissions should be 0600")
        }

        bundle.close()
        assertNotEquals(0, access(path, F_OK), "Temp CA bundle file should be deleted after close()")
    }

    @Test
    fun `SystemInfo describes host OS and architecture`() {
        val info = SystemInfo.describe()
        assertTrue(info.isNotBlank(), "SystemInfo.describe() should not be blank")
        assertNotEquals("Unknown", info)
    }
}
