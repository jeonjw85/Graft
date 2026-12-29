package kr.jjw.graft.ui

/** Why onboarding needs to show an error, kept separate from the displayed copy. */
enum class OnboardingError {
    NOTIFICATIONS_REQUIRED,
    INVALID_CODE,
}

/** Steps a new user walks through before the app can connect. */
enum class OnboardingStep {
    Welcome,
    Permissions,
    Scan,
    Done,
}

data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.Welcome,
    val notificationAccessGranted: Boolean = false,
    val cameraGranted: Boolean = false,
    val useManualCode: Boolean = false,
    val error: OnboardingError? = null,
)

/**
 * Onboarding state holder with no Android dependencies, so it runs as a JVM unit test.
 *
 * The permission names are the strings the Activity passes in; keeping them as data instead of
 * Android constants is what makes this testable.
 */
class OnboardingViewModel {
    var state: OnboardingState = OnboardingState()
        private set

    /** Replaces the in-memory state with a restored one after a configuration change. */
    fun restore(saved: OnboardingState) {
        state = saved
    }

    fun advance() {
        state = when (state.step) {
            OnboardingStep.Welcome -> state.copy(step = OnboardingStep.Permissions, error = null)
            // Notification forwarding is optional, so skipping it must not trap the user here.
            OnboardingStep.Permissions -> state.copy(step = OnboardingStep.Scan, error = null)
            OnboardingStep.Scan -> state.copy(step = OnboardingStep.Done, error = null)
            OnboardingStep.Done -> state
        }
    }

    fun back() {
        state = when (state.step) {
            OnboardingStep.Welcome -> state
            OnboardingStep.Permissions -> state.copy(step = OnboardingStep.Welcome, error = null)
            OnboardingStep.Scan -> state.copy(step = OnboardingStep.Permissions, error = null)
            OnboardingStep.Done -> state.copy(step = OnboardingStep.Scan, error = null)
        }
    }

    fun onPermissionResult(name: String, granted: Boolean) {
        state = when (name) {
            "notifications" -> state.copy(
                notificationAccessGranted = granted,
                error = if (granted) null else OnboardingError.NOTIFICATIONS_REQUIRED,
            )
            "camera" -> state.copy(
                cameraGranted = granted,
                useManualCode = !granted,
                error = null,
            )
            else -> state
        }
    }

    fun onCodeEntered(code: String) {
        state = if (code.length == 6 && code.all { it.isDigit() }) {
            state.copy(error = null)
        } else {
            state.copy(error = OnboardingError.INVALID_CODE)
        }
    }
}
