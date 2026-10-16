package vn.edu.studygroup.server.ui.log;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;

/** Captures only audited operational templates, never arbitrary payload-bearing log messages. */
public final class DashboardAppender extends AppenderBase<ILoggingEvent> {
    public static final LogRing EVENTS=new LogRing(2000);
    @Override protected void append(ILoggingEvent event){
        String logger=event.getLoggerName(),template=event.getMessage();
        boolean admin=logger.equals("vn.edu.studygroup.server.service.AdminService");
        boolean connection=logger.endsWith(".ClientHandler")&&(template.equals("Session {} connected from {}")||template.equals("Session {} closed")||template.equals("Session {} read timeout"));
        boolean timeout=logger.endsWith(".SessionManager")&&template.equals("Session {} expired ({})");
        if(admin||connection||timeout)EVENTS.add(event.getTimeStamp(),event.getLevel().toString(),event.getFormattedMessage());
    }
}
