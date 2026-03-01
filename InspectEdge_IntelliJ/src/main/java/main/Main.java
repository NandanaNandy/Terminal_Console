package main;

import engine.*;
import model.*;
import java.util.*;

/**
 * InspectEdge: Autonomous Gate & Yard Orchestrator (AGYO)
 * Java Console Application - Selection Engine Simulation
 *
 * Based on the research paper: "InspectEdge: An Autonomous Gate & Yard Orchestrator"
 * Implements the Constraint-Based Selection Engine with all operational constraints.
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║       InspectEdge: Autonomous Gate & Yard Orchestrator       ║");
        System.out.println("║                  AGYO - Selection Engine v1.0                ║");
        System.out.println("╚══════════════════════════════════════════════════════════════╝");
        System.out.println();

        // Initialize the Yard and Selection Engine
        YardGrid yard = new YardGrid(5, 10, 4); // 5 blocks, 10 bays, 4 tiers
        SelectionEngine engine = new SelectionEngine(yard);

        // Seed the yard with some pre-existing containers (simulates existing TOS state)
        seedYard(yard);

        // Simulate incoming gate containers
        List<Container> incomingContainers = generateIncomingContainers();

        System.out.println("▶  GATE-IN PROCESSING STARTED");
        System.out.println("═══════════════════════════════════════════════════════════════");

        for (Container container : incomingContainers) {
            System.out.println();
            System.out.println("┌─ GATE-IN: Container " + container.getIsoCode() + " ─────────────────────────────");
            System.out.println("│  Size        : " + container.getSize() + " ft");
            System.out.println("│  Weight      : " + container.getWeightTons() + " tons");
            System.out.println("│  Vessel ID   : " + container.getVesselId());
            System.out.println("│  ETD (hrs)   : " + container.getEtdHours() + " hours from now");
            System.out.println("│  Damage Flag : " + (container.isDamaged() ? "⚠ DAMAGED - EXCLUDED" : "✔ OK"));

            AllocationResult result = engine.allocate(container);

            if (result.isSuccess()) {
                System.out.println("│");
                System.out.println("│  ✔ ALLOCATED → " + result.getCoordinate());
                System.out.println("│  Constraint checks passed:");
                for (String check : result.getConstraintLog()) {
                    System.out.println("│    [✔] " + check);
                }
            } else {
                System.out.println("│");
                System.out.println("│  ✘ ALLOCATION FAILED");
                System.out.println("│  Reason: " + result.getFailureReason());
                System.out.println("│  Constraint violations:");
                for (String check : result.getConstraintLog()) {
                    System.out.println("│    [✘] " + check);
                }
            }
            System.out.println("└───────────────────────────────────────────────────────────");
        }

        System.out.println();
        System.out.println("═══════════════════════════════════════════════════════════════");
        System.out.println("▶  YARD STATE SUMMARY");
        System.out.println("═══════════════════════════════════════════════════════════════");
        yard.printYardMap();

        System.out.println();
        System.out.println("▶  TRUCK TURNAROUND ANALYTICS");
        System.out.println("═══════════════════════════════════════════════════════════════");
        engine.printTATReport();
    }

    /**
     * Seed the yard with existing containers to simulate a real-world state.
     */
    private static void seedYard(YardGrid yard) {
        // Block A, Bay 1 - stack of 2 containers (lighter on top)
        yard.placeContainer("MSCU1234567", "A", 1, 1, 25.0, 40, 10, "V001");
        yard.placeContainer("CMAU7654321", "A", 1, 2, 18.0, 20, 8, "V001");

        // Block A, Bay 2
        yard.placeContainer("TCKU9876543", "A", 2, 1, 30.0, 20, 6, "V002");
        yard.placeContainer("GESU1122334", "A", 2, 2, 22.0, 20, 4, "V002");
        yard.placeContainer("HLCU5544332", "A", 2, 3, 15.0, 20, 2, "V002");

        // Block B, Bay 1
        yard.placeContainer("COSCO112233", "B", 1, 1, 28.0, 40, 12, "V003");
    }

    /**
     * Generate a list of containers arriving at the gate for processing.
     */
    private static List<Container> generateIncomingContainers() {
        List<Container> list = new ArrayList<>();

        // 1. Normal 20ft container - should succeed
        list.add(new Container("APMU2233445", 20, 12.0, "V001", 5, false));

        // 2. Damaged container - must be excluded
        list.add(new Container("OOLU9988776", 20, 18.0, "V002", 3, true));

        // 3. 40ft container
        list.add(new Container("MAEU4455667", 40, 24.0, "V003", 14, false));

        // 4. Very heavy - will fail lighter-on-top rule if placed on existing light container
        list.add(new Container("YMLU3344556", 20, 28.0, "V001", 7, false));

        // 5. Light container with far ETD - ETD ordering constraint test
        list.add(new Container("COSU1122998", 20, 8.0, "V002", 20, false));

        // 6. Normal container
        list.add(new Container("HLCU7766554", 20, 16.0, "V001", 4, false));

        return list;
    }
}
