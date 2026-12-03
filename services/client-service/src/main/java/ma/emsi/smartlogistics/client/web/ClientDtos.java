package ma.emsi.smartlogistics.client.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.emsi.smartlogistics.client.domain.Client;

import java.time.Instant;

/** Objets d'échange de l'API des clients. */
public final class ClientDtos {

    private ClientDtos() {
    }

    public record ClientRequest(
            @NotBlank(message = "La raison sociale est obligatoire") @Size(max = 120) String companyName,
            @NotBlank(message = "Le nom du contact est obligatoire") @Size(max = 100) String contactName,
            @NotBlank @Email(message = "E-mail invalide") @Size(max = 120) String email,
            @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "Téléphone invalide") String phone,
            @Size(max = 200) String address,
            @NotBlank(message = "La ville est obligatoire") @Size(max = 60) String city) {
    }

    public record ClientResponse(Long id, String code, String companyName, String contactName, String email, String phone,
                                 String address, String city, boolean active, Instant createdAt) {
        public static ClientResponse of(Client c) {
            return new ClientResponse(c.getId(), c.getCode(), c.getCompanyName(), c.getContactName(), c.getEmail(), c.getPhone(),
                    c.getAddress(), c.getCity(), c.isActive(), c.getCreatedAt());
        }
    }

    public record ClientStats(long total, long active) {
    }
}
