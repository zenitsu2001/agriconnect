package com.agriconnect.agriconnect.entity.messagerie;

import com.agriconnect.agriconnect.entity.marche.Produit;
import com.agriconnect.agriconnect.entity.metier.Utilisateur;
import com.agriconnect.agriconnect.entity.parametre.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

// ===== Message.java =====  (texte, vocal ou pièce jointe)
@Entity
@Table(name = "messages", indexes = {
        @Index(columnList = "conversation_id, dateEnvoi"),
        @Index(name = "idx_messages_conv_exp_lu", columnList = "conversation_id, expediteur_id, lu"),   // non-lus et « Vu »
        @Index(name = "idx_messages_conv_maj", columnList = "conversation_id, dateMiseAJour")           // modifiés / supprimés
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @SuperBuilder
public class Message extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id")
    private Conversation conversation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expediteur_id")
    private Utilisateur expediteur;

    /** Publication du marché dont parle ce message (facultatif) : l'autre personne voit tout de suite de quel produit il s'agit. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "produit_id")
    private Produit produit;

    @Column(columnDefinition = "TEXT")
    private String contenu;                 // null pour un message vocal, ou un message supprimé

    @Column(length = 255) private String audioUrl;
    private Integer dureeAudioSecondes;

    @Column(length = 255) private String pieceJointeUrl;
    @Column(length = 150) private String pieceJointeNom;

    @Column(nullable = false)
    private LocalDateTime dateEnvoi;

    @Column(nullable = false)
    private Boolean lu;

    /** Le texte a été modifié après l'envoi (affiche « modifié »). */
    @Column(nullable = false)
    @ColumnDefault("false")                 // les messages déjà en base prennent cette valeur lors de l'ajout de la colonne
    private Boolean modifie;

    /** Supprimé par son auteur pour tout le monde : le contenu est effacé, la ligne reste pour garder l'ordre de la discussion. */
    @Column(nullable = false)
    @ColumnDefault("false")
    private Boolean supprime;

    /** Dernière modification ou suppression : l'écran de l'autre personne s'en sert pour se mettre à jour. */
    private LocalDateTime dateMiseAJour;

    @PrePersist
    protected void initialiserDefauts() {
        if (lu == null) lu = false;
        if (modifie == null) modifie = false;
        if (supprime == null) supprime = false;
        if (dateEnvoi == null) dateEnvoi = LocalDateTime.now();
    }
}