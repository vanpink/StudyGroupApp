package vn.edu.studygroup.server.review;

import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.repository.Database;

import java.io.Console;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Objects;

import static java.nio.file.StandardOpenOption.CREATE_NEW;

/** Generates a new standalone review instance. Never opens a pre-existing directory or database. */
public final class ReviewWorkspace {
    private ReviewWorkspace() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Cần đường dẫn đến thư mục review mới.");
        Path directory = Path.of(args[0]).toAbsolutePath().normalize();
        char[] password = readPassword();
        try {
            create(directory, password, LocalDate.now());
            System.out.println("Đã tạo bộ dữ liệu review ở " + directory);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private static char[] readPassword() {
        String supplied = System.getenv("STUDYGROUP_REVIEW_PASSWORD");
        if (supplied != null) return supplied.toCharArray();
        Console console = System.console();
        if (console == null) throw new IllegalArgumentException("Hãy chạy từ terminal hoặc đặt STUDYGROUP_REVIEW_PASSWORD.");
        char[] password = console.readPassword("Mật khẩu cho hai tài khoản review: ");
        if (password == null) throw new IllegalArgumentException("Chưa nhập mật khẩu.");
        return password;
    }

    static void create(Path directory, char[] password, LocalDate today) throws Exception {
        if (password.length > 128 || vn.edu.studygroup.common.dto.AccountValidation.password(password) != null)
            throw new IllegalArgumentException("Mật khẩu review cần 8–128 ký tự, gồm cả chữ và số.");
        // CREATE_DIRECTORY is exclusive, even when two generators start together.
        Files.createDirectories(directory.toAbsolutePath().getParent());
        Files.createDirectory(directory);
        Path pending = directory.resolve("server.pending.properties");
        try (var config = Objects.requireNonNull(ReviewWorkspace.class.getResourceAsStream("/review/server.properties"))) {
            Files.copy(config, pending);
        }
        System.setProperty("studygroup.logDir", directory.resolve("logs").toString());
        ServerConfig settings = ServerConfig.load(pending);
        var database = new Database(settings.databasePath());
        new ReviewData(database,settings,today).populate(password);
        Files.writeString(directory.resolve("client.properties"), "server.host=127.0.0.1\nserver.port=" + settings.port() + "\n", CREATE_NEW);
        // Launchers require the final name. A partial run cannot be mistaken for a usable instance.
        Files.move(pending, directory.resolve("server.properties"), StandardCopyOption.ATOMIC_MOVE);
    }
}
