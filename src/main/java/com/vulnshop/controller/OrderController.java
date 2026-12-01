package com.vulnshop.controller;

import com.vulnshop.model.CartItem;
import com.vulnshop.model.Order;
import com.vulnshop.repository.Mappers;
import com.vulnshop.service.CommerceService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Tunnel d'achat : checkout → paiement simulé → reçu téléchargeable.
 * Le paiement est SIMULÉ : aucune donnée de carte n'est stockée.
 *
 * Règle métier : la CONNEXION est OBLIGATOIRE pour passer commande. La commande
 * créée est rattachée au compte connecté (user_id de session) — ce qui rend la
 * faille A01:2025 IDOR démontrable (voir /account/order/{id} et /receipt/{ref}).
 */
@Controller
public class OrderController {

    private final JdbcTemplate jdbc;
    private final CommerceService commerce;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public OrderController(JdbcTemplate jdbc, CommerceService commerce) {
        this.jdbc = jdbc;
        this.commerce = commerce;
    }

    // 1) Récapitulatif de commande (connexion requise)
    @GetMapping("/checkout")
    public String checkout(HttpSession session, Model model) {
        if (AccountController.currentUser(session) == null) return "redirect:/login?next=/checkout";
        List<CartItem> c = CartController.cart(session);
        if (c.isEmpty()) return "redirect:/cart";
        model.addAttribute("items", c);
        CommerceService.Quote quote = commerce.quote(c, (String) session.getAttribute("couponCode"));
        model.addAttribute("quote", quote);
        model.addAttribute("total", quote.getTotal());
        model.addAttribute("customerName", session.getAttribute("authUser"));
        return "checkout";
    }

    @PostMapping("/checkout/confirm")
    public String confirm(@RequestParam String customerName, HttpSession session) {
        if (AccountController.currentUser(session) == null) return "redirect:/login?next=/checkout";
        session.setAttribute("customerName", customerName == null || customerName.isBlank() ? "Client" : customerName);
        return "redirect:/payment";
    }

    // 2) Paiement simulé (connexion requise)
    @GetMapping("/payment")
    public String payment(HttpSession session, Model model) {
        if (AccountController.currentUser(session) == null) return "redirect:/login?next=/checkout";
        List<CartItem> c = CartController.cart(session);
        if (c.isEmpty()) return "redirect:/cart";
        CommerceService.Quote quote = commerce.quote(c, (String) session.getAttribute("couponCode"));
        model.addAttribute("quote", quote);
        model.addAttribute("total", quote.getTotal());
        model.addAttribute("customerName", session.getAttribute("customerName"));
        return "payment";
    }

    @PostMapping("/payment/process")
    public String process(HttpSession session) {
        if (AccountController.currentUser(session) == null) return "redirect:/login?next=/checkout";
        List<CartItem> c = CartController.cart(session);
        if (c.isEmpty()) return "redirect:/cart";

        Long uid = AccountController.currentUserId(session);
        String ref = "CMD-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String customer = session.getAttribute("customerName") != null
                ? session.getAttribute("customerName").toString()
                : String.valueOf(session.getAttribute("authUser"));
        String when = LocalDateTime.now().format(FMT);
        CommerceService.Quote quote = commerce.quote(c, (String) session.getAttribute("couponCode"));
        double subtotal = CartController.total(c);
        double factor = subtotal == 0 ? 1.0 : (quote.getTotal() / subtotal);

        for (int index = 0; index < c.size(); index++) {
            CartItem i = c.get(index);
            double lineTotal = i.getLineTotal() * factor;
            if (index == c.size() - 1) {
                double previous = c.subList(0, index).stream().mapToDouble(x -> x.getLineTotal() * factor).sum();
                lineTotal = quote.getTotal() - previous;
            }
            jdbc.update("INSERT INTO orders (order_ref, user_id, customer_name, product_name, quantity, total, status, created_at) "
                            + "VALUES (?,?,?,?,?,?,?,?)",
                    ref, uid, customer, i.getName(), i.getQuantity(), lineTotal,
                    quote.isCouponApplied() ? "PAYÉ · coupon " + quote.getCouponCode() : "PAYÉ", when);
            // Mise à jour du stock
            jdbc.update("UPDATE products SET stock = stock - ?, sales_count = sales_count + ? WHERE id = ?",
                    i.getQuantity(), i.getQuantity(), i.getProductId());
        }
        session.removeAttribute("cart");
        session.removeAttribute("couponCode");
        return "redirect:/receipt/" + ref;
    }

    // 3) Reçu
    @GetMapping("/receipt/{ref}")
    public String receipt(@PathVariable String ref, Model model) {
        List<Order> lines = jdbc.query("SELECT * FROM orders WHERE order_ref = ?", Mappers.ORDER, ref);
        model.addAttribute("ref", ref);
        model.addAttribute("lines", lines);
        model.addAttribute("total", lines.stream().mapToDouble(Order::getTotal).sum());
        model.addAttribute("customer", lines.isEmpty() ? "" : lines.get(0).getCustomerName());
        model.addAttribute("date", lines.isEmpty() ? "" : lines.get(0).getCreatedAt());
        return "receipt";
    }

    // Téléchargement du reçu (fichier HTML)
    @GetMapping("/receipt/{ref}/download")
    public ResponseEntity<String> download(@PathVariable String ref) {
        List<Order> lines = jdbc.query("SELECT * FROM orders WHERE order_ref = ?", Mappers.ORDER, ref);
        double total = lines.stream().mapToDouble(Order::getTotal).sum();
        String customer = lines.isEmpty() ? "Client" : lines.get(0).getCustomerName();
        String date = lines.isEmpty() ? "" : lines.get(0).getCreatedAt();

        StringBuilder sb = new StringBuilder();
        sb.append("<html><head><meta charset='UTF-8'><title>Reçu ").append(ref).append("</title>")
          .append("<style>body{font-family:sans-serif;margin:2rem;color:#1e293b}")
          .append("h1{color:#2563eb}table{width:100%;border-collapse:collapse}")
          .append("td,th{border-bottom:1px solid #e5e9f2;padding:.5rem;text-align:left}")
          .append(".tot{font-weight:bold;color:#2563eb;font-size:1.2rem}</style></head><body>");
        sb.append("<h1>🛍️ VulnShop — Reçu</h1>");
        sb.append("<p>Référence : <b>").append(ref).append("</b><br/>Client : ").append(customer)
          .append("<br/>Date : ").append(date).append("</p>");
        sb.append("<table><tr><th>Produit</th><th>Qté</th><th>Total</th></tr>");
        for (Order o : lines) {
            sb.append("<tr><td>").append(o.getProductName()).append("</td><td>")
              .append(o.getQuantity()).append("</td><td>").append(o.getTotal()).append(" MAD</td></tr>");
        }
        sb.append("</table><p class='tot'>Total payé : ").append(total).append(" MAD</p>");
        sb.append("<p>Merci de votre achat ! (paiement simulé — lab)</p></body></html>");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_HTML);
        headers.setContentDispositionFormData("attachment", "recu-" + ref + ".html");
        return new ResponseEntity<>(sb.toString(), headers, 200);
    }
}
