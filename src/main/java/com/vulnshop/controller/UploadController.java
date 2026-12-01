package com.vulnshop.controller;

import com.vulnshop.config.UploadConfig;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;

/**
 * Upload reel d'image produit (admin) via commons-fileupload.
 */
@Controller
@RequestMapping("/admin/product")
public class UploadController {

    private final JdbcTemplate jdbc;

    public UploadController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/upload/{id}")
    public String form(@PathVariable Long id, Model model) {
        model.addAttribute("productId", id);
        return "admin-upload";
    }

    @PostMapping("/upload")
    public String upload(@RequestParam Long id,
                         @RequestParam("file") MultipartFile file) throws Exception {
        if (file != null && !file.isEmpty()) {
            String original = file.getOriginalFilename();
            String clean = (original == null ? "image" : original).replaceAll("[^a-zA-Z0-9._-]", "_");
            String name = "p" + id + "_" + clean;
            File dest = new File(UploadConfig.UPLOAD_DIR, name);
            dest.getParentFile().mkdirs();
            file.transferTo(dest.getAbsoluteFile());
            jdbc.update("UPDATE products SET image_url = ? WHERE id = ?", "/uploads/" + name, id);
        }
        return "redirect:/admin";
    }
}
