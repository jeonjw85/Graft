package kr.jjw.graft.service

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.w3c.dom.Element

/**
 * Guards the manifest requirements that are only enforced by the platform at runtime.
 *
 * Starting the connection service on Android 14+ throws `SecurityException` from
 * `startForeground()` unless the `connectedDevice` prerequisites are declared, and that regression
 * is invisible to every other unit test. See `docs/testing.md` for the on-device check.
 */
class AndroidManifestTest {
    private val document by lazy {
        DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(File("src/main/AndroidManifest.xml"))
    }

    private val androidNamespace = "http://schemas.android.com/apk/res/android"

    private fun permissions(): Set<String> =
        document.getElementsByTagName("uses-permission").let { nodes ->
            (0 until nodes.length)
                .map { nodes.item(it) as Element }
                .mapNotNull { it.getAttributeNS(androidNamespace, "name").takeIf { name -> name.isNotEmpty() } }
                .toSet()
        }

    private fun connectionService(): Element {
        val nodes = document.getElementsByTagName("service")
        val services = (0 until nodes.length).map { nodes.item(it) as Element }
        return services.firstOrNull {
            it.getAttributeNS(androidNamespace, "name").endsWith("ConnectionService")
        } ?: throw AssertionError("ConnectionService is not declared in the manifest")
    }

    @Test
    fun `the connection service is a connectedDevice foreground service`() {
        val service = connectionService()

        assertEquals("connectedDevice", service.getAttributeNS(androidNamespace, "foregroundServiceType"))
        assertNotNull(service.getAttributeNS(androidNamespace, "exported"))
        assertEquals("false", service.getAttributeNS(androidNamespace, "exported"))
    }

    @Test
    fun `connectedDevice declares at least one prerequisite permission`() {
        // Android 14 requires FOREGROUND_SERVICE_CONNECTED_DEVICE plus one of these; without both,
        // startForeground() throws SecurityException before the service ever runs.
        val prerequisites = setOf(
            "android.permission.CHANGE_NETWORK_STATE",
            "android.permission.CHANGE_WIFI_STATE",
            "android.permission.CHANGE_WIFI_MULTICAST_STATE",
            "android.permission.NFC",
            "android.permission.TRANSMIT_IR",
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.BLUETOOTH_ADVERTISE",
            "android.permission.BLUETOOTH_SCAN",
            "android.permission.UWB_RANGING",
        )

        val declared = permissions()
        assertTrue(
            "android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE" in declared,
            "FOREGROUND_SERVICE_CONNECTED_DEVICE must stay declared",
        )
        assertTrue(
            declared.any { it in prerequisites },
            "connectedDevice needs a prerequisite permission; declared: ${declared.sorted()}",
        )
    }

    @Test
    fun `play visibility does not require wi-fi hardware`() {
        // CHANGE_WIFI_MULTICAST_STATE would make android.hardware.wifi required, which hid Graft
        // from Wi-Fi-less tablets on Play. CHANGE_NETWORK_STATE covers the service prerequisite.
        assertTrue("android.permission.CHANGE_WIFI_MULTICAST_STATE" !in permissions())

        val features = document.getElementsByTagName("uses-feature").let { nodes ->
            (0 until nodes.length).map { nodes.item(it) as Element }
        }
        val wifi = features.firstOrNull {
            it.getAttributeNS(androidNamespace, "name") == "android.hardware.wifi"
        }
        assertEquals("false", wifi?.getAttributeNS(androidNamespace, "required"))
    }
}
