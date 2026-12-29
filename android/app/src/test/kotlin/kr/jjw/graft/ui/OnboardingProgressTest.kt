package kr.jjw.graft.ui.onboarding

import kr.jjw.graft.ui.OnboardingStep
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class OnboardingProgressTest {
    @Test
    fun `steps are numbered`() {
        assertEquals(1, OnboardingProgress.position(OnboardingStep.Welcome))
        assertEquals(2, OnboardingProgress.position(OnboardingStep.Permissions))
        assertEquals(3, OnboardingProgress.position(OnboardingStep.Scan))
        assertEquals(3, OnboardingProgress.TOTAL)
    }

    @Test
    fun `the finished step has no counter`() {
        assertNull(OnboardingProgress.position(OnboardingStep.Done))
    }
}
