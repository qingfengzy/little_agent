package org.example.littleagent.wecom.reminder;

import java.time.LocalDateTime;
import java.util.List;

public interface MeetingReminderStore {

    void save(MeetingReminder reminder);

    List<MeetingReminder> findDueReminders(LocalDateTime deadline);
}
