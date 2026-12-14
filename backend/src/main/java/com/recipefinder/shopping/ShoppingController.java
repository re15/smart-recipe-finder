package com.recipefinder.shopping;

import com.recipefinder.auth.AuthUtils;
import com.recipefinder.shopping.ShoppingService.ItemResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/shopping")
@Tag(name = "Shopping list")
public class ShoppingController {

    private final ShoppingService service;

    public ShoppingController(ShoppingService service) {
        this.service = service;
    }

    public record FromRecipeRequest(@NotBlank @Size(max = 40) String ref, @Size(max = 40) List<@Size(max = 100) String> ingredients) {
    }

    public record ItemRequest(@NotBlank @Size(max = 100) String name, @Size(max = 100) String measure) {
    }

    public record CheckRequest(boolean checked) {
    }

    @GetMapping
    @Operation(summary = "The list, grouped by aisle order")
    public List<ItemResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(AuthUtils.userId(jwt));
    }

    @PostMapping("/from-recipe")
    @Operation(summary = "Add a recipe's missing ingredients (or the ones named)")
    public List<ItemResponse> fromRecipe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FromRecipeRequest request) {
        return service.addFromRecipe(AuthUtils.userId(jwt), request.ref(), request.ingredients());
    }

    @PostMapping
    public List<ItemResponse> add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ItemRequest request) {
        return service.addManual(AuthUtils.userId(jwt), request.name(), request.measure());
    }

    @PatchMapping("/{id}")
    public ItemResponse check(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @RequestBody CheckRequest request) {
        return service.setChecked(AuthUtils.userId(jwt), id, request.checked());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.delete(AuthUtils.userId(jwt), id);
    }

    @DeleteMapping("/checked")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearChecked(@AuthenticationPrincipal Jwt jwt) {
        service.clearChecked(AuthUtils.userId(jwt));
    }

    @PostMapping("/checked-to-pantry")
    @Operation(summary = "Move bought (checked) items into the pantry")
    public Map<String, Integer> toPantry(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("moved", service.moveCheckedToPantry(AuthUtils.userId(jwt)));
    }
}
