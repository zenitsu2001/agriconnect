package com.agriconnect.agriconnect.services.impl.notification;

import com.agriconnect.agriconnect.exception.ApiException;
import com.agriconnect.agriconnect.repository.messagerie.MessageRepository;
import com.agriconnect.agriconnect.repository.messagerie.NotificationRepository;
import com.agriconnect.agriconnect.repository.metier.UtilisateurRepository;
import com.agriconnect.agriconnect.security.UtilisateurCourant;
import com.agriconnect.agriconnect.services.dto.messagerie.response.BadgesResponse;
import com.agriconnect.agriconnect.services.impl.messagerie.PresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les pastilles de la barre de navigation (messages non lus, notifications non lues) en UN seul appel :
 * chaque utilisateur connecté le fait toutes les 30 secondes, autant n'envoyer qu'une requête.
 */
@Service
@RequiredArgsConstructor
public class BadgesService {

    private final UtilisateurCourant courant;
    private final UtilisateurRepository utilisateurs;
    private final MessageRepository messages;
    private final NotificationRepository notifications;
    private final PresenceService presence;

    @Transactional(readOnly = true)
    public BadgesResponse badges() {
        Long moiId = courant.id();                                    // le jeton suffit : on ne charge pas l'utilisateur
        if (!utilisateurs.existsByIdAndActifTrue(moiId)) throw ApiException.unauthorized("errors.auth.accountDisabled");
        presence.marquerActif(moiId);                                 // une page de l'application est ouverte : « en ligne »
        return new BadgesResponse(messages.totalNonLus(moiId), notifications.countByDestinataireIdAndLueFalse(moiId));
    }
}