package com.agriconnect.agriconnect.controller.messagerie;

import com.agriconnect.agriconnect.services.dto.messagerie.request.MessageRequest;
import com.agriconnect.agriconnect.services.dto.messagerie.request.NouvelleConversationRequest;
import com.agriconnect.agriconnect.services.dto.messagerie.response.ConversationResponse;
import com.agriconnect.agriconnect.services.dto.messagerie.response.MessageResponse;
import com.agriconnect.agriconnect.services.dto.messagerie.response.MessagesResponse;
import com.agriconnect.agriconnect.services.dto.messagerie.response.NonLusResponse;
import com.agriconnect.agriconnect.services.impl.messagerie.MessagerieService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/** Messagerie : ouverte à tous les profils connectés (chacun ne voit que ses propres conversations). */
@RestController
@RequestMapping("/api/conversations")
@RequiredArgsConstructor
public class ConversationController {

    private final MessagerieService messagerieService;

    @GetMapping
    public List<ConversationResponse> lister() {
        return messagerieService.lister();
    }

    /** Ouvre (ou crée) la conversation avec un contact. Appelé par les boutons « Contacter » du marché et des commandes. */
    @PostMapping
    public ConversationResponse ouvrir(@Valid @RequestBody NouvelleConversationRequest request) {
        return messagerieService.ouvrir(request);
    }

    /** Total des non-lus : le badge du menu. */
    @GetMapping("/non-lus")
    public NonLusResponse nonLus() {
        return messagerieService.nonLus();
    }

    /** GET /api/conversations/{id}/messages?apres=123&depuis=2026-10-24T10:30:00 */
    @GetMapping("/{id}/messages")
    public MessagesResponse messages(@PathVariable Long id,
                                     @RequestParam(required = false) Long apres,
                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime depuis) {
        return messagerieService.messages(id, apres, depuis);
    }

    @PostMapping("/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse envoyer(@PathVariable Long id, @RequestBody MessageRequest request) {
        return messagerieService.envoyer(id, request);
    }

    @PutMapping("/{id}/messages/{messageId}")
    public MessageResponse modifier(@PathVariable Long id, @PathVariable Long messageId, @RequestBody MessageRequest request) {
        return messagerieService.modifier(id, messageId, request);
    }

    @DeleteMapping("/{id}/messages/{messageId}")
    public MessageResponse supprimer(@PathVariable Long id, @PathVariable Long messageId) {
        return messagerieService.supprimer(id, messageId);
    }

    @PostMapping("/{id}/lus")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marquerLus(@PathVariable Long id) {
        messagerieService.marquerLus(id);
    }
}