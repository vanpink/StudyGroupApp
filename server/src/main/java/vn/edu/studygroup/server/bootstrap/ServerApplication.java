package vn.edu.studygroup.server.bootstrap;

import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.service.AdminService;
import vn.edu.studygroup.server.ui.controller.ServerController;
import com.formdev.flatlaf.FlatLightLaf;
import javax.swing.*;
import java.awt.GraphicsEnvironment;
import java.nio.file.*;

/** GUI and headless entry point sharing exactly the same TCP/admin lifecycle. */
public final class ServerApplication {
    public record Options(boolean gui,Path config) { }
    public static Options options(String[] args){
        Boolean gui=null;Path file=Files.exists(Path.of("server.properties"))?Path.of("server.properties"):null;
        for(int i=0;i<args.length;i++)switch(args[i]){
            case "--gui","--headless"->{if(gui!=null)throw new IllegalArgumentException("Chỉ chọn --gui hoặc --headless.");gui=args[i].equals("--gui");}
            case "--config"->{if(++i==args.length)throw new IllegalArgumentException("Thiếu file cấu hình.");file=Path.of(args[i]);}
            default->throw new IllegalArgumentException("Tham số không hợp lệ. Dùng --help.");
        }
        if(Boolean.TRUE.equals(gui)&&GraphicsEnvironment.isHeadless())throw new IllegalArgumentException("Môi trường không có màn hình. Dùng --headless.");
        return new Options(gui==null?!GraphicsEnvironment.isHeadless():gui,file);
    }
    public static void main(String[] args){
        if(java.util.Arrays.asList(args).contains("--help")){System.out.println("Usage: java -jar server.jar [--gui | --headless] [--config server.properties]");return;}
        AdminService admin=null;
        try{Options options=options(args);ServerConfig config=ServerConfig.load(options.config());Files.createDirectories(config.logDirectory());System.setProperty("studygroup.logDir",config.logDirectory().toString());
            admin=new AdminService(config);AdminService running=admin;Runtime.getRuntime().addShutdownHook(new Thread(running::close,"studygroup-shutdown"));admin.start();
            if(options.gui())SwingUtilities.invokeLater(()->{FlatLightLaf.setup();UIManager.put("defaultFont",new javax.swing.plaf.FontUIResource("Segoe UI",java.awt.Font.PLAIN,14));new ServerController(running,options.config()).show();});
        }catch(Exception failure){if(admin!=null)admin.close();System.err.println("Không thể khởi động server. Kiểm tra cấu hình, cổng và quyền truy cập dữ liệu ("+failure.getClass().getSimpleName()+").");System.exit(1);}
    }
}
