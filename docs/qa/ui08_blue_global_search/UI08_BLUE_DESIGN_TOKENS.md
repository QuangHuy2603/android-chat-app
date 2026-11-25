# UI-08 — Blue tokens và contrast

| Role | Light | Dark |
|---|---|---|
| Brand header | #0096FA, ink #102537 | primaryContainer #174F79, ink #D7EDFF |
| Primary control/text | #0067AE / white | #55B8FF / #003352 |
| Primary container / ink | #D5EBFF / #102D45 | #174F79 / #D7EDFF |
| Background / ink | #F6F9FC / #14293A | #101B2B / #EAF4FF |
| Surface / ink | white / #14293A | #1B2B3C / #EAF4FF |
| Muted text | #4D6375 | #B9CDDD |
| Outline | #70889B | #8AA4BA |

Light dùng lightColorScheme, Dark dùng darkColorScheme với toàn bộ tonal surface roles gán rõ blue-gray/navy. Tertiary là blue-cyan, không pink/purple mặc định. Nền Dark không bị phủ bright blue toàn màn. Normal text-bearing controls dùng primary đậm hơn #0096FA để bảo đảm white text đủ tương phản; header giữ brand sáng và dark ink.

ThemePaletteTest bổ sung kiểm blue hue, header ink và các on/container pairs. blue-token-contrast.json liệt kê24 cặp text/background Light/Dark, tất cả >=4.5:1; header #102537/#0096FA=5.025:1. Đây là contrast cho full-opacity semantic text, không tuyên bố mọi disabled alpha/ảnh/wallpaper đạt4.5. Disabled controls giữ cách thể hiện Material3; semantic error vẫn red, success vẫn green.

Theme window hiện hữu tiếp tục dùng background đã resolve, transparent status/navigation bars và light/dark icon appearance. MainSearchTopBar kéo nền qua status inset; Light status ink tối trên Blue, Dark ink sáng trên navy. ThemeRoot/cold-start probes kiểm window appearance; không đổi Samsung system theme/font/rotation.

Files: ui/theme/Theme.kt, Color.kt, res/values/colors.xml, values-night/colors.xml. ChatThemeTokens API không đổi; các feature tiếp tục consume MaterialTheme. Không thêm palette hex trong screen.
