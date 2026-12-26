package dev.twrbot;

import java.util.*;

public final class SortPlannerTest {
    private static void check(boolean condition) {
        if(!condition) throw new AssertionError("Sort planning check failed");
    }
    public static void main(String[] args) {
        check(SortPlanner.bestSpecificity(List.of("*","minecraft:coal"),"minecraft:coal",Set.of())==3);
        check(SortPlanner.bestSpecificity(List.of("*","#minecraft:logs"),"minecraft:oak_log",Set.of("#minecraft:logs"))==2);
        check(SortPlanner.bestSpecificity(List.of("#minecraft:logs"),"minecraft:coal",Set.of())==0);
        check(SortPlanner.bestSpecificity(List.of("*"),"minecraft:coal",Set.of())==1);
        var candidates=List.of(
            new SortPlanner.Candidate("overflow",1,1,64),
            new SortPlanner.Candidate("tag",2,2,64),
            new SortPlanner.Candidate("exact-far",3,40,64),
            new SortPlanner.Candidate("exact-near",3,3,10),
            new SortPlanner.Candidate("exact-full",3,0,0),
            new SortPlanner.Candidate("rejected",0,0,64));
        var result=SortPlanner.rank(candidates,Set.of());
        check(result.stream().map(SortPlanner.Candidate::name).toList().equals(List.of("exact-near","exact-far","tag","overflow")));
        check(result.get(0).capacity()==10);
        check(SortPlanner.rank(candidates,Set.of("exact-near","exact-far")).get(0).name().equals("tag"));
        check(SortPlanner.rank(candidates,Set.of("exact-near","exact-far","tag","overflow")).isEmpty());
        var tie=List.of(new SortPlanner.Candidate("z",2,1,1),new SortPlanner.Candidate("a",2,1,1));
        check(SortPlanner.rank(tie,Set.of()).get(0).name().equals("a"));
        System.out.println("9 deterministic sorting checks passed.");
    }
}
