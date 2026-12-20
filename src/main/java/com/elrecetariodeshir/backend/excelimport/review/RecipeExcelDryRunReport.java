package com.elrecetariodeshir.backend.excelimport.review;

import java.util.List;

public record RecipeExcelDryRunReport(
        RecipeImportPlan plan,
        int legacyCollisionCount,
        List<RecipeLegacyCollision> legacyCollisions) {

    public RecipeExcelDryRunReport {
        legacyCollisions = List.copyOf(legacyCollisions);
    }

    @com.fasterxml.jackson.annotation.JsonProperty(
            value = "blockingLegacyCollisionCount",
            access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    public int blockingLegacyCollisionCount() {
        return blockingLegacyCollisions().size();
    }

    @com.fasterxml.jackson.annotation.JsonProperty(
            value = "blockingLegacyCollisions",
            access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    public List<RecipeLegacyCollision> blockingLegacyCollisions() {
        return legacyCollisions.stream()
                .filter(collision -> plan.entries().stream()
                        .noneMatch(entry ->
                                collision.sourceSheet()
                                        .equals(entry.candidate().sourceSheet())
                                && isReconciled(entry)))
                .toList();
    }

    private boolean isReconciled(RecipeImportPlan.Entry entry) {
        var policy = entry.candidate().reconciliationPolicy();

        if (policy == null || entry.existingRecipeId() == null) {
            return false;
        }

        return entry.status() == RecipeImportPlan.Status.ALREADY_IMPORTED
                || (policy == RecipeImportReconciliationPolicy.PREFER_EXCEL
                    && entry.status() == RecipeImportPlan.Status.REPLACE_WITH_EXCEL)
                || (policy == RecipeImportReconciliationPolicy.PREFER_LEGACY
                    && entry.status() == RecipeImportPlan.Status.KEEP_LEGACY);
    }
}
