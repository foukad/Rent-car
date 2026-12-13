package com.agence.location.web.api;

import com.agence.location.domain.MomentEtatDesLieux;
import com.agence.location.domain.TypePieceJointe;
import com.agence.location.service.EtatDesLieuxSaisi;
import com.agence.location.service.EtatDesLieuxService;
import com.agence.location.service.RegleMetierException;
import com.agence.location.service.ReservationService;
import com.agence.location.service.fichier.LiensFichiers;
import com.agence.location.web.api.Dtos.EtatDesLieuxDto;
import com.agence.location.web.api.Dtos.LienDto;
import com.agence.location.web.api.Dtos.PieceJointeDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.List;

/** États des lieux d'une location (gestionnaire) : saisie, PV signé en PDF et photos. */
@RestController
@RequestMapping("/api/reservations/{reservationId}/etats-des-lieux")
@Transactional
public class EtatDesLieuxApiController {

    private final EtatDesLieuxService etatDesLieuxService;
    private final ReservationService reservationService;
    private final LiensFichiers liens;

    public EtatDesLieuxApiController(EtatDesLieuxService etatDesLieuxService, ReservationService reservationService,
                                     LiensFichiers liens) {
        this.etatDesLieuxService = etatDesLieuxService;
        this.reservationService = reservationService;
        this.liens = liens;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<EtatDesLieuxDto> lister(@PathVariable Long reservationId) {
        return reservationService.obtenir(reservationId).getEtatsDesLieux().stream().map(EtatDesLieuxDto::de).toList();
    }

    /** Complète ou corrige l'état des lieux après coup (les frais déjà calculés ne changent pas). */
    @PutMapping("/{moment}")
    public EtatDesLieuxDto corriger(@PathVariable Long reservationId, @PathVariable MomentEtatDesLieux moment,
                                    @Valid @RequestBody EtatDesLieuxSaisi saisie, @AuthenticationPrincipal Jwt jwt) {
        return EtatDesLieuxDto.de(etatDesLieuxService.corriger(reservationId, moment, saisie, jwt.getSubject()));
    }

    /** PV d'état des lieux signé, en PDF (remplace le précédent). Champ multipart « fichier ». */
    @PostMapping(path = "/{moment}/pv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PieceJointeDto deposerPv(@PathVariable Long reservationId, @PathVariable MomentEtatDesLieux moment,
                                   @RequestParam("fichier") MultipartFile fichier) {
        return PieceJointeDto.de(etatDesLieuxService.ajouterPiece(reservationId, moment, TypePieceJointe.PV_PDF,
                fichier.getOriginalFilename(), octets(fichier)));
    }

    /** Photo (JPEG, PNG, WebP). Champ multipart « fichier ». */
    @PostMapping(path = "/{moment}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PieceJointeDto ajouterPhoto(@PathVariable Long reservationId, @PathVariable MomentEtatDesLieux moment,
                                       @RequestParam("fichier") MultipartFile fichier) {
        return PieceJointeDto.de(etatDesLieuxService.ajouterPiece(reservationId, moment, TypePieceJointe.PHOTO,
                fichier.getOriginalFilename(), octets(fichier)));
    }

    @DeleteMapping("/pieces/{pieceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long reservationId, @PathVariable Long pieceId) {
        etatDesLieuxService.supprimerPiece(reservationId, pieceId);
    }

    /** Lien temporaire (10 min) pour ouvrir le fichier dans le navigateur ou le lecteur PDF. */
    @GetMapping("/pieces/{pieceId}/lien")
    @Transactional(readOnly = true)
    public LienDto lien(@PathVariable Long reservationId, @PathVariable Long pieceId) {
        var p = etatDesLieuxService.piece(pieceId);
        if (!p.getEtatDesLieux().getReservation().getId().equals(reservationId)) {
            throw new com.agence.location.service.RessourceIntrouvableException("Pièce jointe", pieceId);
        }
        return lienSigne(liens, pieceId);
    }

    static LienDto lienSigne(LiensFichiers liens, Long pieceId) {
        String url = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString() + liens.chemin(pieceId);
        return new LienDto(url, LocalDateTime.now().plus(LiensFichiers.VALIDITE));
    }

    static byte[] octets(MultipartFile fichier) {
        if (fichier.isEmpty()) throw new RegleMetierException("Le fichier est vide.");
        try {
            return fichier.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
