package com.juteak.backend.recommendation.api.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * First-pass response for real candidate search results.
 * It returns filtered rows from the imported datasets together with a simple match score.
 */
public record RecommendationSearchResponse(
	String contractType,
	int totalCandidates,
	int returnedCandidates,
	List<String> notes,
	List<Candidate> candidates
) {

	/**
	 * Each candidate represents one unit-level row assembled from the imported CSV-backed tables.
	 */
	public record Candidate(
		String pnuCode,
		String pkCode1,
		String pkCode2,
		String address,
		String buildingName,
		String dongName,
		String hoName,
		String usageName,
		BigDecimal latitude,
		BigDecimal longitude,
		BigDecimal exclusiveArea,
		Integer floorNumber,
		Integer buildYear,
		Integer householdCount,
		Integer predictedDeposit,
		Integer predictedRent,
		Integer referenceDeposit,
		Integer referenceRent,
		int matchScore,
		List<String> matchReasons
	) {
	}
}
