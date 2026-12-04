import cli.CliAction
import cli.CliParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CliParserTest {

    @Test
    fun `parses --version and -v`() {
        assertIs<CliAction.ShowVersion>(CliParser.parse(arrayOf("--version")))
        assertIs<CliAction.ShowVersion>(CliParser.parse(arrayOf("-v")))
        assertTrue(CliParser.versionText().startsWith("KTSynologyDDNSCloudflareMultidomain "))
    }

    @Test
    fun `parses --help and -h`() {
        assertIs<CliAction.ShowHelp>(CliParser.parse(arrayOf("--help")))
        assertIs<CliAction.ShowHelp>(CliParser.parse(arrayOf("-h")))
        assertTrue(CliParser.helpText().contains("--debug"))
    }

    @Test
    fun `parses Synology 4-argument invocation`() {
        val action = CliParser.parse(arrayOf("a.example.com|b.example.com", "secret-token", "unused", "203.0.113.10"))
        val run = assertIs<CliAction.Run>(action)
        assertEquals("a.example.com|b.example.com", run.hostnames)
        assertEquals("secret-token", run.apiToken)
        assertEquals("203.0.113.10", run.ipv4)
        assertFalse(run.debug)
    }

    @Test
    fun `parses 2-argument Task Scheduler invocation with --debug`() {
        val action = CliParser.parse(arrayOf("--debug", "example.com", "secret-token"))
        val run = assertIs<CliAction.Run>(action)
        assertEquals("example.com", run.hostnames)
        assertEquals("secret-token", run.apiToken)
        assertNull(run.ipv4)
        assertTrue(run.debug)
    }

    @Test
    fun `parses 1-argument invocation using CLOUDFLARE_API_TOKEN env var`() {
        val action = CliParser.parse(arrayOf("example.com"), envToken = "env-token")
        val run = assertIs<CliAction.Run>(action)
        assertEquals("example.com", run.hostnames)
        assertEquals("env-token", run.apiToken)
        assertNull(run.ipv4)
    }

    @Test
    fun `rejects invalid argument counts and invalid IPv4`() {
        assertIs<CliAction.Invalid>(CliParser.parse(emptyArray()))
        assertIs<CliAction.Invalid>(CliParser.parse(arrayOf("example.com")))
        assertIs<CliAction.Invalid>(CliParser.parse(arrayOf("example.com", "tok", "unused")))
        assertIs<CliAction.Invalid>(CliParser.parse(arrayOf("example.com", "tok", "unused", "999.1.1.1")))
        assertIs<CliAction.Invalid>(CliParser.parse(arrayOf("example.com", "tok", "unused", "not-an-ip")))
        assertIs<CliAction.Invalid>(CliParser.parse(arrayOf("example.com", "", "unused", "1.2.3.4")))
    }

    @Test
    fun `validates IPv4 format strictly`() {
        assertTrue(CliParser.isValidIpv4("0.0.0.0"))
        assertTrue(CliParser.isValidIpv4("192.168.1.1"))
        assertTrue(CliParser.isValidIpv4("255.255.255.255"))
        assertFalse(CliParser.isValidIpv4("256.1.1.1"))
        assertFalse(CliParser.isValidIpv4("01.2.3.4"))
        assertFalse(CliParser.isValidIpv4("1.2.3"))
        assertFalse(CliParser.isValidIpv4("1.2.3.4.5"))
        assertFalse(CliParser.isValidIpv4(""))
    }
}
