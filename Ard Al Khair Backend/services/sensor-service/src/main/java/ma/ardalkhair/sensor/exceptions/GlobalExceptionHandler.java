package ma.ardalkhair.sensor.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(CapteurIntrouvable.class)
    ProblemDetail absent() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Capteur introuvable.");
    }
    @ExceptionHandler({VersionCapteurIncompatible.class, ObjectOptimisticLockingFailureException.class})
    ProblemDetail conflit() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Version de capteur obsolète.");
    }
}
