package com.khatalens.document;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.*;

/** Rule-based extraction. Checks completeness and arithmetic, not legal validity. */
public final class GstParser {
    public record Result(String docType, String merchant, String gstin, String invoiceNumber,
                         String invoiceDate, String dueDate, BigDecimal taxable, BigDecimal cgst,
                         BigDecimal sgst, BigDecimal igst, BigDecimal cess, BigDecimal total,
                         List<String> issues) {}

    private static final String DATE = "(\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{4}|\\d{1,2}[- ][A-Za-z]{3}[- ]\\d{2,4}|[A-Z][a-z]{2} \\d{1,2}, \\d{4})";
    private static final String NUM = "(?:₹|Rs\\.?|INR)?[ \\t]*(\\d[\\d,]*(?:\\.\\d{1,2})?)";

    public static Result parse(String raw) {
        String t = raw.replace('\u00a0', ' ').replace("\r", "");
        String gstin = find(t, "\\b(\\d{2}[A-Z]{5}\\d{4}[A-Z][1-9A-Z]Z[0-9A-Z])\\b");
        String type = find(t, "(?i)(UPI Ref|Transaction ID|payment acknowledgement)") != null ? "PAYMENT_PROOF"
                : find(t, "(?i)(Bill Month|Consumer Number|Energy Bill)") != null ? "BILL"
                : gstin != null || find(t, "(?i)(tax invoice)") != null ? "TAX_INVOICE" : "UNKNOWN";

        String number = first(t,
                "(?i)invoice\\s*(?:no\\b|number|#)\\.?\\s*[:\\-]?\\s*((?=[A-Z/\\-]*\\d)[A-Z0-9/\\-]+)",
                "(?i)(?:UPI\\s*Ref\\.?\\s*No|Reference\\s*No|Transaction\\s*ID)\\.?\\s*:?\\s*(\\d{6,})",
                "\\b((?:REC|INV)-[A-Z0-9\\-]*\\d)");
        String date = first(t,
                "(?i:(?:invoice|payment|transaction|bill)\\s*date|date issued)\\s*:?\\s*" + DATE,
                "\\b([A-Z][a-z]{2} \\d{1,2}, \\d{4})");
        String due = find(t, "(?i:due date)\\s*:?\\s*" + DATE);
        String merchant = first(t,
                "(?i)Payee Name\\s*:\\s*(.+)",
                "\\b(MSEDCL)\\b",
                "(?im)^\\s*(.*(?:PRIVATE LIMITED|PVT\\.? LTD).*?)\\s*$");

        BigDecimal taxable = amount(t, "(?:taxable\\s*(?:value|amount)|sub\\s*total)");
        BigDecimal cgst = amount(t, "CGST"), sgst = amount(t, "SGST"),
                igst = amount(t, "IGST"), cess = amount(t, "cess");
        BigDecimal total = amount(t, "(?:grand\\s*total|invoice\\s*total|total\\s*amount)");
        if (total == null) total = money(find(t, "(?im)^\\s*amount\\s*:\\s*" + NUM));
        if (total == null) total = money(find(t, "(?i)amount payable\\s*" + NUM));

        List<String> issues = new ArrayList<>();
        if (type.equals("UNKNOWN")) issues.add("Not recognised as an invoice, bill or payment");
        else if (total == null) issues.add("Total not found");
        if (type.equals("BILL") && due == null) issues.add("Due date not found");
        if (type.equals("PAYMENT_PROOF")) {
            if (number == null) issues.add("Reference number not found");
            if (date == null) issues.add("Payment date not found");
            if (find(t, "(?i)Status\\s*:\\s*(FAIL|PENDING)") != null) issues.add("Payment not completed");
        }
        if (type.equals("TAX_INVOICE")) {
            if (gstin == null) issues.add("GSTIN not found");
            if (number == null) issues.add("Invoice number not found");
            if (date == null) issues.add("Invoice date not found");
            if (taxable == null) issues.add("Taxable value not found");
            if ((cgst == null) != (sgst == null)) issues.add("Only one of CGST and SGST found");
            if (positive(cgst) && positive(igst)) issues.add("Both CGST and IGST are charged");
            if (positive(cgst) && find(t, "(?i)(payable on reverse charge)") != null)
                issues.add("Says reverse charge but also charges tax");
            if (taxable != null && total != null) {
                BigDecimal sum = taxable.add(zero(cgst)).add(zero(sgst)).add(zero(igst)).add(zero(cess));
                if (sum.subtract(total).abs().compareTo(BigDecimal.ONE) > 0)
                    issues.add("Taxable value plus tax is " + sum + " but total is " + total);
            }
        }
        return new Result(type, merchant, gstin, number, date, due, taxable, cgst, sgst, igst, cess, total, issues);
    }

    private static boolean positive(BigDecimal v) { return v != null && v.signum() > 0; }
    private static BigDecimal zero(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }
    private static BigDecimal money(String v) { return v == null ? null : new BigDecimal(v.replace(",", "")); }
    private static String first(String t, String... regexes) {
        for (String r : regexes) { String v = find(t, r); if (v != null) return v.trim(); }
        return null;
    }
    private static String find(String t, String regex) {
        Matcher m = Pattern.compile(regex).matcher(t);
        return m.find() ? m.group(1) : null;
    }
    private static BigDecimal amount(String t, String label) {
        return money(find(t, "(?im)^\\s*" + label
                + "(?:[ \\t]*@?[ \\t]*\\(?\\d+(?:\\.\\d+)?[ \\t]*%\\)?)?[ \\t]*[:\\-]?[ \\t]*" + NUM + "[ \\t]*$"));
    }
}
