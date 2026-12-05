package ma.kouzina.api.pricing;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import ma.kouzina.api.catalog.Product;
import ma.kouzina.api.catalog.ProductRepository;
import ma.kouzina.api.catalog.Store;
import ma.kouzina.api.catalog.StoreRepository;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.error.ErrorCode;
import ma.kouzina.api.common.error.ApiErrorDetail;
import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.pricing.dto.ProductPriceResponse;
import ma.kouzina.api.pricing.dto.SubmitPriceRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PricingService {

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final String SOURCE_COMMUNITY = "COMMUNITY";
    private static final String VERIFICATION_UNVERIFIED = "UNVERIFIED";

    private final ProductPriceRepository prices;
    private final ProductRepository products;
    private final StoreRepository stores;
    private final Clock clock;

    public PricingService(ProductPriceRepository prices,
            ProductRepository products,
            StoreRepository stores,
            Clock clock) {
        this.prices = prices;
        this.products = products;
        this.stores = stores;
        this.clock = clock;
    }

    public ProductPriceResponse submitPrice(Long userId, SubmitPriceRequest request) {
        Product product = products.findById(request.productId())
                .orElseThrow(() -> ApiException.notFound("Produit introuvable."));
        if (!product.isActive()) {
            throw new ApiException(ErrorCode.CONFLICT, HttpStatus.CONFLICT, "Ce produit n'est plus actif.");
        }
        Store store = stores.findById(request.storeId()).orElseThrow(() -> ApiException.notFound("Magasin introuvable."));
        if (product.getStore() != null && !product.getStore().getId().equals(store.getId())) {
            throw new ApiException(ErrorCode.CONFLICT, HttpStatus.CONFLICT,
                    "Le produit appartient a un autre magasin.");
        }
        if (request.priceCentimes() == null || request.priceCentimes() <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST,
                    "Le prix doit etre positif.",
                    List.of(new ApiErrorDetail("priceCentimes", "Doit etre superieur a 0")));
        }
        ProductPrice price = new ProductPrice();
        price.setProduct(product);
        price.setStore(store);
        price.setPriceCentimes(request.priceCentimes());
        price.setCurrency(request.currency() == null ? "MAD" : request.currency());
        price.setObservedOn(request.observedOn() == null ? LocalDate.now(java.time.ZoneOffset.UTC) : request.observedOn());
        price.setSource(SOURCE_COMMUNITY);
        price.setVerification(VERIFICATION_UNVERIFIED);
        price.setStatus(STATUS_PENDING);
        price.setSubmittedBy(userId);
        price.setNote(request.note());
        ProductPrice saved = prices.save(price);
        return ProductPriceResponse.from(saved);
    }

    public List<ProductPriceResponse> listMine(Long userId) {
        List<ProductPrice> found = prices.findBySubmittedByOrderByCreatedAtDesc(userId);
        List<ProductPriceResponse> content = new ArrayList<>();
        for (ProductPrice price : found) {
            content.add(ProductPriceResponse.from(price));
        }
        return content;
    }

    public List<ProductPriceResponse> listForProduct(Long productId, LocalDate from, LocalDate to) {
        List<ProductPrice> found = prices.findByProduct_IdAndStatusOrderByObservedOnDesc(productId, STATUS_APPROVED);
        List<ProductPriceResponse> content = new ArrayList<>();
        for (ProductPrice price : found) {
            if (from != null && (price.getObservedOn() == null || price.getObservedOn().isBefore(from))) {
                continue;
            }
            if (to != null && (price.getObservedOn() == null || price.getObservedOn().isAfter(to))) {
                continue;
            }
            content.add(ProductPriceResponse.from(price));
        }
        content.sort((a, b) -> b.observedOn().compareTo(a.observedOn()));
        return content;
    }

    public ProductPriceResponse decide(Long id, String decision, String note) {
        ProductPrice price = prices.findById(id)
                .orElseThrow(() -> ApiException.notFound("Rapport de prix introuvable."));
        if (STATUS_APPROVED.equals(decision)) {
            price.setStatus(STATUS_APPROVED);
        } else if (STATUS_REJECTED.equals(decision)) {
            price.setStatus(STATUS_REJECTED);
        } else {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, "Decision inconnue.");
        }
        if (note != null) {
            price.setNote(note);
        }
        return ProductPriceResponse.from(prices.save(price));
    }

    public List<ProductPriceResponse> queue(String status) {
        String effectiveStatus = (status == null || status.isBlank()) ? STATUS_PENDING : status;
        List<ProductPrice> found = prices.findByStatusOrderByCreatedAtDesc(effectiveStatus);
        List<ProductPriceResponse> content = new ArrayList<>();
        for (ProductPrice price : found) {
            content.add(ProductPriceResponse.from(price));
        }
        return content;
    }

    public Money latestApproved(Product product, Store store) {
        String status = STATUS_APPROVED;
        if (store != null) {
            return prices.findTopByProduct_IdAndStore_IdAndStatusOrderByObservedOnDesc(
                            product.getId(), store.getId(), status)
                    .map(p -> Money.of(p.getPriceCentimes(), p.getCurrency()))
                    .orElse(null);
        }
        return prices.findByProduct_IdAndStatusOrderByObservedOnDesc(product.getId(), status).stream()
                .findFirst()
                .map(p -> Money.of(p.getPriceCentimes(), p.getCurrency()))
                .orElse(null);
    }
}
