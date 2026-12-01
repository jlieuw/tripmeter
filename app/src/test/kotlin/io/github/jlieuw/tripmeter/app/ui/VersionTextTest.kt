package io.github.jlieuw.tripmeter.app.ui

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class VersionTextTest {
    @Test fun tagged_release_gets_commit() = assertEquals("0.5.0 (3078bce)", versionText("0.5.0", "3078bce"))
    @Test fun name_with_commit_unchanged() = assertEquals("0.5.0+3 (3078bce)", versionText("0.5.0+3 (3078bce)", "3078bce"))
    @Test fun no_git_unchanged() = assertEquals("0.0.0", versionText("0.0.0", "unknown"))
}
