package com.agriconnect.agriconnect.repository.messagerie;

import com.agriconnect.agriconnect.entity.messagerie.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    /** Mes conversations AVEC leurs participants dans la même requête (pas une requête par conversation). */
    @Query("select distinct c from Conversation c join fetch c.participants " +
            "where c.id in (select c2.id from Conversation c2 join c2.participants p where p.id = :utilisateurId) " +
            "order by c.derniereActivite desc")
    List<Conversation> findAvecParticipants(@Param("utilisateurId") Long utilisateurId);

    /** Test léger (sans rien charger) : cet utilisateur fait-il partie de la conversation ? Appelé à chaque rafraîchissement. */
    @Query("select count(c) > 0 from Conversation c join c.participants p where c.id = :conversationId and p.id = :utilisateurId")
    boolean estParticipant(@Param("conversationId") Long conversationId, @Param("utilisateurId") Long utilisateurId);

    /** Conversation existante entre deux utilisateurs (pour éviter les doublons). */
    @Query("""
            select c from Conversation c
            where size(c.participants) = 2
              and exists (select 1 from c.participants p where p.id = :a)
              and exists (select 1 from c.participants p where p.id = :b)
            """)
    Optional<Conversation> findEntre(@Param("a") Long a, @Param("b") Long b);
}