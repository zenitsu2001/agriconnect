package com.agriconnect.agriconnect.services.dto.messagerie.response;

import java.time.LocalDateTime;

/**
 * type : weatherAlert | publication | message | order | system
 * titre et message : clés de traduction ; parametres : JSON des valeurs à insérer (ou null).
 */
public record NotificationResponse(Long id, String type, String titre, String message, String parametres,
                                   String lien, boolean lue, LocalDateTime dateCreation) {}