package com.agriconnect.agriconnect.controller.tableaubord;

import com.agriconnect.agriconnect.services.dto.tableaubord.response.TableauDeBordResponse;
import com.agriconnect.agriconnect.services.impl.tableaubord.TableauDeBordService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/agriculteurs/me/tableau-de-bord : les cartes de la page d'accueil de l'agriculteur. */
@RestController
@RequestMapping("/api/agriculteurs/me/tableau-de-bord")
@PreAuthorize("hasRole('AGRICULTEUR')")
@RequiredArgsConstructor
public class TableauDeBordController {

    private final TableauDeBordService tableauDeBordService;

    @GetMapping
    public TableauDeBordResponse tableauDeBord() {
        return tableauDeBordService.tableauDeBord();
    }
}