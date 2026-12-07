package com.agriconnect.agriconnect.services.impl.stock;

import com.agriconnect.agriconnect.entity.metier.Utilisateur;
import com.agriconnect.agriconnect.entity.stock.ArticleStock;
import com.agriconnect.agriconnect.entity.stock.MouvementStock;
import com.agriconnect.agriconnect.enums.FrontCodes;
import com.agriconnect.agriconnect.enums.StatutStock;
import com.agriconnect.agriconnect.enums.TypeMouvement;
import com.agriconnect.agriconnect.enums.TypeNotification;
import com.agriconnect.agriconnect.enums.TypeStock;
import com.agriconnect.agriconnect.enums.Unite;
import com.agriconnect.agriconnect.exception.ApiException;
import com.agriconnect.agriconnect.repository.stock.ArticleStockRepository;
import com.agriconnect.agriconnect.repository.stock.MouvementStockRepository;
import com.agriconnect.agriconnect.security.UtilisateurCourant;
import com.agriconnect.agriconnect.services.dto.stock.request.ArticleStockRequest;
import com.agriconnect.agriconnect.services.dto.stock.request.MouvementStockRequest;
import com.agriconnect.agriconnect.services.dto.stock.request.StockResume;
import com.agriconnect.agriconnect.services.dto.stock.response.ArticleStockResponse;
import com.agriconnect.agriconnect.services.dto.stock.response.MouvementStockResponse;
import com.agriconnect.agriconnect.services.impl.notification.NotificationService;
import com.agriconnect.agriconnect.services.mapper.StockMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Stock d'un agriculteur : récoltes et intrants.
 * Règle d'or : la quantité d'un article ne change QUE par un mouvement (entrée / sortie), pour que l'historique
 * explique toujours le stock. Modifier la quantité d'un article enregistre donc un mouvement de « correction ».
 */
@Service
@RequiredArgsConstructor
public class StockService {

    // Motifs posés par le système : ce sont des clés de traduction que l'interface Angular affiche dans la langue choisie
    public static final String MOTIF_INITIAL = "farmer.stock.motif.initial";
    public static final String MOTIF_CORRECTION = "farmer.stock.motif.correction";

    private final UtilisateurCourant courant;
    private final ArticleStockRepository articles;
    private final MouvementStockRepository mouvements;
    private final StockMapper mapper;
    private final NotificationService notifications;

    // ------------------------------------------------------------------ lecture

    /** GET /api/stock/articles?q=tomate&type=harvest : les articles de l'agriculteur connecté, les plus récents d'abord. */
    @Transactional(readOnly = true)
    public List<ArticleStockResponse> lister(String q, String type) {
        Long proprietaireId = courant.entite().getId();
        TypeStock filtre = (type == null || type.isBlank()) ? null : FrontCodes.fromCode(TypeStock.class, type);
        // La requête fait « like '%' || :q || '%' » : un q null donnerait zéro résultat, d'où la chaîne vide
        String recherche = q == null ? "" : q.trim();
        return articles.rechercher(proprietaireId, recherche, filtre).stream().map(mapper::toResponse).toList();
    }

    /** GET /api/stock/resume : les trois cartes en haut de la page. */
    @Transactional(readOnly = true)
    public StockResume resume() {
        Long proprietaireId = courant.entite().getId();
        LocalDateTime debutDeJournee = LocalDate.now().atStartOfDay();
        return new StockResume(
                articles.totalEnKg(proprietaireId),
                articles.compterStockBas(proprietaireId),
                mouvements.countByArticleProprietaireIdAndTypeAndDateMouvementGreaterThanEqual(
                        proprietaireId, TypeMouvement.ENTREE, debutDeJournee));
    }

    /** GET /api/stock/articles/{id}/mouvements : les 50 derniers mouvements, du plus récent au plus ancien. */
    @Transactional(readOnly = true)
    public List<MouvementStockResponse> historique(Long articleId) {
        articleDuProprietaire(articleId, false);
        return mouvements.findTop50ByArticleIdOrderByDateMouvementDescIdDesc(articleId)
                .stream().map(mapper::toResponse).toList();
    }

    // ------------------------------------------------------------------ écriture

    @Transactional
    public ArticleStockResponse creer(ArticleStockRequest request) {
        Utilisateur proprietaire = courant.entite();
        verifier(request);

        ArticleStock article = mapper.toEntity(request);
        article.setProprietaire(proprietaire);
        article.setRegion(null);                                   // les stocks régionaux sont ceux de l'État
        article.setNom(article.getNom().trim());
        article.setQuantite(arrondir(article.getQuantite()));
        article = articles.save(article);

        if (article.getQuantite().signum() > 0) {                  // le stock de départ compte comme une entrée
            noter(article, TypeMouvement.ENTREE, article.getQuantite(), MOTIF_INITIAL);
        }
        return mapper.toResponse(article);
    }

    @Transactional
    public ArticleStockResponse modifier(Long id, ArticleStockRequest request) {
        ArticleStock article = articleDuProprietaire(id, true);
        verifier(request);

        StatutStock avant = article.getStatut();
        BigDecimal ancienneQuantite = article.getQuantite();
        mapper.mettreAJour(request, article);
        article.setRegion(null);
        article.setNom(article.getNom().trim());
        article.setQuantite(arrondir(article.getQuantite()));

        BigDecimal ecart = article.getQuantite().subtract(ancienneQuantite);
        if (ecart.signum() != 0) {                                 // quantité retouchée : on le garde dans l'historique
            noter(article, ecart.signum() > 0 ? TypeMouvement.ENTREE : TypeMouvement.SORTIE, ecart.abs(), MOTIF_CORRECTION);
        }
        signalerStockBas(article, avant);
        return mapper.toResponse(article);
    }

    /** Supprime l'article et son historique. */
    @Transactional
    public void supprimer(Long id) {
        ArticleStock article = articleDuProprietaire(id, true);
        mouvements.deleteByArticleId(article.getId());
        articles.delete(article);
    }

    /** POST /api/stock/articles/{id}/mouvements : une entrée ou une sortie. Renvoie l'article à jour. */
    @Transactional
    public ArticleStockResponse enregistrerMouvement(Long articleId, MouvementStockRequest request) {
        ArticleStock article = articleDuProprietaire(articleId, true);   // verrou : deux sorties simultanées ne dépassent pas le stock

        StatutStock avant = article.getStatut();
        TypeMouvement type = FrontCodes.fromCode(TypeMouvement.class, request.type());
        BigDecimal quantite = arrondir(request.quantite());
        BigDecimal nouvelle = type == TypeMouvement.ENTREE
                ? article.getQuantite().add(quantite)
                : article.getQuantite().subtract(quantite);
        if (nouvelle.signum() < 0) throw ApiException.conflict("errors.stock.insufficient");

        article.setQuantite(nouvelle);
        String motif = (request.motif() == null || request.motif().isBlank()) ? null : request.motif().trim();
        noter(article, type, quantite, motif);
        signalerStockBas(article, avant);
        return mapper.toResponse(article);
    }

    // ------------------------------------------------------------------ interne

    /** Notification « Stock bas » quand l'article PASSE sous son seuil (pas à chaque mouvement tant qu'il y reste). */
    private void signalerStockBas(ArticleStock article, StatutStock avant) {
        if (avant != StatutStock.BAS && article.getStatut() == StatutStock.BAS) {
            notifications.notifier(article.getProprietaire().getId(), TypeNotification.SYSTEME,
                    "notifications.stock.low.title", "notifications.stock.low.message",
                    Map.of("article", article.getNom()), "/agriculteur/stock");
        }
    }

    private void noter(ArticleStock article, TypeMouvement type, BigDecimal quantite, String motif) {
        mouvements.save(MouvementStock.builder()
                .article(article)
                .type(type)
                .quantite(quantite)
                .dateMouvement(LocalDateTime.now())
                .motif(motif)
                .build());
    }

    /** Un agriculteur ne gère que des récoltes et des intrants (les semences régionales sont gérées par l'État). */
    private void verifier(ArticleStockRequest request) {
        TypeStock type = FrontCodes.fromCode(TypeStock.class, request.type());
        if (type == TypeStock.SEMENCE) throw ApiException.badRequest("errors.stock.typeNotAllowed");
        FrontCodes.fromCode(Unite.class, request.unite());                  // code inconnu : 400

        if (request.seuilBas() != null && request.seuilHaut() != null
                && request.seuilBas().compareTo(request.seuilHaut()) > 0) {
            throw ApiException.badRequest("errors.stock.thresholdsInvalid");
        }
    }

    /** La base stocke deux décimales : on arrondit tout de suite pour que les calculs et la base disent la même chose. */
    private BigDecimal arrondir(BigDecimal valeur) {
        return valeur.setScale(2, RoundingMode.HALF_UP);
    }

    /** L'article d'un AUTRE agriculteur est « introuvable » (on ne révèle pas qu'il existe). */
    private ArticleStock articleDuProprietaire(Long id, boolean verrouiller) {
        Long proprietaireId = courant.entite().getId();
        ArticleStock article = (verrouiller ? articles.verrouillerParId(id) : articles.findById(id))
                .orElseThrow(() -> ApiException.notFound("errors.resource.notFound"));
        if (!article.getProprietaire().getId().equals(proprietaireId)) {
            throw ApiException.notFound("errors.resource.notFound");
        }
        return article;
    }
}