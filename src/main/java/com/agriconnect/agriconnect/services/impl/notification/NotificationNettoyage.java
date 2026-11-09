package com.agriconnect.agriconnect.services.impl.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Tâche de nuit (@EnableScheduling est déjà activé dans PaiementConfig). */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationNettoyage {

    private final NotificationService notificationService;

    @Scheduled(cron = "0 30 3 * * *")          // chaque nuit à 3 h 30
    public void nettoyer() {
        int supprimees = notificationService.nettoyer();
        if (supprimees > 0) log.info("Notifications anciennes supprimées : {}", supprimees);
    }
}