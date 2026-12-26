package dev.twrbot;

public final class TaskQueueTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError("Queue regression");}
    public static void main(String[] args){
        var q=new TaskQueue();
        check(new TaskQueue.Task("tunnel","1 64 2 east 16 3 2").action().equals("tunnel"));
        check(new TaskQueue.Task("clear","1 64 2 5 67 8").action().equals("clear"));
        try{new TaskQueue.Task("clear","1 2 3");throw new AssertionError("Malformed clear");}catch(IllegalArgumentException expected){}
        var first=new TaskQueue.Task("gather","wood 1 64 2 5 #minecraft:logs 32");
        var second=new TaskQueue.Task("deliver","wood");
        q.add(first);q.add(second);
        check(q.next().equals(first));q.pause();check(q.next()==null);q.resume();check(q.next().equals(first));
        q.accepted();check(q.next().equals(second));q.accepted();check(q.next()==null);
        for(int i=0;i<TaskQueue.MAX;i++)q.add(second);
        try{q.add(second);throw new AssertionError("Queue overflow");}catch(IllegalArgumentException expected){}
        check(q.list().size()==16);q.clear();check(q.list().isEmpty());
        try{new TaskQueue.Task("kill","bot");throw new AssertionError("Queued kill");}catch(IllegalArgumentException expected){}
        try{new TaskQueue.Task("gather","wood x");throw new AssertionError("Malformed job");}catch(IllegalArgumentException expected){}
        System.out.println("FIFO, pause/resume, limits and queue validation checks passed.");
    }
}
