package com.scenevibe.tvcompanionpoc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongConsumer;

/** Serializes discovery across receivers, with one task on the service Looper. */
final class TvCloudPollScheduler implements AutoCloseable {
    /** Monotonic clock and delayed execution, with an injectable qualification loop. */
    interface Loop {
        /** Reads the monotonic timestamp. */
        long now();
        /** Posts work after a delay. */
        void post(Runnable task, long delay);
        /** Removes a previously posted task. */
        void remove(Runnable task);
    }

    /** Starts one poll and completes on the owning Looper with its next delay. */
    interface Poll {
        /** Returns control immediately when actual work runs on a worker. */
        void run(LongConsumer complete);
    }

    private final Loop loop;
    private final TvCloudGate gate = new TvCloudGate();
    private final List<Slot> slots = new ArrayList<>();
    private final Runnable task = this::runNext;
    private Slot flight;
    private long sequence;
    private boolean closed;

    /** Binds a scheduler to one owning loop. */
    TvCloudPollScheduler(Loop loop) { this.loop = loop; }

    /** Registers a service receiver once per service instance. */
    Slot register(Poll poll) {
        if (closed) throw new IllegalStateException("TV_CLOUD_SCHEDULER_CLOSED");
        Slot slot = new Slot(poll);
        slots.add(slot);
        arm();
        return slot;
    }

    /** Exposes the shared admission check to the network boundaries. */
    TvCloudGate gate() { return gate; }

    /** Cancels future polls on standby or makes all receivers eligible on wake. */
    void setStandby(boolean standby) {
        if (closed || standby == !gate.permitsNetwork()) return;
        gate.setSuspended(standby);
        if (!standby) {
            long now = loop.now();
            for (Slot slot : slots) slot.due = now;
            if (flight != null) flight.expedited = true;
        }
        arm();
    }

    /** Retains no more than one future task. */
    private void arm() {
        loop.remove(task);
        if (closed || !gate.permitsNetwork() || flight != null) return;
        Slot earliest = earliest();
        if (earliest != null) loop.post(task, Math.max(0L, earliest.due - loop.now()));
    }

    /** Finds the next eligible receiver in stable registration order. */
    private Slot earliest() {
        Slot next = null;
        for (Slot slot : slots) if (next == null || slot.due < next.due) next = slot;
        return next;
    }

    /** Reserves one discovery cycle until its worker reports completion. */
    private void runNext() {
        if (closed || !gate.permitsNetwork() || flight != null) return;
        Slot next = earliest();
        if (next == null || next.due > loop.now()) { arm(); return; }
        flight = next;
        long ticket = ++sequence;
        next.poll.run(delay -> complete(next, ticket, delay));
    }

    /** Rejects stale or duplicate callback delivery. */
    private void complete(Slot slot, long ticket, long delay) {
        if (closed || slot != flight || ticket != sequence) return;
        flight = null;
        slot.due = loop.now() + (slot.expedited ? 0L : Math.max(1L, delay));
        slot.expedited = false;
        arm();
    }

    /** Closes admission and cancels future work before receivers are released. */
    @Override public void close() {
        closed = true;
        gate.setSuspended(true);
        loop.remove(task);
        slots.clear();
        flight = null;
    }

    /** Represents a receiver's next eligible cycle. */
    final class Slot {
        private final Poll poll;
        private long due;
        private boolean expedited;
        /** Initializes new receivers as eligible. */
        private Slot(Poll poll) { this.poll = poll; due = loop.now(); }
        /** Expedites an active pairing without opening network admission in standby. */
        void requestNow() {
            if (closed) return;
            if (flight == this) expedited = true;
            due = loop.now();
            arm();
        }
    }
}
