package com.recipefinder.myrecipe;

import com.recipefinder.auth.AuthUtils;
import com.recipefinder.myrecipe.MyRecipeService.MyRecipeRequest;
import com.recipefinder.recipe.Recipe;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/my-recipes")
@Tag(name = "My recipes")
public class MyRecipeController {

    private final MyRecipeService service;

    public MyRecipeController(MyRecipeService service) {
        this.service = service;
    }

    @GetMapping
    public List<Recipe> list(@AuthenticationPrincipal Jwt jwt) {
        return service.all(AuthUtils.userId(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Recipe create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MyRecipeRequest request) {
        return service.create(AuthUtils.userId(jwt), request);
    }

    @GetMapping("/{id}")
    public Recipe get(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.get(AuthUtils.userId(jwt), id);
    }

    @PutMapping("/{id}")
    public Recipe update(@AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody MyRecipeRequest request) {
        return service.update(AuthUtils.userId(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        service.delete(AuthUtils.userId(jwt), id);
    }
}
