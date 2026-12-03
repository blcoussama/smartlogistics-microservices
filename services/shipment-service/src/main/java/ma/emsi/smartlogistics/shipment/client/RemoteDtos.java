package ma.emsi.smartlogistics.shipment.client;

/** Vues des données des autres services, telles que renvoyées par leurs API REST (lecture seule). */
public final class RemoteDtos {

    private RemoteDtos() {
    }

    public record ClientInfo(Long id, String code, String companyName, String email, boolean active, boolean verified) {
        public static ClientInfo unverified(Long id) {
            return new ClientInfo(id, null, "Client n° " + id + " (non vérifié)", null, true, false);
        }
    }

    public record VehicleInfo(Long id, String plateNumber, String type, double capacityKg, String status, Long currentShipmentId) {
    }

    public record DriverInfo(Long id, String fullName, String status, Long currentShipmentId) {
    }
}
