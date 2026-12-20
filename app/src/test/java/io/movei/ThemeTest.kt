package io.movei

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeTest {
    @Test fun unknownThemesUseClassic() {
        assertEquals("Move-i Classic", Themes.resolve("missing").name)
    }
}
