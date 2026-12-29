package com.khatalens.document;
import java.io.IOException;
import java.security.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
public class ReceiptController {
    private final ReceiptRepository repo;
    public ReceiptController(ReceiptRepository repo) { this.repo = repo; }

    @PostMapping("/documents")
    public Receipt upload(@RequestParam String workspaceId, @RequestParam MultipartFile file,
                          java.security.Principal user)
            throws IOException, NoSuchAlgorithmException {
        String scope = scope(user, workspaceId);
        return ingest(scope, file.getOriginalFilename(), file.getBytes(), false);
    }

    /** Returns null if onlyRecognised is set and the file is not a purchase record with a total. */
    Receipt ingest(String scope, String fileName, byte[] bytes, boolean onlyRecognised)
            throws NoSuchAlgorithmException {
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        // Uploading the same file again re-reads it with the current rules
        var r = repo.findByWorkspaceIdAndChecksum(scope, hash).orElseGet(Receipt::new);
        String text;
        try {
            text = TextExtractor.extract(fileName, bytes);
        } catch (IOException | jakarta.mail.MessagingException e) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Could not read the file. Scans and images need Tesseract.");
        }
        var p = GstParser.parse(text);
        if (onlyRecognised && (p.docType().equals("UNKNOWN") || p.total() == null)) return null;
        r.workspaceId = scope; r.checksum = hash; r.fileName = fileName;
        r.docType = p.docType(); r.merchant = p.merchant(); r.dueDate = p.dueDate();
        r.gstin = p.gstin(); r.invoiceNumber = p.invoiceNumber(); r.invoiceDate = p.invoiceDate();
        r.taxable = p.taxable(); r.cgst = p.cgst(); r.sgst = p.sgst(); r.igst = p.igst();
        r.cess = p.cess(); r.total = p.total();
        r.issues = String.join("; ", p.issues());
        r.status = p.issues().isEmpty() ? "CHECKS_PASSED" : "NEEDS_REVIEW";
        return repo.save(r);
    }

    @GetMapping("/receipts")
    public List<Receipt> list(@RequestParam String workspaceId, java.security.Principal user) {
        return repo.findByWorkspaceIdOrderByCreatedAtDesc(scope(user, workspaceId));
    }

    /** The owner comes from the login session, never from the request. */
    static String scope(java.security.Principal user, String workspace) {
        if (!workspace.equals("personal") && !workspace.equals("business"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown workspace");
        return user.getName() + ":" + workspace;
    }
}
