package ma.kouzina.api.recipe;

import ma.kouzina.api.common.web.PageResponse;
import ma.kouzina.api.recipe.dto.RecipeDetailResponse;
import ma.kouzina.api.recipe.dto.RecipeSummaryResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/recipes")
public class RecipeController {

    private final RecipeService recipeService;

    public RecipeController(RecipeService recipeService) {
        this.recipeService = recipeService;
    }

    @GetMapping
    public PageResponse<RecipeSummaryResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer maxMinutes,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String slot,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return recipeService.search(q, maxMinutes, tag, slot, page, size);
    }

    @GetMapping("/{id}")
    public RecipeDetailResponse detail(@PathVariable Long id, @RequestParam(defaultValue = "fr") String locale) {
        return recipeService.detail(id, locale);
    }
}
