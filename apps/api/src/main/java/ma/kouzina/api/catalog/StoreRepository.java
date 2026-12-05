package ma.kouzina.api.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreRepository extends JpaRepository<Store, Long> {

    List<Store> findByCountryCodeAndCityIgnoreCase(String countryCode, String city);

    List<Store> findByCountryCode(String countryCode);
}
