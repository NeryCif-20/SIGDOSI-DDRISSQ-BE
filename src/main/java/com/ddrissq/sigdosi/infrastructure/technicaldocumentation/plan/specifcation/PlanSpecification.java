package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.specifcation;

import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.model.Plan;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plantype.model.PlanType;
import jakarta.persistence.criteria.Join;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;

import java.util.Set;
import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class PlanSpecification {

    public static Specification<Plan> hasHealthFacility(UUID healthFacilityId) {
        return (root, query, builder) -> builder.equal(
                root.get("healthFacility").get("id"),
                healthFacilityId);
    }

    public static Specification<Plan> hasType(Set<UUID> types) {
        return (root, query, builder) -> {
            if (types == null || types.isEmpty()) {
                return null;
            }
            Join<Plan, PlanType> join = root.join("type");
            return join.get("id").in(types);
        };
    }

    public static Specification<Plan> hasVersion(Short version) {
        return (root, query, criteriaBuilder) -> {
            if (version == null) {
                return null;
            }
            return criteriaBuilder.equal(
                    root.get("version"),
                    version);
        };
    }

}
