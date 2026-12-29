package com.khatalens.document;
import com.fasterxml.jackson.databind.*;
import jakarta.servlet.http.HttpSession;
import java.net.*;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Read-only Gmail scan. The access token lives only in the login session and is never stored. */
@RestController
@RequestMapping("/api/v1")
public class GmailController {
    private static final String REDIRECT = "http://localhost:8083/api/v1/oauth/google/callback";
    private static final String API = "https://gmail.googleapis.com/gmail/v1/users/me/messages";
    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json = new ObjectMapper();
    private final ReceiptController receipts;
    private final String clientId, clientSecret;

    public GmailController(ReceiptController receipts,
                           @Value("${GOOGLE_CLIENT_ID:}") String clientId,
                           @Value("${GOOGLE_CLIENT_SECRET:}") String clientSecret) {
        this.receipts = receipts; this.clientId = clientId; this.clientSecret = clientSecret;
    }

    @GetMapping("/gmail/connect")
    public ResponseEntity<Void> connect(HttpSession session) throws NoSuchAlgorithmException {
        if (clientId.isBlank() || clientSecret.isBlank())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Google client is not configured");
        String state = random(), verifier = random();
        session.setAttribute("state", state);
        session.setAttribute("verifier", verifier);
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        return redirect("https://accounts.google.com/o/oauth2/v2/auth?" + form(Map.of(
                "client_id", clientId, "redirect_uri", REDIRECT, "response_type", "code",
                "scope", "https://www.googleapis.com/auth/gmail.readonly",
                "state", state, "code_challenge", challenge, "code_challenge_method", "S256")));
    }

    @GetMapping("/oauth/google/callback")
    public ResponseEntity<Void> callback(@RequestParam(required = false) String code,
                                         @RequestParam String state, HttpSession session) throws Exception {
        Object expected = session.getAttribute("state");
        session.removeAttribute("state");
        if (expected == null || !expected.equals(state))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid state");
        if (code == null) return redirect("/");
        var request = HttpRequest.newBuilder(URI.create("https://oauth2.googleapis.com/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form(Map.of(
                        "code", code, "client_id", clientId, "client_secret", clientSecret,
                        "redirect_uri", REDIRECT, "grant_type", "authorization_code",
                        "code_verifier", (String) session.getAttribute("verifier")))))
                .build();
        session.setAttribute("gmail", send(request, session).path("access_token").asText());
        return redirect("/");
    }

    @PostMapping("/gmail/scan")
    public Map<String, Integer> scan(@RequestParam String workspaceId, Principal user, HttpSession session)
            throws Exception {
        String scope = ReceiptController.scope(user, workspaceId);
        String token = (String) session.getAttribute("gmail");
        if (token == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "Connect Gmail first");
        String query = URLEncoder.encode("newer_than:30d {receipt invoice bill payment UPI}", StandardCharsets.UTF_8);
        JsonNode list = get(API + "?maxResults=25&q=" + query, token, session);
        int checked = 0, saved = 0, skipped = 0;
        for (JsonNode m : list.path("messages")) {
            checked++;
            String raw = get(API + "/" + m.path("id").asText() + "?format=raw", token, session).path("raw").asText();
            byte[] eml = Base64.getUrlDecoder().decode(raw);
            var files = new LinkedHashMap<String, byte[]>();
            files.put("gmail-" + m.path("id").asText() + ".eml", eml);
            try { files.putAll(TextExtractor.pdfAttachments(eml)); }
            catch (Exception e) { skipped++; }
            for (var file : files.entrySet()) {
                try { if (receipts.ingest(scope, file.getKey(), file.getValue(), true) != null) saved++; }
                catch (Exception e) { skipped++; } // one unreadable file must not stop the scan
            }
        }
        return Map.of("checked", checked, "saved", saved, "skipped", skipped);
    }

    private JsonNode get(String url, String token, HttpSession session) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(url)).header("Authorization", "Bearer " + token).build(), session);
    }

    private JsonNode send(HttpRequest request, HttpSession session) throws Exception {
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 401) session.removeAttribute("gmail");
        if (response.statusCode() != 200)
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google returned " + response.statusCode());
        return json.readTree(response.body());
    }

    private static ResponseEntity<Void> redirect(String to) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(to)).build();
    }
    private static String random() {
        byte[] b = new byte[32];
        new SecureRandom().nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
    private static String form(Map<String, String> values) {
        return values.entrySet().stream()
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(java.util.stream.Collectors.joining("&"));
    }
}
