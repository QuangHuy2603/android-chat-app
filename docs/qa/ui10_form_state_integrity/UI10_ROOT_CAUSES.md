# UI-10 — Root causes

BUG-01: ProfileSettingsScreen GetContent result decoded bytes and invoked onUploadAvatar, bound directly to AuthViewModel.uploadAvatar. That function immediately called repository.uploadAvatar. The existing backend POST /users/me/avatar both stores the image and updates users.avatar_url. There was no pending-vs-saved model, so the picker was itself a commit point despite a visible Save button.

BUG-02: CreateGroupViewModel is retained in SessionViewModels. CreateGroupScreen leaving the composition did not dispose its session-owned VM; neither Back route reset draft state. Same-session reopening therefore displayed the previous group name and member set. Current session bind does clear VMs across an actual changed session; that existing fence is preserved. The reported logout case is covered through fresh authenticated sessions; we do not claim an unproven persistence mechanism outside this source.

Related defects found: profile text/bio draft also outlived its editing route; profile/group loading locks were set inside launched coroutines; and group transport failures could be retried as if no server write occurred. AUTH retry also needed an owner-session check before reusing a refreshed token.

Fix is at the common route write boundary: every route assignment synchronously discards a departing Profile/CreateGroup draft. It is not an onDispose reset, so activity recreation and background/foreground in the same flow keep draft state. It is not one Back callback, so shared tab/Search/Plus/Privacy navigation is covered too. Auth logout separately discards/cancels profile work; SessionViewModels.bind still clears old session jobs.
