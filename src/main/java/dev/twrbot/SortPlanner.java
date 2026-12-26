package dev.twrbot;

import java.util.*;

/** Pure deterministic policy; capacity and access are supplied by the server. */
final class SortPlanner {
    record Candidate(String name, int specificity, double distanceSquared, int capacity) {}
    static int bestSpecificity(List<String> rules,String item,Set<String> matchingTags) {
        int best=0;
        for(String rule:rules) {
            if(rule.equals(item)) best=Math.max(best,3);
            else if(rule.startsWith("#") && matchingTags.contains(rule)) best=Math.max(best,2);
            else if(rule.equals("*")) best=Math.max(best,1);
        }
        return best;
    }
    static List<Candidate> rank(Collection<Candidate> options,Set<String> excluded) {
        return options.stream().filter(c->c.specificity>0 && c.capacity>0 && !excluded.contains(c.name))
            .sorted(Comparator.comparingInt(Candidate::specificity).reversed()
                .thenComparingDouble(Candidate::distanceSquared).thenComparing(Candidate::name))
            .toList();
    }
}
