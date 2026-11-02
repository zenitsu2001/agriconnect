package com.agriconnect.agriconnect.services.mapper;

import com.agriconnect.agriconnect.entity.messagerie.Conversation;
import com.agriconnect.agriconnect.entity.messagerie.Message;
import com.agriconnect.agriconnect.entity.metier.Utilisateur;
import com.agriconnect.agriconnect.services.config.CentralConfig;
import com.agriconnect.agriconnect.services.dto.messagerie.response.ConversationResponse;
import com.agriconnect.agriconnect.services.dto.messagerie.response.MessageResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

// ===== MessagerieMapper.java =====
// (la méthode toEntity(MessageRequest) a disparu : les messages sont construits à la main dans le service,
//  pour ne jamais copier des champs envoyés par le client comme audioUrl ou pieceJointeUrl)
@Mapper(config = CentralConfig.class, uses = {UtilisateurMapper.class, ProduitMapper.class})   // ProduitMapper : carte du produit joint
public interface MessagerieMapper {

    /** `mien` : le message a été écrit par l'utilisateur connecté. */
    @Mapping(source = "message.conversation.id", target = "conversationId")
    @Mapping(target = "mien", expression = "java(message.getExpediteur().getId().equals(utilisateurId))")
    MessageResponse toResponse(Message message, Long utilisateurId);

    /** Le contact, le dernier message, les non-lus et la présence sont fournis par le service. */
    @Mapping(source = "conversation.id", target = "id")
    @Mapping(source = "conversation.derniereActivite", target = "derniereActivite")
    @Mapping(source = "contact", target = "contact")
    @Mapping(source = "dernier.contenu", target = "dernierMessage")
    @Mapping(target = "dernierMessageVocal", expression = "java(dernier != null && dernier.getAudioUrl() != null)")
    @Mapping(target = "dernierMessageSupprime", expression = "java(dernier != null && Boolean.TRUE.equals(dernier.getSupprime()))")
    @Mapping(source = "nonLus", target = "nonLus")
    @Mapping(source = "enLigne", target = "enLigne")
    ConversationResponse toResponse(Conversation conversation, Utilisateur contact, Message dernier,
                                    long nonLus, boolean enLigne);

    default Utilisateur autreParticipant(Conversation conversation, Long utilisateurId) {
        return conversation.getParticipants().stream()
                .filter(u -> !u.getId().equals(utilisateurId))
                .findFirst().orElse(null);
    }
}