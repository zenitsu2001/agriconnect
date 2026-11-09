package com.agriconnect.agriconnect.services.impl.notification;

import com.agriconnect.agriconnect.entity.messagerie.Notification;
import com.agriconnect.agriconnect.repository.messagerie.NotificationRepository;
import com.agriconnect.agriconnect.repository.metier.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/** Écrit une notification dans sa PROPRE transaction (classe à part pour que @Transactional s'applique). */
@Component
@RequiredArgsConstructor
public class NotificationEcriture {

    private final NotificationRepository notifications;
    private final UtilisateurRepository utilisateurs;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void enregistrer(NotificationEvenement evenement) {
        notifications.save(Notification.builder()
                .destinataire(utilisateurs.getReferenceById(evenement.destinataireId()))
                .type(evenement.type())
                .titre(evenement.cleTitre())
                .message(evenement.cleMessage())
                .parametres(json(evenement.parametres()))
                .lien(evenement.lien())
                .lue(false)
                .build());
    }

    /** JSON minimal {"cle":"valeur"} (chaînes seulement), échappé à la main : aucune dépendance à la version de Jackson. */
    static String json(Map<String, String> valeurs) {
        if (valeurs == null || valeurs.isEmpty()) return null;
        StringBuilder sb = new StringBuilder("{");
        boolean premier = true;
        for (Map.Entry<String, String> e : valeurs.entrySet()) {
            if (!premier) sb.append(',');
            premier = false;
            sb.append('"').append(echapper(e.getKey())).append("\":\"").append(echapper(e.getValue())).append('"');
        }
        String resultat = sb.append('}').toString();
        return resultat.length() <= 500 ? resultat : null;     // la colonne fait 500 caractères : mieux vaut aucun paramètre qu'un JSON coupé
    }

    private static String echapper(String texte) {
        if (texte == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : texte.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> { if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c); }
            }
        }
        return sb.toString();
    }
}