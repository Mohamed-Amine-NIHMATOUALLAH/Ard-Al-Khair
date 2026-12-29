package ma.ardalkhair.disease.domain;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface DiseasePredictionRepository extends JpaRepository<DiseasePrediction, UUID> {
  List<DiseasePredictionSummary> findTop50ProjectedByUserSubjectOrderByCreatedAtDesc(String userSubject);
  Optional<DiseasePrediction> findByIdAndUserSubject(UUID id, String userSubject);
  List<DiseasePredictionSummary> findTop50ProjectedByReviewEmailOrderByCreatedAtDesc(String reviewEmail);
  List<DiseasePredictionSummary> findTop50ProjectedByReviewEmailInOrderByCreatedAtDesc(Collection<String> reviewEmails);
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select p from DiseasePrediction p where p.id = :id")
  Optional<DiseasePrediction> lockById(@Param("id") UUID id);
}
