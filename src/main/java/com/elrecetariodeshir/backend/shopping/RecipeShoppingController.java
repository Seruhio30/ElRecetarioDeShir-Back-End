package com.elrecetariodeshir.backend.shopping;

import java.math.BigDecimal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/recipes")
public class RecipeShoppingController {

    private final RecipeShoppingService service;

    public RecipeShoppingController(RecipeShoppingService service) {
        this.service = service;
    }

    @GetMapping("/{id}/shopping-list")
    public RecipeShoppingPlan calculate(
            @PathVariable("id") Long id,
            @RequestParam("people") int people,
            @RequestParam(name = "baseServings", required = false)
            BigDecimal baseServings) {

        return service.calculate(id, people, baseServings);
    }
}
