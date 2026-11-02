package com.agriconnect.agriconnect.services.impl.messagerie;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * « En ligne » = a fait un appel à la messagerie ou au badge du menu dans les 75 dernières secondes
 * (la page interroge le serveur toutes les 4 à 30 secondes tant qu'elle est ouverte et visible).
 * Les données restent en mémoire : si l'application tourne sur plusieurs instances, il faudra les partager (Redis par exemple).
 */
@Component
public class PresenceService {

    private static final Duration FENETRE = Duration.ofSeconds(75);

    private final Map<Long, Instant> dernieresActivites = new ConcurrentHashMap<>();

    public void marquerActif(Long utilisateurId) {
        dernieresActivites.put(utilisateurId, Instant.now());
    }

    public boolean enLigne(Long utilisateurId) {
        Instant derniere = dernieresActivites.get(utilisateurId);
        return derniere != null && derniere.isAfter(Instant.now().minus(FENETRE));
    }
}