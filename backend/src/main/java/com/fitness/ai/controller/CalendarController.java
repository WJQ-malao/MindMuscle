package com.fitness.ai.controller;

import com.fitness.ai.common.Result;
import com.fitness.ai.dto.CalendarMarks;
import com.fitness.ai.service.CalendarService;
import com.fitness.ai.util.UserContext;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/calendar")
public class CalendarController {

    private final CalendarService calendarService;

    public CalendarController(CalendarService calendarService) {
        this.calendarService = calendarService;
    }

    @GetMapping("/marks")
    public Result<CalendarMarks> marks(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        if (end.isBefore(start) || start.plusDays(370).isBefore(end)) {
            throw new IllegalArgumentException("日期范围不正确");
        }
        return Result.ok(calendarService.marks(UserContext.getUserId(), start, end));
    }
}
