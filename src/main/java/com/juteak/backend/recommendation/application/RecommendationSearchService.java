package com.juteak.backend.recommendation.application;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.juteak.backend.recommendation.api.dto.RecommendationRequest;
import com.juteak.backend.recommendation.api.dto.RecommendationSearchResponse;

/**
 * Performs the first real candidate search on top of the imported sample data.
 * The logic here is intentionally simple: filter first, then compute a readable score.
 */
@Service
public class RecommendationSearchService {

	private final JdbcTemplate jdbcTemplate;

	public RecommendationSearchService(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	/**
	 * Searches imported housing data using the same request contract the frontend already sends.
	 */
	public RecommendationSearchResponse search(RecommendationRequest request) {
		RecommendationRequest.BasicConditions basic = defaultBasic(request.basic());
		RecommendationRequest.HousingConditions housing = defaultHousing(request.housing());
		RecommendationRequest.RankingConditions ranking = defaultRanking(request.ranking());

		List<SearchCandidateRow> filteredRows = isJeonse(basic.contractType())
			? queryJeonseCandidates(basic, housing, ranking)
			: queryWolseCandidates(basic, housing, ranking);

		List<String> notes = buildNotes(request, filteredRows.isEmpty());

		List<RecommendationSearchResponse.Candidate> candidates = filteredRows.stream()
			.map(row -> toCandidate(row, basic, housing, ranking))
			.sorted(Comparator
				.comparingInt(RecommendationSearchResponse.Candidate::matchScore)
				.reversed()
				.thenComparing(RecommendationSearchResponse.Candidate::address, Comparator.nullsLast(String::compareTo)))
			.limit(limitSize(ranking.resultCount()))
			.toList();

		return new RecommendationSearchResponse(
			basic.contractType(),
			filteredRows.size(),
			candidates.size(),
			notes,
			candidates
		);
	}

	private List<SearchCandidateRow> queryJeonseCandidates(
		RecommendationRequest.BasicConditions basic,
		RecommendationRequest.HousingConditions housing,
		RecommendationRequest.RankingConditions ranking
	) {
		String areaExpression = """
			coalesce(
			    hl.exclusive_area,
			    case
			        when jp.predicted_deposit_per_area is not null and jp.predicted_deposit_per_area <> 0
			        then cast(jp.predicted_deposit as decimal(18, 3)) / jp.predicted_deposit_per_area
			    end
			)
			""";
		String addressExpression = "coalesce(hb.address, jp.address)";
		String buildYearExpression = "coalesce(jp.build_year, hb.build_year)";

		StringBuilder sql = new StringBuilder("""
			select
			    jp.pnu_code,
			    coalesce(hl.pk_code1, hb.pk_code1, jp.pk_code1) as pk_code1,
			    coalesce(hl.pk_code2, jp.pk_code2) as pk_code2,
			    coalesce(hb.address, jp.address) as address,
			    coalesce(hb.building_name, jp.building_name) as building_name,
			    coalesce(hl.dong_name, hb.dong_name, jp.dong_name) as dong_name,
			    coalesce(hl.ho_name, jp.ho_name) as ho_name,
			    hb.usage_name,
			    hb.latitude,
			    hb.longitude,
			""");
		sql.append(areaExpression).append("""
			     as exclusive_area,
			    hl.floor_number,
			""");
		sql.append(buildYearExpression).append("""
			     as build_year,
			    hb.household_count,
			    jp.predicted_deposit,
			    cast(null as integer) as predicted_rent,
			    cast(jc.avg_sample_value as integer) as reference_deposit,
			    cast(wc.avg_adjusted_rent as integer) as reference_rent,
			    cast(wc.avg_adjusted_deposit as integer) as reference_wolse_deposit,
			    hl.has_jeonse_market,
			    hl.has_wolse_market
			from jeonse_prediction jp
			left join (
			    select pnu_code, max(id) as latest_id
			    from house_basic
			    group by pnu_code
			) hb_latest
			  on hb_latest.pnu_code = jp.pnu_code
			left join house_basic hb
			  on hb.id = hb_latest.latest_id
			left join (
			    select pnu_code, max(id) as latest_id
			    from house_layout
			    group by pnu_code
			) hl_latest
			  on hl_latest.pnu_code = jp.pnu_code
			left join house_layout hl
			  on hl.id = hl_latest.latest_id
			left join (
			    select pnu_code, avg(sample_value) as avg_sample_value
			    from jeonse_case
			    group by pnu_code
			) jc
			  on jc.pnu_code = jp.pnu_code
			left join (
			    select
			        pnu_code,
			        avg(adjusted_deposit) as avg_adjusted_deposit,
			        avg(adjusted_rent) as avg_adjusted_rent
			    from wolse_case
			    group by pnu_code
			) wc
			  on wc.pnu_code = jp.pnu_code
			where 1 = 1
			""");

		List<Object> parameters = new ArrayList<>();
		addTextFilter(sql, parameters, addressExpression, basic.district());
		addTextFilter(sql, parameters, addressExpression, basic.neighborhood());
		addMapBoundsFilter(sql, parameters, basic);
		addAreaFilter(sql, parameters, areaExpression, housing.areaMin(), housing.areaMax());
		addRangeFilter(sql, parameters, buildYearExpression, "custom".equalsIgnoreCase(housing.agePreference()), housing.buildYearMin(), housing.buildYearMax());
		addRangeFilter(sql, parameters, "hl.floor_number", "custom".equalsIgnoreCase(housing.floorPreference()), housing.floorMin(), housing.floorMax());
		addComplexScaleFilters(sql, parameters, housing);
		addHouseTypeFilters(sql, parameters, housing);

		if (Boolean.TRUE.equals(housing.requirePriceData())) {
			sql.append(" and (jp.predicted_deposit is not null or coalesce(hl.has_jeonse_market, false) = true) ");
		}

		if (basic.budgetMin() != null) {
			sql.append(" and jp.predicted_deposit >= ? ");
			parameters.add(basic.budgetMin());
		}

		if (basic.budgetMax() != null) {
			sql.append(" and jp.predicted_deposit <= ? ");
			parameters.add(basic.budgetMax());
		}

		addMapReadyFilter(sql, parameters, ranking);

		return jdbcTemplate.query(sql.toString(), (resultSet, rowNum) -> mapRow(resultSet), parameters.toArray());
	}

	private List<SearchCandidateRow> queryWolseCandidates(
		RecommendationRequest.BasicConditions basic,
		RecommendationRequest.HousingConditions housing,
		RecommendationRequest.RankingConditions ranking
	) {
		String areaExpression = """
			coalesce(
			    hl.exclusive_area,
			    case
			        when wp.predicted_rent_per_area is not null and wp.predicted_rent_per_area <> 0
			        then cast(wp.predicted_rent as decimal(18, 3)) / wp.predicted_rent_per_area
			    end
			)
			""";
		String addressExpression = "coalesce(hb.address, wp.address)";

		StringBuilder sql = new StringBuilder("""
			select
			    wp.pnu_code,
			    coalesce(hl.pk_code1, hb.pk_code1, wp.pk_code1) as pk_code1,
			    coalesce(hl.pk_code2, wp.pk_code2) as pk_code2,
			    coalesce(hb.address, wp.address) as address,
			    coalesce(hb.building_name, wp.building_name) as building_name,
			    coalesce(hl.dong_name, hb.dong_name, wp.dong_name) as dong_name,
			    coalesce(hl.ho_name, wp.ho_name) as ho_name,
			    hb.usage_name,
			    hb.latitude,
			    hb.longitude,
			""");
		sql.append(areaExpression).append("""
			     as exclusive_area,
			    hl.floor_number,
			    hb.build_year as build_year,
			    hb.household_count,
			    cast(null as integer) as predicted_deposit,
			    wp.predicted_rent,
			    cast(jc.avg_sample_value as integer) as reference_deposit,
			    cast(wc.avg_adjusted_rent as integer) as reference_rent,
			    cast(wc.avg_adjusted_deposit as integer) as reference_wolse_deposit,
			    hl.has_jeonse_market,
			    hl.has_wolse_market
			from wolse_prediction wp
			left join (
			    select pnu_code, max(id) as latest_id
			    from house_basic
			    group by pnu_code
			) hb_latest
			  on hb_latest.pnu_code = wp.pnu_code
			left join house_basic hb
			  on hb.id = hb_latest.latest_id
			left join (
			    select pnu_code, max(id) as latest_id
			    from house_layout
			    group by pnu_code
			) hl_latest
			  on hl_latest.pnu_code = wp.pnu_code
			left join house_layout hl
			  on hl.id = hl_latest.latest_id
			left join (
			    select pnu_code, avg(sample_value) as avg_sample_value
			    from jeonse_case
			    group by pnu_code
			) jc
			  on jc.pnu_code = wp.pnu_code
			left join (
			    select
			        pnu_code,
			        avg(adjusted_deposit) as avg_adjusted_deposit,
			        avg(adjusted_rent) as avg_adjusted_rent
			    from wolse_case
			    group by pnu_code
			) wc
			  on wc.pnu_code = wp.pnu_code
			where 1 = 1
			""");

		List<Object> parameters = new ArrayList<>();
		addTextFilter(sql, parameters, addressExpression, basic.district());
		addTextFilter(sql, parameters, addressExpression, basic.neighborhood());
		addMapBoundsFilter(sql, parameters, basic);
		addAreaFilter(sql, parameters, areaExpression, housing.areaMin(), housing.areaMax());
		addRangeFilter(sql, parameters, "hb.build_year", "custom".equalsIgnoreCase(housing.agePreference()), housing.buildYearMin(), housing.buildYearMax());
		addRangeFilter(sql, parameters, "hl.floor_number", "custom".equalsIgnoreCase(housing.floorPreference()), housing.floorMin(), housing.floorMax());
		addComplexScaleFilters(sql, parameters, housing);
		addHouseTypeFilters(sql, parameters, housing);

		if (Boolean.TRUE.equals(housing.requirePriceData())) {
			sql.append(" and (wp.predicted_rent is not null or coalesce(hl.has_wolse_market, false) = true) ");
		}

		if (basic.monthlyRentMax() != null) {
			sql.append(" and wp.predicted_rent <= ? ");
			parameters.add(basic.monthlyRentMax());
		}

		if (basic.depositMax() != null) {
			sql.append(" and cast(wc.avg_adjusted_deposit as integer) <= ? ");
			parameters.add(basic.depositMax());
		}

		addMapReadyFilter(sql, parameters, ranking);

		return jdbcTemplate.query(sql.toString(), (resultSet, rowNum) -> mapRow(resultSet), parameters.toArray());
	}

	private void addTextFilter(StringBuilder sql, List<Object> parameters, String expression, String value) {
		if (hasText(value)) {
			sql.append(" and lower(").append(expression).append(") like ? ");
			parameters.add(likeValue(value));
		}
	}

	private void addAreaFilter(
		StringBuilder sql,
		List<Object> parameters,
		String expression,
		Double min,
		Double max
	) {
		if (min != null) {
			sql.append(" and ").append(expression).append(" >= ? ");
			parameters.add(BigDecimal.valueOf(min));
		}

		if (max != null) {
			sql.append(" and ").append(expression).append(" <= ? ");
			parameters.add(BigDecimal.valueOf(max));
		}
	}

	private void addRangeFilter(
		StringBuilder sql,
		List<Object> parameters,
		String expression,
		boolean enabled,
		Integer min,
		Integer max
	) {
		if (!enabled) {
			return;
		}

		if (min != null) {
			sql.append(" and ").append(expression).append(" >= ? ");
			parameters.add(min);
		}

		if (max != null) {
			sql.append(" and ").append(expression).append(" <= ? ");
			parameters.add(max);
		}
	}

	private void addMapBoundsFilter(
		StringBuilder sql,
		List<Object> parameters,
		RecommendationRequest.BasicConditions basic
	) {
		if (basic.boundSouthLat() == null
			|| basic.boundWestLng() == null
			|| basic.boundNorthLat() == null
			|| basic.boundEastLng() == null) {
			return;
		}

		double south = Math.min(basic.boundSouthLat(), basic.boundNorthLat());
		double north = Math.max(basic.boundSouthLat(), basic.boundNorthLat());
		double west = Math.min(basic.boundWestLng(), basic.boundEastLng());
		double east = Math.max(basic.boundWestLng(), basic.boundEastLng());

		sql.append(" and hb.latitude is not null and hb.longitude is not null ");
		sql.append(" and hb.latitude between ? and ? ");
		sql.append(" and hb.longitude between ? and ? ");
		parameters.add(BigDecimal.valueOf(south));
		parameters.add(BigDecimal.valueOf(north));
		parameters.add(BigDecimal.valueOf(west));
		parameters.add(BigDecimal.valueOf(east));
	}

	private void addLocationFilters(
		StringBuilder sql,
		List<Object> parameters,
		RecommendationRequest.BasicConditions basic
	) {
		if (hasText(basic.district())) {
			sql.append(" and lower(hb.address) like ? ");
			parameters.add(likeValue(basic.district()));
		}

		if (hasText(basic.neighborhood())) {
			sql.append(" and lower(hb.address) like ? ");
			parameters.add(likeValue(basic.neighborhood()));
		}
	}

	private void addAreaFilters(
		StringBuilder sql,
		List<Object> parameters,
		RecommendationRequest.HousingConditions housing
	) {
		if (housing.areaMin() != null) {
			sql.append(" and hl.exclusive_area >= ? ");
			parameters.add(BigDecimal.valueOf(housing.areaMin()));
		}

		if (housing.areaMax() != null) {
			sql.append(" and hl.exclusive_area <= ? ");
			parameters.add(BigDecimal.valueOf(housing.areaMax()));
		}
	}

	private void addBuildYearFilters(
		StringBuilder sql,
		List<Object> parameters,
		RecommendationRequest.HousingConditions housing
	) {
		if ("custom".equalsIgnoreCase(housing.agePreference()) && housing.buildYearMin() != null) {
			sql.append(" and coalesce(hb.build_year, jp.build_year) >= ? ");
			parameters.add(housing.buildYearMin());
		}

		if ("custom".equalsIgnoreCase(housing.agePreference()) && housing.buildYearMax() != null) {
			sql.append(" and coalesce(hb.build_year, jp.build_year) <= ? ");
			parameters.add(housing.buildYearMax());
		}
	}

	private void addFloorFilters(
		StringBuilder sql,
		List<Object> parameters,
		RecommendationRequest.HousingConditions housing
	) {
		if ("custom".equalsIgnoreCase(housing.floorPreference()) && housing.floorMin() != null) {
			sql.append(" and hl.floor_number >= ? ");
			parameters.add(housing.floorMin());
		}

		if ("custom".equalsIgnoreCase(housing.floorPreference()) && housing.floorMax() != null) {
			sql.append(" and hl.floor_number <= ? ");
			parameters.add(housing.floorMax());
		}
	}

	private void addComplexScaleFilters(
		StringBuilder sql,
		List<Object> parameters,
		RecommendationRequest.HousingConditions housing
	) {
		if ("small".equalsIgnoreCase(housing.complexScale())) {
			sql.append(" and coalesce(hb.household_count, 0) between 1 and 9 ");
		} else if ("medium".equalsIgnoreCase(housing.complexScale())) {
			sql.append(" and coalesce(hb.household_count, 0) between 10 and 29 ");
		} else if ("large".equalsIgnoreCase(housing.complexScale())) {
			sql.append(" and coalesce(hb.household_count, 0) >= 30 ");
		}
	}

	private void addHouseTypeFilters(
		StringBuilder sql,
		List<Object> parameters,
		RecommendationRequest.HousingConditions housing
	) {
		if ("apartment".equalsIgnoreCase(housing.houseType())) {
			sql.append(" and hb.usage_code = ? ");
			parameters.add("02000");
		} else if ("office".equalsIgnoreCase(housing.houseType())) {
			sql.append(" and hb.usage_name like ? ");
			parameters.add("%업무시설%");
		} else if ("mixed".equalsIgnoreCase(housing.houseType())) {
			sql.append(" and hb.usage_name like ? ");
			parameters.add("%근린생활시설%");
		}
	}

	private void addMarketDataFilters(
		StringBuilder sql,
		List<Object> parameters,
		RecommendationRequest.BasicConditions basic,
		RecommendationRequest.HousingConditions housing
	) {
		if (!Boolean.TRUE.equals(housing.requirePriceData())) {
			return;
		}

		if (isJeonse(basic.contractType())) {
			sql.append(" and (coalesce(hl.has_jeonse_market, false) = true or jp.predicted_deposit is not null) ");
		} else {
			sql.append(" and (coalesce(hl.has_wolse_market, false) = true or wp.predicted_rent is not null) ");
		}
	}

	private void addBudgetFilters(
		StringBuilder sql,
		List<Object> parameters,
		RecommendationRequest.BasicConditions basic
	) {
		if (isJeonse(basic.contractType())) {
			if (basic.budgetMin() != null) {
				sql.append(" and jp.predicted_deposit >= ? ");
				parameters.add(basic.budgetMin());
			}

			if (basic.budgetMax() != null) {
				sql.append(" and jp.predicted_deposit <= ? ");
				parameters.add(basic.budgetMax());
			}
		} else {
			if (basic.monthlyRentMax() != null) {
				sql.append(" and wp.predicted_rent <= ? ");
				parameters.add(basic.monthlyRentMax());
			}

			if (basic.depositMax() != null) {
				sql.append(" and cast(wc.avg_adjusted_deposit as integer) <= ? ");
				parameters.add(basic.depositMax());
			}
		}
	}

	private void addMapReadyFilter(
		StringBuilder sql,
		List<Object> parameters,
		RecommendationRequest.RankingConditions ranking
	) {
		if (Boolean.TRUE.equals(ranking.showOnlyMapReady())) {
			sql.append(" and hb.latitude is not null and hb.longitude is not null ");
		}
	}

	private SearchCandidateRow mapRow(ResultSet resultSet) throws SQLException {
		return new SearchCandidateRow(
			resultSet.getString("pnu_code"),
			resultSet.getString("pk_code1"),
			resultSet.getString("pk_code2"),
			resultSet.getString("address"),
			resultSet.getString("building_name"),
			resultSet.getString("dong_name"),
			resultSet.getString("ho_name"),
			resultSet.getString("usage_name"),
			resultSet.getBigDecimal("latitude"),
			resultSet.getBigDecimal("longitude"),
			resultSet.getBigDecimal("exclusive_area"),
			getInteger(resultSet, "floor_number"),
			getInteger(resultSet, "build_year"),
			getInteger(resultSet, "household_count"),
			getInteger(resultSet, "predicted_deposit"),
			getInteger(resultSet, "predicted_rent"),
			getInteger(resultSet, "reference_deposit"),
			getInteger(resultSet, "reference_rent"),
			getInteger(resultSet, "reference_wolse_deposit"),
			resultSet.getObject("has_jeonse_market", Boolean.class),
			resultSet.getObject("has_wolse_market", Boolean.class)
		);
	}

	private RecommendationSearchResponse.Candidate toCandidate(
		SearchCandidateRow row,
		RecommendationRequest.BasicConditions basic,
		RecommendationRequest.HousingConditions housing,
		RecommendationRequest.RankingConditions ranking
	) {
		List<String> reasons = new ArrayList<>();
		int score = 0;

		score += locationScore(row, basic, reasons);
		score += areaScore(row, housing, ranking, reasons);
		score += budgetScore(row, basic, ranking, reasons);
		score += ageScore(row, housing, ranking, reasons);
		score += floorScore(row, housing, reasons);
		score += marketScore(row, basic, housing, reasons);

		Integer referenceDeposit = isJeonse(basic.contractType())
			? row.referenceDeposit()
			: row.referenceWolseDeposit();

		return new RecommendationSearchResponse.Candidate(
			row.pnuCode(),
			row.pkCode1(),
			row.pkCode2(),
			row.address(),
			row.buildingName(),
			row.dongName(),
			row.hoName(),
			row.usageName(),
			row.latitude(),
			row.longitude(),
			row.exclusiveArea(),
			row.floorNumber(),
			row.buildYear(),
			row.householdCount(),
			row.predictedDeposit(),
			row.predictedRent(),
			referenceDeposit,
			row.referenceRent(),
			score,
			reasons
		);
	}

	private int locationScore(
		SearchCandidateRow row,
		RecommendationRequest.BasicConditions basic,
		List<String> reasons
	) {
		int score = 0;
		String address = lower(row.address());

		if (hasText(basic.district()) && address.contains(lower(basic.district()))) {
			score += 12;
			reasons.add("희망 지역구와 일치");
		}

		if (hasText(basic.neighborhood()) && address.contains(lower(basic.neighborhood()))) {
			score += 14;
			reasons.add("희망 동네와 일치");
		}

		return score;
	}

	private int areaScore(
		SearchCandidateRow row,
		RecommendationRequest.HousingConditions housing,
		RecommendationRequest.RankingConditions ranking,
		List<String> reasons
	) {
		if (row.exclusiveArea() == null) {
			return 0;
		}

		double weight = "space".equalsIgnoreCase(ranking.rankingStyle()) ? 1.5 : 1.0;
		double desiredMidpoint = midpoint(housing.areaMin(), housing.areaMax());
		if (desiredMidpoint <= 0) {
			return 0;
		}

		double actual = row.exclusiveArea().doubleValue();
		double distanceRatio = Math.abs(actual - desiredMidpoint) / Math.max(desiredMidpoint, 1.0);
		int score = (int) Math.max(0, Math.round((24 - (distanceRatio * 24)) * weight));

		if (score > 0) {
			reasons.add("희망 면적과 비슷함");
		}

		return score;
	}

	private int budgetScore(
		SearchCandidateRow row,
		RecommendationRequest.BasicConditions basic,
		RecommendationRequest.RankingConditions ranking,
		List<String> reasons
	) {
		double weight = "budget".equalsIgnoreCase(ranking.rankingStyle()) ? 1.6 : 1.0;

		if (isJeonse(basic.contractType())) {
			if (row.predictedDeposit() == null || basic.budgetMax() == null) {
				return 0;
			}

			double ratio = row.predictedDeposit() / (double) basic.budgetMax();
			int score = (int) Math.max(0, Math.round((28 - Math.max(0, ratio - 0.5) * 24) * weight));
			if (score > 0) {
				reasons.add("전세금이 예산에 맞음");
			}
			return score;
		}

		if (row.predictedRent() == null || basic.monthlyRentMax() == null) {
			return 0;
		}

		double ratio = row.predictedRent() / (double) basic.monthlyRentMax();
		int score = (int) Math.max(0, Math.round((24 - Math.max(0, ratio - 0.5) * 20) * weight));
		if (score > 0) {
			reasons.add("월세가 예산에 맞음");
		}

		if (basic.depositMax() != null && row.referenceWolseDeposit() != null && row.referenceWolseDeposit() <= basic.depositMax()) {
			score += 8;
			reasons.add("보증금 추정값이 예산에 맞음");
		}

		return score;
	}

	private int ageScore(
		SearchCandidateRow row,
		RecommendationRequest.HousingConditions housing,
		RecommendationRequest.RankingConditions ranking,
		List<String> reasons
	) {
		if (row.buildYear() == null) {
			return 0;
		}

		int score = 0;
		if ("newer".equalsIgnoreCase(housing.agePreference())) {
			int base = Math.max(0, row.buildYear() - 1990);
			score = Math.min(16, base / 2);
			if ("newer".equalsIgnoreCase(ranking.rankingStyle())) {
				score = (int) Math.round(score * 1.5);
			}
			if (score > 0) {
				reasons.add("신축 선호 조건에 가까움");
			}
		}

		if ("custom".equalsIgnoreCase(housing.agePreference())
			&& housing.buildYearMin() != null
			&& row.buildYear() >= housing.buildYearMin()) {
			score += 10;
			reasons.add("건축연도가 입력 범위에 포함됨");
		}

		return score;
	}

	private int floorScore(
		SearchCandidateRow row,
		RecommendationRequest.HousingConditions housing,
		List<String> reasons
	) {
		if (row.floorNumber() == null) {
			return 0;
		}

		String preference = housing.floorPreference();
		int floor = row.floorNumber();

		if ("low".equalsIgnoreCase(preference) && floor >= 1 && floor <= 3) {
			reasons.add("선호한 저층 조건에 맞음");
			return 10;
		}

		if ("middle".equalsIgnoreCase(preference) && floor >= 4 && floor <= 8) {
			reasons.add("선호한 중층 조건에 맞음");
			return 10;
		}

		if ("high".equalsIgnoreCase(preference) && floor >= 9) {
			reasons.add("선호한 고층 조건에 맞음");
			return 10;
		}

		if ("custom".equalsIgnoreCase(preference)
			&& housing.floorMin() != null
			&& housing.floorMax() != null
			&& floor >= housing.floorMin()
			&& floor <= housing.floorMax()) {
			reasons.add("층수가 입력 범위에 포함됨");
			return 10;
		}

		return 0;
	}

	private int marketScore(
		SearchCandidateRow row,
		RecommendationRequest.BasicConditions basic,
		RecommendationRequest.HousingConditions housing,
		List<String> reasons
	) {
		if (!Boolean.TRUE.equals(housing.requirePriceData())) {
			return 0;
		}

		if (isJeonse(basic.contractType())) {
			if (Boolean.TRUE.equals(row.hasJeonseMarket()) || row.predictedDeposit() != null) {
				reasons.add("전세 시세 정보가 있음");
				return 12;
			}
			return 0;
		}

		if (Boolean.TRUE.equals(row.hasWolseMarket()) || row.predictedRent() != null) {
			reasons.add("월세 시세 정보가 있음");
			return 12;
		}

		return 0;
	}

	private List<String> buildNotes(RecommendationRequest request, boolean emptyResult) {
		List<String> notes = new ArrayList<>();

		if (request.ranking() != null && "transport".equalsIgnoreCase(request.ranking().rankingStyle())) {
			notes.add("교통 우선 추천은 아직 POI 데이터와 연결되지 않아 기본 점수 방식으로 계산했습니다.");
		}

		if (request.lifestyle() != null) {
			notes.add("생활 조건 중요도는 입력받고 있지만, 아직 외부 POI나 공공데이터와 연결되지는 않았습니다.");
		}

		if (emptyResult) {
			notes.add("현재 조건에 맞는 후보가 없습니다. 예산이나 면적 범위를 조금 넓혀보세요.");
		}

		return notes;
	}

	private RecommendationRequest.BasicConditions defaultBasic(RecommendationRequest.BasicConditions basic) {
		if (basic != null) {
			return basic;
		}

		return new RecommendationRequest.BasicConditions(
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
			null,
			null,
			null,
			null
		);
	}

	private RecommendationRequest.HousingConditions defaultHousing(RecommendationRequest.HousingConditions housing) {
		if (housing != null) {
			return housing;
		}

		return new RecommendationRequest.HousingConditions(null, null, "any", null, null, "any", null, null, "any", "all", false);
	}

	private RecommendationRequest.RankingConditions defaultRanking(RecommendationRequest.RankingConditions ranking) {
		if (ranking != null) {
			return ranking;
		}

		return new RecommendationRequest.RankingConditions("balanced", 20, false);
	}

	private boolean isJeonse(String contractType) {
		return !"wolse".equalsIgnoreCase(contractType);
	}

	private boolean hasText(String value) {
		return value != null && !value.isBlank();
	}

	private String likeValue(String value) {
		return "%" + lower(value) + "%";
	}

	private String lower(String value) {
		return value == null ? "" : value.toLowerCase(Locale.ROOT);
	}

	private double midpoint(Double min, Double max) {
		if (min == null && max == null) {
			return 0;
		}

		if (min == null) {
			return max;
		}

		if (max == null) {
			return min;
		}

		return (min + max) / 2.0;
	}

	private int limitSize(Integer resultCount) {
		if (resultCount == null || resultCount <= 0) {
			return 20;
		}

		return Math.min(resultCount, 50);
	}

	private Integer getInteger(ResultSet resultSet, String columnName) throws SQLException {
		int value = resultSet.getInt(columnName);
		return resultSet.wasNull() ? null : value;
	}

	private record SearchCandidateRow(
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
		Integer referenceWolseDeposit,
		Boolean hasJeonseMarket,
		Boolean hasWolseMarket
	) {
	}
}
