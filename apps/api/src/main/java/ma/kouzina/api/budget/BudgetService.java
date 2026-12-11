package ma.kouzina.api.budget;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import ma.kouzina.api.budget.dto.BudgetResponse;
import ma.kouzina.api.budget.dto.BudgetSummaryResponse;
import ma.kouzina.api.budget.dto.CreateBudgetRequest;
import ma.kouzina.api.budget.dto.UpdateBudgetRequest;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.error.ErrorCode;
import ma.kouzina.api.household.Household;
import ma.kouzina.api.household.HouseholdMemberRepository;
import ma.kouzina.api.household.HouseholdRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BudgetService {

    private final BudgetRepository budgets;
    private final HouseholdRepository households;
    private final HouseholdMemberRepository members;
    private final ma.kouzina.api.spending.SpendingRepository spending;

    public BudgetService(BudgetRepository budgets,
            HouseholdRepository households,
            HouseholdMemberRepository members, ma.kouzina.api.spending.SpendingRepository spending) {
        this.budgets = budgets;
        this.households = households;
        this.members = members;
        this.spending = spending;
    }

    public List<BudgetResponse> list(Long householdId, Long userId) {
        requireMembership(householdId, userId);
        return budgets.findByHousehold_IdOrderByStartsOnDesc(householdId).stream()
                .map(BudgetResponse::from)
                .toList();
    }

    @Transactional
    public BudgetResponse create(Long householdId, Long userId, CreateBudgetRequest request) {
        Household household = requireOwned(householdId, userId);
        long amount = request.amountCentimes() == null ? 0L : request.amountCentimes();
        if (amount <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, "Le budget doit etre superieur a zero.");
        }
        LocalDate startsOn = request.startsOn() == null ? LocalDate.now(java.time.ZoneOffset.UTC) : request.startsOn();
        LocalDate endsOn = request.endsOn() == null ? startsOn.plusDays(periodDays(request.periodType())) : request.endsOn();
        if (endsOn.isBefore(startsOn)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, "La periode doit etre valide.");
        }
        Budget budget = new Budget();
        budget.setHousehold(household);
        budget.setAmountCentimes(amount);
        budget.setCurrency(request.currency() == null || request.currency().isBlank() ? household.getCurrency() : request.currency());
        budget.setPeriodType(request.periodType() == null || request.periodType().isBlank() ? "WEEKLY" : request.periodType());
        budget.setStartsOn(startsOn);
        budget.setEndsOn(endsOn);
        budget.setReservePercent(request.reservePercent() == null ? java.math.BigDecimal.valueOf(8) : request.reservePercent());
        budget.setActive(true);
        budgets.findByHousehold_IdAndActiveTrue(householdId).ifPresent(b -> {
            b.setActive(false);
            budgets.saveAndFlush(b); // flush first: only one active budget may exist at a time
        });
        return BudgetResponse.from(budgets.save(budget));
    }

    @Transactional
    public BudgetResponse update(Long budgetId, Long userId, UpdateBudgetRequest request) {
        Budget budget = budgets.findById(budgetId)
                .orElseThrow(() -> ApiException.notFound("Budget introuvable."));
        requireOwned(budget.getHouseholdId(), userId);

        // Validate everything first, then apply: a rejected edit must leave the budget untouched.
        LocalDate startsOn = request.startsOn() != null ? request.startsOn() : budget.getStartsOn();
        LocalDate endsOn = request.endsOn() != null ? request.endsOn() : budget.getEndsOn();
        if (request.amountCentimes() != null && request.amountCentimes() <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, "Le budget doit etre superieur a zero.");
        }
        if (request.periodType() != null && !List.of("WEEKLY", "MONTHLY", "CUSTOM").contains(request.periodType())) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, "Periode inconnue.");
        }
        if (endsOn.isBefore(startsOn)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, "La periode doit etre valide.");
        }
        if (request.reservePercent() != null
                && (request.reservePercent().signum() < 0 || request.reservePercent().compareTo(BigDecimal.valueOf(30)) > 0)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST,
                    "La marge doit etre comprise entre 0 et 30 %.");
        }

        if (request.amountCentimes() != null) {
            budget.setAmountCentimes(request.amountCentimes());
        }
        if (request.periodType() != null) {
            budget.setPeriodType(request.periodType());
        }
        budget.setStartsOn(startsOn);
        budget.setEndsOn(endsOn);
        if (request.reservePercent() != null) {
            budget.setReservePercent(request.reservePercent());
        }
        return BudgetResponse.from(budgets.save(budget));
    }

    /** Makes this budget the household's only active one. */
    @Transactional
    public BudgetResponse activate(Long budgetId, Long userId) {
        Budget budget = budgets.findById(budgetId)
                .orElseThrow(() -> ApiException.notFound("Budget introuvable."));
        requireOwned(budget.getHouseholdId(), userId);
        budgets.findByHousehold_IdAndActiveTrue(budget.getHouseholdId())
                .filter(other -> !other.getId().equals(budget.getId()))
                .ifPresent(other -> {
                    other.setActive(false);
                    budgets.saveAndFlush(other); // the partial unique index allows one active budget
                });
        budget.setActive(true);
        return BudgetResponse.from(budgets.save(budget));
    }

    /** Permanent delete. Plans built on it keep their own copy of the amount (budget_id is set to null). */
    @Transactional
    public void delete(Long budgetId, Long userId) {
        Budget budget = budgets.findById(budgetId)
                .orElseThrow(() -> ApiException.notFound("Budget introuvable."));
        requireOwned(budget.getHouseholdId(), userId);
        budgets.delete(budget);
    }

    public BudgetSummaryResponse summary(Long budgetId, Long userId) {
        Budget budget = budgets.findById(budgetId)
                .orElseThrow(() -> ApiException.notFound("Budget introuvable."));
        requireMembership(budget.getHouseholdId(), userId);
        long spent = spentCentimes(budget);
        return BudgetSummaryResponse.of(BudgetResponse.from(budget), spent,
                spending.unconfirmed(budget.getHouseholdId(),budget.getStartsOn(),budget.getEndsOn()));
    }

    public BudgetResponse active(Long householdId, Long userId) {
        requireMembership(householdId, userId);
        return BudgetResponse.from(budgets.findByHousehold_IdAndActiveTrue(householdId)
                .orElseThrow(() -> ApiException.notFound("Budget actif introuvable.")));
    }

    private long spentCentimes(Budget budget) {
        return spending.spent(budget.getHouseholdId(),budget.getCurrency(),budget.getStartsOn(),budget.getEndsOn());
    }

    private long periodDays(String periodType) {
        return switch (periodType == null ? "WEEKLY" : periodType) {
            case "MONTHLY" -> 30;
            case "CUSTOM" -> 7;
            default -> 7;
        };
    }

    private Household requireMembership(Long householdId, Long userId) {
        if (!members.existsByHousehold_IdAndUser_Id(householdId, userId)) {
            throw ApiException.notFound("Foyer introuvable.");
        }
        return households.findById(householdId)
                .orElseThrow(() -> ApiException.notFound("Foyer introuvable."));
    }

    private Household requireOwned(Long householdId, Long userId) {
        Household household = households.findById(householdId)
                .orElseThrow(() -> ApiException.notFound("Foyer introuvable."));
        if (!members.existsByHousehold_IdAndUser_Id(householdId, userId)
                || !household.getOwner().getId().equals(userId)) {
            throw ApiException.notFound("Foyer introuvable.");
        }
        return household;
    }
}
