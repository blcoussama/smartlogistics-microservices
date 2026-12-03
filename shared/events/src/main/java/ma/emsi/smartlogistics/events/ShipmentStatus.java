package ma.emsi.smartlogistics.events;

/** Statuts d'une expédition, du dépôt à la livraison. */
public enum ShipmentStatus {
    CREATED, ASSIGNED, PICKED_UP, IN_TRANSIT, DELIVERED, CANCELLED;

    /** Vrai si l'expédition occupe un véhicule et un chauffeur. */
    public boolean isActive() {
        return this == ASSIGNED || this == PICKED_UP || this == IN_TRANSIT;
    }
}
