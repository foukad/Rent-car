package com.agence.location.service;

import com.agence.location.domain.Client;
import com.agence.location.repository.ClientRepository;
import com.agence.location.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ClientService {

    private final ClientRepository clientRepository;
    private final ReservationRepository reservationRepository;

    public ClientService(ClientRepository clientRepository, ReservationRepository reservationRepository) {
        this.clientRepository = clientRepository;
        this.reservationRepository = reservationRepository;
    }

    public List<Client> rechercher(String q) {
        return clientRepository.rechercher(q == null ? null : q.trim());
    }

    public Client obtenir(Long id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Client", id));
    }

    @Transactional
    public Client creer(Client client) {
        client.setId(null);
        normaliser(client);
        if (clientRepository.existsByEmailIgnoreCase(client.getEmail())) {
            throw new RegleMetierException("Un client avec l'e-mail " + client.getEmail() + " existe déjà.");
        }
        if (clientRepository.existsByNumeroPermisIgnoreCase(client.getNumeroPermis())) {
            throw new RegleMetierException("Le permis n° " + client.getNumeroPermis() + " est déjà enregistré.");
        }
        return clientRepository.save(client);
    }

    @Transactional
    public Client modifier(Long id, Client donnees) {
        Client c = obtenir(id);
        normaliser(donnees);
        if (clientRepository.existsByEmailIgnoreCaseAndIdNot(donnees.getEmail(), id)) {
            throw new RegleMetierException("Un autre client utilise déjà l'e-mail " + donnees.getEmail() + ".");
        }
        if (clientRepository.existsByNumeroPermisIgnoreCaseAndIdNot(donnees.getNumeroPermis(), id)) {
            throw new RegleMetierException("Le permis n° " + donnees.getNumeroPermis() + " appartient à un autre client.");
        }
        c.setNom(donnees.getNom());
        c.setPrenom(donnees.getPrenom());
        c.setEmail(donnees.getEmail());
        c.setTelephone(donnees.getTelephone());
        c.setAdresse(donnees.getAdresse());
        c.setNumeroPermis(donnees.getNumeroPermis());
        c.setDatePermis(donnees.getDatePermis());
        c.setDateNaissance(donnees.getDateNaissance());
        return c;
    }

    @Transactional
    public void supprimer(Long id) {
        Client c = obtenir(id);
        if (reservationRepository.existsByClientId(id)) {
            throw new RegleMetierException("Ce client a un historique de locations : il ne peut pas être supprimé.");
        }
        clientRepository.delete(c);
    }

    private static void normaliser(Client c) {
        if (c.getEmail() != null) c.setEmail(c.getEmail().trim().toLowerCase());
        if (c.getNumeroPermis() != null) c.setNumeroPermis(c.getNumeroPermis().trim().toUpperCase());
    }
}
