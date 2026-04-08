package com.juteak.backend.recommendation.api.dto;

import java.util.List;

/**
 * Describes how each CSV dataset should land in the database.
 * This gives the project a concrete import target before the importer itself exists.
 */
public record DatasetSchemaResponse(
	String overview,
	List<DatasetTable> datasets
) {

	public record DatasetTable(
		String datasetKey,
		String sourceRole,
		String targetTable,
		List<String> joinKeys,
		List<String> indexedColumns,
		List<String> importantColumns,
		String importStrategy
	) {
	}
}
