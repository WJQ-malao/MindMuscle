package com.fitness.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fitness.ai.dto.AdminNoticeView;
import com.fitness.ai.dto.NoticeSendRequest;
import com.fitness.ai.dto.UserNoticeView;
import com.fitness.ai.entity.Notice;
import com.fitness.ai.entity.User;
import com.fitness.ai.entity.UserNotice;
import com.fitness.ai.mapper.NoticeMapper;
import com.fitness.ai.mapper.UserMapper;
import com.fitness.ai.mapper.UserNoticeMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class NoticeService {

    private static final Set<String> TYPES = Set.of(
            "SYSTEM", "ANNOUNCEMENT", "TRAINING", "DIET", "REPORT");

    private final NoticeMapper noticeMapper;
    private final UserNoticeMapper userNoticeMapper;
    private final UserMapper userMapper;

    public NoticeService(NoticeMapper noticeMapper, UserNoticeMapper userNoticeMapper, UserMapper userMapper) {
        this.noticeMapper = noticeMapper;
        this.userNoticeMapper = userNoticeMapper;
        this.userMapper = userMapper;
    }

    @Transactional
    public Notice send(Long senderId, NoticeSendRequest request) {
        String scope = request.sendScope().trim().toUpperCase();
        if (!"ALL".equals(scope) && !"SPECIFIC".equals(scope)) {
            throw new IllegalArgumentException("发送范围应为 ALL 或 SPECIFIC");
        }
        String type = request.type().trim().toUpperCase();
        if (!TYPES.contains(type)) {
            throw new IllegalArgumentException("消息类型不正确");
        }
        String link = request.link() == null ? null : request.link().trim();
        if (link != null && !link.isBlank() && !link.startsWith("/")) {
            throw new IllegalArgumentException("跳转地址必须是站内路径");
        }

        List<Long> recipientIds = List.of();
        if ("SPECIFIC".equals(scope)) {
            recipientIds = request.recipientIds() == null ? List.of() : request.recipientIds().stream()
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .toList();
            if (recipientIds.isEmpty()) {
                throw new IllegalArgumentException("请选择至少一个接收用户");
            }
            List<User> users = userMapper.selectBatchIds(recipientIds);
            if (users.size() != recipientIds.size()) {
                throw new IllegalArgumentException("部分接收用户不存在");
            }
        }

        int recipientCount = "ALL".equals(scope)
                ? Math.toIntExact(userMapper.selectCount(null))
                : recipientIds.size();
        if (recipientCount == 0) {
            throw new IllegalStateException("当前没有可接收消息的用户");
        }

        Notice notice = new Notice();
        notice.setTitle(request.title().trim());
        notice.setContent(request.content().trim());
        notice.setType(type);
        notice.setLink(link == null || link.isBlank() ? null : link);
        notice.setSendScope(scope);
        notice.setRecipientCount(recipientCount);
        notice.setReadCount(0);
        notice.setSenderId(senderId);
        notice.setEventKey(null);
        noticeMapper.insert(notice);

        if ("ALL".equals(scope)) {
            userNoticeMapper.insertForAllUsers(notice.getId());
        } else {
            for (Long userId : recipientIds) {
                UserNotice userNotice = new UserNotice();
                userNotice.setUserId(userId);
                userNotice.setNoticeId(notice.getId());
                userNotice.setIsRead(false);
                userNoticeMapper.insert(userNotice);
            }
        }
        return notice;
    }

    /** 系统自动消息：指定单个用户，并通过 eventKey 保证同一个事件只发一次 */
    @Transactional
    public Notice sendSystemNotice(Long userId, String type, String title, String content,
                                   String link, String eventKey) {
        if (noticeMapper.selectCount(new LambdaQueryWrapper<Notice>()
                .eq(Notice::getEventKey, eventKey)) > 0) {
            return null;
        }
        Notice notice = new Notice();
        notice.setTitle(title);
        notice.setContent(content);
        notice.setType(type);
        notice.setLink(link);
        notice.setSendScope("SPECIFIC");
        notice.setRecipientCount(1);
        notice.setReadCount(0);
        notice.setSenderId(null);
        notice.setEventKey(eventKey);
        noticeMapper.insert(notice);

        UserNotice userNotice = new UserNotice();
        userNotice.setUserId(userId);
        userNotice.setNoticeId(notice.getId());
        userNotice.setIsRead(false);
        userNoticeMapper.insert(userNotice);
        return notice;
    }

    public List<UserNoticeView> inbox(Long userId, boolean onlyUnread) {
        return userNoticeMapper.listForUser(userId, onlyUnread);
    }

    public int unreadCount(Long userId) {
        return userNoticeMapper.unreadCount(userId);
    }

    @Transactional
    public void markRead(Long userId, Long noticeId) {
        UserNotice userNotice = userNoticeMapper.selectOne(new LambdaQueryWrapper<UserNotice>()
                .eq(UserNotice::getUserId, userId)
                .eq(UserNotice::getNoticeId, noticeId)
                .last("LIMIT 1"));
        if (userNotice == null) {
            throw new IllegalArgumentException("消息不存在或无权操作");
        }
        if (Boolean.TRUE.equals(userNotice.getIsRead())) {
            return;
        }
        userNotice.setIsRead(true);
        userNotice.setReadTime(LocalDateTime.now());
        userNoticeMapper.updateById(userNotice);
        noticeMapper.incrementRead(noticeId, 1);
    }

    @Transactional
    public int markAllRead(Long userId) {
        List<UserNotice> unread = userNoticeMapper.selectList(new LambdaQueryWrapper<UserNotice>()
                .eq(UserNotice::getUserId, userId)
                .eq(UserNotice::getIsRead, false));
        if (unread.isEmpty()) {
            return 0;
        }
        Map<Long, Integer> counts = new HashMap<>();
        for (UserNotice item : unread) {
            counts.merge(item.getNoticeId(), 1, Integer::sum);
        }
        userNoticeMapper.update(null, new LambdaUpdateWrapper<UserNotice>()
                .eq(UserNotice::getUserId, userId)
                .eq(UserNotice::getIsRead, false)
                .set(UserNotice::getIsRead, true)
                .set(UserNotice::getReadTime, LocalDateTime.now()));
        counts.forEach((noticeId, count) -> noticeMapper.incrementRead(noticeId, count));
        return unread.size();
    }

    public List<AdminNoticeView> adminLogs() {
        List<Notice> notices = noticeMapper.selectList(new LambdaQueryWrapper<Notice>()
                .orderByDesc(Notice::getId)
                .last("LIMIT 200"));
        if (notices.isEmpty()) {
            return List.of();
        }
        List<Long> senderIds = notices.stream()
                .map(Notice::getSenderId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, User> senders = senderIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(senderIds).stream()
                    .collect(Collectors.toMap(User::getId, user -> user));
        List<AdminNoticeView> result = new ArrayList<>();
        for (Notice notice : notices) {
            AdminNoticeView view = new AdminNoticeView();
            view.setId(notice.getId());
            view.setTitle(notice.getTitle());
            view.setContent(notice.getContent());
            view.setType(notice.getType());
            view.setLink(notice.getLink());
            view.setSendScope(notice.getSendScope());
            view.setRecipientCount(notice.getRecipientCount());
            view.setReadCount(notice.getReadCount());
            view.setSenderId(notice.getSenderId());
            User sender = senders.get(notice.getSenderId());
            view.setSenderName(notice.getSenderId() == null
                    ? "系统消息"
                    : (sender == null
                        ? "已删除用户"
                        : (sender.getNickname() == null || sender.getNickname().isBlank()
                            ? sender.getUsername() : sender.getNickname())));
            view.setCreateTime(notice.getCreateTime());
            result.add(view);
        }
        return result;
    }
}
