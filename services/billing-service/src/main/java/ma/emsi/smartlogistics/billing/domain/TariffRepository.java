package ma.emsi.smartlogistics.billing.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TariffRepository extends JpaRepository<Tariff, Long> {

    Optional<Tariff> findFirstByActiveTrueOrderByIdDesc();

    List<Tariff> findAllByOrderByIdDesc();

    long count();
}
