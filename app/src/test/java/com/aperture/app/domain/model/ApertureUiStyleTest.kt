package com.aperture.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ApertureUiStyleTest {

    @Test
    fun userPreferences_defaultsToExpressive() {
        val prefs = UserPreferences()
        assertEquals(ApertureUiStyle.EXPRESSIVE.key, prefs.uiStyle)
        assertEquals(ApertureUiStyle.EXPRESSIVE, ApertureUiStyle.fromKey(prefs.uiStyle))
    }

    @Test
    fun fromKey_fallsBackToExpressiveAndResolvesAllStyles() {
        assertEquals(ApertureUiStyle.EXPRESSIVE, ApertureUiStyle.fromKey(null))
        assertEquals(ApertureUiStyle.EXPRESSIVE, ApertureUiStyle.fromKey(""))
        assertEquals(ApertureUiStyle.EXPRESSIVE, ApertureUiStyle.fromKey("unknown"))
        assertEquals(ApertureUiStyle.EXPRESSIVE, ApertureUiStyle.fromKey("expressive"))
        assertEquals(ApertureUiStyle.GLASS, ApertureUiStyle.fromKey("glass"))
        assertEquals(ApertureUiStyle.CLASSIC, ApertureUiStyle.fromKey("classic"))
    }

    @Test
    fun userPreferences_defaultsToDynamicExpressiveColorTheme() {
        val prefs = UserPreferences()
        assertEquals(ExpressiveColorTheme.DYNAMIC.key, prefs.expressiveColorTheme)
        assertEquals(
            ExpressiveColorTheme.DYNAMIC,
            ExpressiveColorTheme.fromKey(prefs.expressiveColorTheme),
        )
    }

    @Test
    fun expressiveColorTheme_fromKeyResolvesDynamicBlackGrayAndGoogleDefault() {
        assertEquals(ExpressiveColorTheme.DYNAMIC, ExpressiveColorTheme.fromKey(null))
        assertEquals(ExpressiveColorTheme.DYNAMIC, ExpressiveColorTheme.fromKey(""))
        assertEquals(ExpressiveColorTheme.DYNAMIC, ExpressiveColorTheme.fromKey("unknown"))
        assertEquals(ExpressiveColorTheme.DYNAMIC, ExpressiveColorTheme.fromKey("dynamic"))
        assertEquals(ExpressiveColorTheme.DYNAMIC, ExpressiveColorTheme.fromKey("DYNAMIC"))
        assertEquals(ExpressiveColorTheme.BLACK, ExpressiveColorTheme.fromKey("black"))
        assertEquals(ExpressiveColorTheme.GRAY, ExpressiveColorTheme.fromKey("gray"))
        assertEquals(ExpressiveColorTheme.GOOGLE_DEFAULT, ExpressiveColorTheme.fromKey("google_default"))
        assertEquals(ExpressiveColorTheme.GOOGLE_DEFAULT, ExpressiveColorTheme.fromKey("GOOGLE_DEFAULT"))
    }
}
