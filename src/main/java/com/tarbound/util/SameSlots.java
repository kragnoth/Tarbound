package com.tarbound.util;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Tells handlers that show the very same slots from handlers that just hold the same things. The transfer API hands
 * out values, not the stored stack objects, so the only way to know is to take something from one and see whether the
 * other changes, in a transaction that is always rolled back.
 */
public final class SameSlots {
    private SameSlots() {
    }

    /** What a slot shows. */
    private record Shown(int slot, Resource resource, long amount) {
        boolean stillIn(ResourceHandler<?> h) {
            return slot < h.size() && h.getAmountAsLong(slot) == amount && h.getResource(slot).equals(resource);
        }
    }

    private record Content(Resource resource, long amount) {
    }

    private static List<Shown> shown(ResourceHandler<?> h) {
        List<Shown> out = new ArrayList<>();
        for (int i = 0, n = h.size(); i < n; i++) {
            Resource r = h.getResource(i);
            if (!r.isEmpty()) {
                out.add(new Shown(i, r, h.getAmountAsLong(i)));
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static <R extends Resource> void takeOne(ResourceHandler<R> h, Shown s, Transaction tx) {
        h.extract(s.slot(), (R) s.resource(), 1, tx);
    }

    /**
     * Indexes of the handlers whose every filled slot is also shown by handlers earlier in the list. Empty handlers and
     * ones that refuse to give anything up are never reported.
     */
    public static <R extends Resource> Set<Integer> repeats(List<ResourceHandler<R>> handlers) {
        List<List<Shown>> shown = new ArrayList<>(handlers.size());
        Set<Content> seen = new HashSet<>();
        boolean possible = false;
        for (ResourceHandler<R> h : handlers) {
            List<Shown> s = shown(h);
            List<Content> contents = s.stream().map(x -> new Content(x.resource(), x.amount())).toList();
            possible |= !s.isEmpty() && seen.containsAll(contents);
            seen.addAll(contents);
            shown.add(s);
        }
        Set<Integer> repeats = new HashSet<>();
        if (!possible) {
            return repeats; // nothing holds what another holds: no need to touch anything
        }
        try (Transaction tx = Slots.open()) {
            for (int i = 0; i < handlers.size(); i++) {
                ResourceHandler<R> h = handlers.get(i);
                List<Shown> s = shown.get(i);
                if (s.isEmpty()) {
                    continue;
                }
                if (s.stream().noneMatch(x -> x.stillIn(h))) {
                    repeats.add(i); // every slot was already marked through another handler
                    continue;
                }
                for (Shown x : s) {
                    if (x.stillIn(h)) {
                        takeOne(h, x, tx);
                    }
                }
            }
        } // never committed
        return repeats;
    }

    /**
     * Whether two views of one block are the same slots. When neither side lets anything out there's nothing to test
     * with, and matching contents count as the same.
     */
    public static <R extends Resource> boolean same(ResourceHandler<R> a, ResourceHandler<R> b) {
        if (a == b || a.equals(b)) {
            return true;
        }
        List<Shown> sa = shown(a);
        if (a.size() != b.size() || sa.isEmpty() || !sa.equals(shown(b))) {
            return false;
        }
        for (int turn = 0; turn < 2; turn++) {
            ResourceHandler<R> from = turn == 0 ? a : b;
            ResourceHandler<R> other = turn == 0 ? b : a;
            for (Shown x : sa) {
                try (Transaction tx = Slots.open()) {
                    takeOne(from, x, tx);
                    if (!x.stillIn(from)) {
                        return !x.stillIn(other);
                    }
                }
            }
        }
        return true;
    }
}
