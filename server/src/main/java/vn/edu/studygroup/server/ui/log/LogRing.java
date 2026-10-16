package vn.edu.studygroup.server.ui.log;

import java.util.*;

/** Bounded immutable snapshots of operational events; clearing a view does not erase the audit log. */
public final class LogRing {
    public record Entry(long sequence,long timestamp,String level,String text) { }
    private final int capacity;
    private long sequence;
    private final ArrayDeque<Entry> entries=new ArrayDeque<>();
    public LogRing(int capacity){if(capacity<1||capacity>2000)throw new IllegalArgumentException("Capacity must be 1..2000");this.capacity=capacity;}
    public synchronized void add(long time,String level,String text){if(entries.size()==capacity)entries.removeFirst();String line=text==null?"":text.replaceAll("[\\r\\n\\p{Cntrl}]"," ");if(line.length()>1000)line=line.substring(0,1000);entries.addLast(new Entry(++sequence,time,level,line));}
    public synchronized List<Entry> snapshot(){return List.copyOf(entries);}
}
