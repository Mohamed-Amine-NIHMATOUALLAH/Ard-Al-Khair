package ma.ardalkhair.parcel.presentation.exception;

import ma.ardalkhair.parcel.application.port.in.ParcelleIntrouvable;
import ma.ardalkhair.parcel.application.port.in.VersionParcelleIncompatible;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

@RestControllerAdvice
class ParcelleProblemHandler {
    @ExceptionHandler(ParcelleIntrouvable.class)
    ProblemDetail parcelleIntrouvable() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Parcelle introuvable.");
    }
    @ExceptionHandler(VersionParcelleIncompatible.class)
    ProblemDetail versionIncompatible() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Version de parcelle obsolète.");
    }
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail conflitConcurrent() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "La parcelle a été modifiée par une autre requête.");
    }
}
