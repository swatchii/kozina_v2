package ma.kouzina.api.plan.dto;

public record DiningOutRequest(
        String externalId,
        String source,
        String name,
        String cuisine,
        String address,
        Double lat,
        Double lon,
        String url,
        Long estimatedCostCentimes
) {}
