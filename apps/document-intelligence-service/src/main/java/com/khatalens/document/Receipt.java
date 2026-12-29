package com.khatalens.document;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "receipts")
public class Receipt {
    @Id public UUID id = UUID.randomUUID();
    public String workspaceId, checksum, fileName, gstin, invoiceNumber, invoiceDate, status, issues,
            docType, merchant, dueDate;
    public BigDecimal taxable, cgst, sgst, igst, cess, total;
    public Instant createdAt = Instant.now();
}
