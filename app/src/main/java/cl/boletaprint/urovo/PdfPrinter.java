package cl.boletaprint.urovo;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Renderiza un PDF a 384 px de ancho y lo envía a la impresora Urovo.
 *
 * Cada página se recorta al área con contenido para no desperdiciar papel,
 * algo importante cuando el PDF viene del diálogo de impresión de Android y
 * trae grandes márgenes blancos.
 */
public final class PdfPrinter {

    private static final String TAG = "PdfPrinter";
    private static final int PRINT_WIDTH = 384;
    private static final int MAX_STRIP_HEIGHT = 1800;
    private static final int SAFETY_MARGIN = 4;

    private PdfPrinter() {
    }

    public interface CancelCheck {
        boolean isCancelled();
    }

    public interface Callback {
        void onSuccess(int pages, int strips);

        void onError(String message);

        void onCancelled();
    }

    public static class CancelledException extends IOException {
        CancelledException() {
            super("Cancelado");
        }
    }

    /**
     * Método bloqueante. Debe ejecutarse fuera del hilo principal.
     */
    public static void print(Context context, Uri uri, int threshold, int feedDots,
                             int endFeedDots, CancelCheck cancelCheck, Callback callback) {
        File temp = null;
        try {
            temp = copyToCache(context, uri);
            try (ParcelFileDescriptor pfd = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY);
                 PdfRenderer renderer = new PdfRenderer(pfd);
                 PrinterHelper.Session session = PrinterHelper.Session.open()) {

                int pageCount = renderer.getPageCount();
                if (pageCount <= 0) {
                    throw new IOException("El PDF no tiene páginas");
                }

                int strips = 0;
                for (int i = 0; i < pageCount; i++) {
                    checkCancelled(cancelCheck);
                    try (PdfRenderer.Page page = renderer.openPage(i)) {
                        int pageWidth = page.getWidth();
                        int pageHeight = page.getHeight();
                        if (pageWidth <= 0 || pageHeight <= 0) {
                            continue;
                        }

                        float scale = PRINT_WIDTH / (float) pageWidth;
                        int fullHeight = Math.max(1, Math.round(pageHeight * scale));

                        Bitmap rendered = Bitmap.createBitmap(
                                PRINT_WIDTH, fullHeight, Bitmap.Config.ARGB_8888);
                        try {
                            Canvas canvas = new Canvas(rendered);
                            canvas.drawColor(Color.WHITE);

                            Matrix matrix = new Matrix();
                            matrix.setScale(scale, scale);
                            page.render(rendered, null, matrix,
                                    PdfRenderer.Page.RENDER_MODE_FOR_PRINT);
                        } finally {
                            // El objeto page se cierra en el try externo.
                        }

                        Bitmap content = trimToContent(rendered, threshold);
                        try {
                            if (content == null) {
                                Log.i(TAG, "Página " + (i + 1) + " en blanco: se omite");
                                continue;
                            }

                            int contentHeight = content.getHeight();
                            int offset = 0;
                            while (offset < contentHeight) {
                                checkCancelled(cancelCheck);
                                int stripHeight = Math.min(
                                        MAX_STRIP_HEIGHT, contentHeight - offset);

                                Bitmap strip = Bitmap.createBitmap(
                                        content, 0, offset, PRINT_WIDTH, stripHeight);
                                Bitmap mono = null;
                                try {
                                    mono = PrinterHelper.toMonochrome(strip, threshold);
                                    session.printBitmap(mono, feedDots);
                                } finally {
                                    if (mono != null) {
                                        mono.recycle();
                                    }
                                    strip.recycle();
                                }

                                offset += stripHeight;
                                strips++;
                            }
                        } finally {
                            if (content != null && content != rendered) {
                                content.recycle();
                            }
                            rendered.recycle();
                        }
                    }
                }

                checkCancelled(cancelCheck);
                if (strips > 0 && endFeedDots > 0) {
                    session.feed(endFeedDots);
                }
                callback.onSuccess(pageCount, strips);
            }
        } catch (CancelledException e) {
            Log.i(TAG, "Impresión cancelada");
            callback.onCancelled();
        } catch (Throwable t) {
            Log.e(TAG, "Error imprimiendo PDF", t);
            callback.onError(message(t));
        } finally {
            if (temp != null && temp.exists()) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
        }
    }

    /**
     * Devuelve un bitmap recortado al contenido visible de la página o null
     * si la página está completamente en blanco.
     */
    private static Bitmap trimToContent(Bitmap page, int threshold) {
        int width = page.getWidth();
        int height = page.getHeight();
        int[] pixels = new int[width * height];
        page.getPixels(pixels, 0, width, 0, 0, width, height);

        int top = -1;
        int bottom = -1;
        for (int y = 0; y < height; y++) {
            int rowStart = y * width;
            boolean hasContent = false;
            for (int x = 0; x < width; x++) {
                int pixel = pixels[rowStart + x];
                int alpha = (pixel >>> 24) & 0xFF;
                if (alpha == 0) {
                    continue;
                }
                int r = (pixel >> 16) & 0xFF;
                int g = (pixel >> 8) & 0xFF;
                int b = pixel & 0xFF;
                if (alpha < 255) {
                    int inv = 255 - alpha;
                    r = (r * alpha + 255 * inv) / 255;
                    g = (g * alpha + 255 * inv) / 255;
                    b = (b * alpha + 255 * inv) / 255;
                }
                int luminance = (r * 299 + g * 587 + b * 114) / 1000;
                if (luminance < threshold) {
                    hasContent = true;
                    break;
                }
            }
            if (hasContent) {
                if (top < 0) {
                    top = y;
                }
                bottom = y;
            }
        }

        if (top < 0) {
            return null;
        }

        top = Math.max(0, top - SAFETY_MARGIN);
        bottom = Math.min(height - 1, bottom + SAFETY_MARGIN);
        int croppedHeight = bottom - top + 1;
        if (croppedHeight >= height) {
            return page;
        }
        return Bitmap.createBitmap(page, 0, top, width, croppedHeight);
    }

    private static void checkCancelled(CancelCheck cancelCheck) throws CancelledException {
        if (cancelCheck != null && cancelCheck.isCancelled()) {
            throw new CancelledException();
        }
    }

    private static String message(Throwable t) {
        String msg = t.getMessage();
        if (msg == null || msg.trim().isEmpty()) {
            msg = t.getClass().getSimpleName();
        }
        return msg;
    }

    private static File copyToCache(Context context, Uri uri) throws IOException {
        InputStream input = openInput(context, uri);
        if (input == null) {
            throw new IOException("No se pudo abrir el PDF");
        }

        File temp = File.createTempFile("boletaprint_", ".pdf", context.getCacheDir());
        try (InputStream in = input;
             OutputStream out = new FileOutputStream(temp)) {
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            out.flush();
        }
        return temp;
    }

    private static InputStream openInput(Context context, Uri uri) throws IOException {
        String scheme = uri.getScheme();
        if (scheme == null || "file".equalsIgnoreCase(scheme)) {
            String path = uri.getPath();
            if (path == null) {
                throw new IOException("Ruta de archivo inválida");
            }
            return new FileInputStream(new File(path));
        }
        return context.getContentResolver().openInputStream(uri);
    }
}
