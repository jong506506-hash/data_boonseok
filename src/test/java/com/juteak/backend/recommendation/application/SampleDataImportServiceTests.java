package com.juteak.backend.recommendation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.juteak.backend.recommendation.api.dto.SampleImportResponse;

/**
 * Verifies that the current sample CSV files can really be loaded into the H2 schema.
 * The test is skipped automatically if the configured local files do not exist.
 */
@SpringBootTest
class SampleDataImportServiceTests {

	@Autowired
	private SampleDataImportService sampleDataImportService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Value("${app.import.sample.house-basic-path}")
	private String houseBasicPath;

	/**
	 * This covers the happy path for the current local sample data.
	 * If the source files are present, the import should load rows into all six tables.
	 */
	@Test
	void importAllLoadsConfiguredSampleFilesIntoDatabase() {
		Assumptions.assumeTrue(Files.exists(Path.of(houseBasicPath)));

		SampleImportResponse response = sampleDataImportService.importAll();

		assertThat(response.success()).isTrue();
		assertThat(response.datasets()).hasSize(6);
		assertThat(response.totalImportedRows()).isGreaterThan(0);
		assertThat(jdbcTemplate.queryForObject("select count(*) from house_basic", Integer.class)).isGreaterThan(0);
		assertThat(jdbcTemplate.queryForObject("select count(*) from house_layout", Integer.class)).isGreaterThan(0);
		assertThat(jdbcTemplate.queryForObject("select count(*) from jeonse_case", Integer.class)).isGreaterThan(0);
		assertThat(jdbcTemplate.queryForObject("select count(*) from jeonse_prediction", Integer.class)).isGreaterThan(0);
		assertThat(jdbcTemplate.queryForObject("select count(*) from wolse_case", Integer.class)).isGreaterThan(0);
		assertThat(jdbcTemplate.queryForObject("select count(*) from wolse_prediction", Integer.class)).isGreaterThan(0);
	}
}
