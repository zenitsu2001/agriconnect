package com.agriconnect.agriconnect.services.impl.notification;

import com.agriconnect.agriconnect.enums.ObjetPaiement;
import com.agriconnect.agriconnect.enums.StatutPaiement;
import com.agriconnect.agriconnect.enums.TypeNotification;
import com.agriconnect.agriconnect.paiement.PaiementTraiteEvent;
import com.agriconnect.agriconnect.repository.abonnement.PaiementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Notifie l'utilisateur quand son paiement aboutit ou échoue. Se branche sur l'événement que PaiementService publie
 * déjà : le code des paiements n'est pas modifié.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationsPaiement {

    private final PaiementRepository paiements;
    private final NotificationService notifications;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void surPaiementTraite(PaiementTraiteEvent evenement) {
        try {
            if (evenement.statut() != StatutPaiement.REUSSI && evenement.statut() != StatutPaiement.ECHOUE) return;

            // Lecture simple de l'identifiant (le paiement est déjà dans la session de la transaction qui vient de se terminer)
            Long utilisateurId = paiements.findById(evenement.paiementId())
                    .map(p -> p.getUtilisateur().getId()).orElse(null);
            if (utilisateurId == null) return;

            boolean abonnement = evenement.objet() == ObjetPaiement.ABONNEMENT;
            String lien = abonnement ? "/subscribe" : "/agriculteur/marketplace";

            if (evenement.statut() == StatutPaiement.REUSSI) {
                String base = abonnement ? "notifications.payment.subscription.success" : "notifications.payment.boost.success";
                notifications.notifier(utilisateurId, TypeNotification.SYSTEME, base + ".title", base + ".message", null, lien);
            } else {
                notifications.notifier(utilisateurId, TypeNotification.SYSTEME,
                        "notifications.payment.failed.title", "notifications.payment.failed.message", null, lien);
            }
        } catch (RuntimeException e) {
            log.warn("Notification de paiement non créée (paiement {}) : {}", evenement.paiementId(), e.getMessage());
        }
    }
}