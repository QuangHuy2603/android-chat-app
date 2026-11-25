# UI18 — danh sách thành viên là màn con

Group room → GroupInfo → Thành viên → GroupMembersScreen cũ → Back → GroupInfo → Back → room. Cả back button và hardware Back đi đúng cấp. GroupInfo quick-add đi cùng member screen, mở sheet Add hiện có nếu canManageMembers; không submit trên entry. Back/Hủy chỉ đóng sheet và về Info.

Giữ logic add/remove/role/leave cũ. GroupMembersScreen chỉ thêm tag và input openAddOnEntry/consume để dùng sheet hiện có; không viết lại member management, không sửa permission rules/API. Root group-add flag được consume, không re-open sheet từ trạng thái cũ khi vào qua hàng Thành viên.

GroupInfo không render dữ liệu riêng trước authorized membership GET mới, retry/onResume revalidate; nếu lỗi/no active currentUserRole thì không hiện tên/media/member list cũ. GroupMembersViewModel clear snapshot trên GET mới/error và loadGeneration loại response cũ khi đổi nhóm. SessionViewModels tiếp tục clear theo account/session.

A71: count N bằng số row API thật, thành viên/roles trước sau đúng cùng JSON; mở Add sheet rồi Back, không confirm; groupId/conversationId giữ nguyên; draft trong composer giữ qua Info/member/search/Back. Add/remove/role/leave mutations không chạy trên máy thật theo giới hạn người dùng; unit regression hiện có kiểm logic này.
