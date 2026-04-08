package com.juteak.backend.recommendation.application;

import java.util.List;

import org.springframework.stereotype.Service;

import com.juteak.backend.recommendation.api.dto.DatasetSchemaResponse;
import com.juteak.backend.recommendation.api.dto.RecommendationPlanResponse;
import com.juteak.backend.recommendation.api.dto.RecommendationRequest;

/**
 * This service centralizes the first design decisions around recommendation input fields.
 * For now it returns planning metadata instead of real recommendation results.
 * Later we can replace or extend this service with CSV import, DB filtering, and scoring.
 */
@Service
public class RecommendationPlanningService {

	/**
	 * Returns a developer-friendly view of how the frontend question flow should map
	 * to datasets and future database tables.
	 */
	public RecommendationPlanResponse buildPlan() {
		return new RecommendationPlanResponse(
			"First-pass contract for the housing recommendation flow based on the current CSV samples.",
			List.of(
				new RecommendationPlanResponse.FieldMapping(
					"basic",
					"basic.contractType",
					"Whether the user is looking for jeonse or wolse.",
					List.of("jeonse_prediction_sample_csv", "wolse_prediction_sample_csv", "jeonse_case_sample_csv", "wolse_case_sample_csv"),
					List.of("jeonse_prediction", "wolse_prediction", "jeonse_case", "wolse_case"),
					List.of("contract_type (derived by dataset group)"),
					"Selects the price model, case table, and budget logic branch.",
					"ready"
				),
				new RecommendationPlanResponse.FieldMapping(
					"basic",
					"basic.district / basic.neighborhood",
					"Administrative area filters chosen by the user.",
					List.of("housing_basic_sample_csv", "jeonse_prediction_sample_csv", "wolse_prediction_sample_csv"),
					List.of("house_basic", "jeonse_prediction", "wolse_prediction"),
					List.of("address", "sreg", "seub"),
					"Filters candidates by area before price scoring.",
					"ready"
				),
				new RecommendationPlanResponse.FieldMapping(
					"basic",
					"basic.mapSearch",
					"Free-text location intent used with Kakao Map search later.",
					List.of("No current CSV source"),
					List.of("search_context"),
					List.of("map_search_text"),
					"Can be converted into map center coordinates or POI search context.",
					"future"
				),
				new RecommendationPlanResponse.FieldMapping(
					"basic",
					"basic.mapSelectionMode / basic.selectedRegionLabel / basic.mapCenterLat / basic.mapCenterLng / basic.mapZoomLevel / basic.boundSouthLat / basic.boundWestLng / basic.boundNorthLat / basic.boundEastLng",
					"Map interaction data captured from Kakao Map.",
					List.of("housing_basic_sample_csv"),
					List.of("search_context", "house_basic"),
					List.of("latitude", "longitude", "address"),
					"Supports coordinate-based filtering and visual map feedback.",
					"ready"
				),
				new RecommendationPlanResponse.FieldMapping(
					"basic",
					"basic.budgetMin / basic.budgetMax",
					"Jeonse budget range.",
					List.of("jeonse_prediction_sample_csv", "jeonse_case_sample_csv"),
					List.of("jeonse_prediction", "jeonse_case"),
					List.of("depo_pred", "sample_value"),
					"Filters and scores jeonse listings by predicted deposit price.",
					"ready"
				),
				new RecommendationPlanResponse.FieldMapping(
					"basic",
					"basic.depositMax / basic.monthlyRentMax",
					"Wolse budget ceiling for deposit and monthly rent.",
					List.of("wolse_prediction_sample_csv", "wolse_case_sample_csv"),
					List.of("wolse_prediction", "wolse_case"),
					List.of("pred_rent", "sr_deposit", "sr_rent", "sr_mod_depo", "sr_mod_rent"),
					"Filters and scores wolse listings by both deposit and rent affordability.",
					"ready"
				),
				new RecommendationPlanResponse.FieldMapping(
					"housing",
					"housing.areaMin / housing.areaMax",
					"Desired usable area range.",
					List.of("housing_layout_sample_csv", "housing_basic_sample_csv", "jeonse_case_sample_csv", "wolse_case_sample_csv"),
					List.of("house_layout", "house_basic", "jeonse_case", "wolse_case"),
					List.of("jyarea", "gyarea", "yarea", "bon_jyarea", "bon_ho_area"),
					"Primary size filter and part of the similarity score.",
					"ready"
				),
				new RecommendationPlanResponse.FieldMapping(
					"housing",
					"housing.agePreference / housing.buildYearMin / housing.buildYearMax",
					"Building age preference.",
					List.of("housing_basic_sample_csv", "jeonse_prediction_sample_csv", "wolse_case_sample_csv"),
					List.of("house_basic", "jeonse_prediction", "wolse_case"),
					List.of("buildyear", "bldconyear", "sr_con_year"),
					"Used to boost newer buildings or enforce a custom year range.",
					"ready"
				),
				new RecommendationPlanResponse.FieldMapping(
					"housing",
					"housing.floorPreference / housing.floorMin / housing.floorMax",
					"Desired floor level or explicit floor range.",
					List.of("housing_layout_sample_csv", "housing_basic_sample_csv", "jeonse_case_sample_csv", "wolse_case_sample_csv"),
					List.of("house_layout", "house_basic", "jeonse_case", "wolse_case"),
					List.of("floornumber", "jsfloor", "sample_floor", "sr_floor"),
					"Used for floor filtering and preference scoring.",
					"ready"
				),
				new RecommendationPlanResponse.FieldMapping(
					"housing",
					"housing.complexScale",
					"Small, medium, or large complex preference.",
					List.of("housing_basic_sample_csv"),
					List.of("house_basic"),
					List.of("sedecnt", "ho_count1", "ho_count2"),
					"Can be derived into size bands for scoring.",
					"ready"
				),
				new RecommendationPlanResponse.FieldMapping(
					"housing",
					"housing.houseType",
					"Preferred building usage group.",
					List.of("housing_basic_sample_csv"),
					List.of("house_basic"),
					List.of("jyongdo_code", "jyongdo"),
					"Allows filtering between apartment-focused and mixed-use candidates.",
					"ready"
				),
				new RecommendationPlanResponse.FieldMapping(
					"housing",
					"housing.requirePriceData",
					"Whether results must have supporting market data.",
					List.of("housing_layout_sample_csv", "jeonse_prediction_sample_csv", "wolse_prediction_sample_csv"),
					List.of("house_layout", "jeonse_prediction", "wolse_prediction"),
					List.of("have_sise1", "have_sise2", "pred_bon_cnt", "pred_sare_cnt"),
					"Used to prefer candidates that already have enough pricing evidence.",
					"ready"
				),
				new RecommendationPlanResponse.FieldMapping(
					"lifestyle",
					"lifestyle.commuteImportance / lifestyle.transportImportance",
					"Future transport-related preference weights.",
					List.of("Future POI/public data"),
					List.of("transport_poi", "commute_profile"),
					List.of("station_distance", "bus_stop_count", "job_center_distance"),
					"Will become weight multipliers once map/transport data is loaded.",
					"future"
				),
				new RecommendationPlanResponse.FieldMapping(
					"lifestyle",
					"lifestyle.facilityImportance / lifestyle.parkingImportance / lifestyle.educationImportance / lifestyle.petImportance",
					"Future lifestyle preference weights.",
					List.of("Future POI/public data"),
					List.of("facility_poi", "parking_poi", "education_poi", "pet_poi"),
					List.of("mart_count", "parking_count", "school_distance", "pet_facility_count"),
					"Will drive optional scoring modules for richer recommendations.",
					"future"
				),
				new RecommendationPlanResponse.FieldMapping(
					"result",
					"ranking.rankingStyle / ranking.resultCount / ranking.showOnlyMapReady",
					"How results should be sorted and how many should be returned.",
					List.of("housing_basic_sample_csv", "jeonse_prediction_sample_csv", "wolse_prediction_sample_csv"),
					List.of("house_basic", "jeonse_prediction", "wolse_prediction"),
					List.of("lat", "lng", "depo_pred", "pred_rent"),
					"Controls final ranking weights and map-ready filtering.",
					"ready"
				)
			),
			new RecommendationPlanResponse.RequestExample(
				new RecommendationRequest.BasicConditions(
					"jeonse",
					"Gangnam-gu",
					"Yeoksam-dong",
					"Line 2 nearby",
					"click",
					"Gangnam Station",
					37.4979,
					127.0276,
					5,
					null,
					null,
					null,
					null,
					10000,
					30000,
					null,
					null
				),
				new RecommendationRequest.HousingConditions(
					30.0,
					84.0,
					"newer",
					2015,
					2026,
					"middle",
					null,
					null,
					"medium",
					"apartment",
					true
				),
				new RecommendationRequest.LifestyleConditions(
					4,
					4,
					3,
					2,
					2,
					1
				),
				new RecommendationRequest.RankingConditions(
					"balanced",
					20,
					true
				)
			),
			List.of(
				"Create import jobs that load the six CSV files into normalized DB tables.",
				"Replace suggested column names with real JPA entities or SQL schema definitions.",
				"Connect the React form payload to this DTO shape.",
				"Implement candidate filtering first, then add recommendation scoring."
			)
		);
	}

	/**
	 * Returns a lightweight preview of how an incoming request would be interpreted.
	 * This is useful before real DB queries exist because we can already validate the contract.
	 */
	public RecommendationPlanResponse previewRequest(RecommendationRequest request) {
		return new RecommendationPlanResponse(
			"Preview of the current request contract. The backend has accepted the payload shape, but real recommendation scoring is not implemented yet.",
			buildPlan().fieldMappings(),
			new RecommendationPlanResponse.RequestExample(
				request.basic(),
				request.housing(),
				request.lifestyle(),
				request.ranking()
			),
			List.of(
				"Use the basic section for first-pass DB filtering.",
				"Use the housing section for CSV/DB column matching.",
				"Store the lifestyle section even before POI data is connected.",
				"Use the ranking section when implementing final recommendation sorting."
			)
		);
	}

	/**
	 * Returns the first-pass database landing plan for each CSV group.
	 * This becomes the reference when we build CSV import jobs and repositories.
	 */
	public DatasetSchemaResponse buildDatasetSchema() {
		return new DatasetSchemaResponse(
			"Database landing design for the six CSV datasets used by the housing recommendation service.",
			List.of(
				new DatasetSchemaResponse.DatasetTable(
					"housing_basic_sample_csv",
					"Building-level base information",
					"house_basic",
					List.of("pnu_code", "pk_code1"),
					List.of("pnu_code", "pk_code1", "sreg", "seub"),
					List.of("address", "latitude", "longitude", "usage_name", "build_year", "household_count"),
					"Load one source row into one table row with minimal transformation."
				),
				new DatasetSchemaResponse.DatasetTable(
					"housing_layout_sample_csv",
					"Unit or room-level layout information",
					"house_layout",
					List.of("pnu_code", "pk_code1", "pk_code2"),
					List.of("pnu_code", "pk_code2"),
					List.of("exclusive_area", "common_area", "floor_number", "ho_name", "has_jeonse_market", "has_wolse_market"),
					"Load one source row into one table row and join to house_basic by pnu_code or pk_code1."
				),
				new DatasetSchemaResponse.DatasetTable(
					"jeonse_case_sample_csv",
					"Comparable jeonse transaction cases",
					"jeonse_case",
					List.of("pnu_code", "pk_code1", "pk_code2"),
					List.of("pnu_code", "pk_code2"),
					List.of("sample_value", "sample_distance", "sample_score", "sample_exclusive_area"),
					"Store raw comparable cases for future recommendation explanation and validation."
				),
				new DatasetSchemaResponse.DatasetTable(
					"jeonse_prediction_sample_csv",
					"Predicted jeonse market price",
					"jeonse_prediction",
					List.of("pnu_code", "pk_code1", "pk_code2"),
					List.of("pnu_code", "pk_code2", "sreg", "seub"),
					List.of("predicted_deposit", "predicted_deposit_per_area", "subject_case_count", "nearby_case_count"),
					"Store one prediction row per target unit so budget filters stay fast."
				),
				new DatasetSchemaResponse.DatasetTable(
					"wolse_case_sample_csv",
					"Comparable wolse transaction cases",
					"wolse_case",
					List.of("pnu_code", "pk_code1", "pk_code2"),
					List.of("pnu_code", "pk_code2"),
					List.of("sample_deposit", "sample_rent", "adjusted_deposit", "adjusted_rent"),
					"Preserve original and adjusted values so later scoring can choose the right comparison logic."
				),
				new DatasetSchemaResponse.DatasetTable(
					"wolse_prediction_sample_csv",
					"Predicted wolse market price",
					"wolse_prediction",
					List.of("pnu_code", "pk_code1", "pk_code2"),
					List.of("pnu_code", "pk_code2", "sreg", "seub"),
					List.of("predicted_rent", "predicted_rent_per_area", "address", "ho_name"),
					"Store one prediction row per target unit to support rent-focused ranking."
				)
			)
		);
	}
}
