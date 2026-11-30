package org.example.littleagent.wecom.reminder;

import org.example.littleagent.wecom.client.WeComBotClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class MeetingReminderService {

    private static final Logger log = LoggerFactory.getLogger(MeetingReminderService.class);
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final MeetingReminderParser parser;
    private final MeetingReminderStore reminderStore;
    private final WeComBotClient weComBotClient;

    public MeetingReminderService(
            MeetingReminderParser parser,
            MeetingReminderStore reminderStore,
            WeComBotClient weComBotClient
    ) {
        this.parser = parser;
        this.reminderStore = reminderStore;
        this.weComBotClient = weComBotClient;
    }

    public Optional<String> handleReminderCommand(String userId, String conversationId, String message) {
        Optional<MeetingReminderCommand> command = parser.parse(message);
        if (command.isPresent()) {
            if (!StringUtils.hasText(conversationId)) {
                return Optional.of("这条会议提醒暂时没法绑定会话，请在企业微信会话里重新发一次提醒指令。");
            }
            MeetingReminder reminder = createReminder(userId, conversationId, message, command.get());
            reminderStore.save(reminder);
            return Optional.of(buildCreatedMessage(reminder));
        }
        if (parser.needsMeetingReminderDetails(message)) {
            return Optional.of("要设会议提醒的话，请告诉我具体开会时间，例如：明天下午3点开会，提前40分钟提醒我。");
        }
        return Optional.empty();
    }

    @Scheduled(fixedDelayString = "${wecom.reminder.scan-interval-ms:30000}")
    public void deliverDueReminders() {
        List<MeetingReminder> dueReminders = reminderStore.findDueReminders(LocalDateTime.now());
        for (MeetingReminder reminder : dueReminders) {
            boolean sent = weComBotClient.sendTextToConversation(
                    reminder.getConversationId(),
                    buildReminderMessage(reminder)
            );
            if (!sent) {
                log.warn("meeting reminder not delivered because wecom websocket is unavailable, reminderId={}",
                        reminder.getId());
                continue;
            }
            reminder.setDelivered(true);
            reminder.setDeliveredAt(LocalDateTime.now());
            reminderStore.save(reminder);
        }
    }

    private MeetingReminder createReminder(
            String userId,
            String conversationId,
            String sourceMessage,
            MeetingReminderCommand command
    ) {
        LocalDateTime meetingTime = command.meetingTime();
        int remindMinutes = command.remindMinutes();
        return new MeetingReminder(
                UUID.randomUUID().toString(),
                userId,
                conversationId,
                command.title(),
                sourceMessage,
                meetingTime,
                meetingTime.minusMinutes(remindMinutes),
                remindMinutes,
                false,
                LocalDateTime.now(),
                null
        );
    }

    private String buildCreatedMessage(MeetingReminder reminder) {
        return "好，已经记下了。将在 "
                + reminder.getRemindAt().format(DATE_TIME_FORMATTER)
                + " 提醒你 "
                + reminder.getMeetingTime().format(DATE_TIME_FORMATTER)
                + " 的"
                + safeTitle(reminder)
                + "。";
    }

    private String buildReminderMessage(MeetingReminder reminder) {
        return safeTitle(reminder)
                + "提醒：距离 "
                + reminder.getMeetingTime().format(TIME_FORMATTER)
                + " 的会议还有 "
                + reminder.getRemindMinutes()
                + " 分钟。";
    }

    private String safeTitle(MeetingReminder reminder) {
        return StringUtils.hasText(reminder.getTitle()) ? reminder.getTitle() : "会议";
    }
}
