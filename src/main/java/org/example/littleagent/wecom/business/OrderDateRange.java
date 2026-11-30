package org.example.littleagent.wecom.business;

import java.time.LocalDate;

public record OrderDateRange(LocalDate startDate, LocalDate endDate, String label) {
}
