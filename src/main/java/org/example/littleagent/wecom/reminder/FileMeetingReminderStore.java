package org.example.littleagent.wecom.reminder;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

@Component
public class FileMeetingReminderStore implements MeetingReminderStore {

    private final ObjectMapper objectMapper;
    private final Path rootPath;

    @Autowired
    public FileMeetingReminderStore(ObjectMapper objectMapper) {
        this(objectMapper, Path.of(".meeting-reminders"));
    }

    public FileMeetingReminderStore(ObjectMapper objectMapper, Path rootPath) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper 不能为空");
        this.rootPath = Objects.requireNonNull(rootPath, "rootPath 不能为空").toAbsolutePath().normalize();
    }

    @Override
    public void save(MeetingReminder reminder) {
        try {
            Files.createDirectories(rootPath);
            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(resolveReminderPath(reminder.getId()).toFile(), reminder);
        } catch (IOException exception) {
            throw new IllegalStateException("保存会议提醒失败: " + reminder.getId(), exception);
        }
    }

    @Override
    public List<MeetingReminder> findDueReminders(LocalDateTime deadline) {
        if (!Files.exists(rootPath)) {
            return List.of();
        }
        try (Stream<Path> pathStream = Files.list(rootPath)) {
            return pathStream
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .map(this::readReminder)
                    .filter(Objects::nonNull)
                    .filter(reminder -> !reminder.isDelivered())
                    .filter(reminder -> reminder.getRemindAt() != null && !reminder.getRemindAt().isAfter(deadline))
                    .sorted(Comparator.comparing(MeetingReminder::getRemindAt))
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("加载待触发会议提醒失败", exception);
        }
    }

    private MeetingReminder readReminder(Path path) {
        try {
            return objectMapper.readValue(path.toFile(), MeetingReminder.class);
        } catch (IOException exception) {
            throw new IllegalStateException("读取会议提醒失败: " + path, exception);
        }
    }

    private Path resolveReminderPath(String reminderId) {
        Objects.requireNonNull(reminderId, "reminderId 不能为空");
        if (reminderId.isBlank()) {
            throw new IllegalArgumentException("reminderId 不能为空白");
        }
        return rootPath.resolve(reminderId + ".json");
    }
}
