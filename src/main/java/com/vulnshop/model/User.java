package com.vulnshop.model;

public class User {
    private Long id;
    private String username;
    private String password;   // stocké en clair/faible côté VULN, haché (BCrypt) côté FIX
    private String role;       // USER / ADMIN
    private String email;
    private String apiToken;   // token d'API (démo tokens prédictibles / timing)

    public User() {}
    public User(Long id, String username, String password, String role, String email, String apiToken) {
        this.id = id; this.username = username; this.password = password;
        this.role = role; this.email = email; this.apiToken = apiToken;
    }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getApiToken() { return apiToken; }
    public void setApiToken(String apiToken) { this.apiToken = apiToken; }
}
