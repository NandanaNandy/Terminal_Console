package model;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Represents a single column/slot in the yard (a block-bay-row).
 * Containers are stacked vertically up to maxTier.
 *
 * Maintains a stack where Tier 1 = bottom, Tier N = top.
 */
public class YardSlot {

    private final String block;
    private final int bay;
    private final int row;
    private final int maxTier;
    private final int slotSizeFt;   // 20 or 40 ft slot

    // Stack: bottom element = first inserted (Tier 1), top = last inserted
    private final Deque<StackedContainer> stack = new ArrayDeque<>();

    public YardSlot(String block, int bay, int row, int maxTier, int slotSizeFt) {
        this.block = block;
        this.bay = bay;
        this.row = row;
        this.maxTier = maxTier;
        this.slotSizeFt = slotSizeFt;
    }

    // ── Queries ──────────────────────────────────────────────────────────────

    public boolean isEmpty()         { return stack.isEmpty(); }
    public int currentHeight()       { return stack.size(); }
    public boolean isFull()          { return stack.size() >= maxTier; }
    public int getSlotSizeFt()       { return slotSizeFt; }
    public String getBlock()         { return block; }
    public int getBay()              { return bay; }

    /** Returns weight of the topmost container, or 0 if empty. */
    public double getTopWeight() {
        return stack.isEmpty() ? 0.0 : stack.peek().getWeightTons();
    }

    /** Returns ETD of the topmost container, or Integer.MAX_VALUE if empty. */
    public int getTopEtdHours() {
        return stack.isEmpty() ? Integer.MAX_VALUE : stack.peek().getEtdHours();
    }

    /** Returns the vessel ID reserved for this slot, or null if empty. */
    public String getReservedVesselId() {
        return stack.isEmpty() ? null : stack.peekLast().getVesselId(); // bottom container
    }

    /** Coordinate string e.g. B12-R05-T2 */
    public String coordinate() {
        return String.format("%s%02d-R%02d-T%d", block, bay, row, stack.size() + 1);
    }

    // ── Mutations ─────────────────────────────────────────────────────────────

    /**
     * Place a container on top of this slot.
     * Caller must have validated all constraints before calling this.
     */
    public boolean push(StackedContainer sc) {
        if (isFull()) return false;
        stack.push(sc);
        return true;
    }

    // ── Helper class ─────────────────────────────────────────────────────────

    public static class StackedContainer {
        private final String isoCode;
        private final double weightTons;
        private final int etdHours;
        private final String vesselId;
        private final int sizeFt;

        public StackedContainer(String isoCode, double weightTons,
                                int etdHours, String vesselId, int sizeFt) {
            this.isoCode = isoCode;
            this.weightTons = weightTons;
            this.etdHours = etdHours;
            this.vesselId = vesselId;
            this.sizeFt = sizeFt;
        }

        public double getWeightTons() { return weightTons; }
        public int getEtdHours()      { return etdHours; }
        public String getVesselId()   { return vesselId; }
        public String getIsoCode()    { return isoCode; }
        public int getSizeFt()        { return sizeFt; }

        @Override
        public String toString() {
            return String.format("[%s | %.1ft | ETD:%dh]", isoCode, weightTons, etdHours);
        }
    }
}
