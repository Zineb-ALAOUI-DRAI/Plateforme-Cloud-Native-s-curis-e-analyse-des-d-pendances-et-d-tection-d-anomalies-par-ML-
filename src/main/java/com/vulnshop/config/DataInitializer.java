package com.vulnshop.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.DatabaseMetaData;
import java.sql.ResultSet;

/**
 * Initialise la base de données au démarrage, de façon DB-agnostique (H2 fichier
 * ou MySQL) et PERSISTANTE : les tables sont créées si absentes, et les données
 * de départ ne sont insérées que si les tables sont vides. Les avis/commandes/
 * produits ajoutés par la suite sont donc conservés entre deux démarrages.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final JdbcTemplate jdbc;

    public DataInitializer(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static String img(String tag, long id) {
        return "https://loremflickr.com/400/320/" + tag + "?lock=" + id;
    }

    @Override
    public void run(String... args) {
        jdbc.execute("CREATE TABLE IF NOT EXISTS users (" +
                "id BIGINT PRIMARY KEY, username VARCHAR(100) NOT NULL, password VARCHAR(200) NOT NULL, " +
                "role VARCHAR(20) NOT NULL, email VARCHAR(200), api_token VARCHAR(200))");
        jdbc.execute("CREATE TABLE IF NOT EXISTS products (" +
                "id BIGINT PRIMARY KEY, name VARCHAR(200) NOT NULL, description VARCHAR(2000), " +
                "price DOUBLE NOT NULL, stock INT NOT NULL, category VARCHAR(50), " +
                "sales_count INT DEFAULT 0, icon VARCHAR(20), image_url VARCHAR(500))");
        jdbc.execute("CREATE TABLE IF NOT EXISTS reviews (" +
                "id BIGINT AUTO_INCREMENT PRIMARY KEY, product_id BIGINT NOT NULL, author VARCHAR(100), " +
                "content VARCHAR(2000), rating INT DEFAULT 5, created_at VARCHAR(50))");
        jdbc.execute("CREATE TABLE IF NOT EXISTS orders (" +
                "id BIGINT AUTO_INCREMENT PRIMARY KEY, order_ref VARCHAR(50), user_id BIGINT, " +
                "customer_name VARCHAR(200), product_name VARCHAR(200), quantity INT, total DOUBLE, " +
                "status VARCHAR(50), created_at VARCHAR(50))");

        // ----- Colonnes "profil client" (ajoutées après coup, DB persistante) -----
        // A04/A02 : données personnelles (PII) stockées en clair, visibles dans l'espace admin.
        // 'bio' est rendu brut (th:utext) côté admin => XSS stocké via une vraie feature (profil).
        // Portabilité : MySQL ne connaît pas "ADD COLUMN IF NOT EXISTS" (seuls H2/MariaDB),
        // on teste donc l'existence de la colonne via les métadonnées JDBC avant l'ALTER.
        addColumnIfMissing("users", "display_name", "VARCHAR(200)");
        addColumnIfMissing("users", "phone", "VARCHAR(50)");
        addColumnIfMissing("users", "address", "VARCHAR(300)");
        addColumnIfMissing("users", "avatar_url", "VARCHAR(500)");
        addColumnIfMissing("users", "bio", "VARCHAR(2000)");
        addColumnIfMissing("users", "created_at", "VARCHAR(50)");

        // Boîte de réception du support (messages de contact). 'message' rendu brut côté admin => XSS stocké.
        jdbc.execute("CREATE TABLE IF NOT EXISTS contact_messages (" +
                "id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(200), email VARCHAR(200), " +
                "subject VARCHAR(300), message VARCHAR(4000), created_at VARCHAR(50))");

        // Données métier réellement utilisées par les écrans d'administration et le tunnel d'achat.
        jdbc.execute("CREATE TABLE IF NOT EXISTS coupons (" +
                "id BIGINT PRIMARY KEY, code VARCHAR(80) UNIQUE NOT NULL, label VARCHAR(300), " +
                "discount_percent DOUBLE NOT NULL, minimum_amount DOUBLE NOT NULL, active BOOLEAN NOT NULL, " +
                "created_at VARCHAR(50))");
        jdbc.execute("CREATE TABLE IF NOT EXISTS shop_settings (" +
                "setting_key VARCHAR(100) PRIMARY KEY, setting_value VARCHAR(4000))");
        jdbc.execute("CREATE TABLE IF NOT EXISTS custom_reports (" +
                "id BIGINT PRIMARY KEY, name VARCHAR(200), metric VARCHAR(1000), value VARCHAR(500), " +
                "created_at VARCHAR(50))");
        jdbc.execute("CREATE TABLE IF NOT EXISTS integrations (" +
                "id BIGINT PRIMARY KEY, name VARCHAR(200), jdbc_url VARCHAR(2000), last_status VARCHAR(1000), " +
                "updated_at VARCHAR(50))");

        if (count("users") == 0) seedUsers();
        backfillProfiles();
        if (count("products") == 0) seedProducts();
        if (count("reviews") == 0) seedReviews();
        if (count("orders") == 0) seedOrders();
        if (count("contact_messages") == 0) seedMessages();
        seedCommerceSettings();
    }

    /** ALTER TABLE ... ADD COLUMN uniquement si la colonne est absente (fonctionne sur H2 et MySQL). */
    private void addColumnIfMissing(String table, String column, String type) {
        if (!columnExists(table, column)) {
            jdbc.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + type);
        }
    }

    private boolean columnExists(String table, String column) {
        Boolean found = jdbc.execute((ConnectionCallback<Boolean>) con -> {
            DatabaseMetaData md = con.getMetaData();
            // H2 stocke les identifiants non quotés en MAJUSCULES, MySQL tels quels : on teste les deux.
            for (String t : new String[] {table, table.toUpperCase()}) {
                try (ResultSet rs = md.getColumns(con.getCatalog(), con.getSchema(), t, null)) {
                    while (rs.next()) {
                        if (column.equalsIgnoreCase(rs.getString("COLUMN_NAME"))) return true;
                    }
                }
            }
            return false;
        });
        return Boolean.TRUE.equals(found);
    }

    private int count(String table) {
        Integer c = jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
        return c == null ? 0 : c;
    }

    private void seedUsers() {
        // Mots de passe en clair = VULN A04:2025 ; token prédictible = A07:2025.
        jdbc.update("INSERT INTO users (id, username, password, role, email, api_token) VALUES (?,?,?,?,?,?)",
                1L, "admin", "admin123", "ADMIN", "admin@vulnshop.ma", "token-1");
        jdbc.update("INSERT INTO users (id, username, password, role, email, api_token) VALUES (?,?,?,?,?,?)",
                2L, "zineb", "password1", "USER", "zineb@vulnshop.ma", "token-2");
        jdbc.update("INSERT INTO users (id, username, password, role, email, api_token) VALUES (?,?,?,?,?,?)",
                3L, "maha", "qwerty", "USER", "maha@vulnshop.ma", "token-3");
    }

    /** Complète les profils manquants (comptes seed + comptes créés avant l'ajout des colonnes). */
    private void backfillProfiles() {
        jdbc.update("UPDATE users SET display_name = username WHERE display_name IS NULL");
        jdbc.update("UPDATE users SET created_at = '2026-01-10' WHERE created_at IS NULL");
        setProfile(1L, "Administrateur VulnShop", "0661-000001", "Siège, Casablanca",
                "Compte d'administration de la boutique.");
        setProfile(2L, "Zineb Alaoui", "0662-111222", "Maârif, Casablanca",
                "Cliente fidèle depuis 2026. Passionnée de high-tech.");
        setProfile(3L, "Maha Idar", "0663-333444", "Gauthier, Casablanca",
                "Aime les accessoires gaming.");
    }

    private void setProfile(long id, String displayName, String phone, String address, String bio) {
        jdbc.update("UPDATE users SET display_name=?, phone=?, address=?, bio=? WHERE id=? " +
                        "AND (phone IS NULL OR phone='')",
                displayName, phone, address, bio, id);
    }

    private void seedProducts() {
        Object[][] p = {
            {1L,  "Nova 5G",          "Smartphone 6.5\" 128 Go, 5G, triple capteur 50MP", 3499.0, 30, "TELEPHONES",  120, "📱", "smartphone"},
            {2L,  "PhoneMax Pro",     "Flagship 256 Go, écran AMOLED 120Hz",              8999.0, 15, "TELEPHONES",   85, "📱", "smartphone,black"},
            {3L,  "Zen Lite",         "Smartphone entrée de gamme 64 Go",                 1799.0, 50, "TELEPHONES",  200, "📱", "phone"},
            {4L,  "Pixel Vue 8",      "Photo IA, 128 Go, charge rapide",                  5499.0, 20, "TELEPHONES",   95, "📱", "smartphone,camera"},
            {5L,  "TitanBook 15",     "Portable i7 16 Go SSD 512 Go",                    12999.0, 12, "PC_GAMING",    60, "💻", "laptop"},
            {6L,  "Gaming Rig RTX",   "Tour gaming RTX, 32 Go RAM",                      18999.0,  8, "PC_GAMING",    45, "🖥️", "gaming,computer"},
            {7L,  "UltraBook Air",    "Ultraportable 1.2 kg, autonomie 18h",             9999.0, 18, "PC_GAMING",    70, "💻", "laptop,thin"},
            {8L,  "Console PlayX",    "Console nouvelle génération 1 To",                 4999.0, 25, "PC_GAMING",   150, "🎮", "console,game"},
            {9L,  "OLED Vision 55\"", "TV 4K OLED HDR, 55 pouces",                        7999.0, 10, "TELEVISEURS",  40, "📺", "television"},
            {10L, "QLED 65\"",        "TV 4K QLED 120Hz, 65 pouces",                     11999.0,  7, "TELEVISEURS",  30, "📺", "television,tv"},
            {11L, "SmartTV 43\"",     "TV Full HD connectée, 43 pouces",                  2999.0, 22, "TELEVISEURS",  90, "📺", "tv"},
            {12L, "Clavier Méca RGB", "Clavier mécanique switches rouges, RGB",            499.0, 40, "ACCESSOIRES", 180, "⌨️", "keyboard"},
            {13L, "Souris Gamer",     "Capteur 16000 DPI, 7 boutons",                      299.0, 60, "ACCESSOIRES", 220, "🖱️", "mouse,computer"},
            {14L, "Casque RGB 7.1",   "Casque gaming surround 7.1",                        899.0, 35, "ACCESSOIRES", 110, "🎧", "headphones"},
            {15L, "Webcam HD",        "Webcam Full HD 1080p",                              349.0, 45, "ACCESSOIRES",  75, "📷", "webcam"},
            {16L, "Manette sans fil", "Manette Bluetooth multiplateforme",                 449.0, 50, "ACCESSOIRES", 130, "🎮", "gamepad"},
        };
        for (Object[] r : p) {
            long id = (Long) r[0];
            jdbc.update("INSERT INTO products (id, name, description, price, stock, category, sales_count, icon, image_url) " +
                            "VALUES (?,?,?,?,?,?,?,?,?)",
                    id, r[1], r[2], r[3], r[4], r[5], r[6], r[7], img((String) r[8], id));
        }
    }

    private void seedReviews() {
        Object[][] r = {
            {1L,  "Youssef", "Super téléphone, batterie au top !",   5, "2026-11-20"},
            {1L,  "Salma",   "Bon rapport qualité-prix.",            4, "2026-11-22"},
            {8L,  "Omar",    "Console géniale, livraison rapide.",   5, "2026-11-25"},
            {12L, "Imane",   "Clavier très réactif, superbe RGB.",   5, "2026-11-26"},
            {5L,  "Karim",   "PC puissant, parfait pour le dev.",    4, "2026-11-27"},
            {9L,  "Nadia",   "Image incroyable sur cette OLED.",     5, "2026-11-28"},
        };
        for (Object[] x : r) {
            jdbc.update("INSERT INTO reviews (product_id, author, content, rating, created_at) VALUES (?,?,?,?,?)",
                    x[0], x[1], x[2], x[3], x[4]);
        }
    }

    /**
     * Commandes de départ, rattachées à des user_id différents (admin=1, zineb=2, maha=3).
     * Permet la démo A01 (IDOR) : un client peut lire la commande d'un autre via /account/order/{id}.
     */
    private void seedOrders() {
        Object[][] o = {
            // order_ref, user_id, customer_name, product_name, quantity, total, status, created_at
            {"CMD-20261120094501", 2L, "Zineb Alaoui", "Nova 5G",          1,  3499.0, "PAYÉ",    "2026-11-20 09:45"},
            {"CMD-20261120094501", 2L, "Zineb Alaoui", "Casque RGB 7.1",   1,   899.0, "PAYÉ",    "2026-11-20 09:45"},
            {"CMD-20261124160233", 3L, "Maha Idar",    "Souris Gamer",     2,   598.0, "EXPÉDIÉ", "2026-11-24 16:02"},
            {"CMD-20261124160233", 3L, "Maha Idar",    "Clavier Méca RGB", 1,   499.0, "EXPÉDIÉ", "2026-11-24 16:02"},
            {"CMD-20261128211010", 1L, "Administrateur VulnShop", "OLED Vision 55\"", 1, 7999.0, "PAYÉ", "2026-11-28 21:10"},
        };
        for (Object[] r : o) {
            jdbc.update("INSERT INTO orders (order_ref, user_id, customer_name, product_name, quantity, total, status, created_at) "
                            + "VALUES (?,?,?,?,?,?,?,?)",
                    r[0], r[1], r[2], r[3], r[4], r[5], r[6], r[7]);
        }
    }

    private void seedMessages() {
        Object[][] m = {
            {"Yassine B.", "yassine@mail.ma", "Délai de livraison", "Bonjour, sous combien de jours êtes-vous livrés à Rabat ?", "2026-11-27 10:12"},
            {"Fatima Z.",  "fatima@mail.ma",  "Facture",            "Pouvez-vous me renvoyer la facture de ma dernière commande ?",  "2026-11-29 14:35"},
        };
        for (Object[] r : m) {
            jdbc.update("INSERT INTO contact_messages (name, email, subject, message, created_at) VALUES (?,?,?,?,?)",
                    r[0], r[1], r[2], r[3], r[4]);
        }
    }

    private void seedCommerceSettings() {
        settingIfMissing("promotion_rule", "subtotal >= 5000 ? 5 : 0");
        settingIfMissing("shipping_rule", "subtotal >= 3000 ? 0 : weight * 20");
        settingIfMissing("store_announcement", "Livraison offerte dès 3 000 MAD · Paiement simulé sécurisé");
        settingIfMissing("email_template", "Bonjour $customer, votre commande $orderId est confirmée. Merci pour votre confiance !");
        if (count("coupons") == 0) {
            jdbc.update("INSERT INTO coupons (id, code, label, discount_percent, minimum_amount, active, created_at) " +
                            "VALUES (?,?,?,?,?,?,?)",
                    1L, "BIENVENUE10", "Bienvenue : -10 % dès 1 000 MAD", 10.0, 1000.0, true, "2026-11-30 10:00");
        }
    }

    private void settingIfMissing(String key, String value) {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM shop_settings WHERE setting_key = ?", Integer.class, key) == 0) {
            jdbc.update("INSERT INTO shop_settings (setting_key, setting_value) VALUES (?,?)", key, value);
        }
    }
}
