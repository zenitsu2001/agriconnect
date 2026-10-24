package com.agriconnect.agriconnect.controller.stock;

import com.agriconnect.agriconnect.services.dto.stock.request.ArticleStockRequest;
import com.agriconnect.agriconnect.services.dto.stock.request.MouvementStockRequest;
import com.agriconnect.agriconnect.services.dto.stock.request.StockResume;
import com.agriconnect.agriconnect.services.dto.stock.response.ArticleStockResponse;
import com.agriconnect.agriconnect.services.dto.stock.response.MouvementStockResponse;
import com.agriconnect.agriconnect.services.impl.stock.StockService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Stock de l'agriculteur connecté (récoltes et intrants). */
@RestController
@RequestMapping("/api/stock")
@PreAuthorize("hasRole('AGRICULTEUR')")
@RequiredArgsConstructor
public class StockController {

    private final StockService stockService;

    /** GET /api/stock/articles?q=tomate&type=harvest */
    @GetMapping("/articles")
    public List<ArticleStockResponse> lister(@RequestParam(required = false) String q,
                                             @RequestParam(required = false) String type) {
        return stockService.lister(q, type);
    }

    /** GET /api/stock/resume : stock total (kg), nombre d'articles au stock bas, entrées du jour. */
    @GetMapping("/resume")
    public StockResume resume() {
        return stockService.resume();
    }

    @PostMapping("/articles")
    @ResponseStatus(HttpStatus.CREATED)
    public ArticleStockResponse creer(@Valid @RequestBody ArticleStockRequest request) {
        return stockService.creer(request);
    }

    @PutMapping("/articles/{id}")
    public ArticleStockResponse modifier(@PathVariable Long id, @Valid @RequestBody ArticleStockRequest request) {
        return stockService.modifier(id, request);
    }

    @DeleteMapping("/articles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        stockService.supprimer(id);
    }

    /** POST /api/stock/articles/{id}/mouvements  { "type": "entry" | "exit", "quantite": 20, "motif": "..." } */
    @PostMapping("/articles/{id}/mouvements")
    @ResponseStatus(HttpStatus.CREATED)
    public ArticleStockResponse enregistrerMouvement(@PathVariable Long id,
                                                     @Valid @RequestBody MouvementStockRequest request) {
        return stockService.enregistrerMouvement(id, request);
    }

    @GetMapping("/articles/{id}/mouvements")
    public List<MouvementStockResponse> historique(@PathVariable Long id) {
        return stockService.historique(id);
    }
}