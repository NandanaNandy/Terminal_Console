package model;

/**
 * Represents a shipping container arriving at the terminal gate.
 *
 * Fields are derived from ISO 6346 specifications and the operational
 * constraints defined in the InspectEdge research paper.
 */
public class Container {

    private final String isoCode;       // ISO 6346 identification code (from OCR)
    private final int size;             // 20 or 40 feet
    private final double weightTons;    // Declared gross weight in metric tons
    private final String vesselId;      // Associated vessel identifier
    private final int etdHours;         // Estimated Time of Departure (hours from now)
    private final boolean damaged;      // Vision module damage detection flag
    private long gateInTimestamp;       // Simulation timestamp (ms)

    public Container(String isoCode, int size, double weightTons,
                     String vesselId, int etdHours, boolean damaged) {
        if (size != 20 && size != 40) {
            throw new IllegalArgumentException("Container size must be 20 or 40 feet. Got: " + size);
        }
        if (weightTons <= 0) {
            throw new IllegalArgumentException("Weight must be positive. Got: " + weightTons);
        }
        this.isoCode = isoCode;
        this.size = size;
        this.weightTons = weightTons;
        this.vesselId = vesselId;
        this.etdHours = etdHours;
        this.damaged = damaged;
        this.gateInTimestamp = System.currentTimeMillis();
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public String getIsoCode()      { return isoCode; }
    public int getSize()            { return size; }
    public double getWeightTons()   { return weightTons; }
    public String getVesselId()     { return vesselId; }
    public int getEtdHours()        { return etdHours; }
    public boolean isDamaged()      { return damaged; }
    public long getGateInTimestamp(){ return gateInTimestamp; }

    @Override
    public String toString() {
        return String.format("Container[%s | %dft | %.1ft | Vessel:%s | ETD:%dh | Damaged:%b]",
                isoCode, size, weightTons, vesselId, etdHours, damaged);
    }
}
