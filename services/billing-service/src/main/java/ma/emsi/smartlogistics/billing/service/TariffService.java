package ma.emsi.smartlogistics.billing.service;

import ma.emsi.smartlogistics.billing.domain.Tariff;
import ma.emsi.smartlogistics.billing.domain.TariffRepository;
import ma.emsi.smartlogistics.billing.web.BillingDtos.TariffRequest;
import ma.emsi.smartlogistics.starter.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.List;

@Service
@Transactional
public class TariffService {

    private final TariffRepository repository;

    public TariffService(TariffRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Tariff current() {
        return repository.findFirstByActiveTrueOrderByIdDesc()
                .orElseThrow(() -> new IllegalStateException("Aucune grille tarifaire active"));
    }

    @Transactional(readOnly = true)
    public List<Tariff> history() {
        return repository.findAllByOrderByIdDesc();
    }

    /** Publie une nouvelle version de la grille ; l'ancienne reste consultable (devis déjà émis). */
    public Tariff publish(TariffRequest r) {
        repository.findFirstByActiveTrueOrderByIdDesc().ifPresent(Tariff::deactivate);
        String version = "T-%d-%02d".formatted(Year.now().getValue(), repository.count() + 1);
        return repository.save(new Tariff(version, r.baseFee(), r.perKm(), r.perKmLong(), r.perKg(), r.expressSurchargePct(),
                r.tvaRate(), CurrentUser.username()));
    }
}
