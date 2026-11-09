package com.agriconnect.agriconnect.entity.messagerie;

import com.agriconnect.agriconnect.entity.metier.Utilisateur;
import com.agriconnect.agriconnect.entity.parametre.BaseEntity;
import com.agriconnect.agriconnect.enums.TypeNotification;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

// ===== Notification.java =====  (cloche de la barre supérieure)
@Entity
@Table(name = "notifications", indexes = {
        @Index(columnList = "destinataire_id, lue"),                                  // la pastille de la cloche
        @Index(name = "idx_notif_dest_date", columnList = "destinataire_id, dateCreation")   // la liste, la plus récente d'abord
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @SuperBuilder
public class Notification extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destinataire_id")
    private Utilisateur destinataire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeNotification type;

    /**
     * CLÉ de traduction (ex. « notifications.order.new.title »), pas un texte : l'application existe en français,
     * en anglais et en wolof, et chacun doit lire la notification dans SA langue, même celle reçue hier.
     */
    @Column(nullable = false, length = 200)
    private String titre;

    /** Clé de traduction du message ; ses « {acheteur} », « {produit} »... sont remplis avec les paramètres ci-dessous. */
    @Column(length = 500)
    private String message;

    /** Valeurs à insérer dans le message, au format JSON : {"acheteur":"Awa Diop","produit":"Tomates"}. */
    @Column(length = 500)
    private String parametres;

    @Column(length = 255)
    private String lien;                // route Angular, ex. /agriculteur/orders

    @Column(nullable = false)
    private Boolean lue;

    @PrePersist
    protected void initialiserDefauts() {
        if (lue == null) lue = false;
    }
}