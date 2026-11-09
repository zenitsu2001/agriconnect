package com.agriconnect.agriconnect.controller.notification;

import com.agriconnect.agriconnect.services.dto.messagerie.response.NotificationResponse;
import com.agriconnect.agriconnect.services.impl.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Notifications de l'utilisateur connecté (tous profils). */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public List<NotificationResponse> lister(@RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int taille) {
        return notificationService.lister(page, taille);
    }

    @PostMapping("/{id}/lue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marquerLue(@PathVariable Long id) {
        notificationService.marquerLue(id);
    }

    @PostMapping("/lues")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marquerToutesLues() {
        notificationService.marquerToutesLues();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        notificationService.supprimer(id);
    }
}