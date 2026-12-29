package com.khatalens.document;
import java.io.IOException;
import java.security.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** No authentication yet: run on localhost only. */
@RestController
@RequestMapping("/api/v1")
public class ReceiptController {
    private final ReceiptRepository repo;
    public ReceiptController(ReceiptRepository repo) { this.repo = repo; }

    @PostMapping("/documents")
    public Receipt upload(@RequestParam String workspaceId, @RequestParam MultipartFile file)
            throws IOException, NoSuchAlgorithmException {
        byte[] bytes = file.getBytes();
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        // Uploading the same file again re-reads it with the current rules
        var r = repo.findByWorkspaceIdAndChecksum(workspaceId, hash).orElseGet(Receipt::new);
        String text;
        try {
            text = TextExtractor.extract(file.getOriginalFilename(), bytes);
        } catch (IOException | jakarta.mail.MessagingException e) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Upload a PDF or EML file");
        }
        var p = GstParser.parse(text);
        r.workspaceId = workspaceId; r.checksum = hash; r.fileName = file.getOriginalFilename();
        r.docType = p.docType(); r.merchant = p.merchant(); r.dueDate = p.dueDate();
        r.gstin = p.gstin(); r.invoiceNumber = p.invoiceNumber(); r.invoiceDate = p.invoiceDate();
        r.taxable = p.taxable(); r.cgst = p.cgst(); r.sgst = p.sgst(); r.igst = p.igst();
        r.cess = p.cess(); r.total = p.total();
        r.issues = String.join("; ", p.issues());
        r.status = p.issues().isEmpty() ? "CHECKS_PASSED" : "NEEDS_REVIEW";
        return repo.save(r);
    }

    @GetMapping("/receipts")
    public List<Receipt> list(@RequestParam String workspaceId) {
        return repo.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
    }
}
