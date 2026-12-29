package com.khatalens.document;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;

/** Runs the locally installed Tesseract program. */
final class Ocr {
    static String read(BufferedImage image) throws IOException {
        if (image == null) throw new IOException("Not an image");
        Path in = Files.createTempFile("ocr", ".png"), out = Files.createTempFile("ocr", ".txt");
        try {
            ImageIO.write(image, "png", in.toFile());
            var cmd = System.getenv().getOrDefault("TESSERACT_CMD", "tesseract");
            var process = new ProcessBuilder(cmd, in.toString(), "stdout")
                    .redirectOutput(out.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(60, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IOException("OCR timed out");
            }
            if (process.exitValue() != 0) throw new IOException("OCR failed");
            return Files.readString(out, StandardCharsets.UTF_8);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("OCR interrupted", e);
        } finally {
            Files.deleteIfExists(in);
            Files.deleteIfExists(out);
        }
    }
}
