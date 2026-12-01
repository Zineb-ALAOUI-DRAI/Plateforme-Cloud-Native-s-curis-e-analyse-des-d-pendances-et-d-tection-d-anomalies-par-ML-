package com.vulnshop.controller;

import com.vulnshop.model.User;
import com.vulnshop.repository.Mappers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.List;

/**
 * Authentification de la boutique (user + admin).
 * NB : le vrai /login (POST) concatène le username dans la requête SQL => A05:2025 Injection SQL
 * (la faille vit dans une fonctionnalité réelle). Le paramètre "next" permet de revenir
 * vers la page demandée (ex. /checkout) après connexion.
 */
@Controller
public class LoginController {

    private final JdbcTemplate jdbc;

    public LoginController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/login")
    public String form(@RequestParam(required = false) String error,
                       @RequestParam(required = false) String admin,
                       @RequestParam(required = false) String registered,
                       @RequestParam(required = false) String next,
                       Model model) {
        if (error != null) model.addAttribute("message", "Identifiants invalides.");
        if (admin != null) model.addAttribute("message", "Veuillez vous connecter en tant qu'administrateur.");
        if (registered != null) model.addAttribute("info", "Compte créé. Vous pouvez vous connecter.");
        model.addAttribute("next", next == null ? "" : next);
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String username,
                        @RequestParam String password,
                        @RequestParam(required = false) String next,
                        HttpSession session) {
        // A05:2025 SQLi : le username est concaténé tel quel dans la requête du vrai login.
        List<User> found = jdbc.query("SELECT * FROM users WHERE username = '" + username + "'", Mappers.USER);
        if (!found.isEmpty() && CryptoHelper.passwordMatches(password, found.get(0).getPassword())) {
            User u = found.get(0);
            session.setAttribute("authUser", u.getUsername());
            session.setAttribute("authRole", u.getRole());
            session.setAttribute("authUserId", u.getId());
            if (next != null && next.startsWith("/")) return "redirect:" + next;
            return "ADMIN".equals(u.getRole()) ? "redirect:/admin" : "redirect:/";
        }
        String suffix = (next != null && next.startsWith("/")) ? "&next=" + next : "";
        return "redirect:/login?error" + suffix;
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }
}
