package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.specification;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacilityStatus;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.PropertyStatus;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.PropertyTenure;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.model.HealthFacilityType;
import jakarta.persistence.criteria.Join;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HealthFacilitySpecification {

    public static Specification<HealthFacility> hasCommunityName(String communityName) {
        return (root, query, builder) -> {
            if (!StringUtils.hasText(communityName)) {
                return null;
            }
            return builder.like(
                    builder.lower(root.get("community").get("name")),
                    "%" + communityName.trim().toLowerCase() + "%");
        };
    }

    public static Specification<HealthFacility> hasRissName(String rissName) {
        return (root, query, builder) -> {
            if (!StringUtils.hasText(rissName)) {
                return null;
            }
            return builder.like(
                    builder.lower(root.get("community").get("riss").get("name")),
                    "%" + rissName.trim().toLowerCase() + "%");
        };
    }

    public static Specification<HealthFacility> hasType(Collection<UUID> types) {
        return (root, query, builder) -> {
            if (types == null || types.isEmpty()) {
                return null;
            }
            Join<HealthFacility, HealthFacilityType> roleJoin = root.join("type");
            return roleJoin.get("id").in(types);
        };
    }

    public static Specification<HealthFacility> isHeadquarters(Boolean isHeadquarters) {
        return (root, query, builder) -> {
            if (isHeadquarters == null) {
                return null;
            }
            return builder.equal(root.get("isHeadquarters"), isHeadquarters);
        };
    }

    public static Specification<HealthFacility> hasStatus(Collection<HealthFacilityStatus> statuses) {
        return (root, query, builder) -> {
            if (statuses == null || statuses.isEmpty()) {
                return null;
            }
            return root.get("status").in(statuses);
        };
    }

    public static Specification<HealthFacility> hasPropertyTenure(Collection<PropertyTenure> propertyTenures) {
        return (root, query, builder) -> {
            if (propertyTenures == null || propertyTenures.isEmpty()) {
                return null;
            }
            return root.get("propertyTenure").in(propertyTenures);
        };
    }

    public static Specification<HealthFacility> hasPropertyStatus(Collection<PropertyStatus> propertyStatuses) {
        return (root, query, builder) -> {
            if (propertyStatuses == null || propertyStatuses.isEmpty()) {
                return null;
            }
            return root.get("propertyStatus").in(propertyStatuses);
        };
    }

    public static Specification<HealthFacility> hasTotalLandAreaBetween(
            BigDecimal minTotalLandArea,
            BigDecimal maxTotalLandArea) {
        return (root, query, builder) -> {
            if (minTotalLandArea == null && maxTotalLandArea == null) {
                return null;
            }
            if (minTotalLandArea != null && maxTotalLandArea != null) {
                return builder.between(
                        root.get("totalLandArea"),
                        minTotalLandArea,
                        maxTotalLandArea);
            }
            if (minTotalLandArea != null) {
                return builder.greaterThanOrEqualTo(
                        root.get("totalLandArea"), minTotalLandArea);
            }
            return builder.lessThanOrEqualTo(
                    root.get("totalLandArea"), maxTotalLandArea);
        };
    }

    public static Specification<HealthFacility> hasBuildingFootprintBetween(
            BigDecimal minBuildingFootprint,
            BigDecimal maxBuildingFootprint) {
        return (root, query, builder) -> {
            if (minBuildingFootprint == null && maxBuildingFootprint == null) {
                return null;
            }
            if (minBuildingFootprint != null && maxBuildingFootprint != null) {
                return builder.between(
                        root.get("buildingFootprint"),
                        minBuildingFootprint,
                        maxBuildingFootprint);
            }
            if (minBuildingFootprint != null) {
                return builder.greaterThanOrEqualTo(
                        root.get("buildingFootprint"), minBuildingFootprint);
            }
            return builder.lessThanOrEqualTo(
                    root.get("buildingFootprint"), maxBuildingFootprint);
        };
    }

    public static Specification<HealthFacility> hasAvailableExpansionAreaBetween(
            BigDecimal minAvailableExpansionArea,
            BigDecimal maxAvailableExpansionArea) {
        return (root, query, builder) -> {
            if (minAvailableExpansionArea == null && maxAvailableExpansionArea == null) {
                return null;
            }
            if (minAvailableExpansionArea != null && maxAvailableExpansionArea != null) {
                return builder.between(
                        root.get("availableExpansionArea"),
                        minAvailableExpansionArea,
                        maxAvailableExpansionArea);
            }
            if (minAvailableExpansionArea != null) {
                return builder.greaterThanOrEqualTo(
                        root.get("availableExpansionArea"), minAvailableExpansionArea);
            }
            return builder.lessThanOrEqualTo(
                    root.get("availableExpansionArea"), maxAvailableExpansionArea);
        };
    }

}
