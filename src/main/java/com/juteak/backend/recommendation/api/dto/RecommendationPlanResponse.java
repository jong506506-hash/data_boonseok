package com.juteak.backend.recommendation.api.dto;

import java.util.List;

/**
 * This response is not the final recommendation result yet.
 * Its purpose is to document and expose how the current question form maps to
 * datasets, DB tables, and future scoring logic.
 */
public record RecommendationPlanResponse(
	String overview,
	List<FieldMapping> fieldMappings,
	RequestExample requestExample,
	List<String> nextSteps
) {

	/**
	 * One mapping row explains how a single frontend field should be interpreted.
	 */
	public record FieldMapping(
		String wizardStep,
		String requestField,
		String businessMeaning,
		List<String> datasetSources,
		List<String> suggestedTables,
		List<String> suggestedColumns,
		String recommendationUsage,
		String implementationStatus
	) {
	}

	/**
	 * The example payload gives us a stable reference when we later connect the real frontend.
	 */
	public record RequestExample(
		RecommendationRequest.BasicConditions basic,
		RecommendationRequest.HousingConditions housing,
		RecommendationRequest.LifestyleConditions lifestyle,
		RecommendationRequest.RankingConditions ranking
	) {
	}
}
