# UI-12 — Navigation/state

| Entry | Result | Data/state policy |
|---|---|---|
| Direct Chat menu (three horizontal lines) | CONVERSATION_INFO | current room ID/title/peer/messages; no create-direct API |
| Info header Back | CHAT_ROOM | retained session ChatRoomViewModel, same composer/messages |
| Android Back from Info | CHAT_ROOM | same path; does not clear active conversation |
| Activity recreation while Info | Info retained | existing session route rememberSaveable + retained session VM |
| Logout while Info | auth/login root | old session VM store cleared; account B starts Chats with fresh room state |
| Group Chat | existing TopBar | no new Info entry; member/search/wallpaper actions retained |

New route is inside existing key(authenticated session ID), same Main Scaffold. No main tab maps to Info so main top/footer are absent. Existing routeStateHolder.SaveableStateProvider saves ChatRoom list state while Info is shown. No openConversation, clearActiveConversation or repository call occurs on opening Info. Returning room uses existing history-read lifecycle and does not replace its draft. Tests compare draft/message IDs+content and scroll (controlled sufficiently long list) across roundtrip. Live short conversation cannot prove long-list scrolling by itself.

Peer avatar is matched by peer user ID in current session-owned Contacts state. If not available, fallback is used; no cross-account shared draft/info model. Existing session bind clears stale VMs and navigation key, checked by logging into QA17 then QA18 without changing demo friendships. Original credential/session/theme/language are restored at completion. Search/Call/Group entry semantics outside the direct topbar are unchanged.

Verified final: actual direct ID57 and peer19 across both Back methods and recreation, draft/content retained, then logout-to-QA18 reset room ID/draft and hid old Info. Controlled long-list scroll position matched before/after. No conversation/member/message/call count changed. Original session/theme/locale/recent keys restored.
