package com.agriconnect.agriconnect.repository.messagerie;

import com.agriconnect.agriconnect.entity.messagerie.Notification;
import org.springframework.data.domain.Pageable;            // (l'ancien fichier importait java.awt.print.Pageable : mauvais type)
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByDestinataireIdOrderByDateCreationDesc(Long destinataireId, Pageable pageable);

    long countByDestinataireIdAndLueFalse(Long destinataireId);                // pastille de la cloche

    boolean existsByIdAndDestinataireId(Long id, Long destinataireId);

    @Modifying
    @Query("update Notification n set n.lue = true where n.id = :id and n.destinataire.id = :destinataireId and n.lue = false")
    int marquerLue(@Param("id") Long id, @Param("destinataireId") Long destinataireId);

    @Modifying
    @Query("update Notification n set n.lue = true where n.destinataire.id = :id and n.lue = false")
    int marquerToutesLues(@Param("id") Long destinataireId);

    @Modifying
    @Query("delete from Notification n where n.id = :id and n.destinataire.id = :destinataireId")
    int supprimer(@Param("id") Long id, @Param("destinataireId") Long destinataireId);

    /** Nettoyage : les notifications lues anciennes, puis toutes les très anciennes. */
    @Modifying
    @Query("delete from Notification n where n.lue = true and n.dateCreation < :limite")
    int supprimerLuesAvant(@Param("limite") LocalDateTime limite);

    @Modifying
    @Query("delete from Notification n where n.dateCreation < :limite")
    int supprimerToutesAvant(@Param("limite") LocalDateTime limite);
}