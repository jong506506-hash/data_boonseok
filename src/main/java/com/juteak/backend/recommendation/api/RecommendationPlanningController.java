package com.juteak.backend.recommendation.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.juteak.backend.recommendation.api.dto.DatasetSchemaResponse;
import com.juteak.backend.recommendation.api.dto.RecommendationPlanResponse;
import com.juteak.backend.recommendation.api.dto.RecommendationRequest;
import com.juteak.backend.recommendation.api.dto.SampleImportResponse;
import com.juteak.backend.recommendation.application.RecommendationPlanningService;
import com.juteak.backend.recommendation.application.SampleDataImportService;

/**
 * This controller exposes planning endpoints before the real recommendation engine exists.
 * It gives us a stable API place for the frontend team and a concrete reference for
 * how request fields should map to CSV columns and future DB tables.
 */
@RestController
@RequestMapping("/api/recommendation-planning")
public class RecommendationPlanningController {

	private final RecommendationPlanningService recommendationPlanningService;
	private final SampleDataImportService sampleDataImportService;

	public RecommendationPlanningController(
		RecommendationPlanningService recommendationPlanningService,
		SampleDataImportService sampleDataImportService
	) {
		this.recommendationPlanningService = recommendationPlanningService;
		this.sampleDataImportService = sampleDataImportService;
	}

	/**
	 * Returns field-level mapping metadata and an example request payload.
	 * Frontend work can use this endpoint as a temporary contract while the DB layer is built.
	 */
	@GetMapping("/form-definition")
	public RecommendationPlanResponse getFormDefinition() {
		return recommendationPlanningService.buildPlan();
	}

	/**
	 * Returns how the current CSV samples should map into relational tables.
	 * This helps the next implementation step: building CSV import jobs and repositories.
	 */
	@GetMapping("/dataset-schema")
	public DatasetSchemaResponse getDatasetSchema() {
		return recommendationPlanningService.buildDatasetSchema();
	}

	/**
	 * Accepts the same payload shape the future recommendation endpoint will use.
	 * For now it simply confirms the structure and returns a planning-oriented preview.
	 */
	@PostMapping("/preview")
	public RecommendationPlanResponse previewRequest(@RequestBody RecommendationRequest request) {
		return recommendationPlanningService.previewRequest(request);
	}

	/**
	 * Loads the configured sample CSV files into the current H2 tables.
	 * This gives us real local data before the production import pipeline exists.
	 */
	@PostMapping("/sample-import")
	public SampleImportResponse importSampleData() {
		return sampleDataImportService.importAll();
	}
}
