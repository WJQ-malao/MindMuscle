package com.fitness.ai.controller;

import com.fitness.ai.common.Result;
import com.fitness.ai.dto.UserNoticeView;
import com.fitness.ai.service.NoticeService;
import com.fitness.ai.util.UserContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    @GetMapping
    public Result<List<UserNoticeView>> inbox(
            @RequestParam(defaultValue = "false") boolean onlyUnread) {
        return Result.ok(noticeService.inbox(UserContext.getUserId(), onlyUnread));
    }

    @GetMapping("/unread-count")
    public Result<Integer> unreadCount() {
        return Result.ok(noticeService.unreadCount(UserContext.getUserId()));
    }

    @PutMapping("/{noticeId}/read")
    public Result<String> markRead(@PathVariable Long noticeId) {
        noticeService.markRead(UserContext.getUserId(), noticeId);
        return Result.ok("已读");
    }

    @PutMapping("/read-all")
    public Result<String> markAllRead() {
        int count = noticeService.markAllRead(UserContext.getUserId());
        return Result.ok("已将 " + count + " 条消息标记为已读");
    }
}
