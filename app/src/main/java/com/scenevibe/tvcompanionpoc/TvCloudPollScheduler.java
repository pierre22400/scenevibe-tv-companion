package com.scenevibe.tvcompanionpoc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongConsumer;

/** Serializes discovery across receivers, with one task on the service Looper. */
final class TvCloudPollScheduler implements AutoCloseable {
    static final long WAIT_FOR_EVENT = Long.MAX_VALUE;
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

    /** Indique si le cycle résulte d'un réveil, d'un signal ou d'une action locale. */
    interface RequestedPoll {
        /** Distinguishes demand from a timer reserved for ongoing security or delivery. */
        void run(boolean requested, LongConsumer complete);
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
        return registerRequested((requested, complete) -> poll.run(complete));
    }

    /** Inscrit un récepteur qui distingue rattrapage et contrôles de droit. */
    Slot registerRequested(RequestedPoll poll) { return registerRequested(poll,true); }

    /** Un démarrage demandé uniquement pour une copie locale ne crée pas de lecture Cloud. */
    Slot registerRequested(RequestedPoll poll, boolean initiallyDue) {
        if (closed) throw new IllegalStateException("TV_CLOUD_SCHEDULER_CLOSED");
        Slot slot = new Slot(poll,initiallyDue);
        slots.add(slot);
        arm();
        return slot;
    }

    /** Exposes the shared admission check to the network boundaries. */
    TvCloudGate gate() { return gate; }

    /** Cancels future polls on standby or makes all receivers eligible on wake. */
    void setStandby(boolean standby) {
        setStandby(standby, true);
    }

    /** Le mode groupé peut réouvrir l'admission sans déclencher les trois lectures historiques. */
    void setStandby(boolean standby, boolean discoverOnWake) {
        if (closed || standby == !gate.permitsNetwork()) return;
        gate.setSuspended(standby);
        if (!standby && discoverOnWake) {
            long now = loop.now();
            for (Slot slot : slots) {
                slot.due = now;
                slot.requested = true;
            }
            if (flight != null) flight.expedited = true;
        }
        arm();
    }

    /** Retains no more than one future task. */
    private void arm() {
        loop.remove(task);
        if (closed || !gate.permitsNetwork() || flight != null) return;
        Slot earliest = earliest();
        if (earliest != null && earliest.due != WAIT_FOR_EVENT) loop.post(task, Math.max(0L, earliest.due - loop.now()));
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
        boolean requested = next.requested;
        next.requested = false;
        next.poll.run(requested, delay -> complete(next, ticket, delay));
    }

    /** Rejects stale or duplicate callback delivery. */
    private void complete(Slot slot, long ticket, long delay) {
        if (closed || slot != flight || ticket != sequence) return;
        flight = null;
        slot.due = slot.expedited ? loop.now() : delay == WAIT_FOR_EVENT ? WAIT_FOR_EVENT : loop.now() + Math.max(1L, delay);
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
        private final RequestedPoll poll;
        private long due;
        private boolean expedited;
        private boolean requested = true;
        /** Initializes new receivers as eligible. */
        private Slot(RequestedPoll poll, boolean initiallyDue) {
            this.poll=poll;
            due=initiallyDue?loop.now():WAIT_FOR_EVENT;
            requested=initiallyDue;
        }
        /** Expedites an active pairing without opening network admission in standby. */
        void requestNow() {
            if (closed) return;
            if (flight == this) expedited = true;
            requested = true;
            due = loop.now();
            arm();
        }
    }
}
