package com.agriconnect.agriconnect.services.dto.messagerie.response;

import com.agriconnect.agriconnect.services.dto.marche.response.ProduitReference;

import java.time.LocalDateTime;

public record MessageResponse(Long id, Long conversationId, String contenu, String audioUrl,
                              Integer dureeAudioSecondes, String pieceJointeUrl, String pieceJointeNom,
                              LocalDateTime dateEnvoi, boolean mien, boolean lu,
                              boolean modifie, boolean supprime,
                              ProduitReference produit) {}      // la publication jointe, ou null