package com.juteak.backend.recommendation.persistence.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Raw storage model for wolse case data.
 * It preserves both original and adjusted rent-related values from the source CSV.
 */
@Entity
@Table(name = "wolse_case")
public class WolseCaseEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "pnu_code", nullable = false, length = 32)
	private String pnuCode;

	@Column(name = "key_month", length = 16)
	private String keyMonth;

	@Column(name = "pk_code1", length = 64)
	private String pkCode1;

	@Column(name = "pk_code2", length = 64)
	private String pkCode2;

	@Column(name = "subject_address")
	private String subjectAddress;

	@Column(name = "case_number", length = 32)
	private String caseNumber;

	@Column(name = "subject_exclusive_area", precision = 18, scale = 3)
	private BigDecimal subjectExclusiveArea;

	@Column(name = "sample_address")
	private String sampleAddress;

	@Column(name = "sample_bunji1", length = 16)
	private String sampleBunji1;

	@Column(name = "sample_bunji2", length = 16)
	private String sampleBunji2;

	@Column(name = "sample_building_name")
	private String sampleBuildingName;

	@Column(name = "sample_month", length = 16)
	private String sampleMonth;

	@Column(name = "sample_deposit")
	private Integer sampleDeposit;

	@Column(name = "sample_rent")
	private Integer sampleRent;

	@Column(name = "adjusted_deposit")
	private Integer adjustedDeposit;

	@Column(name = "adjusted_rent")
	private Integer adjustedRent;

	@Column(name = "sample_build_year")
	private Integer sampleBuildYear;

	@Column(name = "sample_exclusive_area", precision = 18, scale = 3)
	private BigDecimal sampleExclusiveArea;

	@Column(name = "sample_floor")
	private Integer sampleFloor;

	protected WolseCaseEntity() {
	}
}
