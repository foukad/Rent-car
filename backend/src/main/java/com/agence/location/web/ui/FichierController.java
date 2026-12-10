package com.agence.location.web.ui;

import com.agence.location.domain.PieceJointe;
import com.agence.location.service.EtatDesLieuxService;
import com.agence.location.service.fichier.LiensFichiers;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/** Téléchargement d'un PV ou d'une photo d'état des lieux, via un lien signé (voir {@link LiensFichiers}). */
@RestController
public class FichierController {

    private final EtatDesLieuxService etatsDesLieux;
    private final LiensFichiers liens;

    public FichierController(EtatDesLieuxService etatsDesLieux, LiensFichiers liens) {
        this.etatsDesLieux = etatsDesLieux;
        this.liens = liens;
    }

    @GetMapping("/fichiers/{id}")
    public ResponseEntity<Resource> telecharger(@PathVariable Long id, @RequestParam long expire,
                                                @RequestParam String signature) {
        if (!liens.valide(id, expire, signature)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return reponse(etatsDesLieux.piece(id));
    }

    /** Back-office : accès direct avec la session du gestionnaire. */
    @GetMapping("/reservations/{reservationId}/pieces/{id}")
    public ResponseEntity<Resource> backOffice(@PathVariable Long reservationId, @PathVariable Long id) {
        PieceJointe p = etatsDesLieux.piece(id);
        if (!p.getEtatDesLieux().getReservation().getId().equals(reservationId)) {
            return ResponseEntity.notFound().build();
        }
        return reponse(p);
    }

    private ResponseEntity<Resource> reponse(PieceJointe p) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(p.getTypeContenu()))
                .contentLength(p.getTaille())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(p.getNomOrigine(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=600")
                .body(etatsDesLieux.contenu(p));
    }
}
