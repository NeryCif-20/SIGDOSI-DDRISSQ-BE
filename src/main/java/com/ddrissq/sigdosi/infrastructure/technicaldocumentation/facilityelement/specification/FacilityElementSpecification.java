package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.specification;

import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.model.BuildingMaterial;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.model.FacilityElement;
import jakarta.persistence.criteria.Join;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class FacilityElementSpecification {

    public static Specification<FacilityElement> hasHealthFacility(UUID healthFacilityId) {
        return (root, query, builder) -> builder.equal(
                root.get("healthFacility").get("id"),
                healthFacilityId);
    }

    public static Specification<FacilityElement> hasBuildingMaterial(Collection<UUID> buildingMaterials) {
        return (root, query, builder) -> {
            if (buildingMaterials == null || buildingMaterials.isEmpty()) {
                return null;
            }
            Join<FacilityElement, BuildingMaterial> join = root.join("buildingMaterial");
            return join.get("id").in(buildingMaterials);
        };
    }

    public static Specification<FacilityElement> hasBuildingElementName(String buildingElementName) {
        return (root, query, builder) -> {
            if (!StringUtils.hasText(buildingElementName)) {
                return null;
            }
            return builder.like(
                    builder.lower(root.get("buildingElement").get("name")),
                    "%" + buildingElementName.trim().toLowerCase() + "%");
        };
    }

}
