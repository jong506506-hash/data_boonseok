package com.juteak.backend.recommendation.api;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.juteak.backend.recommendation.api.dto.RecommendationRequest;
import com.juteak.backend.recommendation.api.dto.RecommendationSearchResponse;
import com.juteak.backend.recommendation.application.RecommendationSearchService;

/**
 * First real search endpoint for recommendation candidates.
 * It uses the imported sample data and the existing frontend request shape.
 */
@RestController
@RequestMapping("/api/recommendations")
public class RecommendationSearchController {

	private final RecommendationSearchService recommendationSearchService;

	public RecommendationSearchController(RecommendationSearchService recommendationSearchService) {
		this.recommendationSearchService = recommendationSearchService;
	}

	/**
	 * Filters imported housing rows and returns a first-pass ranked candidate list.
	 */
	@PostMapping("/search")
	public RecommendationSearchResponse search(@RequestBody RecommendationRequest request) {
		return recommendationSearchService.search(request);
	}
}
