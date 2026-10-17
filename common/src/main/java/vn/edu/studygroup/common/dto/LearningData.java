package vn.edu.studygroup.common.dto;

import java.util.List;

/** Additive v2 payloads for group resources; timestamps are UTC epoch milliseconds. */
public final class LearningData {
    private LearningData() { }
    public record GroupPage(long groupId, long beforeId) { }
    public record ItemId(long groupId, long id) { }
    public record Done(boolean ok) { }
    public record UploadBegin(long groupId, String name, long size, String sha256) { }
    public record UploadReady(String uploadId, int chunkBytes) { }
    public record UploadChunk(String uploadId, long offset, String data) { }
    public record UploadId(String uploadId) { }
    public record UploadProgress(long received) { }
    public record Download(long groupId, long id, long offset) { }
    public record FileChunk(long offset, String data, boolean last, long size, String sha256) { }
    public record Document(long id, long groupId, String name, long uploaderId, String uploaderName,
                           long size, String sha256, long createdAt) { }
    public record Documents(List<Document> items, long nextCursor) { }
    public record ScheduleSave(long groupId, long id, String title, long startsAt, long endsAt,
                               String location, String notes) { }
    public record ScheduleQuery(long groupId, long from, long to, long beforeId) { }
    public record Schedule(long id, long groupId, long creatorId, String title, long startsAt,
                           long endsAt, String location, String notes, long createdAt) { }
    public record Schedules(List<Schedule> items, long nextCursor) { }
    public enum TaskStatus { TODO, IN_PROGRESS, DONE }
    public record TaskSave(long groupId, long id, String title, String description, Long assigneeId,
                           long dueAt, TaskStatus status) { }
    public record TaskQuery(long groupId, TaskStatus status, Long assigneeId, long beforeId) { }
    public record Task(long id, long groupId, long creatorId, String title, String description,
                       Long assigneeId, String assigneeName, long dueAt, TaskStatus status,
                       long createdAt, long revision) { }
    public record Tasks(List<Task> items, long nextCursor) { }
    public record NotificationQuery(long beforeId) { }
    public record NotificationRead(long id) { }
    public record Notification(long id, long groupId, String kind, String title, long entityId,
                               long createdAt, Long readAt) { }
    public record Notifications(List<Notification> items, long nextCursor, long unreadCount) { }
    /** A hint only: the client fetches authorized persisted rows, never trusts push content. */
    public record NotificationEvent(boolean changed) { }
}
