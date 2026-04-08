package com.juteak.backend.recommendation.persistence.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Raw storage model for the housing basic CSV.
 * The goal is to keep columns close to the source file so bulk import stays predictable.
 */
@Entity
@Table(name = "house_basic")
public class HouseBasicEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "pnu_code", nullable = false, length = 32)
	private String pnuCode;

	@Column(name = "key_month", length = 16)
	private String keyMonth;

	@Column(name = "pk_code1", length = 64)
	private String pkCode1;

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

	@Column(name = "longitude", precision = 18, scale = 12)
	private BigDecimal longitude;

	@Column(name = "latitude", precision = 18, scale = 12)
	private BigDecimal latitude;

	@Column(name = "building_name")
	private String buildingName;

	@Column(name = "dong_name")
	private String dongName;

	@Column(name = "usage_code", length = 32)
	private String usageCode;

	@Column(name = "usage_name", length = 128)
	private String usageName;

	@Column(name = "lot_area", precision = 18, scale = 3)
	private BigDecimal lotArea;

	@Column(name = "building_area", precision = 18, scale = 3)
	private BigDecimal buildingArea;

	@Column(name = "building_coverage_ratio", precision = 18, scale = 3)
	private BigDecimal buildingCoverageRatio;

	@Column(name = "gross_floor_area", precision = 18, scale = 3)
	private BigDecimal grossFloorArea;

	@Column(name = "above_ground_area", precision = 18, scale = 3)
	private BigDecimal aboveGroundArea;

	@Column(name = "floor_area_ratio", precision = 18, scale = 3)
	private BigDecimal floorAreaRatio;

	@Column(name = "building_height", precision = 18, scale = 3)
	private BigDecimal buildingHeight;

	@Column(name = "above_ground_floor_count")
	private Integer aboveGroundFloorCount;

	@Column(name = "below_ground_floor_count")
	private Integer belowGroundFloorCount;

	@Column(name = "household_count")
	private Integer householdCount;

	@Column(name = "approval_date", length = 16)
	private String approvalDate;

	@Column(name = "build_year")
	private Integer buildYear;

	@Column(name = "district_unit")
	private String districtUnit;

	@Column(name = "jeonse_market_household_count")
	private Integer jeonseMarketHouseholdCount;

	@Column(name = "wolse_market_household_count")
	private Integer wolseMarketHouseholdCount;

	protected HouseBasicEntity() {
	}
}
