package com.agence.location.service;

import com.agence.location.domain.*;
import com.agence.location.repository.PieceJointeRepository;
import com.agence.location.repository.ReservationRepository;
import com.agence.location.service.fichier.FichiersProperties;
import com.agence.location.service.fichier.StockageFichiers;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** États des lieux de départ et de retour, avec leur PV signé (PDF) et leurs photos. */
@Service
@Transactional(readOnly = true)
public class EtatDesLieuxService {

    private final ReservationRepository reservationRepository;
    private final PieceJointeRepository pieceJointeRepository;
    private final StockageFichiers stockage;
    private final FichiersProperties fichiersProperties;
    private final EtatDesLieuxProperties props;
    private final Clock clock;

    public EtatDesLieuxService(ReservationRepository reservationRepository,
                               PieceJointeRepository pieceJointeRepository,
                               StockageFichiers stockage,
                               FichiersProperties fichiersProperties,
                               EtatDesLieuxProperties props,
                               Clock clock) {
        this.reservationRepository = reservationRepository;
        this.pieceJointeRepository = pieceJointeRepository;
        this.stockage = stockage;
        this.fichiersProperties = fichiersProperties;
        this.props = props;
        this.clock = clock;
    }

    /** Crée ou remplace l'état des lieux d'un moment (appelé au départ et au retour). */
    EtatDesLieux enregistrer(Reservation r, MomentEtatDesLieux moment, int kilometrage, int carburant,
                             Proprete proprete, List<DommageSaisi> dommages, String observations, String auteur) {
        EtatDesLieux edl = r.etatDesLieux(moment).orElseGet(() -> {
            EtatDesLieux nouveau = new EtatDesLieux();
            nouveau.setMoment(moment);
            r.ajouterEtatDesLieux(nouveau);
            return nouveau;
        });
        edl.setKilometrage(kilometrage);
        edl.setCarburant(carburant);
        edl.setProprete(proprete);
        edl.getDommages().clear();
        if (dommages != null) {
            dommages.forEach(d -> edl.getDommages().add(d.versEntite(moment == MomentEtatDesLieux.RETOUR)));
        }
        edl.setObservations(observations);
        edl.setRealiseLe(LocalDateTime.now(clock));
        edl.setRealisePar(auteur);
        return edl;
    }

    /** Huitièmes de réservoir manquants au retour × prix du huitième. */
    BigDecimal fraisCarburant(Integer carburantDepart, Integer carburantRetour) {
        if (carburantDepart == null || carburantRetour == null || carburantRetour >= carburantDepart) {
            return BigDecimal.ZERO;
        }
        return props.prixHuitiemeCarburant().multiply(BigDecimal.valueOf(carburantDepart - carburantRetour));
    }

    /**
     * Complète ou corrige un état des lieux après coup (oubli, faute de frappe). Les frais déjà calculés
     * au retour ne sont pas recalculés : ajustez-les par un paiement si besoin.
     */
    @Transactional
    public EtatDesLieux corriger(Long reservationId, MomentEtatDesLieux moment, EtatDesLieuxSaisi saisie, String auteur) {
        Reservation r = reservation(reservationId);
        verifierMomentAtteint(r, moment);
        return enregistrer(r, moment, saisie.kilometrage(), saisie.carburant(), saisie.proprete(),
                saisie.dommages(), saisie.observations(), auteur);
    }

    /**
     * Ajoute le PV signé (remplace le précédent) ou une photo. Le type réel du fichier est vérifié
     * sur son contenu, pas sur l'extension ni l'en-tête envoyé par le client.
     */
    @Transactional
    public PieceJointe ajouterPiece(Long reservationId, MomentEtatDesLieux moment, TypePieceJointe type,
                                    String nomOrigine, byte[] contenu) {
        Reservation r = reservation(reservationId);
        EtatDesLieux edl = r.etatDesLieux(moment).orElseThrow(() -> new RegleMetierException(
                "Enregistrez d'abord l'état des lieux de " + moment.getLibelle().toLowerCase() + "."));
        if (contenu == null || contenu.length == 0) throw new RegleMetierException("Le fichier est vide.");

        FormatFichier format = FormatFichier.detecter(contenu);
        if (type == TypePieceJointe.PV_PDF && format != FormatFichier.PDF) {
            throw new RegleMetierException("Le procès-verbal doit être un fichier PDF.");
        }
        if (type == TypePieceJointe.PHOTO && (format == null || format == FormatFichier.PDF)) {
            throw new RegleMetierException("Les photos doivent être au format JPEG, PNG ou WebP.");
        }
        if (type == TypePieceJointe.PHOTO && edl.getPhotos().size() >= fichiersProperties.photosMax()) {
            throw new RegleMetierException("Pas plus de " + fichiersProperties.photosMax() + " photos par état des lieux.");
        }
        if (type == TypePieceJointe.PV_PDF) {
            edl.getPv().ifPresent(ancien -> {
                edl.getPieces().remove(ancien);
                supprimerApresValidation(ancien.getCleStockage());
            });
        }

        String cle = stockage.enregistrer(contenu, format.extension);
        supprimerSiAnnulation(cle);

        PieceJointe p = new PieceJointe();
        p.setType(type);
        p.setNomOrigine(nomPropre(nomOrigine, format));
        p.setTypeContenu(format.typeContenu);
        p.setTaille(contenu.length);
        p.setCleStockage(cle);
        p.setAjouteLe(LocalDateTime.now(clock));
        edl.ajouterPiece(p);
        reservationRepository.flush(); // persiste l'état des lieux et la pièce (cascade) pour obtenir l'identifiant
        return p;
    }

    @Transactional
    public void supprimerPiece(Long reservationId, Long pieceId) {
        PieceJointe p = piece(pieceId);
        if (!p.getEtatDesLieux().getReservation().getId().equals(reservationId)) {
            throw new RessourceIntrouvableException("Pièce jointe", pieceId);
        }
        p.getEtatDesLieux().getPieces().remove(p);
        supprimerApresValidation(p.getCleStockage());
    }

    public PieceJointe piece(Long pieceId) {
        return pieceJointeRepository.trouverAvecReservation(pieceId)
                .orElseThrow(() -> new RessourceIntrouvableException("Pièce jointe", pieceId));
    }

    public Resource contenu(PieceJointe p) {
        return stockage.lire(p.getCleStockage());
    }

    private Reservation reservation(Long id) {
        return reservationRepository.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Réservation", id));
    }

    private static void verifierMomentAtteint(Reservation r, MomentEtatDesLieux moment) {
        boolean ok = switch (moment) {
            case DEPART -> r.getStatut() == StatutReservation.EN_COURS || r.getStatut() == StatutReservation.TERMINEE;
            case RETOUR -> r.getStatut() == StatutReservation.TERMINEE;
        };
        if (!ok) {
            throw new RegleMetierException("L'état des lieux de " + moment.getLibelle().toLowerCase()
                    + " se fait lors du " + moment.getLibelle().toLowerCase() + " du véhicule.");
        }
    }

    private static String nomPropre(String nom, FormatFichier format) {
        String base = nom == null ? "" : nom.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (base.isEmpty()) base = format == FormatFichier.PDF ? "pv-etat-des-lieux.pdf" : "photo." + format.extension;
        return base.length() > 150 ? base.substring(base.length() - 150) : base;
    }

    /** Le fichier est déjà écrit : on l'efface si la transaction échoue, pour ne pas laisser d'orphelin. */
    private void supprimerSiAnnulation(String cle) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) stockage.supprimer(cle);
            }
        });
    }

    /** Le fichier n'est effacé qu'une fois la suppression validée en base. */
    private void supprimerApresValidation(String cle) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            stockage.supprimer(cle);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                stockage.supprimer(cle);
            }
        });
    }

    enum FormatFichier {
        PDF("pdf", "application/pdf"),
        JPEG("jpg", "image/jpeg"),
        PNG("png", "image/png"),
        WEBP("webp", "image/webp");

        final String extension;
        final String typeContenu;

        FormatFichier(String extension, String typeContenu) {
            this.extension = extension;
            this.typeContenu = typeContenu;
        }

        static FormatFichier detecter(byte[] c) {
            if (commencePar(c, 0, '%', 'P', 'D', 'F', '-')) return PDF;
            if (commencePar(c, 0, 0xFF, 0xD8, 0xFF)) return JPEG;
            if (commencePar(c, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) return PNG;
            if (commencePar(c, 0, 'R', 'I', 'F', 'F') && commencePar(c, 8, 'W', 'E', 'B', 'P')) return WEBP;
            return null;
        }

        private static boolean commencePar(byte[] c, int decalage, int... octets) {
            if (c.length < decalage + octets.length) return false;
            for (int i = 0; i < octets.length; i++) {
                if ((c[decalage + i] & 0xFF) != octets[i]) return false;
            }
            return true;
        }
    }
}
