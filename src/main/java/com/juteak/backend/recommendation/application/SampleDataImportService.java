package com.juteak.backend.recommendation.application;

import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.juteak.backend.recommendation.api.dto.SampleImportResponse;

/**
 * Imports the six sample CSV files into the current relational schema.
 * The importer intentionally stays close to the raw columns so later migration
 * to a larger database remains straightforward.
 */
@Service
public class SampleDataImportService {

	private static final Pattern HEADER_CODE_PATTERN = Pattern.compile("\\(([A-Z0-9_]+)\\)\\s*$");

	private final JdbcTemplate jdbcTemplate;
	private final Charset importCharset;
	private final SampleImportPaths sampleImportPaths;

	public SampleDataImportService(
		JdbcTemplate jdbcTemplate,
		@Value("${app.import.charset:MS949}") String importCharsetName,
		@Value("${app.import.sample.house-basic-path}") String houseBasicPath,
		@Value("${app.import.sample.house-layout-path}") String houseLayoutPath,
		@Value("${app.import.sample.jeonse-case-path}") String jeonseCasePath,
		@Value("${app.import.sample.jeonse-prediction-path}") String jeonsePredictionPath,
		@Value("${app.import.sample.wolse-case-path}") String wolseCasePath,
		@Value("${app.import.sample.wolse-prediction-path}") String wolsePredictionPath
	) {
		this.jdbcTemplate = jdbcTemplate;
		this.importCharset = Charset.forName(importCharsetName);
		this.sampleImportPaths = new SampleImportPaths(
			Path.of(houseBasicPath),
			Path.of(houseLayoutPath),
			Path.of(jeonseCasePath),
			Path.of(jeonsePredictionPath),
			Path.of(wolseCasePath),
			Path.of(wolsePredictionPath)
		);
	}

	/**
	 * Clears and reloads all six sample datasets in one transaction.
	 * This is useful during early development because we can re-import quickly after schema changes.
	 */
	@Transactional
	public SampleImportResponse importAll() {
		List<SampleImportResponse.DatasetImportResult> results = new ArrayList<>();
		int totalImportedRows = 0;

		clearTables();

		results.add(importHouseBasic());
		results.add(importHouseLayout());
		results.add(importJeonseCase());
		results.add(importJeonsePrediction());
		results.add(importWolseCase());
		results.add(importWolsePrediction());

		for (SampleImportResponse.DatasetImportResult result : results) {
			totalImportedRows += result.importedRows();
		}

		return new SampleImportResponse(true, totalImportedRows, results);
	}

	private void clearTables() {
		// Clear detail tables first even though we do not use foreign keys yet.
		jdbcTemplate.update("delete from wolse_prediction");
		jdbcTemplate.update("delete from wolse_case");
		jdbcTemplate.update("delete from jeonse_prediction");
		jdbcTemplate.update("delete from jeonse_case");
		jdbcTemplate.update("delete from house_layout");
		jdbcTemplate.update("delete from house_basic");
	}

	private SampleImportResponse.DatasetImportResult importHouseBasic() {
		Path path = sampleImportPaths.houseBasicPath();
		List<Map<String, String>> rows = readRows(path);
		String sql = """
			insert into house_basic (
				pnu_code, key_month, pk_code1, address, sreg, seub, daeji, bunji1, bunji2,
				longitude, latitude, building_name, dong_name, usage_code, usage_name, lot_area,
				building_area, building_coverage_ratio, gross_floor_area, above_ground_area,
				floor_area_ratio, building_height, above_ground_floor_count, below_ground_floor_count,
				household_count, approval_date, build_year, district_unit,
				jeonse_market_household_count, wolse_market_household_count
			) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			""";

		jdbcTemplate.batchUpdate(sql, new MapBatchSetter(rows) {
			@Override
			public void setValues(PreparedStatement ps, int index) throws SQLException {
				Map<String, String> row = row(index);
				ps.setString(1, text(row, "PNU"));
				ps.setString(2, text(row, "KEYMONTH"));
				ps.setString(3, text(row, "PKCODE1"));
				ps.setString(4, text(row, "ADDRESS"));
				ps.setString(5, text(row, "SREG"));
				ps.setString(6, text(row, "SEUB"));
				ps.setString(7, text(row, "DAEJI"));
				ps.setString(8, text(row, "BUNJI1"));
				ps.setString(9, text(row, "BUNJI2"));
				ps.setBigDecimal(10, decimal(row, "LNG"));
				ps.setBigDecimal(11, decimal(row, "LAT"));
				ps.setString(12, text(row, "BLDNAME"));
				ps.setString(13, text(row, "DONGNAME"));
				ps.setString(14, text(row, "JYONGDO_CODE"));
				ps.setString(15, text(row, "JYONGDO"));
				ps.setBigDecimal(16, decimal(row, "DJAREA"));
				ps.setBigDecimal(17, decimal(row, "GCAREA"));
				ps.setBigDecimal(18, decimal(row, "GPRATE"));
				ps.setBigDecimal(19, decimal(row, "YAREA"));
				ps.setBigDecimal(20, decimal(row, "JSYAREA"));
				ps.setBigDecimal(21, decimal(row, "YJRATE"));
				ps.setBigDecimal(22, decimal(row, "HIGH"));
				ps.setObject(23, integer(row, "JSFLOOR"));
				ps.setObject(24, integer(row, "JHFLOOR"));
				ps.setObject(25, integer(row, "SEDECNT"));
				ps.setString(26, text(row, "SYDATE"));
				ps.setObject(27, integer(row, "BUILDYEAR"));
				ps.setString(28, text(row, "JYJG"));
				ps.setObject(29, integer(row, "HO_COUNT1"));
				ps.setObject(30, integer(row, "HO_COUNT2"));
			}
		});

		return success("housing_basic_sample_csv", path, "house_basic", rows.size());
	}

	private SampleImportResponse.DatasetImportResult importHouseLayout() {
		Path path = sampleImportPaths.houseLayoutPath();
		List<Map<String, String>> rows = readRows(path);
		String sql = """
			insert into house_layout (
				pnu_code, key_month, pk_code1, pk_code2, address, sreg, seub, daeji, bunji1, bunji2,
				building_name, dong_name, floor_type, floor_number, ho_name, structure_name,
				roof_name, exclusive_area, common_area, has_jeonse_market, has_wolse_market
			) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			""";

		jdbcTemplate.batchUpdate(sql, new MapBatchSetter(rows) {
			@Override
			public void setValues(PreparedStatement ps, int index) throws SQLException {
				Map<String, String> row = row(index);
				ps.setString(1, text(row, "PNU"));
				ps.setString(2, text(row, "KEYMONTH"));
				ps.setString(3, text(row, "PKCODE1"));
				ps.setString(4, text(row, "PKCODE2"));
				ps.setString(5, text(row, "ADDRESS"));
				ps.setString(6, text(row, "SREG"));
				ps.setString(7, text(row, "SEUB"));
				ps.setString(8, text(row, "DAEJI"));
				ps.setString(9, text(row, "BUNJI1"));
				ps.setString(10, text(row, "BUNJI2"));
				ps.setString(11, text(row, "BLDNAME"));
				ps.setString(12, text(row, "DONGNAME"));
				ps.setObject(13, integer(row, "FLOORTYPE"));
				ps.setObject(14, integer(row, "FLOORNUMBER"));
				ps.setString(15, text(row, "HONAME"));
				ps.setString(16, text(row, "GUJONAME"));
				ps.setString(17, text(row, "ROOFNAME"));
				ps.setBigDecimal(18, decimal(row, "JYAREA"));
				ps.setBigDecimal(19, decimal(row, "GYAREA"));
				ps.setObject(20, bool(row, "HAVE_SISE1"));
				ps.setObject(21, bool(row, "HAVE_SISE2"));
			}
		});

		return success("housing_layout_sample_csv", path, "house_layout", rows.size());
	}

	private SampleImportResponse.DatasetImportResult importJeonseCase() {
		Path path = sampleImportPaths.jeonseCasePath();
		List<Map<String, String>> rows = readRows(path);
		String sql = """
			insert into jeonse_case (
				pnu_code, key_month, pk_code1, pk_code2, case_number, subject_address,
				subject_exclusive_area, sample_address, sample_bunji1, sample_bunji2,
				sample_building_name, sample_month, sample_value, sample_build_year,
				sample_exclusive_area, sample_floor, sample_distance, sample_score
			) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			""";

		jdbcTemplate.batchUpdate(sql, new MapBatchSetter(rows) {
			@Override
			public void setValues(PreparedStatement ps, int index) throws SQLException {
				Map<String, String> row = row(index);
				ps.setString(1, text(row, "PNU"));
				ps.setString(2, text(row, "KEYMONTH"));
				ps.setString(3, text(row, "PKCODE1"));
				ps.setString(4, text(row, "PKCODE2"));
				ps.setString(5, text(row, "SRNUM"));
				ps.setString(6, text(row, "ADDRESS"));
				ps.setBigDecimal(7, decimal(row, "BON_JYAREA"));
				ps.setString(8, text(row, "SAMPLE_ADDRESS"));
				ps.setString(9, text(row, "SAMPLE_BUNJI1"));
				ps.setString(10, text(row, "SAMPLE_BUNJI2"));
				ps.setString(11, text(row, "SAMPLE_BLDNAME"));
				ps.setString(12, text(row, "SAMPLE_MONTH"));
				ps.setObject(13, integer(row, "SAMPLE_VALUE"));
				ps.setObject(14, integer(row, "SAMPLE_BUILDYEAR"));
				ps.setBigDecimal(15, decimal(row, "SAMPLE_JYAREA"));
				ps.setObject(16, integer(row, "SAMPLE_FLOOR"));
				ps.setObject(17, integer(row, "SAMPLE_DISTANCE"));
				ps.setBigDecimal(18, decimal(row, "SAMPLE_SCORE"));
			}
		});

		return success("jeonse_case_sample_csv", path, "jeonse_case", rows.size());
	}

	private SampleImportResponse.DatasetImportResult importJeonsePrediction() {
		Path path = sampleImportPaths.jeonsePredictionPath();
		List<Map<String, String>> rows = readRows(path);
		String sql = """
			insert into jeonse_prediction (
				pnu_code, key_month, pk_code1, pk_code2, address, sreg, seub, daeji, bunji1, bunji2,
				building_name, dong_name, ho_name, build_year, subject_case_count, nearby_case_count,
				predicted_deposit_per_area, predicted_deposit
			) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			""";

		jdbcTemplate.batchUpdate(sql, new MapBatchSetter(rows) {
			@Override
			public void setValues(PreparedStatement ps, int index) throws SQLException {
				Map<String, String> row = row(index);
				ps.setString(1, text(row, "PNU"));
				ps.setString(2, text(row, "KEYMONTH"));
				ps.setString(3, text(row, "PKCODE1"));
				ps.setString(4, text(row, "PKCODE2"));
				ps.setString(5, text(row, "ADDRESS"));
				ps.setString(6, text(row, "SREG"));
				ps.setString(7, text(row, "SEUB"));
				ps.setString(8, text(row, "DAEJI"));
				ps.setString(9, text(row, "BUNJI1"));
				ps.setString(10, text(row, "BUNJI2"));
				ps.setString(11, text(row, "BLDNAME"));
				ps.setString(12, text(row, "DONGNAME"));
				ps.setString(13, text(row, "HONAME"));
				ps.setObject(14, integer(row, "BLDCONYEAR"));
				ps.setObject(15, integer(row, "PRED_BON_CNT"));
				ps.setObject(16, integer(row, "PRED_SARE_CNT"));
				ps.setBigDecimal(17, decimal(row, "DEPO_AREA_PRED"));
				ps.setObject(18, integer(row, "DEPO_PRED"));
			}
		});

		return success("jeonse_prediction_sample_csv", path, "jeonse_prediction", rows.size());
	}

	private SampleImportResponse.DatasetImportResult importWolseCase() {
		Path path = sampleImportPaths.wolseCasePath();
		List<Map<String, String>> rows = readRows(path);
		String sql = """
			insert into wolse_case (
				pnu_code, key_month, pk_code1, pk_code2, subject_address, case_number,
				subject_exclusive_area, sample_address, sample_bunji1, sample_bunji2,
				sample_building_name, sample_month, sample_deposit, sample_rent,
				adjusted_deposit, adjusted_rent, sample_build_year, sample_exclusive_area, sample_floor
			) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			""";

		jdbcTemplate.batchUpdate(sql, new MapBatchSetter(rows) {
			@Override
			public void setValues(PreparedStatement ps, int index) throws SQLException {
				Map<String, String> row = row(index);
				ps.setString(1, text(row, "PNU"));
				ps.setString(2, text(row, "KEYMONTH"));
				ps.setString(3, text(row, "PKCODE1"));
				ps.setString(4, text(row, "PKCODE2"));
				ps.setString(5, text(row, "ADDRESS"));
				ps.setString(6, text(row, "SRNUM"));
				ps.setBigDecimal(7, decimal(row, "BON_HO_AREA"));
				ps.setString(8, text(row, "SR_ADDRESS"));
				ps.setString(9, text(row, "SR_BUN1"));
				ps.setString(10, text(row, "SR_BUN2"));
				ps.setString(11, text(row, "SR_BLDNAME"));
				ps.setString(12, text(row, "SR_YYYYMM"));
				ps.setObject(13, integer(row, "SR_DEPOSIT"));
				ps.setObject(14, integer(row, "SR_RENT"));
				ps.setObject(15, integer(row, "SR_MOD_DEPO"));
				ps.setObject(16, integer(row, "SR_MOD_RENT"));
				ps.setObject(17, integer(row, "SR_CON_YEAR"));
				ps.setBigDecimal(18, decimal(row, "SR_AREA"));
				ps.setObject(19, integer(row, "SR_FLOOR"));
			}
		});

		return success("wolse_case_sample_csv", path, "wolse_case", rows.size());
	}

	private SampleImportResponse.DatasetImportResult importWolsePrediction() {
		Path path = sampleImportPaths.wolsePredictionPath();
		List<Map<String, String>> rows = readRows(path);
		String sql = """
			insert into wolse_prediction (
				pnu_code, key_month, pk_code1, pk_code2, address, sreg, seub, daeji, bunji1, bunji2,
				building_name, dong_name, ho_name, predicted_rent_per_area, predicted_rent
			) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			""";

		jdbcTemplate.batchUpdate(sql, new MapBatchSetter(rows) {
			@Override
			public void setValues(PreparedStatement ps, int index) throws SQLException {
				Map<String, String> row = row(index);
				ps.setString(1, text(row, "PNU"));
				ps.setString(2, text(row, "KEYMONTH"));
				ps.setString(3, text(row, "PKCODE1"));
				ps.setString(4, text(row, "PKCODE2"));
				ps.setString(5, text(row, "ADDRESS"));
				ps.setString(6, text(row, "SREG"));
				ps.setString(7, text(row, "SEUB"));
				ps.setString(8, text(row, "DAEJI"));
				ps.setString(9, text(row, "BUNJI1"));
				ps.setString(10, text(row, "BUNJI2"));
				ps.setString(11, text(row, "BLDNAME"));
				ps.setString(12, text(row, "DONGNAME"));
				ps.setString(13, text(row, "HONAME"));
				ps.setBigDecimal(14, decimal(row, "AREA_PRED_RENT"));
				ps.setObject(15, integer(row, "PRED_RENT"));
			}
		});

		return success("wolse_prediction_sample_csv", path, "wolse_prediction", rows.size());
	}

	private List<Map<String, String>> readRows(Path path) {
		if (!Files.exists(path)) {
			throw new IllegalStateException("Sample CSV file not found: " + path);
		}

		try (Reader reader = Files.newBufferedReader(path, importCharset);
		     CSVParser parser = CSVFormat.DEFAULT.parse(reader)) {
			List<CSVRecord> records = parser.getRecords();
			if (records.isEmpty()) {
				return List.of();
			}

			List<String> headers = normalizeHeaders(records.get(0));
			List<Map<String, String>> rows = new ArrayList<>();

			for (int recordIndex = 1; recordIndex < records.size(); recordIndex++) {
				CSVRecord record = records.get(recordIndex);
				Map<String, String> row = new LinkedHashMap<>();

				for (int columnIndex = 0; columnIndex < headers.size() && columnIndex < record.size(); columnIndex++) {
					row.put(headers.get(columnIndex), record.get(columnIndex));
				}

				rows.add(row);
			}

			return rows;
		} catch (IOException exception) {
			throw new IllegalStateException("Failed to read CSV file: " + path, exception);
		}
	}

	private List<String> normalizeHeaders(CSVRecord headerRecord) {
		List<String> headers = new ArrayList<>();
		for (String rawHeader : headerRecord) {
			headers.add(normalizeHeader(rawHeader));
		}
		return headers;
	}

	private String normalizeHeader(String rawHeader) {
		String cleaned = rawHeader == null ? "" : rawHeader.trim();
		Matcher matcher = HEADER_CODE_PATTERN.matcher(cleaned);
		if (matcher.find()) {
			return matcher.group(1);
		}
		return cleaned.replaceAll("[^A-Za-z0-9_]", "_").toUpperCase();
	}

	private String text(Map<String, String> row, String key) {
		String value = row.getOrDefault(key, "").trim();
		return value.isEmpty() ? null : value;
	}

	private Integer integer(Map<String, String> row, String key) {
		String value = text(row, key);
		if (value == null) {
			return null;
		}

		try {
			return Integer.valueOf(value);
		} catch (NumberFormatException ignored) {
			BigDecimal fallback = decimalFromLooseString(value);
			return fallback == null ? null : fallback.intValue();
		}
	}

	private BigDecimal decimal(Map<String, String> row, String key) {
		String value = text(row, key);
		return decimalFromLooseString(value);
	}

	private Boolean bool(Map<String, String> row, String key) {
		String value = text(row, key);
		if (value == null) {
			return null;
		}
		return "1".equals(value) || "true".equalsIgnoreCase(value);
	}

	private BigDecimal decimalFromLooseString(String value) {
		if (value == null) {
			return null;
		}

		String trimmed = value.trim();
		if (trimmed.isEmpty()) {
			return null;
		}

		try {
			return new BigDecimal(trimmed);
		} catch (NumberFormatException ignored) {
			String normalized = trimmed
				.replace(",", "")
				.replaceAll("[^0-9.\\-]", "");

			if (normalized.isEmpty() || "-".equals(normalized) || ".".equals(normalized) || "-.".equals(normalized)) {
				return null;
			}

			try {
				return new BigDecimal(normalized);
			} catch (NumberFormatException ignoredAgain) {
				return null;
			}
		}
	}

	private SampleImportResponse.DatasetImportResult success(
		String datasetKey,
		Path sourcePath,
		String targetTable,
		int importedRows
	) {
		return new SampleImportResponse.DatasetImportResult(
			datasetKey,
			sourcePath.toString(),
			targetTable,
			importedRows,
			"success",
			"Imported into the in-memory H2 schema."
		);
	}

	/**
	 * Small helper that keeps row access and batch sizing logic in one place.
	 */
	private abstract static class MapBatchSetter implements BatchPreparedStatementSetter {

		private final List<Map<String, String>> rows;

		private MapBatchSetter(List<Map<String, String>> rows) {
			this.rows = rows;
		}

		@Override
		public int getBatchSize() {
			return rows.size();
		}

		protected Map<String, String> row(int index) {
			return rows.get(index);
		}
	}

	/**
	 * Groups the configured file locations so constructor parameters stay understandable.
	 */
	private record SampleImportPaths(
		Path houseBasicPath,
		Path houseLayoutPath,
		Path jeonseCasePath,
		Path jeonsePredictionPath,
		Path wolseCasePath,
		Path wolsePredictionPath
	) {
	}
}
