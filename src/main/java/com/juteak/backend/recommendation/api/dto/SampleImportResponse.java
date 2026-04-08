package com.juteak.backend.recommendation.api.dto;

import java.util.List;

/**
 * Summarizes one import run so we can quickly see what was loaded into the DB.
 */
public record SampleImportResponse(
	boolean success,
	int totalImportedRows,
	List<DatasetImportResult> datasets
) {

	/**
	 * One result row per dataset keeps failures easy to trace without digging through logs first.
	 */
	public record DatasetImportResult(
		String datasetKey,
		String sourcePath,
		String targetTable,
		int importedRows,
		String status,
		String message
	) {
	}
}
