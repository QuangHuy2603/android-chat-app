# UI-12 — Direct Chat TopBar

2026-11-18, workspace mobile-main. Owner affected: CHAT UI with shared navigation; call handlers are MEDIA-owned and reused unchanged. This is the explicitly requested UI preview refinement, not a new functional feature or completion claim for a rubric gate. Rubric/plan/API/source checked; Stitch and the three referenced images NOT VERIFIED because only a text attachment was available. No external app assets copied. Workspace snapshot has no .git; no Git/history/commit operation performed.

Direct-only DirectChatTopBar: Back + real conversationTitle (one line/ellipsis) + Phone + Video + three-horizontal-line Menu. No avatar, online/last-seen subtitle, Search, QR or wallpaper action on the direct topbar. Material Menu icon is not an overflow three-dot icon. Icons have 48dp hit targets and localized content descriptions. TitleMedium and constrained Material3 title slot keep long titles from pushing actions offscreen. Light uses existing LightSearchBarBlue #0077C8 + white (same UI10 accessible search-header pair), dark uses existing primaryContainer/onPrimaryContainer; SYSTEM uses resolved app scheme. No new independent palette.

ChatRoomScreen chooses new bar only when !isGroup. Existing Group TopAppBar and its member/search/wallpaper/call callbacks remain. Phone/Video still invoke the exact existing onVoiceCallClick/onVideoCallClick closures supplied by MainActivity; no Toast or fake production handler. No mic/camera/audio/call is started for QA.

Production files under android-app/app/src/main/:

- java/vn/edu/hcmute/androidchat/feature/chat/ui/DirectChatTopBar.kt (new)
- java/vn/edu/hcmute/androidchat/feature/chat/ui/ConversationInfoScreen.kt (new)
- java/vn/edu/hcmute/androidchat/feature/chat/ui/ChatRoomScreen.kt (direct/group topbar branch, info callback, stable test tags)
- java/vn/edu/hcmute/androidchat/MainActivity.kt (session-local CONVERSATION_INFO route, peer data mapping, navigation/back)
- res/values/ui12_strings.xml and res/values-vi/ui12_strings.xml (VI/EN)

Tests: new Ui12InfoRenderTest (long name, font1.3, both themes, safe call callback counters, disabled rows, scroll restoration, group controls and attachment metadata); new Ui12ConversationInfoLiveTest (real MainActivity/API/QA data and restore). No new Backend/DB/API/repository/ViewModel or media changes. AI assistance used for source/tests/reports; team review and understanding are required.
