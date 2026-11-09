package com.agriconnect.agriconnect.services.impl.notification;

import com.agriconnect.agriconnect.enums.TypeNotification;

import java.util.Map;

/** Demande de notification, publiée par un service métier et traitée APRÈS la validation de sa transaction. */
public record NotificationEvenement(Long destinataireId, TypeNotification type, String cleTitre, String cleMessage,
                                    Map<String, String> parametres, String lien) {}