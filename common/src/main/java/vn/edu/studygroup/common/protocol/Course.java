package vn.edu.studygroup.common.protocol;

/** Thông tin học phần dùng chung giữa Client và Server. */
public class Course {
    public final String id;
    public final String subject;
    public final String className;
    public final String lecturer;
    public final String school;

    public Course(String id, String subject, String className, String lecturer, String school) {
        this.id = id;
        this.subject = subject;
        this.className = className;
        this.lecturer = lecturer;
        this.school = school;
    }

    public boolean isComplete() {
        return validDetails(subject, className, lecturer, school);
    }

    public static boolean validDetails(String subject, String className, String lecturer, String school) {
        return validField(subject) && validField(className) && validField(lecturer) && validField(school);
    }

    private static boolean validField(String value) {
        return value != null && value.length() <= 160 && !value.contains("|") && Protocol.validMessage(value);
    }

    public String toWire() {
        return String.join("|", id, subject, className, lecturer, school);
    }

    public static Course fromWire(String value) {
        String[] fields = value.split("\\|", -1);
        if (fields.length != 5) throw new IllegalArgumentException("Thông tin học phần không hợp lệ.");
        return new Course(fields[0], fields[1], fields[2], fields[3], fields[4]);
    }

    public static Course general() {
        return new Course(Protocol.DEFAULT_CHANNEL, "Phòng chung", "", "", "");
    }

    @Override public String toString() { return subject; }
}
