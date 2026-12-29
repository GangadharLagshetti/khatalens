package com.khatalens.document;
import jakarta.mail.*;
import jakarta.mail.internet.MimeMessage;
import java.io.*;
import java.util.Properties;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.web.util.HtmlUtils;

final class TextExtractor {
    static String extract(String fileName, byte[] bytes) throws IOException, MessagingException {
        if (fileName != null && fileName.toLowerCase().endsWith(".eml")) {
            var msg = new MimeMessage(Session.getInstance(new Properties()), new ByteArrayInputStream(bytes));
            return "Subject: " + msg.getSubject() + "\n" + body(msg);
        }
        if (fileName != null && fileName.toLowerCase().matches(".*\\.(png|jpe?g)"))
            return Ocr.read(javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes)));
        try (var pdf = Loader.loadPDF(bytes)) {
            var stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String text = stripper.getText(pdf);
            if (text.strip().length() >= 30) return text;
            var renderer = new org.apache.pdfbox.rendering.PDFRenderer(pdf);
            var scanned = new StringBuilder();
            for (int i = 0; i < Math.min(pdf.getNumberOfPages(), 5); i++)
                scanned.append(Ocr.read(renderer.renderImageWithDPI(i, 300))).append('\n');
            return scanned.toString();
        }
    }

    static java.util.Map<String, byte[]> pdfAttachments(byte[] eml) throws IOException, MessagingException {
        var found = new java.util.LinkedHashMap<String, byte[]>();
        collect(new MimeMessage(Session.getInstance(new Properties()), new ByteArrayInputStream(eml)), found);
        return found;
    }

    private static void collect(Part part, java.util.Map<String, byte[]> found) throws IOException, MessagingException {
        if (part.isMimeType("multipart/*")) {
            var mp = (Multipart) part.getContent();
            for (int i = 0; i < mp.getCount(); i++) collect(mp.getBodyPart(i), found);
        } else if (part.getFileName() != null && part.getFileName().toLowerCase().endsWith(".pdf")) {
            found.put(part.getFileName(), part.getInputStream().readAllBytes());
        }
    }

    /** Reads the message body; attachments are skipped. */
    private static String body(Part part) throws IOException, MessagingException {
        if (Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition())) return "";
        if (part.isMimeType("multipart/alternative")) {
            var mp = (Multipart) part.getContent();
            return body(mp.getBodyPart(mp.getCount() - 1));
        }
        if (part.isMimeType("multipart/*")) {
            var mp = (Multipart) part.getContent();
            var out = new StringBuilder();
            for (int i = 0; i < mp.getCount(); i++) out.append(body(mp.getBodyPart(i))).append('\n');
            return out.toString();
        }
        if (part.isMimeType("text/plain")) return part.getContent().toString();
        if (!part.isMimeType("text/html")) return "";
        String s = part.getContent().toString()
                .replaceAll("(?is)<(style|script|head)\\b.*?</\\1>", "")
                .replaceAll("\\s+", " ")
                .replaceAll("(?i)</(tr|p|div|h\\d)>|<br\\s*/?>", "\n")
                .replaceAll("<[^>]+>", " ");
        return HtmlUtils.htmlUnescape(s).replace('\u00a0', ' ').replaceAll("[ \\t]+", " ").replaceAll("(?m)^ | $", "");
    }
}
