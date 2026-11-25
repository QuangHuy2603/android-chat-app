# UI-10 — Light-only topbar

MainSearchTopBar light branch now uses Color.White for Search icon, Tìm kiếm text and Plus icon. LightSearchBarBlue #0077C8 is a topbar-only token; global BrandBlue remains #0096FA. Layout/touch targets/menu/Search contracts are unchanged. White/#0077C8 contrast is approximately 4.70:1 and exceeds the 4.5:1 threshold; unit test asserts it. Dark branches remain exactly primaryContainer #174F79 and onPrimaryContainer #D7EDFF; DarkColorScheme is unchanged. SYSTEM follows the resolved MaterialTheme background exactly as before.

Device regression samples the actual topbar background and foreground pixels within Search/Plus in all four tabs for Light/Dark. ThemeRoot tests the LIGHT/DARK/SYSTEM preference and recreation. Original theme/language/session are restored after QA. Screenshots topbar_light_white_foreground.png and topbar_dark_unchanged.png come from real MainActivity, not a preview.
