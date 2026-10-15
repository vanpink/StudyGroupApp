package vn.edu.studygroup.common.dto;

/** Public membership information; online reflects all active connections. */
public record MemberDto(long userId, String username, String fullName, String role, long joinedAt, boolean online) { }
