package kr.jjw.graft.ui

import kr.jjw.graft.core.PairingOffer
import kr.jjw.graft.core.PairingUri
import kr.jjw.graft.core.PairingUriException

/** Why a scanned or typed pairing value was rejected. */
enum class ScanError {
    EMPTY_QR,
    NOT_GRAFT,
    DAMAGED,
    NEWER_VERSION,
    INVALID_ADDRESS,
    INVALID_TOKEN,
    INVALID_PAIRING_CODE,
    CODE_DIGITS,
    HOST_MISSING,
    FINGERPRINT_MISSING,
}

data class ScanState(
    val offer: PairingOffer? = null,
    val error: ScanError? = null,
    val useManualCode: Boolean = false,
)

/**
 * Turns scanned or typed pairing input into an offer.
 *
 * No Android dependencies, so the validation rules run as JVM tests.
 */
class ScanViewModel(private val defaultHost: String? = null) {
    var state: ScanState = ScanState()
        private set

    fun onQRScanned(raw: String) {
        val trimmed = raw.trim()
        state = when {
            trimmed.isEmpty() -> ScanState(error = ScanError.EMPTY_QR)
            !trimmed.startsWith("graft://") -> ScanState(error = ScanError.NOT_GRAFT)
            else -> try {
                ScanState(offer = PairingUri.parse(trimmed))
            } catch (error: PairingUriException) {
                ScanState(error = describe(error))
            }
        }
    }

    fun onCodeEntered(code: String, host: String?) {
        val trimmed = code.trim()
        val targetHost = host?.trim()?.takeIf { it.isNotEmpty() } ?: defaultHost

        state = when {
            trimmed.length != 6 || !trimmed.all { it.isDigit() } ->
                ScanState(error = ScanError.CODE_DIGITS, useManualCode = true)

            targetHost.isNullOrBlank() ->
                ScanState(error = ScanError.HOST_MISSING, useManualCode = true)

            // The code alone is not enough: the manual form also collects the fingerprint prefix
            // the Mac displays, and ManualPairingRules validates all three values.
            else -> ScanState(
                error = ScanError.FINGERPRINT_MISSING,
                useManualCode = true,
            )
        }
    }

    private fun describe(error: PairingUriException): ScanError = when {
        error.message?.contains("fingerprint") == true -> ScanError.DAMAGED
        error.message?.contains("version") == true -> ScanError.NEWER_VERSION
        error.message?.contains("port") == true -> ScanError.INVALID_ADDRESS
        error.message?.contains("token") == true -> ScanError.INVALID_TOKEN
        else -> ScanError.INVALID_PAIRING_CODE
    }

}
