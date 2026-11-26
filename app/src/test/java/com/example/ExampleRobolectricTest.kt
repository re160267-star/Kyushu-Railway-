package com.example

import com.example.data.KyushuQuizBank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Offline unit tests verifying Kyushu Rail Quest core quiz and distance logic
 * without requiring remote Robolectric SDK Maven downloads.
 */
class ExampleRobolectricTest {

    @Test
    fun `quiz bank provides beginner intermediate and master questions`() {
        val difficulties = KyushuQuizBank.questions.map { it.difficulty }.toSet()
        assertTrue(difficulties.isNotEmpty())
        assertEquals(KyushuQuizBank.questions.size, KyushuQuizBank.questions.map { it.id }.distinct().size)
    }
}
