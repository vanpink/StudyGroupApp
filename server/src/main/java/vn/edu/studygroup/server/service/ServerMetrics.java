package vn.edu.studygroup.server.service;

import vn.edu.studygroup.server.repository.impl.JdbcAdminRepository;
import java.time.*;
import java.util.*;

/** Thread-safe live counters. Database totals are installed by the background admin sampler. */
public final class ServerMetrics {
    public record Snapshot(boolean running,int port,long uptimeSeconds,int connections,long users,long groups,long todayMessages,long databaseBytes,List<Integer> samples) { }
    private final Clock clock;
    private final ArrayDeque<Integer> samples=new ArrayDeque<>();
    private LocalDate day;
    private long started,today,users,groups,bytes;
    public ServerMetrics(){this(Clock.systemDefaultZone());}
    public ServerMetrics(Clock clock){this.clock=clock;day=LocalDate.now(clock);}
    public synchronized void started(long initialMessages){started=clock.millis();day=LocalDate.now(clock);today=initialMessages;samples.clear();}
    public synchronized void messageCommitted(long timestamp){rollDay();if(Instant.ofEpochMilli(timestamp).atZone(clock.getZone()).toLocalDate().equals(day))today++;}
    private void rollDay(){LocalDate now=LocalDate.now(clock);if(!now.equals(day)){day=now;today=0;}}
    public long dayStart(){return LocalDate.now(clock).atStartOfDay(clock.getZone()).toInstant().toEpochMilli();}
    public synchronized void totals(JdbcAdminRepository.Totals totals,long bytes){users=totals.users();groups=totals.groups();this.bytes=bytes;}
    public synchronized Snapshot sample(boolean running,int port,int connections){rollDay();if(samples.size()==60)samples.removeFirst();samples.addLast(connections);return new Snapshot(running,port,running?Math.max(0,(clock.millis()-started)/1000):0,connections,users,groups,today,bytes,List.copyOf(samples));}
}
