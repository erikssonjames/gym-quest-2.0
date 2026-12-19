package com.heroweight.identity.account;

import com.heroweight.platform.ApiException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import org.springframework.http.HttpStatus;

/**
 * Turns whatever a phone sent into the picture that is kept: a square from the middle, small, and
 * written anew as a JPEG. Writing it anew is what drops everything else a photo carries, the place
 * it was taken above all, and what makes sure that only an image is ever handed out again.
 */
public final class PictureScaler {

    /** As wide and tall as a picture is kept: enough for the largest the app shows one on a sharp screen. */
    static final int SIDE = 512;

    /** As many bytes as a phone may send. */
    public static final int MAX_BYTES = 10 * 1024 * 1024;

    // An image this large is a mistake or an attack: a small file can claim to be enormous.
    private static final long MAX_PIXELS = 60_000_000;

    private static final float QUALITY = 0.85f;

    static {
        // The pictures are small; a cache on disk would only need a place to write to.
        ImageIO.setUseCache(false);
    }

    private PictureScaler() {}

    /** {@code picture_unreadable} for anything that is not a JPEG or a PNG of a reasonable size. */
    public static byte[] scale(byte[] upload) {
        if (upload.length > MAX_BYTES) {
            throw new ApiException(
                    HttpStatus.CONTENT_TOO_LARGE, "picture_too_large", "That picture is too large. Pick a smaller one.");
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
            return write(square(read(input)));
        } catch (ApiException refused) {
            throw refused;
        } catch (IOException | RuntimeException damaged) {
            // A damaged file makes the readers fail in many ways, and none of them is ours to look at.
            throw unreadable();
        }
    }

    private static BufferedImage read(ImageInputStream input) throws IOException {
        Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
        if (!readers.hasNext()) {
            throw unreadable();
        }
        ImageReader reader = readers.next();
        try {
            String format = reader.getFormatName().toLowerCase(Locale.ROOT);
            if (!format.equals("jpeg") && !format.equals("png")) {
                throw unreadable();
            }
            reader.setInput(input, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if ((long) width * height > MAX_PIXELS) {
                throw unreadable();
            }
            // Every nth pixel of a large photo is enough to scale down from, and takes far less memory.
            int every = Math.max(1, Math.min(width, height) / (SIDE * 2));
            ImageReadParam how = reader.getDefaultReadParam();
            how.setSourceSubsampling(every, every, 0, 0);
            return reader.read(0, how);
        } finally {
            reader.dispose();
        }
    }

    private static BufferedImage square(BufferedImage image) {
        int side = Math.min(image.getWidth(), image.getHeight());
        int left = (image.getWidth() - side) / 2;
        int top = (image.getHeight() - side) / 2;
        BufferedImage scaled = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = scaled.createGraphics();
        try {
            // What is see-through in a PNG would otherwise come out black.
            canvas.setColor(Color.WHITE);
            canvas.fillRect(0, 0, SIDE, SIDE);
            canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            canvas.drawImage(image, 0, 0, SIDE, SIDE, left, top, left + side, top + side, null);
        } finally {
            canvas.dispose();
        }
        return scaled;
    }

    private static byte[] write(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(output);
            ImageWriteParam how = writer.getDefaultWriteParam();
            how.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            how.setCompressionQuality(QUALITY);
            writer.write(null, new IIOImage(image, null, null), how);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    private static ApiException unreadable() {
        return new ApiException(
                HttpStatus.BAD_REQUEST, "picture_unreadable", "That file could not be read as a picture. Pick another.");
    }
}
