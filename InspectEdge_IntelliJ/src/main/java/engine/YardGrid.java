package engine;

import model.YardSlot;
import model.YardSlot.StackedContainer;

import java.util.*;

/**
 * YardGrid models the entire container yard as a structured grid.
 *
 * Structure:
 *   Block (A–E) → Bay (1–N) → Row (1–2, one 20ft each or one combined 40ft)
 *
 * Each slot is a vertical stack up to maxTier containers tall.
 */
public class YardGrid {

    public static final double BAY_CAPACITY_THRESHOLD = 0.90; // 90% triggers Spread Command

    private final int numBlocks;
    private final int numBays;
    private final int maxTier;

    // Map: "A-1-1" → YardSlot
    private final Map<String, YardSlot> slots = new LinkedHashMap<>();

    // Block labels
    private static final String[] BLOCK_LABELS = {"A", "B", "C", "D", "E", "F", "G", "H"};

    public YardGrid(int numBlocks, int numBays, int maxTier) {
        this.numBlocks = numBlocks;
        this.numBays = numBays;
        this.maxTier = maxTier;
        initSlots();
    }

    // ── Initialization ────────────────────────────────────────────────────────

    private void initSlots() {
        for (int b = 0; b < numBlocks; b++) {
            String block = BLOCK_LABELS[b];
            for (int bay = 1; bay <= numBays; bay++) {
                // Each bay has 2 rows of 20ft slots
                for (int row = 1; row <= 2; row++) {
                    String key = slotKey(block, bay, row);
                    slots.put(key, new YardSlot(block, bay, row, maxTier, 20));
                }
            }
        }
    }

    // ── Key helpers ───────────────────────────────────────────────────────────

    public static String slotKey(String block, int bay, int row) {
        return block + "-" + bay + "-" + row;
    }

    // ── Queries ──────────────────────────────────────────────────────────────

    public YardSlot getSlot(String block, int bay, int row) {
        return slots.get(slotKey(block, bay, row));
    }

    /**
     * Compute bay occupancy ratio (occupied tiers / total tiers across all rows in a bay).
     */
    public double getBayOccupancy(String block, int bay) {
        int totalCapacity = 2 * maxTier; // 2 rows × maxTier
        int used = 0;
        for (int row = 1; row <= 2; row++) {
            YardSlot slot = getSlot(block, bay, row);
            if (slot != null) used += slot.currentHeight();
        }
        return (double) used / totalCapacity;
    }

    /**
     * Find adjacent bay that is below capacity threshold (Spread Command).
     * Returns -1 if no adjacent bay is available.
     */
    public int findAdjacentBayBelowThreshold(String block, int bay) {
        int[] candidates = {bay - 1, bay + 1};
        for (int candidate : candidates) {
            if (candidate >= 1 && candidate <= numBays) {
                if (getBayOccupancy(block, candidate) < BAY_CAPACITY_THRESHOLD) {
                    return candidate;
                }
            }
        }
        return -1;
    }

    /**
     * Find the best block for a given vessel ID.
     * Prefers blocks where the vessel's containers already exist.
     */
    public String findBlockForVessel(String vesselId) {
        for (int b = 0; b < numBlocks; b++) {
            String block = BLOCK_LABELS[b];
            for (int bay = 1; bay <= numBays; bay++) {
                for (int row = 1; row <= 2; row++) {
                    YardSlot slot = getSlot(block, bay, row);
                    if (slot != null && vesselId.equals(slot.getReservedVesselId())) {
                        return block;
                    }
                }
            }
        }
        // Default: use first block with available capacity
        for (int b = 0; b < numBlocks; b++) {
            String block = BLOCK_LABELS[b];
            for (int bay = 1; bay <= numBays; bay++) {
                for (int row = 1; row <= 2; row++) {
                    YardSlot slot = getSlot(block, bay, row);
                    if (slot != null && !slot.isFull()) {
                        return block;
                    }
                }
            }
        }
        return BLOCK_LABELS[0]; // fallback
    }

    public Collection<YardSlot> getAllSlots() {
        return slots.values();
    }

    public int getNumBays()    { return numBays; }
    public int getMaxTier()    { return maxTier; }
    public int getNumBlocks()  { return numBlocks; }

    // ── Mutations ─────────────────────────────────────────────────────────────

    /**
     * Directly place a container during yard seeding (bypasses engine constraints).
     */
    public boolean placeContainer(String isoCode, String block, int bay, int tier,
                                  double weightTons, int sizeFt, int etdHours, String vesselId) {
        // Tier here is used sequentially, so we push to the row that matches
        int row = (tier <= maxTier) ? 1 : 2; // Simple mapping for seeding
        YardSlot slot = getSlot(block, bay, row);
        if (slot == null || slot.isFull()) {
            // Try other row
            row = (row == 1) ? 2 : 1;
            slot = getSlot(block, bay, row);
        }
        if (slot == null || slot.isFull()) return false;
        return slot.push(new StackedContainer(isoCode, weightTons, etdHours, vesselId, sizeFt));
    }

    // ── Display ───────────────────────────────────────────────────────────────

    /**
     * Print a color-coded ASCII yard map to the console.
     */
    public void printYardMap() {
        System.out.println();
        for (int b = 0; b < numBlocks; b++) {
            String block = BLOCK_LABELS[b];
            System.out.printf("  Block %s%n", block);
            System.out.print("  Bay:   ");
            for (int bay = 1; bay <= numBays; bay++) {
                System.out.printf(" [%2d]", bay);
            }
            System.out.println();

            for (int row = 1; row <= 2; row++) {
                System.out.printf("  Row %d: ", row);
                for (int bay = 1; bay <= numBays; bay++) {
                    YardSlot slot = getSlot(block, bay, row);
                    if (slot == null) {
                        System.out.print("  --- ");
                    } else {
                        int h = slot.currentHeight();
                        double occ = (double) h / maxTier;
                        String symbol;
                        if (h == 0)        symbol = " ░░░ ";
                        else if (occ < 0.5) symbol = " ▒▒▒ ";
                        else if (occ < 0.9) symbol = " ▓▓▓ ";
                        else                symbol = " ███ ";
                        System.out.printf("%s", symbol);
                    }
                }
                System.out.println();
            }
            System.out.println();
        }
        System.out.println("  Legend: ░ Empty  ▒ <50%  ▓ <90%  █ ≥90%");
    }
}
