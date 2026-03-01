# InspectEdge AGYO — Java Console Application
## Selection Engine · Constraint-Based Yard Allocator

Based on the research paper:
**"InspectEdge: An Autonomous Gate & Yard Orchestrator"**

---

## Project Structure

```
InspectEdge/
└── src/main/java/
    ├── main/
    │   └── Main.java              ← Entry point (run this)
    ├── model/
    │   ├── Container.java         ← Gate-in container (ISO 6346)
    │   ├── YardSlot.java          ← Vertical stack slot model
    │   └── AllocationResult.java  ← Constraint audit result
    └── engine/
        ├── YardGrid.java          ← Full yard grid (blocks/bays/rows/tiers)
        └── SelectionEngine.java   ← Core constraint engine
```

---

## Constraints Implemented (Section VIII of Paper)

| # | Constraint | Rule |
|---|------------|------|
| C1 | Structural Safety | Damaged containers → REJECTED outright |
| C2 | Size Compatibility | 20ft / 40ft ISO slot matching enforced |
| C3 | Vessel & Bay Capacity | Block reservation + 90% → Spread Command |
| C4 | Weight Stability | Lighter-on-Top (Centre of Gravity) rule |
| C5 | ETD Ordering (LIFO) | Sooner ETD must sit above later ETD — no reshuffles |

---

## How to Run in IntelliJ IDEA

1. Open IntelliJ IDEA → **File → Open** → select the `InspectEdge` folder
2. IntelliJ will detect the `.iml` file automatically
3. If prompted, set SDK to **Java 11+** (tested on Java 21)
4. Right-click `Main.java` → **Run 'Main.main()'**

No external dependencies. Pure Java standard library only.

---

## Sample Output

```
╔══════════════════════════════════════════════════════════════╗
║       InspectEdge: Autonomous Gate & Yard Orchestrator       ║
║                  AGYO - Selection Engine v1.0                ║
╚══════════════════════════════════════════════════════════════╝

▶  GATE-IN PROCESSING STARTED
═══════════════════════════════════════════════════════════════

┌─ GATE-IN: Container APMU2233445 ─────────────────────────────
│  Size        : 20 ft
│  Weight      : 12.0 tons
│  Vessel ID   : V001
│  ETD (hrs)   : 5 hours from now
│  Damage Flag : ✔ OK
│
│  ✔ ALLOCATED → A01-R01-T3
│  Constraint checks passed:
│    [✔] C1-STRUCTURAL SAFETY: No damage detected ✔
│    [✔] C2-SIZE COMPATIBILITY: Size = 20ft — valid ISO dimension ✔
│    [✔] C3-VESSEL ALLOCATION: Vessel V001 mapped to Block A ✔
│    [✔] C4-WEIGHT STABILITY: Weight rule satisfied (lighter-on-top) ✔
│    [✔] C5-ETD ORDERING (LIFO): ETD ordering satisfied ✔
└───────────────────────────────────────────────────────────

┌─ GATE-IN: Container OOLU9988776 ─────────────────────────────
│  Damage Flag : ⚠ DAMAGED - EXCLUDED
│
│  ✘ ALLOCATION FAILED
│  Reason: Damaged container cannot be stacked — safety constraint violated.
└───────────────────────────────────────────────────────────
```

---

## Extending the System

To add new containers: edit `generateIncomingContainers()` in `Main.java`
To change yard size: adjust `new YardGrid(blocks, bays, tiers)` in `Main.java`
To add new constraints: extend `SelectionEngine.allocate()` with additional checks
