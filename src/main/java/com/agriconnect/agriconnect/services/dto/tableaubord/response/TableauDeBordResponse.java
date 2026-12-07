package com.agriconnect.agriconnect.services.dto.tableaubord.response;

import java.math.BigDecimal;

/**
 * Chiffres du tableau de bord de l'agriculteur.
 *
 * Les variations sont en POURCENTAGE (12.5 = +12,5 %) et valent null quand la période de comparaison est vide
 * (un pourcentage par rapport à zéro n'a pas de sens : l'écran n'affiche alors rien).
 *   stock   : stock total en kg, comparé à celui d'il y a 30 jours
 *   récolte : entrées de récoltes en kg depuis le début du mois, comparées à la MÊME période du mois dernier
 *   ventes  : commandes livrées depuis le début du mois (FCFA), comparées à la MÊME période du mois dernier
 */
public record TableauDeBordResponse(BigDecimal stockTotalKg, Double variationStockPct,
                                    BigDecimal recolteMoisKg, Double variationRecoltePct,
                                    BigDecimal ventesMois, Double variationVentesPct,
                                    long commandesEnAttente, long articlesStockBas) {}