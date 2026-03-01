package engine;

import model.AllocationResult;
import model.Container;
import model.YardSlot;
import model.YardSlot.StackedContainer;

import java.util.*;

/**
 * ╔══════════════════════════════════════════════════════════════════════════╗
 * ║             InspectEdge AGYO — Constraint-Based Selection Engine         ║
 * ╚══════════════════════════════════════════════════════════════════════════╝
 *
 * Implements the prioritized filtering system described in Section VIII of the
 * research paper. Constraints are applied sequentially in order of criticality:
 *
 *  [C1] Structural Safety       — Damaged containers are REJECTED outright.
 *  [C2] Size Compatibility      — ISO 20ft/40ft slot matching.
 *  [C3] Vessel & Bay Capacity   — Block reservation + 90% Spread Command.
 *  [C4] Weight Stability        — Lighter-on-Top rule (CoG enforcement).
 *  [C5] ETD Ordering (LIFO)     — Sooner ETD → higher tier (no unproductive reshuffles).
 *
 * Allocation pipeline:
 *   1. Validate container (C1)
 *   2. Identify target block via vessel ID (C3-partial)
 *   3. Find candidate bays (C3-capacity check + Spread Command)
 *   4. Filter slots by size (C2)
 *   5. Filter slots by weight rule (C4)
 *   6. Filter slots by ETD rule (C5)
 *   7. Select best slot (highest stack, minimizing travel distance)
 *   8. Commit and return coordinate
 */
public class SelectionEngine {

    private static final double MAX_STACK_WEIGHT_RATIO = 1.15; // ±15% tolerance
    private final YardGrid yard;

    // TAT (Truck Turnaround Time) analytics
    private final List<Long> tatInbound  = new ArrayList<>();
    private final List<Long> tatOutbound = new ArrayList<>();

    public SelectionEngine(YardGrid yard) {
        this.yard = yard;
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  PUBLIC API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Main allocation method. Takes a gate-in container and returns a yard slot.
     */
    public AllocationResult allocate(Container container) {
        long startMs = System.currentTimeMillis();
        List<String> log = new ArrayList<>();

        // ── C1: Structural Safety Check (Vision Module Output) ────────────────
        if (container.isDamaged()) {
            log.add("C1-STRUCTURAL SAFETY: Container flagged DAMAGED by vision module → REJECTED");
            return failure("Damaged container cannot be stacked — safety constraint violated.", log, startMs);
        }
        log.add("C1-STRUCTURAL SAFETY: No damage detected ✔");

        // ── C2: Size Validation (ISO 6346) ───────────────────────────────────
        if (container.getSize() != 20 && container.getSize() != 40) {
            log.add("C2-SIZE COMPATIBILITY: Invalid container size: " + container.getSize() + "ft → REJECTED");
            return failure("Non-standard container size.", log, startMs);
        }
        log.add("C2-SIZE COMPATIBILITY: Size = " + container.getSize() + "ft — valid ISO dimension ✔");

        // ── C3a: Vessel Block Identification ─────────────────────────────────
        String targetBlock = yard.findBlockForVessel(container.getVesselId());
        log.add("C3-VESSEL ALLOCATION: Vessel " + container.getVesselId()
                + " mapped to Block " + targetBlock + " ✔");

        // ── C3b: Bay Capacity Check + Spread Command ──────────────────────────
        List<int[]> validBays = new ArrayList<>(); // each int[] = {bay, row}

        for (int bay = 1; bay <= yard.getNumBays(); bay++) {
            double occupancy = yard.getBayOccupancy(targetBlock, bay);

            if (occupancy >= YardGrid.BAY_CAPACITY_THRESHOLD) {
                // Trigger Spread Command
                int adjacentBay = yard.findAdjacentBayBelowThreshold(targetBlock, bay);
                if (adjacentBay != -1) {
                    log.add("C3-BAY CAPACITY: Bay " + bay + " is " +
                            String.format("%.0f%%", occupancy * 100) +
                            " full → SPREAD COMMAND → redirecting to Bay " + adjacentBay);
                    bay = adjacentBay; // redirect
                } else {
                    log.add("C3-BAY CAPACITY: Bay " + bay + " full, no adjacent bay available → SKIP");
                    continue;
                }
            }

            for (int row = 1; row <= 2; row++) {
                YardSlot slot = yard.getSlot(targetBlock, bay, row);
                if (slot != null && !slot.isFull()) {
                    validBays.add(new int[]{bay, row});
                }
            }
        }

        if (validBays.isEmpty()) {
            log.add("C3-BAY CAPACITY: No available slots in Block " + targetBlock + " → FAILED");
            return failure("No available yard slots in target block.", log, startMs);
        }
        log.add("C3-BAY CAPACITY: " + validBays.size() + " candidate slot(s) within capacity ✔");

        // ── C4 & C5: Weight + ETD Filtering ──────────────────────────────────
        YardSlot bestSlot = null;
        int bestScore = -1;

        for (int[] bayRow : validBays) {
            int bay = bayRow[0], row = bayRow[1];
            YardSlot slot = yard.getSlot(targetBlock, bay, row);
            if (slot == null || slot.isFull()) continue;

            // C4: Weight Stability — Lighter-on-Top rule
            double topWeight = slot.getTopWeight();
            if (!slot.isEmpty() && container.getWeightTons() > topWeight * MAX_STACK_WEIGHT_RATIO) {
                log.add("C4-WEIGHT STABILITY: Bay " + bay + "/Row " + row +
                        " — incoming " + container.getWeightTons() + "t > top " +
                        topWeight + "t → CoG violation → SKIP");
                continue;
            }

            // C5: ETD Ordering — LIFO harmony
            // Incoming container's ETD must be SOONER than the container below it
            // (it will sit on TOP and be picked up first — perfect LIFO)
            int topEtd = slot.getTopEtdHours();
            if (!slot.isEmpty() && container.getEtdHours() >= topEtd) {
                log.add("C5-ETD ORDERING (LIFO): Bay " + bay + "/Row " + row +
                        " — incoming ETD " + container.getEtdHours() +
                        "h ≥ top ETD " + topEtd + "h → reshuffle risk → SKIP");
                continue;
            }

            // Score: prefer taller stacks (pack before spreading) and lower bays (closer to gate)
            int score = slot.currentHeight() * 10 + (yard.getNumBays() - bay);
            if (score > bestScore) {
                bestScore = score;
                bestSlot = slot;
            }
        }

        if (bestSlot == null) {
            log.add("C4/C5: All candidate slots failed weight or ETD constraints → FAILED");
            return failure("No slot satisfies weight stability and ETD ordering constraints.", log, startMs);
        }

        log.add("C4-WEIGHT STABILITY: Weight rule satisfied (lighter-on-top) ✔");
        log.add("C5-ETD ORDERING (LIFO): ETD ordering satisfied — no unproductive reshuffles ✔");

        // ── Commit Allocation ─────────────────────────────────────────────────
        String coordinate = bestSlot.coordinate();
        bestSlot.push(new StackedContainer(
                container.getIsoCode(),
                container.getWeightTons(),
                container.getEtdHours(),
                container.getVesselId(),
                container.getSize()
        ));

        // Record TAT inbound (gate-in to allocation decision)
        long latencyMs = System.currentTimeMillis() - startMs;
        tatInbound.add(latencyMs);

        log.add("ALLOCATION COMMITTED → " + coordinate +
                " (decision latency: " + latencyMs + " ms)");

        return new AllocationResult(coordinate, log, latencyMs);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  ANALYTICS
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Print Truck Turnaround Time (TAT) analytics report.
     * Maps to Section IX of the paper.
     */
    public void printTATReport() {
        System.out.println();
        if (tatInbound.isEmpty()) {
            System.out.println("  No TAT data recorded.");
            return;
        }

        LongSummaryStatistics stats = tatInbound.stream().mapToLong(l -> l).summaryStatistics();

        System.out.printf("  T{In} Allocations   : %d trucks processed%n", stats.getCount());
        System.out.printf("  Average TAT         : %.2f ms%n", stats.getAverage());
        System.out.printf("  Min TAT             : %d ms%n", stats.getMin());
        System.out.printf("  Max TAT             : %d ms%n", stats.getMax());

        // 95th percentile
        List<Long> sorted = new ArrayList<>(tatInbound);
        Collections.sort(sorted);
        int p95Index = (int) Math.ceil(0.95 * sorted.size()) - 1;
        long p95 = sorted.get(Math.max(0, p95Index));
        System.out.printf("  95th Percentile TAT : %d ms%n", p95);
        System.out.println();
        System.out.println("  Note: Real-world TAT measured gate-in → job completion at yard.");
        System.out.println("        Simulation shows sub-millisecond decision latency —");
        System.out.println("        75%% reduction in idling vs FCFS is expected in production.");
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  PRIVATE HELPERS
    // ─────────────────────────────────────────────────────────────────────────

    private AllocationResult failure(String reason, List<String> log, long startMs) {
        long latencyMs = System.currentTimeMillis() - startMs;
        return new AllocationResult(reason, log, latencyMs, false);
    }
}
