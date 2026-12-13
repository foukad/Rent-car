package com.agence.location.web.api;

import com.agence.location.securite.IdentifiantsInvalidesException;
import com.agence.location.service.RegleMetierException;
import com.agence.location.service.RessourceIntrouvableException;
import com.agence.location.service.paiement.PaiementException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/** Erreurs API au format RFC 9457 (application/problem+json). */
@RestControllerAdvice(basePackages = "com.agence.location.web.api")
public class ApiExceptionHandler {

    @ExceptionHandler(RessourceIntrouvableException.class)
    public ProblemDetail introuvable(RessourceIntrouvableException e) {
        return probleme(HttpStatus.NOT_FOUND, "Ressource introuvable", e.getMessage());
    }

    @ExceptionHandler(IdentifiantsInvalidesException.class)
    public ProblemDetail identifiants(IdentifiantsInvalidesException e) {
        return probleme(HttpStatus.UNAUTHORIZED, "Connexion refusée", e.getMessage());
    }

    @ExceptionHandler(RegleMetierException.class)
    public ProblemDetail regleMetier(RegleMetierException e) {
        return probleme(HttpStatus.CONFLICT, "Règle de gestion non respectée", e.getMessage());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ProblemDetail concurrence(ObjectOptimisticLockingFailureException e) {
        return probleme(HttpStatus.CONFLICT, "Modification concurrente",
                "La donnée a été modifiée entre-temps, rechargez-la puis réessayez.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail integrite(DataIntegrityViolationException e) {
        return probleme(HttpStatus.CONFLICT, "Donnée en conflit", "Une contrainte d'unicité ou d'intégrité a été violée.");
    }

    @ExceptionHandler(PaiementException.class)
    public ProblemDetail paiement(PaiementException e) {
        return probleme(HttpStatus.BAD_GATEWAY, "Paiement impossible", e.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail tropGros(MaxUploadSizeExceededException e) {
        return probleme(HttpStatus.CONTENT_TOO_LARGE, "Fichier trop volumineux", "Le fichier dépasse la taille autorisée (10 Mo).");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validation(MethodArgumentNotValidException e) {
        ProblemDetail pd = probleme(HttpStatus.BAD_REQUEST, "Données invalides", "Un ou plusieurs champs sont invalides.");
        Map<String, String> erreurs = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(fe -> erreurs.putIfAbsent(fe.getField(), fe.getDefaultMessage()));
        pd.setProperty("erreurs", erreurs);
        return pd;
    }

    private static ProblemDetail probleme(HttpStatus status, String titre, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(titre);
        return pd;
    }
}
