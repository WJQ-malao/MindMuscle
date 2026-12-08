package com.fitness.ai.controller;

import com.fitness.ai.common.Result;
import com.fitness.ai.dto.AdminNoticeView;
import com.fitness.ai.dto.NoticeSendRequest;
import com.fitness.ai.entity.Notice;
import com.fitness.ai.security.RequireRole;
import com.fitness.ai.service.NoticeService;
import com.fitness.ai.util.UserContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/notices")
@RequireRole("ADMIN")
public class AdminNoticeController {

    private final NoticeService noticeService;

    public AdminNoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    @GetMapping
    public Result<List<AdminNoticeView>> logs() {
        return Result.ok(noticeService.adminLogs());
    }

    @PostMapping
    public Result<Notice> send(@Valid @RequestBody NoticeSendRequest request) {
        return Result.ok(noticeService.send(UserContext.getUserId(), request));
    }
}
