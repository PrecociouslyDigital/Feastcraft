package feastcraft.worldgenprofile;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAccumulator;
import java.util.concurrent.atomic.LongAdder;

/** Times nested pieces of worldgen on whichever thread runs them, grouped by the region being generated. */
public final class Timings {
    public enum Kind {
        STAGE, BIOMES, NOISE, STRUCTURE_START, STRUCTURE_PLACE, FEATURE, CARVER, HEIGHT_LOOKUP
    }

    /** Compares the subject by identity, because hashing a feature walks its whole config. */
    record Work(Kind kind, Object subject) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Work work && work.kind == kind && work.subject == subject;
        }

        @Override
        public int hashCode() {
            return 31 * kind.hashCode() + System.identityHashCode(subject);
        }
    }

    /** {@code parent} is null for outermost work. */
    record Key(String region, Work work, Work parent) {
    }

    static final class Stat {
        final LongAdder calls = new LongAdder();
        /** Calls that produced something, such as a valid structure start or a changed block. */
        final LongAdder successes = new LongAdder();
        final LongAdder totalNanos = new LongAdder();
        final LongAdder selfNanos = new LongAdder();
        final LongAccumulator maxNanos = new LongAccumulator(Math::max, 0);
    }

    private static final class Frame {
        final Work work;
        final long start = System.nanoTime();
        long childNanos;

        Frame(Work work) {
            this.work = work;
        }
    }

    static final Map<Key, Stat> STATS = new ConcurrentHashMap<>();
    private static final ThreadLocal<Deque<Frame>> FRAMES = ThreadLocal.withInitial(ArrayDeque::new);
    static volatile String region = "startup";

    private Timings() {
    }

    /** Starts timing on this thread. Every call needs a matching {@link #exit}. */
    public static void enter(Kind kind, Object subject) {
        FRAMES.get().push(new Frame(new Work(kind, subject)));
    }

    /** Stops the innermost timing on this thread. */
    public static void exit(boolean success) {
        Deque<Frame> frames = FRAMES.get();
        Frame frame = frames.pop();
        Frame parent = frames.peek();
        long nanos = System.nanoTime() - frame.start;
        if (parent != null) {
            parent.childNanos += nanos;
        }
        Stat stat = STATS.computeIfAbsent(
                new Key(region, frame.work, parent == null ? null : parent.work), key -> new Stat());
        stat.calls.increment();
        if (success) {
            stat.successes.increment();
        }
        stat.totalNanos.add(nanos);
        stat.selfNanos.add(nanos - frame.childNanos);
        stat.maxNanos.accumulate(nanos);
    }
}
