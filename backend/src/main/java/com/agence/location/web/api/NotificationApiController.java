package com.agence.location.web.api;

import com.agence.location.service.notification.NotificationService;
import com.agence.location.web.api.Dtos.CompteurDto;
import com.agence.location.web.api.Dtos.NotificationDto;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Notifications de l'agence (nouvelles réservations, paiements, cautions expirées…). */
@RestController
@RequestMapping("/api/notifications")
public class NotificationApiController {

    private final NotificationService notifications;

    public NotificationApiController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public List<NotificationDto> lister() {
        return notifications.deLAgence().stream().map(NotificationDto::de).toList();
    }

    @GetMapping("/non-lues")
    public CompteurDto nonLues() {
        return new CompteurDto(notifications.nonLuesAgence());
    }

    @PostMapping("/{id}/lue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marquerLue(@PathVariable Long id) {
        notifications.marquerLue(id, null);
    }

    @PostMapping("/lues")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void toutMarquerLu() {
        notifications.toutMarquerLu(null);
    }
}
