package vn.edu.studygroup.common.dto;

/** Public account information; never contains password hashes or lock counters. */
public record UserDto(long id, String username, String email, String fullName, String studentId) { }
