package org.example.littleagent.wecom.business;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class BusinessQueryParser {

    private static final Pattern ISO_RANGE_PATTERN = Pattern.compile("(\\d{4}-\\d{1,2}-\\d{1,2})\\s*(?:到|至|~)\\s*(\\d{4}-\\d{1,2}-\\d{1,2})");
    private static final Pattern MONTH_DAY_RANGE_PATTERN = Pattern.compile("(\\d{1,2})月(\\d{1,2})日\\s*(?:到|至|~)\\s*(\\d{1,2})月(\\d{1,2})日");

    public Optional<BusinessQueryCommand> parse(String message) {
        if (!StringUtils.hasText(message)) {
            return Optional.empty();
        }
        if (isOrderQueryQuestion(message)) {
            OrderDateRange dateRange = parseDateRange(message);
            if (dateRange == null) {
                return Optional.empty();
            }
            return Optional.of(new BusinessQueryCommand(BusinessQueryCommand.ORDER_QUERY, dateRange));
        }
        return Optional.empty();
    }

    public boolean needsOrderRangeDetails(String message) {
        return isOrderQueryQuestion(message) && parseDateRange(message) == null;
    }

    private boolean isOrderQueryQuestion(String message) {
        return message.contains("订单")
                && (message.contains("多少")
                || message.contains("几单")
                || message.contains("数量")
                || message.contains("订单数")
                || message.contains("总数")
                || message.contains("明细")
                || message.contains("列表"));
    }

    private OrderDateRange parseDateRange(String message) {
        Matcher isoMatcher = ISO_RANGE_PATTERN.matcher(message);
        if (isoMatcher.find()) {
            LocalDate startDate = LocalDate.parse(isoMatcher.group(1));
            LocalDate endDate = LocalDate.parse(isoMatcher.group(2));
            return normalizeRange(startDate, endDate, startDate + " 到 " + endDate);
        }

        Matcher monthDayMatcher = MONTH_DAY_RANGE_PATTERN.matcher(message);
        if (monthDayMatcher.find()) {
            int year = LocalDate.now().getYear();
            LocalDate startDate = LocalDate.of(year, Integer.parseInt(monthDayMatcher.group(1)), Integer.parseInt(monthDayMatcher.group(2)));
            LocalDate endDate = LocalDate.of(year, Integer.parseInt(monthDayMatcher.group(3)), Integer.parseInt(monthDayMatcher.group(4)));
            return normalizeRange(startDate, endDate, startDate + " 到 " + endDate);
        }

        LocalDate today = LocalDate.now();
        if (message.contains("今天")) {
            return new OrderDateRange(today, today, "今天");
        }
        if (message.contains("昨天")) {
            LocalDate yesterday = today.minusDays(1);
            return new OrderDateRange(yesterday, yesterday, "昨天");
        }
        if (message.contains("本周")) {
            LocalDate startDate = today.with(DayOfWeek.MONDAY);
            LocalDate endDate = today.with(DayOfWeek.SUNDAY);
            return new OrderDateRange(startDate, endDate, "本周");
        }
        if (message.contains("上周")) {
            LocalDate lastWeek = today.minusWeeks(1);
            LocalDate startDate = lastWeek.with(DayOfWeek.MONDAY);
            LocalDate endDate = lastWeek.with(DayOfWeek.SUNDAY);
            return new OrderDateRange(startDate, endDate, "上周");
        }
        return null;
    }

    private OrderDateRange normalizeRange(LocalDate startDate, LocalDate endDate, String label) {
        if (endDate.isBefore(startDate)) {
            return new OrderDateRange(endDate, startDate, label);
        }
        return new OrderDateRange(startDate, endDate, label);
    }
}
