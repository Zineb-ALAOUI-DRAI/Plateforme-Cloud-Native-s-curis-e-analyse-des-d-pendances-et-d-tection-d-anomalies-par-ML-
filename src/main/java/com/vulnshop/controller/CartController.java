package com.vulnshop.controller;

import com.vulnshop.model.CartItem;
import com.vulnshop.model.Product;
import com.vulnshop.repository.Mappers;
import com.vulnshop.service.CommerceService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.List;

/** Panier (stocké en session). */
@Controller
public class CartController {

    private final JdbcTemplate jdbc;
    private final CommerceService commerce;

    public CartController(JdbcTemplate jdbc, CommerceService commerce) {
        this.jdbc = jdbc;
        this.commerce = commerce;
    }

    @SuppressWarnings("unchecked")
    static List<CartItem> cart(HttpSession s) {
        List<CartItem> c = (List<CartItem>) s.getAttribute("cart");
        if (c == null) { c = new ArrayList<>(); s.setAttribute("cart", c); }
        return c;
    }

    static double total(List<CartItem> c) {
        return c.stream().mapToDouble(CartItem::getLineTotal).sum();
    }

    @GetMapping("/cart")
    public String view(HttpSession session, Model model) {
        List<CartItem> c = cart(session);
        model.addAttribute("items", c);
        CommerceService.Quote quote = commerce.quote(c, (String) session.getAttribute("couponCode"));
        model.addAttribute("quote", quote);
        model.addAttribute("total", quote.getTotal());
        return "cart";
    }

    @PostMapping("/cart/add")
    public String add(@RequestParam Long productId,
                      @RequestParam(defaultValue = "1") int quantity,
                      HttpSession session) {
        Product p = jdbc.query("SELECT * FROM products WHERE id = ?", Mappers.PRODUCT, productId)
                .stream().findFirst().orElse(null);
        if (p != null) {
            List<CartItem> c = cart(session);
            CartItem existing = c.stream().filter(i -> i.getProductId().equals(productId))
                    .findFirst().orElse(null);
            if (existing != null) existing.setQuantity(existing.getQuantity() + quantity);
            else c.add(new CartItem(p.getId(), p.getName(), p.getPrice(), quantity));
        }
        return "redirect:/cart";
    }

    @PostMapping("/cart/remove")
    public String remove(@RequestParam Long productId, HttpSession session) {
        cart(session).removeIf(i -> i.getProductId().equals(productId));
        return "redirect:/cart";
    }

    @PostMapping("/cart/clear")
    public String clear(HttpSession session) {
        session.removeAttribute("cart");
        return "redirect:/cart";
    }
}
