package com.fitness.ai.event;

import java.time.LocalDate;

public record CheckinCompletedEvent(Long userId, LocalDate date) {
}
