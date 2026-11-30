package org.example.littleagent.wecom.reminder;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MeetingReminderParser {

    private static final Pattern DATE_PATTERN = Pattern.compile("(今天|明天|后天|(\\d{4})-(\\d{1,2})-(\\d{1,2})|(\\d{1,2})月(\\d{1,2})日)");
    private static final Pattern TIME_PATTERN = Pattern.compile("(上午|中午|下午|晚上)?\\s*(\\d{1,2})(?:[:点时](\\d{1,2})|点半|点)?");
    private static final Pattern REMIND_MINUTES_PATTERN = Pattern.compile("提前\\s*(\\d{1,3})\\s*分钟");

    public Optional<MeetingReminderCommand> parse(String message) {
        if (!isReminderIntent(message)) {
            return Optional.empty();
        }

        LocalDateTime meetingTime = parseMeetingTime(message);
        if (meetingTime == null) {
            return Optional.empty();
        }

        return Optional.of(new MeetingReminderCommand(
                "会议",
                meetingTime,
                parseRemindMinutes(message)
        ));
    }

    public boolean needsMeetingReminderDetails(String message) {
        return isReminderIntent(message) && parseMeetingTime(message) == null;
    }

    private boolean isReminderIntent(String message) {
        if (!StringUtils.hasText(message)) {
            return false;
        }
        return message.contains("提醒")
                && (message.contains("开会") || message.contains("会议"));
    }

    private LocalDateTime parseMeetingTime(String message) {
        LocalDate date = parseDate(message);
        LocalTime time = parseTime(message);
        if (date == null || time == null) {
            return null;
        }
        return LocalDateTime.of(date, time);
    }

    private LocalDate parseDate(String message) {
        Matcher matcher = DATE_PATTERN.matcher(message);
        if (!matcher.find()) {
            return null;
        }
        String token = matcher.group(1);
        LocalDate today = LocalDate.now();
        if ("今天".equals(token)) {
            return today;
        }
        if ("明天".equals(token)) {
            return today.plusDays(1);
        }
        if ("后天".equals(token)) {
            return today.plusDays(2);
        }
        if (matcher.group(2) != null) {
            return LocalDate.of(
                    Integer.parseInt(matcher.group(2)),
                    Integer.parseInt(matcher.group(3)),
                    Integer.parseInt(matcher.group(4))
            );
        }
        if (matcher.group(5) != null) {
            return LocalDate.of(
                    today.getYear(),
                    Integer.parseInt(matcher.group(5)),
                    Integer.parseInt(matcher.group(6))
            );
        }
        return null;
    }

    private LocalTime parseTime(String message) {
        Matcher matcher = TIME_PATTERN.matcher(message);
        while (matcher.find()) {
            String wholeMatch = matcher.group();
            if (!wholeMatch.contains("点") && !wholeMatch.contains(":") && !wholeMatch.contains("时")) {
                continue;
            }
            String period = matcher.group(1);
            int hour = Integer.parseInt(matcher.group(2));
            int minute = parseMinute(wholeMatch, matcher.group(3));

            if ("下午".equals(period) || "晚上".equals(period)) {
                if (hour < 12) {
                    hour += 12;
                }
            } else if ("中午".equals(period)) {
                if (hour < 11) {
                    hour += 12;
                }
            } else if ("上午".equals(period) && hour == 12) {
                hour = 0;
            }

            if (hour > 23 || minute > 59) {
                return null;
            }
            return LocalTime.of(hour, minute);
        }
        return null;
    }

    private int parseMinute(String wholeMatch, String explicitMinute) {
        if (wholeMatch.contains("点半")) {
            return 30;
        }
        if (StringUtils.hasText(explicitMinute)) {
            return Integer.parseInt(explicitMinute);
        }
        return 0;
    }

    private int parseRemindMinutes(String message) {
        Matcher matcher = REMIND_MINUTES_PATTERN.matcher(message);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }
        return 40;
    }
}
