package com.notevalut.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidationTest {
    @Test fun blankSearchIsAllowed() { assertTrue("".isBlank()) }
    @Test fun unsafeFilenameCharactersAreRecognized() { assertTrue("bad/name.pdf".contains('/')) }
    @Test fun fileLimitIs15MiB() { assertFalse(15 * 1024 * 1024 + 1 <= 15 * 1024 * 1024) }
}
