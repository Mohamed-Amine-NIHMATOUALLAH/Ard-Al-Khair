package ma.ardalkhair.sensor.presentation.exception;
import ma.ardalkhair.sensor.application.port.in.*; import org.springframework.http.*; import org.springframework.orm.ObjectOptimisticLockingFailureException; import org.springframework.web.bind.annotation.*;
@RestControllerAdvice class CapteurProblemHandler {
 @ExceptionHandler(CapteurIntrouvable.class) ProblemDetail absent(){return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,"Capteur introuvable.");}
 @ExceptionHandler({VersionCapteurIncompatible.class,ObjectOptimisticLockingFailureException.class}) ProblemDetail conflit(){return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,"Version de capteur obsolète.");}
}
