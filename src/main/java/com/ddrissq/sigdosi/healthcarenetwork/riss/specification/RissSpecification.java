package com.ddrissq.sigdosi.healthcarenetwork.riss.specification;

import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import jakarta.persistence.criteria.Join;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RissSpecification {

    public static Specification<Riss> hasName(String name) {
        return (root, query, builder) -> {
            if (!StringUtils.hasText(name)) {
                return null;
            }
            return builder.like(
                    builder.lower(root.get("name")),
                    "%" + name.trim().toLowerCase() + "%");
        };
    }

    public static Specification<Riss> hasDms(Collection<UUID> dms) {
        return (root, query, builder) -> {
            if (dms == null || dms.isEmpty()) {
                return null;
            }
            Join<Riss, Dms> roleJoin = root.join("dms");
            return roleJoin.get("id").in(dms);
        };
    }

}
