package com.agence.location.service.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Emails texte via le serveur SMTP configuré (spring.mail.*). Envoi asynchrone : une panne SMTP ne bloque pas l'API. */
@Component
public class CanalEmail implements CanalNotification {

    private static final Logger log = LoggerFactory.getLogger(CanalEmail.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final NotificationProperties props;

    public CanalEmail(ObjectProvider<JavaMailSender> mailSender, NotificationProperties props) {
        this.mailSender = mailSender;
        this.props = props;
    }

    @Override
    @Async
    public void envoyer(String destinataireEmail, boolean pourAgence, String titre, String message) {
        if (destinataireEmail == null || destinataireEmail.isBlank()) return;
        JavaMailSender sender = mailSender.getIfAvailable();
        if (!props.emailActif() || sender == null) {
            log.info("[email non envoyé, location.notifications.email-actif=false] à {} : {}", destinataireEmail, titre);
            return;
        }
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(props.expediteur());
        mail.setTo(destinataireEmail);
        mail.setSubject(titre);
        mail.setText(message + "\n\n--\nLocation Véhicules");
        try {
            sender.send(mail);
        } catch (MailException e) {
            log.warn("Échec de l'envoi de l'email « {} » à {} : {}", titre, destinataireEmail, e.getMessage());
        }
    }
}
