package ma.kouzina.api.catalog.dto;

public record StoreResponse(
        Long id,
        String name,
        String chainCode,
        String city,
        String countryCode,
        String type) {
}
