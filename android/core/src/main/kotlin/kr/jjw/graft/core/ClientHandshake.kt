package kr.jjw.graft.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * The first message the phone sends once TLS is up.
 *
 * A paired phone says hello; an unpaired one asks to pair with the code the user typed. Sending
 * nothing leaves both sides waiting, so the app shows "Connecting…" forever.
 */
object ClientHandshake {
    val supportedCaps = listOf(
        "file.transfer",
        "clipboard.text",
        "notification.post",
        "notification.reply",
        "notification.dismiss",
        "device.status",
        "device.ring",
    )

    fun hello(
        appVersion: String,
        deviceId: String,
        name: String,
        platform: String = "android",
    ): Envelope = Envelope.create(
        "hello",
        buildJsonObject {
            put("deviceId", JsonPrimitive(deviceId))
            put("name", JsonPrimitive(name))
            put("platform", JsonPrimitive(platform))
            put("appVersion", JsonPrimitive(appVersion))
            put("proto", JsonPrimitive(Compatibility.PROTOCOL_VERSION))
            put(
                "caps",
                JsonArray(supportedCaps.map { JsonPrimitive(it) }),
            )
        },
    )

    fun initial(
        paired: Boolean,
        token: String,
        deviceId: String,
        name: String,
        appVersion: String,
        platform: String = "android",
    ): Envelope =
        if (paired) {
            hello(appVersion = appVersion, deviceId = deviceId, name = name, platform = platform)
        } else {
            Envelope.create(
                "pair.request",
                buildJsonObject {
                    put("token", JsonPrimitive(token))
                    put("deviceId", JsonPrimitive(deviceId))
                    put("name", JsonPrimitive(name))
                    put("platform", JsonPrimitive(platform))
                },
            )
        }
}
