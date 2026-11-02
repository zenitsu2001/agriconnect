package com.agriconnect.agriconnect.services.dto.marche.response;

import java.math.BigDecimal;

/**
 * Aperçu léger d'une publication, pour la carte jointe à un message.
 * unite : kg | ton | liter | unit | bag      statut : forSale | sold | withdrawn
 * Calculé à chaque lecture : le nom et le prix sont toujours ceux d'aujourd'hui.
 */
public record ProduitReference(Long id, String nom, String emoji, String imagePrincipale,
                               BigDecimal prix, String unite, String statut) {}