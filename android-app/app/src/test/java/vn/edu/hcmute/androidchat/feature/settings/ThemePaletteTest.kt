package vn.edu.hcmute.androidchat.feature.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.ui.theme.DarkColorScheme
import vn.edu.hcmute.androidchat.ui.theme.LightColorScheme
import vn.edu.hcmute.androidchat.ui.theme.resolveWallpaperBackground
import vn.edu.hcmute.androidchat.ui.theme.BrandBlue
import vn.edu.hcmute.androidchat.ui.theme.OnBrandBlue

class ThemePaletteTest {
    @Test fun lightOnlySearchBarUsesAccessibleWhiteWhileDarkTokensRemainUnchanged() {
        assertTrue(contrast(Color.White, vn.edu.hcmute.androidchat.ui.theme.LightSearchBarBlue) >= 4.5f)
        assertEquals(Color(0xFF174F79), DarkColorScheme.primaryContainer)
        assertEquals(Color(0xFFD7EDFF), DarkColorScheme.onPrimaryContainer)
    }

    @Test fun defaultAndSelectedSolidWallpapersRespectTheResolvedScheme() {
        assertEquals(DarkColorScheme.background, resolveWallpaperBackground(null, DarkColorScheme))
        assertEquals(LightColorScheme.background, resolveWallpaperBackground(null, LightColorScheme))
        val selected = 0xFFE8F0FEL
        assertEquals(Color(selected), resolveWallpaperBackground(selected, LightColorScheme))
        assertTrue(resolveWallpaperBackground(selected, DarkColorScheme).luminance() < .1f)
    }
    private fun contrast(a: Color,b: Color):Float =
        (maxOf(a.luminance(),b.luminance())+.05f)/(minOf(a.luminance(),b.luminance())+.05f)
    @Test fun semanticTextAndBubblePairsRemainLegibleInBothThemes() {
        for(s in listOf(LightColorScheme,DarkColorScheme)) {
            for((fg,bg) in listOf(s.onBackground to s.background,s.onSurface to s.surface,
                s.onSurfaceVariant to s.surfaceContainerLow,s.onPrimary to s.primary,
                s.onPrimaryContainer to s.primaryContainer,s.onErrorContainer to s.errorContainer)) {
                assertTrue("Contrast must be at least 4.5",contrast(fg,bg)>=4.5f)
            }
            assertNotEquals(s.primary,s.surfaceContainerLow)
        }
        assertTrue(LightColorScheme.background.luminance()>.5f)
        assertTrue(DarkColorScheme.background.luminance()<.5f)
    }
    @Test fun blueThemeCoversTextBearingContainersAndBrandHeader() {
        assertTrue(contrast(OnBrandBlue,BrandBlue)>=4.5f)
        for(s in listOf(LightColorScheme,DarkColorScheme)) {
            assertTrue(s.primary.blue>s.primary.red && s.primary.blue>s.primary.green)
            for((fg,bg) in listOf(s.onSecondary to s.secondary,s.onTertiary to s.tertiary,
                s.onSecondaryContainer to s.secondaryContainer,s.onTertiaryContainer to s.tertiaryContainer,
                s.onSurfaceVariant to s.surfaceContainerHighest,s.onSurface to s.surfaceContainerLow,
                s.onError to s.error,s.inverseOnSurface to s.inverseSurface)) {
                assertTrue("Text contrast >=4.5",contrast(fg,bg)>=4.5f)
            }
        }
    }
}
