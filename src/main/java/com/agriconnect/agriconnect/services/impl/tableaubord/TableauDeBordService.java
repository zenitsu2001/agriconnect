package com.agriconnect.agriconnect.services.impl.tableaubord;

import com.agriconnect.agriconnect.repository.stock.ArticleStockRepository;
import com.agriconnect.agriconnect.repository.tableaubord.TableauDeBordRepository;
import com.agriconnect.agriconnect.security.UtilisateurCourant;
import com.agriconnect.agriconnect.services.dto.tableaubord.response.TableauDeBordResponse;
import com.agriconnect.agriconnect.services.impl.stock.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Tableau de bord de l'agriculteur : UN appel qui calcule toutes les cartes.
 * Les mois commencent et finissent à minuit UTC (le serveur est réglé en UTC) ; pour Dakar, c'est la même heure.
 */
@Service
@RequiredArgsConstructor
public class TableauDeBordService {

    private final UtilisateurCourant courant;
    private final ArticleStockRepository articles;
    private final TableauDeBordRepository bord;

    @Transactional(readOnly = true)
    public TableauDeBordResponse tableauDeBord() {
        Long id = courant.entite().getId();
        LocalDateTime maintenant = LocalDateTime.now();

        // --- Stock : maintenant, comparé à il y a 30 jours (stock d'alors = stock actuel moins les mouvements nets depuis)
        BigDecimal stock = articles.totalEnKg(id);
        BigDecimal stockIlYA30Jours = stock.subtract(bord.variationNetteKg(id, maintenant.minusDays(30)));

        // --- Mois en cours, comparé à la MÊME période du mois dernier (sinon, le 3 du mois, tout paraîtrait en forte baisse)
        LocalDateTime debutMois = maintenant.toLocalDate().withDayOfMonth(1).atStartOfDay();
        LocalDateTime debutMoisDernier = debutMois.minusMonths(1);
        LocalDateTime memePeriodeMoisDernier = debutMoisDernier.plus(Duration.between(debutMois, maintenant));
        if (memePeriodeMoisDernier.isAfter(debutMois)) memePeriodeMoisDernier = debutMois;     // 31 jours contre un mois de 30

        BigDecimal recolte = bord.recolteKg(id, debutMois, maintenant, StockService.MOTIF_CORRECTION);
        BigDecimal recolteAvant = bord.recolteKg(id, debutMoisDernier, memePeriodeMoisDernier, StockService.MOTIF_CORRECTION);
        BigDecimal ventes = bord.ventes(id, debutMois, maintenant);
        BigDecimal ventesAvant = bord.ventes(id, debutMoisDernier, memePeriodeMoisDernier);

        return new TableauDeBordResponse(
                stock, variation(stock, stockIlYA30Jours),
                recolte, variation(recolte, recolteAvant),
                ventes, variation(ventes, ventesAvant),
                bord.commandesEnAttente(id), articles.compterStockBas(id));
    }

    /** (actuel − avant) / avant, en %, arrondi à une décimale ; null si « avant » n'est pas positif. */
    private static Double variation(BigDecimal actuel, BigDecimal avant) {
        if (avant == null || avant.signum() <= 0) return null;
        return actuel.subtract(avant)
                .multiply(BigDecimal.valueOf(100))
                .divide(avant, 1, RoundingMode.HALF_UP)
                .doubleValue();
    }
}