package com.ddrissq.sigdosi.infrastructure.request.specification;

import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.infrastructure.request.model.Request;
import com.ddrissq.sigdosi.infrastructure.request.model.RequestStatus;
import jakarta.persistence.criteria.Join;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RequestSpecification {

    public static Specification<Request> hasReferenceCode(String referenceCode) {
        return (root, query, builder) -> {
            if (!StringUtils.hasText(referenceCode)) {
                return null;
            }
            return builder.like(
                    builder.lower(root.get("referenceCode")),
                    "%" + referenceCode.trim().toLowerCase() + "%");
        };
    }

    public static Specification<Request> hasRequesterName(String requesterName) {
        return (root, query, builder) -> {
            if (!StringUtils.hasText(requesterName)) {
                return null;
            }
            return builder.like(
                    builder.lower(root.get("requesterName")),
                    "%" + requesterName.trim().toLowerCase() + "%");
        };
    }

    public static Specification<Request> hasRequesterEmail(String requesterEmail) {
        return (root, query, builder) -> {
            if (!StringUtils.hasText(requesterEmail)) {
                return null;
            }
            return builder.like(
                    builder.lower(root.get("requesterEmail")),
                    "%" + requesterEmail.trim().toLowerCase() + "%");
        };
    }

    public static Specification<Request> hasRequesterPhoneNumber(String requesterPhoneNumber) {
        return (root, query, builder) -> {
            if (!StringUtils.hasText(requesterPhoneNumber)) {
                return null;
            }
            return builder.like(
                    builder.lower(root.get("requesterPhoneNumber")),
                    "%" + requesterPhoneNumber.trim().toLowerCase() + "%");
        };
    }

    public static Specification<Request> hasHealthFacility(Collection<UUID> healthFacilities) {
        return (root, query, builder) -> {
            if (healthFacilities == null || healthFacilities.isEmpty()) {
                return null;
            }
            Join<Request, HealthFacility> join = root.join("healthFacility");
            return join.get("id").in(healthFacilities);
        };
    }

    public static Specification<Request> hasDms(Collection<UUID> dms) {
        return (root, query, builder) -> {
            if (dms == null || dms.isEmpty()) {
                return null;
            }
            Join<Request, HealthFacility> healthFacilityJoin = root.join("healthFacility");
            Join<HealthFacility, Community> communityJoin = healthFacilityJoin.join("community");
            Join<Community, Riss> rissJoin = communityJoin.join("riss");
            Join<Riss, Dms> join = rissJoin.join("dms");
            return join.get("id").in(dms);
        };
    }

    public static Specification<Request> hasRiss(Collection<UUID> riss) {
        return (root, query, builder) -> {
            if (riss == null || riss.isEmpty()) {
                return null;
            }
            Join<Request, HealthFacility> healthFacilityJoin = root.join("healthFacility");
            Join<HealthFacility, Community> communityJoin = healthFacilityJoin.join("community");
            Join<Community, Riss> join = communityJoin.join("riss");
            return join.get("id").in(riss);
        };
    }

    public static Specification<Request> hasCommunity(Collection<UUID> communities) {
        return (root, query, builder) -> {
            if (communities == null || communities.isEmpty()) {
                return null;
            }
            Join<Request, HealthFacility> healthFacilityJoin = root.join("healthFacility");
            Join<HealthFacility, Community> join = healthFacilityJoin.join("community");
            return join.get("id").in(communities);
        };
    }

    public static Specification<Request> hasStatus(RequestStatus status) {
        return (root, query, builder) -> {
            if (status == null) {
                return null;
            }
            return builder.equal(root.get("status"), status);
        };
    }

    public static Specification<Request> aproximateCostBetween(BigDecimal minAproximateCost, BigDecimal maxAproximateCost) {
        return (root, query, builder) -> {
            if (minAproximateCost == null && maxAproximateCost == null) {
                return null;
            }
            if (minAproximateCost != null && maxAproximateCost != null) {
                return builder.between(
                        root.get("aproximateCost"),
                        minAproximateCost,
                        maxAproximateCost);
            }
            if (minAproximateCost != null) {
                return builder.greaterThanOrEqualTo(
                        root.get("aproximateCost"), minAproximateCost);
            }
            return builder.lessThanOrEqualTo(
                    root.get("aproximateCost"), maxAproximateCost);
        };
    }

    public static Specification<Request> roomsToExpandBetween(Short minRoomsToExpand, Short maxRoomsToExpand) {
        return (root, query, builder) -> {
            if (minRoomsToExpand == null && maxRoomsToExpand == null) {
                return null;
            }
            if (minRoomsToExpand != null && maxRoomsToExpand != null) {
                return builder.between(
                        root.get("roomsToExpand"),
                        minRoomsToExpand,
                        maxRoomsToExpand);
            }
            if (minRoomsToExpand != null) {
                return builder.greaterThanOrEqualTo(
                        root.get("roomsToExpand"), minRoomsToExpand);
            }
            return builder.lessThanOrEqualTo(
                    root.get("roomsToExpand"), maxRoomsToExpand);
        };
    }

    public static Specification<Request> requestedDateBetween(LocalDate minRequestedDate, LocalDate maxRequestedDate) {
        return (root, query, builder) -> {
            if (minRequestedDate == null && maxRequestedDate == null) {
                return null;
            }
            if (minRequestedDate != null && maxRequestedDate != null) {
                return builder.between(
                        root.get("requestedDate"),
                        minRequestedDate,
                        maxRequestedDate);
            }
            if (minRequestedDate != null) {
                return builder.greaterThanOrEqualTo(
                        root.get("requestedDate"), minRequestedDate);
            }
            return builder.lessThanOrEqualTo(
                    root.get("requestedDate"), maxRequestedDate);
        };
    }

}
