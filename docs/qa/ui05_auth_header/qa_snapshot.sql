SELECT json_build_object(
'profiles',(SELECT md5(coalesce(string_agg((to_jsonb(u)-'password_hash'-'last_seen_at'-'updated_at')::text,',' ORDER BY id),'')) FROM users u WHERE id BETWEEN 17 AND 26),
'friends',(SELECT md5(coalesce(string_agg(row_to_json(f)::text,',' ORDER BY user_low_id,user_high_id),'')) FROM friend_relationships f WHERE user_low_id BETWEEN 17 AND 26 OR user_high_id BETWEEN 17 AND 26),
'requests',(SELECT md5(coalesce(string_agg(row_to_json(f)::text,',' ORDER BY id),'')) FROM friend_requests f WHERE sender_user_id BETWEEN 17 AND 26 OR recipient_user_id BETWEEN 17 AND 26),
'blocks',(SELECT md5(coalesce(string_agg(row_to_json(b)::text,',' ORDER BY blocker_user_id,blocked_user_id),'')) FROM user_blocks b WHERE blocker_user_id BETWEEN 17 AND 26 OR blocked_user_id BETWEEN 17 AND 26),
'messages',(SELECT md5(coalesce(string_agg(row_to_json(m)::text,',' ORDER BY id),'')) FROM messages m WHERE sender_id BETWEEN 17 AND 26));