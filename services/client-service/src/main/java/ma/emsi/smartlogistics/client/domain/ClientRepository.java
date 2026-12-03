package ma.emsi.smartlogistics.client.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClientRepository extends JpaRepository<Client, Long> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    long countByActiveTrue();

    @Query("""
            select c from Client c
            where lower(c.companyName) like lower(concat('%', :q, '%'))
               or lower(c.contactName) like lower(concat('%', :q, '%'))
               or lower(c.city) like lower(concat('%', :q, '%'))
               or lower(c.code) like lower(concat('%', :q, '%'))
            """)
    Page<Client> search(@Param("q") String q, Pageable pageable);

    @Query("select max(c.id) from Client c")
    Long maxId();
}
