package com.agence.location.web.ui;

import com.agence.location.service.RegleMetierException;
import com.agence.location.service.RessourceIntrouvableException;
import jakarta.servlet.http.HttpServletRequest;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.RequestContextUtils;

@ControllerAdvice(basePackages = "com.agence.location.web.ui")
public class UiExceptionHandler {

    @ExceptionHandler(RessourceIntrouvableException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView introuvable(RessourceIntrouvableException e) {
        ModelAndView mav = new ModelAndView("erreur");
        mav.addObject("message", e.getMessage());
        return mav;
    }

    /** Erreur métier sur une action sans formulaire (ex. suppression) : retour à la page précédente. */
    @ExceptionHandler(RegleMetierException.class)
    public String regleMetier(RegleMetierException e, HttpServletRequest request) {
        RequestContextUtils.getOutputFlashMap(request).put("erreur", e.getMessage());
        return "redirect:" + pageOrigine(request.getHeader("Referer"));
    }

    /** Ne garde que le chemin du Referer pour ne jamais rediriger vers un autre site. */
    private static String pageOrigine(String referer) {
        try {
            String chemin = referer == null ? null : URI.create(referer).getPath();
            return (chemin == null || chemin.isBlank() || !chemin.startsWith("/") || chemin.startsWith("//")) ? "/" : chemin;
        } catch (IllegalArgumentException e) {
            return "/";
        }
    }
}
