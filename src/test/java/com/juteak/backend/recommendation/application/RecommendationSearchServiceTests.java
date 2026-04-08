package com.juteak.backend.recommendation.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.juteak.backend.recommendation.api.dto.RecommendationRequest;
import com.juteak.backend.recommendation.api.dto.RecommendationSearchResponse;

/**
 * Confirms that the imported sample data can be queried with the current frontend request shape.
 */
@SpringBootTest
class RecommendationSearchServiceTests {

	@Autowired
	private SampleDataImportService sampleDataImportService;

	@Autowired
	private RecommendationSearchService recommendationSearchService;

	/**
	 * A broad jeonse search should return ranked candidates after the sample CSV files are imported.
	 */
	@Test
	void searchReturnsRankedJeonseCandidatesAfterSampleImport() {
		sampleDataImportService.importAll();

		RecommendationSearchResponse response = recommendationSearchService.search(
			new RecommendationRequest(
				new RecommendationRequest.BasicConditions(
					"jeonse",
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					1,
					200000,
					null,
					null
				),
				new RecommendationRequest.HousingConditions(
					20.0,
					100.0,
					"any",
					null,
					null,
					"any",
					null,
					null,
					"any",
					"all",
					true
				),
				new RecommendationRequest.LifestyleConditions(3, 3, 3, 2, 2, 1),
				new RecommendationRequest.RankingConditions("balanced", 5, true)
			)
		);

		assertThat(response.contractType()).isEqualTo("jeonse");
		assertThat(response.totalCandidates()).isGreaterThan(0);
		assertThat(response.returnedCandidates()).isBetween(1, 5);
		assertThat(response.candidates()).isNotEmpty();
		assertThat(response.candidates().getFirst().matchScore()).isGreaterThan(0);
	}

	/**
	 * A wolse search should also use the same request contract and respect result limits.
	 */
	@Test
	void searchReturnsLimitedWolseCandidatesAfterSampleImport() {
		sampleDataImportService.importAll();

		RecommendationSearchResponse response = recommendationSearchService.search(
			new RecommendationRequest(
				new RecommendationRequest.BasicConditions(
					"wolse",
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					15000,
					120
				),
				new RecommendationRequest.HousingConditions(
					15.0,
					90.0,
					"any",
					null,
					null,
					"any",
					null,
					null,
					"any",
					"all",
					true
				),
				new RecommendationRequest.LifestyleConditions(3, 4, 3, 2, 1, 1),
				new RecommendationRequest.RankingConditions("budget", 3, true)
			)
		);

		assertThat(response.contractType()).isEqualTo("wolse");
		assertThat(response.returnedCandidates()).isLessThanOrEqualTo(3);
		assertThat(response.candidates()).allMatch(candidate -> candidate.predictedRent() != null);
	}
}
