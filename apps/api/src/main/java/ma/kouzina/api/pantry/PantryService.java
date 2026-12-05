package ma.kouzina.api.pantry;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import ma.kouzina.api.catalog.Ingredient;
import ma.kouzina.api.catalog.IngredientRepository;
import ma.kouzina.api.catalog.IngredientTranslation;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.error.ErrorCode;
import ma.kouzina.api.household.Household;
import ma.kouzina.api.household.HouseholdMemberRepository;
import ma.kouzina.api.household.HouseholdRepository;
import ma.kouzina.api.pantry.dto.AddPantryItemRequest;
import ma.kouzina.api.pantry.dto.PantryItemResponse;
import ma.kouzina.api.pantry.dto.UpdatePantryItemRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PantryService {

    private final PantryItemRepository pantryItems;
    private final IngredientRepository ingredients;
    private final HouseholdRepository households;
    private final HouseholdMemberRepository members;

    public PantryService(PantryItemRepository pantryItems,
            IngredientRepository ingredients,
            HouseholdRepository households,
            HouseholdMemberRepository members) {
        this.pantryItems = pantryItems;
        this.ingredients = ingredients;
        this.households = households;
        this.members = members;
    }

    public List<PantryItemResponse> list(Long householdId, Long userId) {
        requireMembership(householdId, userId);
        List<PantryItemResponse> content = new ArrayList<>();
        for (PantryItem item : pantryItems.findByHousehold_IdOrderByAddedAtAsc(householdId)) {
            content.add(toResponse(item));
        }
        return content;
    }

    @Transactional
    public PantryItemResponse add(Long householdId, Long userId, AddPantryItemRequest request) {
        requireOwned(householdId, userId);
        Ingredient ingredient = ingredients.findById(request.ingredientId())
                .orElseThrow(() -> ApiException.notFound("Ingrédient introuvable."));
        Household household = households.findById(householdId)
                .orElseThrow(() -> ApiException.notFound("Foyer introuvable."));
        PantryItem item = new PantryItem();
        item.setHousehold(household);
        item.setIngredient(ingredient);
        item.setQuantity(request.quantity());
        item.setUnit(request.unit() == null || request.unit().isBlank() ? ingredient.getBaseUnit() : request.unit());
        item.setExpiresOn(request.expiresOn());
        return toResponse(pantryItems.save(item));
    }

    @Transactional
    public PantryItemResponse update(Long householdId, Long itemId, Long userId, UpdatePantryItemRequest request) {
        requireOwned(householdId, userId);
        PantryItem item = pantryItems.findByIdAndHousehold_Id(itemId, householdId)
                .orElseThrow(() -> ApiException.notFound("Article de frigo introuvable."));
        if (request.quantity() != null) {
            if (request.quantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST,
                        "La quantite doit etre superieure a zero.");
            }
            item.setQuantity(request.quantity());
        }
        if (request.unit() != null && !request.unit().isBlank()) {
            item.setUnit(request.unit());
        }
        if (request.expiresOn() != null) {
            item.setExpiresOn(request.expiresOn());
        }
        return toResponse(pantryItems.save(item));
    }

    @Transactional
    public void remove(Long householdId, Long itemId, Long userId) {
        requireOwned(householdId, userId);
        PantryItem item = pantryItems.findByIdAndHousehold_Id(itemId, householdId)
                .orElseThrow(() -> ApiException.notFound("Article de frigo introuvable."));
        pantryItems.delete(item);
    }

    public List<PantryItemResponse> expiring(Long householdId, Long userId, int days) {
        requireMembership(householdId, userId);
        LocalDate today = LocalDate.now(java.time.ZoneOffset.UTC);
        LocalDate until = today.plusDays(Math.max(1, days));
        List<PantryItemResponse> content = new ArrayList<>();
        for (PantryItem item : pantryItems.findByHousehold_IdAndExpiresOnBetweenOrderByExpiresOnAsc(
                householdId, today, until)) {
            content.add(toResponse(item));
        }
        return content;
    }

    private PantryItemResponse toResponse(PantryItem item) {
        Ingredient ingredient = item.getIngredient();
        String ingredientName = ingredient.getTranslations().stream()
                .filter(t -> "fr".equals(t.getLocale()))
                .findFirst()
                .map(IngredientTranslation::getName)
                .orElse(ingredient.getCode());
        return new PantryItemResponse(
                item.getId(),
                item.getHousehold().getId(),
                item.getIngredient().getId(),
                ingredient.getCode(),
                ingredientName,
                item.getQuantity(),
                item.getUnit(),
                item.getExpiresOn(),
                item.getAddedAt());
    }

    private void requireMembership(Long householdId, Long userId) {
        if (!members.existsByHousehold_IdAndUser_Id(householdId, userId)) {
            throw ApiException.notFound("Foyer introuvable.");
        }
    }

    private void requireOwned(Long householdId, Long userId) {
        Household household = households.findById(householdId)
                .orElseThrow(() -> ApiException.notFound("Foyer introuvable."));
        if (!members.existsByHousehold_IdAndUser_Id(householdId, userId)
                || !household.getOwner().getId().equals(userId)) {
            throw ApiException.notFound("Foyer introuvable.");
        }
    }
}
