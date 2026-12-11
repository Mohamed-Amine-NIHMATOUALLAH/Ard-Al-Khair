package ma.ardalkhair.irrigation.specifications;

import java.util.UUID;
import jakarta.persistence.criteria.Predicate;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import org.springframework.data.jpa.domain.Specification;

public final class IrrigationJobSpecifications {
    private IrrigationJobSpecifications() { }

    public static Specification<IrrigationCalculationJob> ownedBy(String subject, UUID parcelId) {
        return (root, query, builder) -> {
            Predicate owner = builder.equal(root.get("ownerSubject"), subject);
            return parcelId == null ? owner : builder.and(owner, builder.equal(root.get("parcelId"), parcelId));
        };
    }
}
