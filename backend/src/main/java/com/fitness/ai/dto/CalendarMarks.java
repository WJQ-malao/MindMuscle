package com.fitness.ai.dto;

import java.time.LocalDate;
import java.util.List;

public record CalendarMarks(
        List<LocalDate> trainingDates,
        List<LocalDate> dietDates
) {
}
