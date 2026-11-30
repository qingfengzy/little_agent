package org.example.littleagent.wecom.reminder;

import java.time.LocalDateTime;

public record MeetingReminderCommand(
        String title,
        LocalDateTime meetingTime,
        int remindMinutes
) {
}
