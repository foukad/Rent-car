package com.agence.location.service.fichier;

import com.agence.location.securite.SecuriteProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;

/**
 * Liens de téléchargement signés et temporaires vers un PV ou une photo. Ils permettent aux applications
 * d'ouvrir le fichier dans le navigateur ou le lecteur PDF du téléphone sans y transmettre le jeton de session.
 * La clé est dérivée du secret JWT mais distincte : une signature de lien ne vaut pas jeton d'API.
 */
@Component
public class LiensFichiers {

    public static final Duration VALIDITE = Duration.ofMinutes(10);

    private final byte[] cle;
    private final Clock clock;

    public LiensFichiers(SecuriteProperties securite, Clock clock) {
        this.cle = hmac("location-fichiers".getBytes(StandardCharsets.UTF_8),
                securite.jwtSecret().getBytes(StandardCharsets.UTF_8));
        this.clock = clock;
    }

    /** Chemin relatif à la racine du serveur, par ex. {@code /fichiers/12?expire=…&signature=…}. */
    public String chemin(Long pieceId) {
        long expire = clock.instant().plus(VALIDITE).getEpochSecond();
        return "/fichiers/" + pieceId + "?expire=" + expire + "&signature=" + signer(pieceId, expire);
    }

    public boolean valide(Long pieceId, long expire, String signature) {
        if (signature == null || clock.instant().getEpochSecond() > expire) return false;
        return MessageDigest.isEqual(signer(pieceId, expire).getBytes(StandardCharsets.US_ASCII),
                signature.getBytes(StandardCharsets.US_ASCII));
    }

    private String signer(Long pieceId, long expire) {
        byte[] sig = hmac(cle, (pieceId + ":" + expire).getBytes(StandardCharsets.UTF_8));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(sig);
    }

    private static byte[] hmac(byte[] cle, byte[] donnees) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(cle, "HmacSHA256"));
            return mac.doFinal(donnees);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
