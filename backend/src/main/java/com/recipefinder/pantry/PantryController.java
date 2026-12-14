package com.recipefinder.pantry;

import com.recipefinder.auth.AuthUtils;
import com.recipefinder.pantry.PantryService.PantryItemResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Pantry")
public class PantryController {

    private final PantryService service;

    public PantryController(PantryService service) {
        this.service = service;
    }

    public record AddRequest(@NotBlank @Size(max = 2000) String names) {
    }

    @GetMapping("/api/pantry")
    @Operation(summary = "Ingredients you have at home")
    public List<PantryItemResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(AuthUtils.userId(jwt));
    }

    @PostMapping("/api/pantry")
    @Operation(summary = "Add ingredients (comma-separated); returns the whole pantry")
    public List<PantryItemResponse> add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddRequest request) {
        return service.add(AuthUtils.userId(jwt), request.names());
    }

    @DeleteMapping("/api/pantry/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.remove(AuthUtils.userId(jwt), id);
    }

    @DeleteMapping("/api/pantry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@AuthenticationPrincipal Jwt jwt) {
        service.clear(AuthUtils.userId(jwt));
    }

    @GetMapping("/api/ingredients")
    @Operation(summary = "Ingredient name suggestions from TheMealDB")
    public List<String> suggest(@RequestParam String q) {
        return service.suggest(q);
    }
}
