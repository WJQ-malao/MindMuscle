package com.fitness.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fitness.ai.dto.UserNoticeView;
import com.fitness.ai.entity.UserNotice;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface UserNoticeMapper extends BaseMapper<UserNotice> {

    @Insert("INSERT INTO user_notice(user_id, notice_id) SELECT id, #{noticeId} FROM sys_user")
    int insertForAllUsers(@Param("noticeId") Long noticeId);

    @Select("SELECT COUNT(*) FROM user_notice WHERE user_id = #{userId} AND is_read = 0")
    int unreadCount(@Param("userId") Long userId);

    @Select("""
            <script>
            SELECT n.id AS noticeId, n.title, n.content, n.type, n.link,
                   COALESCE(NULLIF(s.nickname, ''), s.username, '系统消息') AS senderName,
                   n.create_time AS createTime, un.is_read AS isRead, un.read_time AS readTime
            FROM user_notice un
            JOIN notice n ON n.id = un.notice_id
            LEFT JOIN sys_user s ON s.id = n.sender_id
            WHERE un.user_id = #{userId}
            <if test="onlyUnread">AND un.is_read = 0</if>
            ORDER BY n.id DESC
            LIMIT 200
            </script>
            """)
    List<UserNoticeView> listForUser(@Param("userId") Long userId,
                                     @Param("onlyUnread") boolean onlyUnread);
}
