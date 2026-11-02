package com.agriconnect.agriconnect.services.impl.messagerie;

import com.agriconnect.agriconnect.entity.marche.Produit;
import com.agriconnect.agriconnect.entity.messagerie.Conversation;
import com.agriconnect.agriconnect.entity.messagerie.Message;
import com.agriconnect.agriconnect.entity.metier.Utilisateur;
import com.agriconnect.agriconnect.enums.StatutProduit;
import com.agriconnect.agriconnect.exception.ApiException;
import com.agriconnect.agriconnect.repository.marche.ProduitRepository;
import com.agriconnect.agriconnect.repository.messagerie.ConversationRepository;
import com.agriconnect.agriconnect.repository.messagerie.MessageRepository;
import com.agriconnect.agriconnect.repository.metier.UtilisateurRepository;
import com.agriconnect.agriconnect.security.UtilisateurCourant;
import com.agriconnect.agriconnect.services.dto.messagerie.request.MessageRequest;
import com.agriconnect.agriconnect.services.dto.messagerie.request.NouvelleConversationRequest;
import com.agriconnect.agriconnect.services.dto.messagerie.response.ConversationResponse;
import com.agriconnect.agriconnect.services.dto.messagerie.response.MessageResponse;
import com.agriconnect.agriconnect.services.dto.messagerie.response.MessagesResponse;
import com.agriconnect.agriconnect.services.dto.messagerie.response.NonLusResponse;
import com.agriconnect.agriconnect.services.mapper.MessagerieMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Messagerie entre utilisateurs : conversations à deux, messages texte (envoi, modification, suppression),
 * non-lus, « Vu », présence.
 *
 * Les points appelés en boucle par les écrans (liste, rafraîchissement d'une conversation, badge du menu) sont écrits
 * pour coûter très peu : aucun chargement de l'utilisateur, un nombre FIXE de requêtes quel que soit le nombre de
 * conversations, et uniquement les messages nouveaux ou changés.
 */
@Service
@RequiredArgsConstructor
public class MessagerieService {

    private static final int TAILLE_MAX_MESSAGE = 2000;
    /** Un message se modifie pendant ce délai ; il se supprime à tout moment. */
    private static final Duration DELAI_MODIFICATION = Duration.ofMinutes(15);
    /** Le curseur renvoyé au client recule de quelques secondes : une modification validée au même instant n'est jamais manquée. */
    private static final Duration CHEVAUCHEMENT_CURSEUR = Duration.ofSeconds(5);

    private final UtilisateurCourant courant;
    private final UtilisateurRepository utilisateurs;
    private final ProduitRepository produits;
    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final MessagerieMapper mapper;
    private final PresenceService presence;

    // ------------------------------------------------------------ conversations

    /** GET /api/conversations : mes conversations, la plus récente d'abord (4 requêtes en tout, quel que soit leur nombre). */
    @Transactional(readOnly = true)
    public List<ConversationResponse> lister() {
        Long moiId = idActif();
        presence.marquerActif(moiId);
        return resumes(conversations.findAvecParticipants(moiId), moiId);
    }

    /** POST /api/conversations { contactId } : ouvre la conversation avec ce contact, ou la crée si elle n'existe pas. */
    @Transactional
    public ConversationResponse ouvrir(NouvelleConversationRequest request) {
        Utilisateur moi = courant.entite();
        presence.marquerActif(moi.getId());
        if (moi.getId().equals(request.contactId())) {
            throw ApiException.badRequest("errors.messaging.selfConversation");
        }
        Utilisateur contact = utilisateurs.findById(request.contactId())
                .filter(u -> Boolean.TRUE.equals(u.getActif()))
                .orElseThrow(() -> ApiException.notFound("errors.resource.notFound"));

        Conversation conversation = conversations.findEntre(moi.getId(), contact.getId())
                .orElseGet(() -> conversations.save(Conversation.builder()
                        .participants(new HashSet<>(Set.of(moi, contact)))
                        .derniereActivite(LocalDateTime.now())
                        .build()));
        return resumes(List.of(conversation), moi.getId()).get(0);
    }

    /** GET /api/conversations/non-lus : le badge du menu (appelé toutes les 30 s par chaque utilisateur connecté). */
    @Transactional(readOnly = true)
    public NonLusResponse nonLus() {
        Long moiId = idActif();
        presence.marquerActif(moiId);          // une page de l'application est ouverte : la personne est « en ligne »
        return new NonLusResponse(messages.totalNonLus(moiId));
    }

    // ----------------------------------------------------------------- messages

    /**
     * GET /api/conversations/{id}/messages
     *   sans « apres » : les 100 derniers messages (ouverture de la conversation) ;
     *   avec « apres=ID&depuis=CURSEUR » : les messages plus récents que ID, plus ceux déjà connus qui ont été
     *   modifiés ou supprimés depuis CURSEUR. La réponse indique aussi jusqu'où mes messages sont lus (« Vu »).
     */
    @Transactional(readOnly = true)
    public MessagesResponse messages(Long conversationId, Long apres, LocalDateTime depuis) {
        Long moiId = idActif();
        presence.marquerActif(moiId);
        verifierParticipant(conversationId, moiId);

        LocalDateTime maintenant = LocalDateTime.now();
        List<Message> liste;
        if (apres == null) {
            liste = new ArrayList<>(messages.findTop100ByConversationIdOrderByIdDesc(conversationId));
            Collections.reverse(liste);
        } else {
            liste = new ArrayList<>(messages.findByConversationIdAndIdGreaterThanOrderByIdAsc(conversationId, apres));
            if (depuis != null) {
                liste.addAll(messages.modifiesDepuis(conversationId, apres, depuis));   // ids différents : jamais de doublon
                liste.sort(Comparator.comparing(Message::getId));
            }
        }
        List<MessageResponse> reponses = liste.stream().map(m -> mapper.toResponse(m, moiId)).toList();
        Long luJusquA = messages.dernierMessageLuId(conversationId, moiId);
        return new MessagesResponse(reponses, luJusquA, maintenant.minus(CHEVAUCHEMENT_CURSEUR));
    }

    @Transactional
    public MessageResponse envoyer(Long conversationId, MessageRequest request) {
        Utilisateur moi = courant.entite();
        presence.marquerActif(moi.getId());
        Conversation conversation = conversationDe(conversationId, moi.getId());

        refuserPiecesJointes(request);
        String texte = texteValide(request.contenu());
        Produit produit = request.produitId() == null ? null : produitJoignable(request.produitId(), conversation);

        Message message = messages.save(Message.builder()
                .conversation(conversation)
                .expediteur(moi)
                .contenu(texte)
                .produit(produit)
                .dateEnvoi(LocalDateTime.now())
                .lu(false)
                .modifie(false)
                .supprime(false)
                .build());
        conversation.setDerniereActivite(message.getDateEnvoi());     // la conversation remonte en tête de liste
        return mapper.toResponse(message, moi.getId());
    }

    /** PUT /api/conversations/{id}/messages/{messageId} : modifie le texte de MON message, dans les 15 minutes. */
    @Transactional
    public MessageResponse modifier(Long conversationId, Long messageId, MessageRequest request) {
        Utilisateur moi = courant.entite();
        presence.marquerActif(moi.getId());
        Message message = messageDeAuteur(conversationId, messageId, moi.getId());

        if (Boolean.TRUE.equals(message.getSupprime())) throw ApiException.notFound("errors.resource.notFound");
        if (message.getContenu() == null) throw ApiException.badRequest("errors.messaging.notEditable");   // vocal, pièce jointe
        refuserPiecesJointes(request);
        String texte = texteValide(request.contenu());
        if (Duration.between(message.getDateEnvoi(), LocalDateTime.now()).compareTo(DELAI_MODIFICATION) > 0) {
            throw ApiException.conflict("errors.messaging.editExpired");
        }

        if (!texte.equals(message.getContenu())) {                   // rien de changé : on ne marque pas « modifié »
            message.setContenu(texte);
            message.setModifie(true);
            message.setDateMiseAJour(LocalDateTime.now());
        }
        return mapper.toResponse(message, moi.getId());
    }

    /**
     * DELETE /api/conversations/{id}/messages/{messageId} : supprime MON message pour tout le monde.
     * Le contenu est effacé (pas seulement masqué) ; la ligne reste pour que la discussion garde son ordre.
     */
    @Transactional
    public MessageResponse supprimer(Long conversationId, Long messageId) {
        Utilisateur moi = courant.entite();
        presence.marquerActif(moi.getId());
        Message message = messageDeAuteur(conversationId, messageId, moi.getId());

        if (!Boolean.TRUE.equals(message.getSupprime())) {           // déjà supprimé : l'appel est sans effet
            message.setContenu(null);
            message.setAudioUrl(null);
            message.setDureeAudioSecondes(null);
            message.setPieceJointeUrl(null);
            message.setPieceJointeNom(null);
            message.setProduit(null);                                // la carte du produit disparaît avec le message
            message.setSupprime(true);
            message.setDateMiseAJour(LocalDateTime.now());
        }
        return mapper.toResponse(message, moi.getId());
    }

    /** POST /api/conversations/{id}/lus : marque comme lus les messages que l'autre personne m'a envoyés. */
    @Transactional
    public void marquerLus(Long conversationId) {
        Long moiId = idActif();
        presence.marquerActif(moiId);
        verifierParticipant(conversationId, moiId);
        messages.marquerLus(conversationId, moiId);
    }

    // ------------------------------------------------------------------ interne

    /** Résumés de plusieurs conversations avec un nombre FIXE de requêtes : derniers messages (1) et non-lus (1). */
    private List<ConversationResponse> resumes(List<Conversation> liste, Long moiId) {
        if (liste.isEmpty()) return List.of();
        List<Long> ids = liste.stream().map(Conversation::getId).toList();

        Map<Long, Message> derniers = messages.derniersMessages(ids).stream()
                .collect(Collectors.toMap(m -> m.getConversation().getId(), Function.identity()));
        Map<Long, Long> nonLus = messages.nonLusParConversation(ids, moiId).stream()
                .collect(Collectors.toMap(ligne -> (Long) ligne[0], ligne -> (Long) ligne[1]));

        return liste.stream().map(conversation -> {
            Utilisateur contact = mapper.autreParticipant(conversation, moiId);
            boolean enLigne = contact != null && presence.enLigne(contact.getId());
            return mapper.toResponse(conversation, contact, derniers.get(conversation.getId()),
                    nonLus.getOrDefault(conversation.getId(), 0L), enLigne);
        }).toList();
    }

    /** Appels en boucle : on vérifie le jeton ET que le compte est toujours actif, sans charger l'utilisateur. */
    private Long idActif() {
        Long id = courant.id();
        if (!utilisateurs.existsByIdAndActifTrue(id)) throw ApiException.unauthorized("errors.auth.accountDisabled");
        return id;
    }

    /** Une conversation dont je ne fais pas partie est « introuvable » (on ne révèle pas qu'elle existe). */
    private void verifierParticipant(Long conversationId, Long utilisateurId) {
        if (!conversations.estParticipant(conversationId, utilisateurId)) {
            throw ApiException.notFound("errors.resource.notFound");
        }
    }

    private Conversation conversationDe(Long id, Long utilisateurId) {
        Conversation conversation = conversations.findById(id)
                .orElseThrow(() -> ApiException.notFound("errors.resource.notFound"));
        boolean participant = conversation.getParticipants().stream().anyMatch(u -> u.getId().equals(utilisateurId));
        if (!participant) throw ApiException.notFound("errors.resource.notFound");
        return conversation;
    }

    /** Le message existe dans cette conversation, j'en fais partie, et j'en suis l'auteur (sinon 403). */
    private Message messageDeAuteur(Long conversationId, Long messageId, Long moiId) {
        verifierParticipant(conversationId, moiId);
        Message message = messages.findById(messageId)
                .filter(m -> m.getConversation().getId().equals(conversationId))
                .orElseThrow(() -> ApiException.notFound("errors.resource.notFound"));
        if (!message.getExpediteur().getId().equals(moiId)) throw ApiException.forbidden("errors.messaging.notAuthor");
        return message;
    }

    /**
     * La publication jointe doit exister, ne pas être retirée, et son vendeur doit faire partie de la conversation :
     * on ne peut pas coller n'importe quelle publication du marché dans une discussion qui n'a rien à voir.
     */
    private Produit produitJoignable(Long produitId, Conversation conversation) {
        Produit produit = produits.findById(produitId)
                .filter(p -> p.getStatut() != StatutProduit.RETIRE)
                .orElseThrow(() -> ApiException.notFound("errors.resource.notFound"));
        Long vendeurId = produit.getAgriculteur().getId();
        boolean vendeurPresent = conversation.getParticipants().stream().anyMatch(u -> u.getId().equals(vendeurId));
        if (!vendeurPresent) throw ApiException.badRequest("errors.messaging.productNotInConversation");
        return produit;
    }

    /** Refusés plutôt qu'ignorés : un champ audioUrl ou pieceJointeUrl libre serait un lien choisi par l'expéditeur. */
    private void refuserPiecesJointes(MessageRequest request) {
        if (request.audioUrl() != null || request.pieceJointeUrl() != null) {
            throw ApiException.badRequest("errors.messaging.attachmentsUnsupported");
        }
    }

    private String texteValide(String contenu) {
        String texte = contenu == null ? "" : contenu.strip();
        if (texte.isEmpty()) throw ApiException.badRequest("errors.messaging.emptyMessage");
        if (texte.length() > TAILLE_MAX_MESSAGE) throw ApiException.badRequest("errors.messaging.tooLong");
        return texte;
    }
}