package com.agriconnect.agriconnect.services.impl.notification;

import com.agriconnect.agriconnect.entity.metier.Utilisateur;
import com.agriconnect.agriconnect.enums.TypeNotification;
import com.agriconnect.agriconnect.exception.ApiException;
import com.agriconnect.agriconnect.repository.messagerie.NotificationRepository;
import com.agriconnect.agriconnect.security.UtilisateurCourant;
import com.agriconnect.agriconnect.services.dto.messagerie.response.NotificationResponse;
import com.agriconnect.agriconnect.services.mapper.PublicationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Notifications (la cloche).
 *
 * POUR NOTIFIER depuis un autre service :
 *     notifications.notifier(destinataireId, TypeNotification.COMMANDE,
 *             "notifications.order.new.title", "notifications.order.new.message",
 *             Map.of("acheteur", ..., "produit", ...), "/agriculteur/orders");
 * La notification n'est écrite QU'APRÈS la validation de la transaction de l'appelant (pas de notification pour une
 * commande finalement annulée), dans sa propre transaction, et une erreur ici ne peut JAMAIS faire échouer l'opération
 * métier déjà validée.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final int TAILLE_MAX = 50;
    private static final int JOURS_CONSERVATION_LUES = 90;
    private static final int JOURS_CONSERVATION_TOUTES = 180;

    private final UtilisateurCourant courant;
    private final NotificationRepository notifications;
    private final NotificationEcriture ecriture;
    private final PublicationMapper mapper;
    private final ApplicationEventPublisher evenements;

    // ---------------------------------------------------------------- émission

    public void notifier(Long destinataireId, TypeNotification type, String cleTitre, String cleMessage,
                         Map<String, String> parametres, String lien) {
        evenements.publishEvent(new NotificationEvenement(destinataireId, type, cleTitre, cleMessage, parametres, lien));
    }

    /** « Awa Diop » : prénom et nom pour les paramètres des messages. */
    public static String nomComplet(Utilisateur utilisateur) {
        String prenom = utilisateur.getPrenom() == null ? "" : utilisateur.getPrenom().strip() + " ";
        return prenom + utilisateur.getNom();
    }

    /**
     * Exécuté après la validation de la transaction de l'appelant (ou tout de suite s'il n'y en a pas).
     * Cette méthode n'est PAS transactionnelle et attrape tout : une exception levée ici remonterait jusqu'à la requête
     * de l'utilisateur alors que son opération est déjà enregistrée.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void surEvenement(NotificationEvenement evenement) {
        try {
            ecriture.enregistrer(evenement);
        } catch (RuntimeException e) {
            log.warn("Notification non enregistrée (destinataire {}, {}) : {}",
                    evenement.destinataireId(), evenement.cleTitre(), e.getMessage());
        }
    }

    // ----------------------------------------------------------------- lecture

    /** GET /api/notifications?page=0&taille=20 : les plus récentes d'abord. */
    @Transactional(readOnly = true)
    public List<NotificationResponse> lister(int page, int taille) {
        Long moiId = courant.entite().getId();
        return notifications.findByDestinataireIdOrderByDateCreationDesc(moiId,
                        PageRequest.of(Math.max(page, 0), Math.min(Math.max(taille, 1), TAILLE_MAX)))
                .stream().map(mapper::toResponse).toList();
    }

    // ------------------------------------------------------------------ actions

    @Transactional
    public void marquerLue(Long id) {
        Long moiId = courant.entite().getId();
        if (notifications.marquerLue(id, moiId) == 0 && !notifications.existsByIdAndDestinataireId(id, moiId)) {
            throw ApiException.notFound("errors.resource.notFound");     // celle d'un autre : « introuvable »
        }
    }

    @Transactional
    public void marquerToutesLues() {
        notifications.marquerToutesLues(courant.entite().getId());
    }

    @Transactional
    public void supprimer(Long id) {
        if (notifications.supprimer(id, courant.entite().getId()) == 0) {
            throw ApiException.notFound("errors.resource.notFound");
        }
    }

    // --------------------------------------------------------------- nettoyage

    /** Appelé chaque nuit : les lues de plus de 90 jours et toutes celles de plus de 180 jours disparaissent. */
    @Transactional
    public int nettoyer() {
        LocalDateTime maintenant = LocalDateTime.now();
        return notifications.supprimerLuesAvant(maintenant.minusDays(JOURS_CONSERVATION_LUES))
                + notifications.supprimerToutesAvant(maintenant.minusDays(JOURS_CONSERVATION_TOUTES));
    }
}