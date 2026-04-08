package com.juteak.backend.recommendation.persistence.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Raw storage model for predicted wolse prices.
 * It will later feed affordability filters and ranking calculations.
 */
@Entity
@Table(name = "wolse_prediction")
public class WolsePredictionEntity {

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

	@Column(name = "address")
	private String address;

	@Column(name = "sreg", length = 16)
	private String sreg;

	@Column(name = "seub", length = 16)
	private String seub;

	@Column(name = "daeji", length = 16)
	private String daeji;

	@Column(name = "bunji1", length = 16)
	private String bunji1;

	@Column(name = "bunji2", length = 16)
	private String bunji2;

	@Column(name = "building_name")
	private String buildingName;

	@Column(name = "dong_name")
	private String dongName;

	@Column(name = "ho_name", length = 64)
	private String hoName;

	@Column(name = "predicted_rent_per_area", precision = 18, scale = 4)
	private BigDecimal predictedRentPerArea;

	@Column(name = "predicted_rent")
	private Integer predictedRent;

	protected WolsePredictionEntity() {
	}
}
