package dev.twrbot;

import java.util.*;

/** Finite FIFO; only supported finite work orders may be queued. */
final class TaskQueue {
    static final int MAX=16;
    record Task(String action,String args) {
        Task {
            if(!Set.of("haul","sort","deliver","gather","tunnel","clear").contains(action)) throw new IllegalArgumentException("Unsupported queued task");
            int n=args.trim().split("\\s+").length;
            int expected=switch(action){case "haul"->4;case "sort","deliver"->1;case "gather","tunnel"->7;case "clear"->6;default->-1;};
            if(args.isBlank() || args.length()>512 || n!=expected || args.indexOf('\r')>=0 || args.indexOf('\n')>=0) throw new IllegalArgumentException("Invalid queued task arguments");
        }
        String summary() { return action+" "+args; }
    }
    private final ArrayDeque<Task> pending=new ArrayDeque<>();
    private boolean paused;
    void add(Task task) {
        if(pending.size()>=MAX) throw new IllegalArgumentException("Task queue full (16)");
        pending.addLast(task);
    }
    Task next() { return paused?null:pending.peekFirst(); }
    void accepted() { pending.pollFirst(); }
    void pause() { paused=true; }
    void resume() { paused=false; }
    boolean paused() { return paused; }
    void clear() { pending.clear(); }
    List<Task> list() { return List.copyOf(pending); }
}
