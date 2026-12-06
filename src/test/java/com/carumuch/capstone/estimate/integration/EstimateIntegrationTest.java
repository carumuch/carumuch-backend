package com.carumuch.capstone.estimate.integration;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.carumuch.capstone.common.exception.CustomException;
import com.carumuch.capstone.common.exception.ForbiddenException;
import com.carumuch.capstone.common.exception.NotFoundException;
import com.carumuch.capstone.damage.domain.report.DamageReport;
import com.carumuch.capstone.damage.domain.report.DamageReportRepository;
import com.carumuch.capstone.damage.domain.report.RepairRegion;
import com.carumuch.capstone.damage.domain.vehicle.Vehicle;
import com.carumuch.capstone.damage.domain.vehicle.VehicleOwnershipType;
import com.carumuch.capstone.damage.domain.vehicle.VehicleRepository;
import com.carumuch.capstone.estimate.application.EstimateService;
import com.carumuch.capstone.estimate.domain.Estimate;
import com.carumuch.capstone.estimate.domain.EstimateRepository;
import com.carumuch.capstone.estimate.domain.EstimateStatus;
import com.carumuch.capstone.estimate.presentation.dto.request.EstimateScrollRequest;
import com.carumuch.capstone.estimate.presentation.dto.request.SearchEstimateRequest;
import com.carumuch.capstone.estimate.presentation.dto.response.EstimateDetailResponse;
import com.carumuch.capstone.estimate.presentation.dto.response.EstimateScrollResponse;
import com.carumuch.capstone.identity.domain.user.User;
import com.carumuch.capstone.identity.domain.user.UserRepository;
import com.carumuch.capstone.support.IntegrationSupportTest;
import com.carumuch.capstone.support.fixture.DamageReportFixture;
import com.carumuch.capstone.support.fixture.EstimateFixture;
import com.carumuch.capstone.support.fixture.UserFixture;
import com.carumuch.capstone.support.fixture.VehicleFixture;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

public class EstimateIntegrationTest extends IntegrationSupportTest {

	@Autowired
	EstimateService estimateService;

	@Autowired
	EstimateRepository estimateRepository;

	@Autowired
	DamageReportRepository damageReportRepository;

	@Autowired
	VehicleRepository vehicleRepository;

	@Autowired
	UserRepository userRepository;

	Estimate estimate;
	DamageReport damageReport;
	Vehicle vehicle;
	User user;

	@BeforeEach
	void setUp() {
		User userFixture = UserFixture.USER_FIXTURE_1.create();
		user = userRepository.save(
			new User(
				userFixture.getLoginId(),
				userFixture.getPassword(),
				userFixture.getEmail(),
				userFixture.getName(),
				userFixture.getRole()
			)
		);

		Vehicle vehicleFixture = VehicleFixture.VEHICLE_FIXTURE_1.create();
		vehicle = vehicleRepository.save(
			new Vehicle(
				vehicleFixture.getLicenseNumber().getValue(),
				vehicleFixture.getOwnershipType(),
				vehicleFixture.getBrand(),
				vehicleFixture.getModelYear(),
				vehicleFixture.getModelName(),
				vehicleFixture.getOwnerName(),
				user
			)
		);

		DamageReport damageReportFixture = DamageReportFixture.DAMAGE_REPORT_FIXTURE_1.create();
		damageReport = damageReportRepository.save(
			new DamageReport(
				damageReportFixture.getDescription(),
				damageReportFixture.getPreferredRepairRegion(),
				damageReportFixture.isPickupRequired(),
				damageReportFixture.getImagePath(),
				vehicle,
				user.getId()
			)
		);

		Estimate estimateFixture = EstimateFixture.ESTIMATE_FIXTURE_1.create();
		estimate = estimateRepository.save(
			new Estimate(
				estimateFixture.getRepairCost(),
				estimateFixture.getRepairParts(),
				estimateFixture.getEstimateStatus(),
				estimateFixture.getImagePath(),
				damageReport
			)
		);
	}

	@Nested
	@DisplayName("견적서 상세 조회 기능")
	class FindEstimateDetail {
		@Test
		void 견적서_상세_정보를_조회한다() {
		    //given
			Long estimateId = estimate.getId();

		    //when
			EstimateDetailResponse estimateDetail = estimateService.findEstimateDetail(estimateId);

			//then
			Estimate result = estimateRepository.findDetailById(estimateId)
				.orElseThrow(() -> new AssertionError("estimate not found"));

			assertAll(
				() -> assertThat(estimateDetail.estimateId()).isEqualTo(result.getId()),
				() -> assertThat(estimateDetail.estimateStatus()).isEqualTo(result.getEstimateStatus().name()),
				() -> assertThat(estimateDetail.estimateId()).isEqualTo(result.getId()),
				() -> assertThat(estimateDetail.repairCost()).isEqualTo(result.getRepairCost()),
				() -> assertThat(estimateDetail.repairParts().size()).isEqualTo(result.getRepairParts().size())
			);
			assertAll(
				() -> assertThat(estimateDetail.damageReportInfo().isPickupRequired()).isEqualTo(result.getDamageReport().isPickupRequired()),
				() -> assertThat(estimateDetail.damageReportInfo().preferredRepairSido()).isEqualTo(result.getDamageReport().getPreferredRepairRegion().getSido()),
				() -> assertThat(estimateDetail.damageReportInfo().preferredRepairSigungu()).isEqualTo(result.getDamageReport().getPreferredRepairRegion().getSigungu()),
				() -> assertThat(estimateDetail.damageReportInfo().description()).isEqualTo(result.getDamageReport().getDescription())
			);
			assertAll(
				() -> assertThat(estimateDetail.vehicleInfo().brand()).isEqualTo(result.getDamageReport().getVehicle().getBrand()),
				() -> assertThat(estimateDetail.vehicleInfo().ownershipType()).isEqualTo(result.getDamageReport().getVehicle().getOwnershipType().name()),
				() -> assertThat(estimateDetail.vehicleInfo().ownerName()).isEqualTo(result.getDamageReport().getVehicle().getOwnerName()),
				() -> assertThat(estimateDetail.vehicleInfo().modelName()).isEqualTo(result.getDamageReport().getVehicle().getModelName()),
				() -> assertThat(estimateDetail.vehicleInfo().modelYear()).isEqualTo(result.getDamageReport().getVehicle().getModelYear()),
				() -> assertThat(estimateDetail.vehicleInfo().licenseNumber()).isEqualTo(result.getDamageReport().getVehicle().getLicenseNumber().getValue())
			);
		}

		@Test
		void 견적서를_찾을_수_없다면_예외를_반환한다() {
		    //given
			Long noSavedEstimateId = 300L;

		    //when & then
			assertThatThrownBy(() -> estimateService.findEstimateDetail(noSavedEstimateId))
				.isInstanceOf(NotFoundException.class);
		}
	}

	@Nested
	@DisplayName("사고 레포트를 통한 견적서 상세 조회 기능")
	class FindEstimateDetailByDamageReportId {
		@Test
		void 사고_레포트를_통한_견적서_상세_조회_기능() {
			//given
			Long damageReportId = damageReport.getId();

			//when
			EstimateDetailResponse estimateDetail = estimateService.findEstimateDetailByDamageReportId(damageReportId);

			//then
			Estimate result = estimateRepository.findDetailByDamageReportId(damageReportId)
				.orElseThrow(() -> new AssertionError("estimate not found"));

			assertAll(
				() -> assertThat(estimateDetail.estimateId()).isEqualTo(result.getId()),
				() -> assertThat(estimateDetail.estimateStatus()).isEqualTo(result.getEstimateStatus().name()),
				() -> assertThat(estimateDetail.imagePath()).isEqualTo(result.getImagePath()),
				() -> assertThat(estimateDetail.repairCost()).isEqualTo(result.getRepairCost()),
				() -> assertThat(estimateDetail.repairParts().size()).isEqualTo(result.getRepairParts().size())
			);
			assertAll(
				() -> assertThat(estimateDetail.damageReportInfo().isPickupRequired()).isEqualTo(result.getDamageReport().isPickupRequired()),
				() -> assertThat(estimateDetail.damageReportInfo().preferredRepairSido()).isEqualTo(result.getDamageReport().getPreferredRepairRegion().getSido()),
				() -> assertThat(estimateDetail.damageReportInfo().preferredRepairSigungu()).isEqualTo(result.getDamageReport().getPreferredRepairRegion().getSigungu()),
				() -> assertThat(estimateDetail.damageReportInfo().description()).isEqualTo(result.getDamageReport().getDescription())
			);
			assertAll(
				() -> assertThat(estimateDetail.vehicleInfo().brand()).isEqualTo(result.getDamageReport().getVehicle().getBrand()),
				() -> assertThat(estimateDetail.vehicleInfo().ownershipType()).isEqualTo(result.getDamageReport().getVehicle().getOwnershipType().name()),
				() -> assertThat(estimateDetail.vehicleInfo().ownerName()).isEqualTo(result.getDamageReport().getVehicle().getOwnerName()),
				() -> assertThat(estimateDetail.vehicleInfo().modelName()).isEqualTo(result.getDamageReport().getVehicle().getModelName()),
				() -> assertThat(estimateDetail.vehicleInfo().modelYear()).isEqualTo(result.getDamageReport().getVehicle().getModelYear()),
				() -> assertThat(estimateDetail.vehicleInfo().licenseNumber()).isEqualTo(result.getDamageReport().getVehicle().getLicenseNumber().getValue())
			);
		}

		@Test
		void 견적서를_찾을_수_없다면_예외를_반환한다() {
			//given
			Long noSavedDamageReportId = 200L;

			//when & then
			assertThatThrownBy(() -> estimateService.findEstimateDetailByDamageReportId(noSavedDamageReportId))
				.isInstanceOf(NotFoundException.class);
		}
	}

	@Nested
	@DisplayName("견적서 상태 업데이트 기능")
	class UpdateEstimateStatus {
		@Test
		void 견적서_상태를_업데이트_한다() {
		    //given
			Long estimateId = estimate.getId();
			String estimateStatus = EstimateStatus.PRIVATE.name();

			//when
			estimateService.changeStatus(estimateId, estimateStatus, user.getId());

		    //then
			Estimate result = estimateRepository.findById(estimateId)
				.orElseThrow(() -> new AssertionError("estimate not found"));
			assertThat(result.getEstimateStatus()).isEqualTo(EstimateStatus.from(estimateStatus));
		}

		@Test
		void 견적서를_찾지_못하면_예외를_반환한다() {
			//given
			Long estimateId = 300L;

			//when & then
			assertThatThrownBy(() -> estimateService.changeStatus(estimateId, EstimateStatus.PRIVATE.name(), user.getId()))
				.isInstanceOf(NotFoundException.class);
		}

		@Test
		void 올바른_견적서_상태가_아니라면_예외를_반환한다() {
		    //given
			Long estimateId = estimate.getId();
			String estimateStatus = "WRONG_STATUS";

		    //when & then
			assertThatThrownBy(() -> estimateService.changeStatus(estimateId, estimateStatus, user.getId()))
				.isInstanceOf(CustomException.class);
		}

		@Test
		void 이미_매칭된_견적서의_상태를_변경하면_예외를_반환한다() {
		    //given
			estimate.closeBidding();

			//when & then
			assertThatThrownBy(() -> estimateService.changeStatus(estimate.getId(), EstimateStatus.PRIVATE.name(), user.getId()))
				.isInstanceOf(CustomException.class);
		}

		@Test
		void 자신의_견적서가_아니라면_수정할_수_없다() {
			//given
			Long anotherUserId = 20L;

			//when & then
			assertThatThrownBy(() -> estimateService.changeStatus(estimate.getId(), EstimateStatus.PRIVATE.name(), anotherUserId))
				.isInstanceOf(ForbiddenException.class);
		}

		@Test
		void 견적서를_낙찰된_상태로_변경할_수_없다() {
		    //given
			String estimateStatus = EstimateStatus.CLOSED.name();

		    //when & then
		    assertThatThrownBy(() -> estimateService.changeStatus(estimate.getId(), estimateStatus, user.getId()))
				.isInstanceOf(CustomException.class);
		}
	}

	@Nested
	@DisplayName("견적서 조건 검색 기능")
	class SearchEstimates {
		@PersistenceContext
		EntityManager entityManager;

		@Test
		void 견적서를_조회한다() {
		    //given
				Estimate olderEstimateFixture = EstimateFixture.ESTIMATE_FIXTURE_1.create();
				Estimate recentEstimateFixture = EstimateFixture.ESTIMATE_FIXTURE_4.create();

				User firstSearchUser = userRepository.save(UserFixture.USER_FIXTURE_2.create());
				Vehicle firstSearchVehicle = vehicleRepository.save(
					new Vehicle(
						"99가9991",
						VehicleOwnershipType.PERSONAL,
						"TEST_BRAND_158",
						2099,
						"TEST_MODEL_158",
						"검색유저1",
						firstSearchUser
					)
				);
				DamageReport firstSearchDamageReport = damageReportRepository.save(
					new DamageReport(
						"검색용 사고 1",
						new RepairRegion("테스트시", "테스트구"),
						true,
						"http://search-damage-report-1.com",
						firstSearchVehicle,
						firstSearchUser.getId()
					)
				);
				Estimate olderEstimate = estimateRepository.save(
					new Estimate(
						olderEstimateFixture.getRepairCost(),
						olderEstimateFixture.getRepairParts(),
						EstimateStatus.OPEN,
						"http://search-estimate-1.com",
						firstSearchDamageReport
					)
				);

				User secondSearchUser = userRepository.save(UserFixture.USER_FIXTURE_3.create());
				Vehicle secondSearchVehicle = vehicleRepository.save(
					new Vehicle(
						"99가9992",
						VehicleOwnershipType.PERSONAL,
						"TEST_BRAND_158",
						2099,
						"TEST_MODEL_158",
						"검색유저2",
						secondSearchUser
					)
				);
				DamageReport secondSearchDamageReport = damageReportRepository.save(
					new DamageReport(
						"검색용 사고 2",
						new RepairRegion("테스트시", "테스트구"),
						true,
						"http://search-damage-report-2.com",
						secondSearchVehicle,
						secondSearchUser.getId()
					)
				);
				Estimate recentEstimate = estimateRepository.save(
					new Estimate(
						recentEstimateFixture.getRepairCost(),
						recentEstimateFixture.getRepairParts(),
						EstimateStatus.OPEN,
						"http://search-estimate-2.com",
						secondSearchDamageReport
					)
				);

				SearchEstimateRequest searchEstimateRequest = new SearchEstimateRequest(
					null,
					null,
					"테스트시",
					"테스트구",
					true,
					"TEST_BRAND_158",
					2099,
					"TEST_MODEL_158"
				);
				EstimateScrollRequest firstScrollRequest = new EstimateScrollRequest(null, null, 1);

			entityManager.flush();
			entityManager.clear();

			//when
			EstimateScrollResponse firstResult = estimateService.searchEstimates(
				searchEstimateRequest, firstScrollRequest);

			EstimateScrollRequest secondScrollRequest = new EstimateScrollRequest(
				firstResult.nextCursorCreatedAt(),
				firstResult.nextCursorId(),
				1
			);
			EstimateScrollResponse secondResult = estimateService.searchEstimates(
				searchEstimateRequest, secondScrollRequest);

			//then
			assertAll(
				() -> assertThat(firstResult.content()).hasSize(1),
				() -> assertThat(firstResult.hasNext()).isTrue(),
				() -> assertThat(firstResult.content().get(0).estimateId()).isEqualTo(recentEstimate.getId()),
				() -> assertThat(firstResult.content().get(0).imagePath()).isEqualTo(recentEstimate.getImagePath()),
				() -> assertThat(firstResult.nextCursorId()).isEqualTo(recentEstimate.getId()),
				() -> assertThat(firstResult.nextCursorCreatedAt())
					.isEqualTo(firstResult.content().get(0).createdAt()),
				() -> assertThat(secondResult.content()).hasSize(1),
				() -> assertThat(secondResult.hasNext()).isFalse(),
				() -> assertThat(secondResult.content().get(0).estimateId()).isEqualTo(olderEstimate.getId()),
				() -> assertThat(secondResult.content().get(0).imagePath()).isEqualTo(olderEstimate.getImagePath()),
				() -> assertThat(secondResult.nextCursorId()).isNull(),
				() -> assertThat(secondResult.nextCursorCreatedAt()).isNull()
			);
		}
	}
}
