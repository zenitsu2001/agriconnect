package com.agriconnect.agriconnect.services.dto.messagerie.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Réponse du rafraîchissement d'une conversation.
 *   messages  : les nouveaux messages, plus ceux déjà connus qui ont été modifiés ou supprimés
 *   luJusquA  : mes messages sont lus jusqu'à cet identifiant (affiche « Vu »), null si aucun n'est lu
 *   curseur   : à renvoyer tel quel dans « depuis » au prochain appel (légèrement en arrière de l'heure du serveur,
 *               pour ne manquer aucune modification validée au même instant)
 */
public record MessagesResponse(List<MessageResponse> messages, Long luJusquA, LocalDateTime curseur) {}