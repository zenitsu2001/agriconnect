package com.agriconnect.agriconnect.services.dto.messagerie.response;

/** Les deux pastilles de la barre de navigation, en UN seul appel. */
public record BadgesResponse(long messagesNonLus, long notificationsNonLues) {}