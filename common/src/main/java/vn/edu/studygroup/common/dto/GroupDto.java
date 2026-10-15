package vn.edu.studygroup.common.dto;

/** Group metadata visible only to its members. */
public record GroupDto(long id, String name, String description, String courseCode, String inviteCode,
                       long ownerId, long createdAt, boolean archived, int memberCount, long unreadCount) { }
