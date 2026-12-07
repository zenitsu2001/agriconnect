package com.agriconnect.agriconnect.repository.tableaubord;

import com.agriconnect.agriconnect.entity.marche.Commande;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Totaux du tableau de bord. Un dépôt à part (il ne fait que des calculs sur plusieurs tables) :
 * on ne touche donc pas aux dépôts existants des stocks et des commandes.
 */
public interface TableauDeBordRepository extends Repository<Commande, Long> {

    /** Variation NETTE du stock en kg depuis une date : entrées moins sorties (sert à retrouver le stock d'il y a 30 jours). */
    @Query("select coalesce(sum(case when m.type = com.agriconnect.agriconnect.enums.TypeMouvement.ENTREE " +
            "then m.quantite else (0 - m.quantite) end), 0) " +
            "from MouvementStock m where m.article.proprietaire.id = :proprietaireId " +
            "and m.article.unite = com.agriconnect.agriconnect.enums.Unite.KG and m.dateMouvement >= :depuis")
    BigDecimal variationNetteKg(@Param("proprietaireId") Long proprietaireId, @Param("depuis") LocalDateTime depuis);

    /**
     * Récoltes entrées en stock (en kg) sur une période, SANS les corrections de quantité :
     * corriger une faute de frappe n'est pas une récolte.
     */
    @Query("select coalesce(sum(m.quantite), 0) from MouvementStock m " +
            "where m.article.proprietaire.id = :proprietaireId " +
            "and m.article.type = com.agriconnect.agriconnect.enums.TypeStock.RECOLTE " +
            "and m.article.unite = com.agriconnect.agriconnect.enums.Unite.KG " +
            "and m.type = com.agriconnect.agriconnect.enums.TypeMouvement.ENTREE " +
            "and (m.motif is null or m.motif <> :motifCorrection) " +
            "and m.dateMouvement >= :debut and m.dateMouvement < :fin")
    BigDecimal recolteKg(@Param("proprietaireId") Long proprietaireId, @Param("debut") LocalDateTime debut,
                         @Param("fin") LocalDateTime fin, @Param("motifCorrection") String motifCorrection);

    /**
     * Ventes (FCFA) : commandes LIVRÉES sur la période. La date de livraison est celle de la dernière modification
     * (une commande livrée ne change plus ensuite).
     */
    @Query("select coalesce(sum(c.montantTotal), 0) from Commande c " +
            "where c.produit.agriculteur.id = :agriculteurId " +
            "and c.statut = com.agriconnect.agriconnect.enums.StatutCommande.LIVREE " +
            "and c.dateModification >= :debut and c.dateModification < :fin")
    BigDecimal ventes(@Param("agriculteurId") Long agriculteurId, @Param("debut") LocalDateTime debut,
                      @Param("fin") LocalDateTime fin);

    /** Commandes reçues qui attendent une réponse (confirmer ou refuser). */
    @Query("select count(c) from Commande c where c.produit.agriculteur.id = :agriculteurId " +
            "and c.statut = com.agriconnect.agriconnect.enums.StatutCommande.EN_ATTENTE")
    long commandesEnAttente(@Param("agriculteurId") Long agriculteurId);
}