package com.khatalens.document;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class GstParserTest {
    static final String SAMPLE = """
        GSTIN: 27ABCDE1234F1Z5
        Invoice No: INV-001
        Invoice Date: 20-12-2026
        Taxable Value: 1,000.00
        CGST @ 9%: 90.00
        SGST @ 9%: 90.00
        Grand Total: Rs. 1,180.00
        """;
    @Test void cleanInvoicePasses() { assertEquals(java.util.List.of(), GstParser.parse(SAMPLE).issues()); }
    @Test void wrongTotalIsFlagged() {
        assertFalse(GstParser.parse(SAMPLE.replace("1,180.00", "1,500.00")).issues().isEmpty());
    }
    @Test void upiAlertIsPaymentProof() {
        var r = GstParser.parse("UPI Ref. No. : 100000000001\nPayee Name: Test Cafe\nAmount: 160.00\nTransaction Date: 24/12/2026\nTransaction Status: COMPLETED");
        assertEquals("PAYMENT_PROOF", r.docType());
        assertEquals("Test Cafe", r.merchant());
        assertEquals(java.util.List.of(), r.issues());
    }
    @Test void powerBillReadsAmountAndDueDate() {
        var r = GstParser.parse("Subject: MSEDCL E-Bill, Amount payable Rs.800 and Due Date 14-JAN-2027\nBill Month : Dec 2026");
        assertEquals("BILL", r.docType());
        assertEquals("800", r.total().toString());
        assertEquals("14-JAN-2027", r.dueDate());
    }
}
