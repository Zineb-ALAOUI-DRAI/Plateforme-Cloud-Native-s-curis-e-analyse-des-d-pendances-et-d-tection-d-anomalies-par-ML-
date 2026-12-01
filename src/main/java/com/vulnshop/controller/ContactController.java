package com.vulnshop.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Contact / support client (vraie fonctionnalité de boutique).
 * A05:2025 XSS stocké : le message est enregistré brut puis rendu via th:utext dans la
 * boîte de réception de l'admin (/admin/messages). Un visiteur non authentifié peut donc
 * déposer un payload qui s'exécutera dans le navigateur de l'administrateur.
 */
@Controller
public class ContactController {

    private final JdbcTemplate jdbc;

    public ContactController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/contact")
    public String form(@RequestParam(required = false) String sent, Model model) {
        if (sent != null) model.addAttribute("info", "Message envoyé. Notre équipe vous répondra par e-mail.");
        return "contact";
    }

    @PostMapping("/contact")
    public String submit(@RequestParam(defaultValue = "") String name,
                         @RequestParam(defaultValue = "") String email,
                         @RequestParam(defaultValue = "") String subject,
                         @RequestParam(defaultValue = "") String message) {
        jdbc.update("INSERT INTO contact_messages (name, email, subject, message, created_at) VALUES (?,?,?,?,?)",
                name, email, subject, message,
                java.time.LocalDateTime.now()
                        .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        return "redirect:/contact?sent";
    }
}
