package vn.edu.studygroup.common.ui.theme;

import java.io.IOException;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

/** Per-application appearance only; never stores credentials or edits endpoint configuration. */
public final class ThemePreference {
    private ThemePreference() { }
    private static Path file(String app){if(!app.equals("client")&&!app.equals("server"))throw new IllegalArgumentException();return Path.of(System.getProperty("user.home"),".studygroup",app+"-theme.properties");}
    public static boolean load(String app,boolean fallback) throws IOException {Path file=file(app);if(!Files.exists(file))return fallback;if(Files.size(file)>128)throw new IOException("Invalid appearance file");return Files.readString(file).strip().equals("dark=true");}
    public static void save(String app,boolean dark) throws IOException {Path file=file(app);Files.createDirectories(file.getParent());Path temporary=Files.createTempFile(file.getParent(),"theme-",".tmp");try{Files.writeString(temporary,"dark="+dark+"\n",StandardCharsets.UTF_8);try{Files.move(temporary,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(temporary,file,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(temporary);}}
}
