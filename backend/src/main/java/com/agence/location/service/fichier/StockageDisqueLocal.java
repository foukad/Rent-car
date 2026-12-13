package com.agence.location.service.fichier;

import com.agence.location.service.RessourceIntrouvableException;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
public class StockageDisqueLocal implements StockageFichiers {

    /** Les clés sont générées ici : on refuse tout le reste (pas de « ../ »). */
    private static final Pattern CLE_VALIDE = Pattern.compile("[0-9a-f-]{36}\\.[a-z]{3,4}");

    private final Path racine;

    public StockageDisqueLocal(FichiersProperties props) {
        this.racine = props.repertoire().toAbsolutePath().normalize();
    }

    @Override
    public String enregistrer(byte[] contenu, String extension) {
        String cle = UUID.randomUUID() + "." + extension;
        try {
            Files.createDirectories(racine);
            Files.write(chemin(cle), contenu);
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible d'enregistrer le fichier " + cle, e);
        }
        return cle;
    }

    @Override
    public Resource lire(String cle) {
        Path p = chemin(cle);
        if (!Files.isRegularFile(p)) throw new RessourceIntrouvableException("Fichier", cle);
        return new FileSystemResource(p);
    }

    @Override
    public void supprimer(String cle) {
        try {
            Files.deleteIfExists(chemin(cle));
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de supprimer le fichier " + cle, e);
        }
    }

    private Path chemin(String cle) {
        if (!CLE_VALIDE.matcher(cle).matches()) throw new IllegalArgumentException("Clé de fichier invalide");
        return racine.resolve(cle);
    }
}
