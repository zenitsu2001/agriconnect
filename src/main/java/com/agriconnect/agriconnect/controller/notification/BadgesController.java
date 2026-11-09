package com.agriconnect.agriconnect.controller.notification;

import com.agriconnect.agriconnect.services.dto.messagerie.response.BadgesResponse;
import com.agriconnect.agriconnect.services.impl.notification.BadgesService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/badges : messages non lus et notifications non lues, pour la barre de navigation. */
@RestController
@RequestMapping("/api/badges")
@RequiredArgsConstructor
public class BadgesController {

    private final BadgesService badgesService;

    @GetMapping
    public BadgesResponse badges() {
        return badgesService.badges();
    }
}