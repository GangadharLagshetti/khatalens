package com.khatalens.document;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
public class AccountController {
    private final JdbcTemplate db;
    private final PasswordEncoder encoder;
    public AccountController(JdbcTemplate db, PasswordEncoder encoder) { this.db = db; this.encoder = encoder; }

    @GetMapping(value = "/register", produces = MediaType.TEXT_HTML_VALUE)
    public String form(CsrfToken csrf) { return page(csrf, ""); }

    @PostMapping(value = "/register", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> register(@RequestParam String email, @RequestParam String password, CsrfToken csrf) {
        String id = email.trim().toLowerCase();
        int size = password.getBytes(StandardCharsets.UTF_8).length;
        if (id.length() > 200 || !id.matches("[^@\\s:]+@[^@\\s:]+") || size < 10 || size > 72)
            return ResponseEntity.badRequest().body(page(csrf, "Enter a valid email and a password of 10 to 72 characters."));
        try {
            db.update("INSERT INTO app_users(email, password_hash) VALUES (?, ?)", id, encoder.encode(password));
        } catch (DuplicateKeyException e) {
            return ResponseEntity.badRequest().body(page(csrf, "Could not create that account."));
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER).header("Location", "/login").build();
    }

    @GetMapping("/api/v1/me")
    public Map<String, String> me(Principal user, CsrfToken csrf) {
        return Map.of("email", user.getName(), "header", csrf.getHeaderName(), "token", csrf.getToken());
    }

    private static String page(CsrfToken csrf, String message) {
        return """
            <!doctype html><meta charset="utf-8"><title>Create account</title>
            <h1>Create account</h1><p>%s</p>
            <form method="post" action="/register"><input type="hidden" name="%s" value="%s">
            <p><label>Email <input name="email" type="email" required></label></p>
            <p><label>Password <input name="password" type="password" minlength="10" required></label></p>
            <button>Create account</button></form><p><a href="/login">Log in</a></p>
            """.formatted(message, csrf.getParameterName(), csrf.getToken());
    }
}
