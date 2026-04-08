package com.juteak.backend.recommendation.api.dto;

/**
 * This DTO is the contract between the React question form and the Spring backend.
 * Each nested record represents one logical step from the frontend wizard so
 * the request structure stays easy to understand for future development.
 */
public record RecommendationRequest(
	BasicConditions basic,
	HousingConditions housing,
	LifestyleConditions lifestyle,
	RankingConditions ranking
) {

	/**
	 * Fields from the first step:
	 * contract type, location, and budget are the first filters we will apply in the DB.
	 */
	public record BasicConditions(
		String contractType,
		String district,
		String neighborhood,
		String mapSearch,
		String mapSelectionMode,
		String selectedRegionLabel,
		Double mapCenterLat,
		Double mapCenterLng,
		Integer mapZoomLevel,
		Double boundSouthLat,
		Double boundWestLng,
		Double boundNorthLat,
		Double boundEastLng,
		Integer budgetMin,
		Integer budgetMax,
		Integer depositMax,
		Integer monthlyRentMax
	) {
	}

	/**
	 * Fields from the second step:
	 * these values map closely to the building/layout CSV columns we already have.
	 */
	public record HousingConditions(
		Double areaMin,
		Double areaMax,
		String agePreference,
		Integer buildYearMin,
		Integer buildYearMax,
		String floorPreference,
		Integer floorMin,
		Integer floorMax,
		String complexScale,
		String houseType,
		Boolean requirePriceData
	) {
	}

	/**
	 * Fields from the third step:
	 * some values are not backed by the current CSV files yet, but we still accept them
	 * now so future POI/public-data integration does not force a request redesign.
	 */
	public record LifestyleConditions(
		Integer commuteImportance,
		Integer transportImportance,
		Integer facilityImportance,
		Integer parkingImportance,
		Integer educationImportance,
		Integer petImportance
	) {
	}

	/**
	 * Fields from the last step:
	 * they help us choose how to score and sort recommendation candidates.
	 */
	public record RankingConditions(
		String rankingStyle,
		Integer resultCount,
		Boolean showOnlyMapReady
	) {
	}
}
