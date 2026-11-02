package com.agriconnect.agriconnect.repository.messagerie;

import com.agriconnect.agriconnect.entity.messagerie.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    /** Ouverture d'une conversation : les 100 derniers messages (à remettre dans l'ordre chronologique). */
    List<Message> findTop100ByConversationIdOrderByIdDesc(Long conversationId);

    /** Rafraîchissement : seulement ce qui est arrivé depuis le dernier message connu. */
    List<Message> findByConversationIdAndIdGreaterThanOrderByIdAsc(Long conversationId, Long apres);

    /** Messages déjà connus du client mais modifiés ou supprimés depuis son dernier rafraîchissement. */
    @Query("select m from Message m where m.conversation.id = :conversationId " +
            "and m.id <= :apres and m.dateMiseAJour >= :depuis order by m.id asc")
    List<Message> modifiesDepuis(@Param("conversationId") Long conversationId,
                                 @Param("apres") Long apres,
                                 @Param("depuis") LocalDateTime depuis);

    /** « Vu » : les messages de cet utilisateur sont lus jusqu'à cet identifiant (la lecture marque tout d'un coup). */
    @Query("select max(m.id) from Message m where m.conversation.id = :conversationId " +
            "and m.expediteur.id = :utilisateurId and m.lu = true")
    Long dernierMessageLuId(@Param("conversationId") Long conversationId, @Param("utilisateurId") Long utilisateurId);

    /** Dernier message de chaque conversation : UNE requête pour toute la liste. */
    @Query("select m from Message m where m.id in " +
            "(select max(m2.id) from Message m2 where m2.conversation.id in :conversationIds group by m2.conversation.id)")
    List<Message> derniersMessages(@Param("conversationIds") Collection<Long> conversationIds);

    /** Non-lus de chaque conversation : UNE requête. Lignes {idConversation, nombre}. Un message supprimé ne compte plus. */
    @Query("select m.conversation.id, count(m) from Message m where m.conversation.id in :conversationIds " +
            "and m.expediteur.id <> :utilisateurId and m.lu = false and m.supprime = false group by m.conversation.id")
    List<Object[]> nonLusParConversation(@Param("conversationIds") Collection<Long> conversationIds,
                                         @Param("utilisateurId") Long utilisateurId);

    /** Total des non-lus de l'utilisateur : le badge du menu. */
    @Query("select count(m) from Message m where m.conversation.id in " +
            "(select c.id from Conversation c join c.participants p where p.id = :utilisateurId) " +
            "and m.expediteur.id <> :utilisateurId and m.lu = false and m.supprime = false")
    long totalNonLus(@Param("utilisateurId") Long utilisateurId);

    @Modifying
    @Query("update Message m set m.lu = true " +
            "where m.conversation.id = :conversationId and m.expediteur.id <> :utilisateurId and m.lu = false")
    int marquerLus(@Param("conversationId") Long conversationId, @Param("utilisateurId") Long utilisateurId);
}