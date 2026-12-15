package cl.boletaprint.urovo;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.util.Log;

import android.device.PrinterManager;

import java.io.IOException;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Envoltorio del SDK Urovo. Serializa todo el acceso a la impresora interna
 * para que el PrintService, el botón flotante y la pantalla principal no
 * impriman al mismo tiempo.
 */
public final class PrinterHelper {

    private static final String TAG = "PrinterHelper";

    public static final int PRNSTS_OK = 0;
    public static final int PRNSTS_OUT_OF_PAPER = -1;
    public static final int PRNSTS_OVER_HEAT = -2;
    public static final int PRNSTS_UNDER_VOLTAGE = -3;
    public static final int PRNSTS_BUSY = -4;
    public static final int PRNSTS_ERR = -256;
    public static final int PRNSTS_ERR_DRIVER = -257;

    private static final ReentrantLock PRINT_LOCK = new ReentrantLock(true);

    private PrinterHelper() {
    }

    public static String statusText(int status) {
        switch (status) {
            case PRNSTS_OK:
                return "OK";
            case PRNSTS_OUT_OF_PAPER:
                return "Sin papel";
            case PRNSTS_OVER_HEAT:
                return "Sobrecalentada";
            case PRNSTS_UNDER_VOLTAGE:
                return "Voltaje bajo";
            case PRNSTS_BUSY:
                return "Ocupada";
            case PRNSTS_ERR:
                return "Error general";
            case PRNSTS_ERR_DRIVER:
                return "Error de driver";
            default:
                return "Estado desconocido (" + status + ")";
        }
    }

    public static StatusInfo readStatus() {
        if (!PRINT_LOCK.tryLock()) {
            return new StatusInfo(-999, PRNSTS_BUSY, "Ocupada imprimiendo");
        }
        PrinterManager printer = null;
        try {
            printer = new PrinterManager();
            int open = printer.open();
            int status = printer.getStatus();
            return new StatusInfo(open, status, statusText(status));
        } catch (Throwable t) {
            Log.e(TAG, "readStatus", t);
            return new StatusInfo(-1, PRNSTS_ERR, "Error: " + t.getMessage());
        } finally {
            if (printer != null) {
                try {
                    printer.close();
                } catch (Throwable ignored) {
                }
            }
            PRINT_LOCK.unlock();
        }
    }

    public static void printTestPage(Context context, int threshold, int feedDots) throws IOException {
        Bitmap bitmap = buildTestPage();
        try {
            Session session = Session.open();
            try {
                Bitmap mono = toMonochrome(bitmap, threshold);
                try {
                    session.printBitmap(mono, feedDots);
                } finally {
                    mono.recycle();
                }
            } finally {
                session.close();
            }
        } finally {
            bitmap.recycle();
        }
    }

    public static Bitmap buildTestPage() {
        int width = 384;
        int height = 760;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.WHITE);

        Paint paint = new Paint();
        paint.setColor(Color.BLACK);
        paint.setAntiAlias(false);
        paint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));

        int y = 34;
        paint.setTextSize(26);
        paint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        canvas.drawText("BOLETAPRINT UROVO", 20, y, paint);

        paint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));
        paint.setTextSize(20);
        y += 38;
        canvas.drawText("PRUEBA DE IMPRESORA", 20, y, paint);

        y += 24;
        canvas.drawRect(20, y, 364, y + 3, paint);

        paint.setTextSize(19);
        y += 32;
        canvas.drawText("Modelo : " + Build.MODEL, 20, y, paint);
        y += 28;
        canvas.drawText("Android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")", 20, y, paint);
        y += 28;
        canvas.drawText("Papel  : 58 mm / 203 dpi", 20, y, paint);
        y += 28;
        canvas.drawText("Ancho  : 384 puntos", 20, y, paint);

        y += 24;
        canvas.drawRect(20, y, 364, y + 3, paint);

        paint.setTextSize(19);
        y += 32;
        canvas.drawText("Acentos: áéíóú ÁÉÍÓÚ", 20, y, paint);
        y += 28;
        canvas.drawText("        ñ Ñ ¿? ¡!", 20, y, paint);
        y += 28;
        canvas.drawText("1234567890", 20, y, paint);
        y += 28;
        canvas.drawText("ABCDEFGHIJKLMNOPQRSTUVWXYZ", 20, y, paint);
        y += 28;
        canvas.drawText("abcdefghijklmnopqrstuvwxyz", 20, y, paint);

        y += 24;
        canvas.drawRect(20, y, 364, y + 3, paint);

        paint.setTextSize(18);
        y += 30;
        canvas.drawText("Si lee esto, la impresora interna", 20, y, paint);
        y += 26;
        canvas.drawText("del i9000S está funcionando.", 20, y, paint);

        y += 22;
        canvas.drawRect(20, y, 364, y + 3, paint);
        y += 24;
        canvas.drawText("UROVO SDK / 58 mm", 20, y, paint);

        return bitmap;
    }

    /** Convierte una imagen a blanco y negro puro para la térmica. */
    public static Bitmap toMonochrome(Bitmap source, int threshold) {
        int width = source.getWidth();
        int height = source.getHeight();
        int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);

        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            int alpha = (pixel >>> 24) & 0xFF;
            if (alpha == 0) {
                pixels[i] = Color.WHITE;
                continue;
            }
            int r = (pixel >> 16) & 0xFF;
            int g = (pixel >> 8) & 0xFF;
            int b = pixel & 0xFF;

            // Componer sobre blanco si hay transparencia.
            if (alpha < 255) {
                int inv = 255 - alpha;
                r = (r * alpha + 255 * inv) / 255;
                g = (g * alpha + 255 * inv) / 255;
                b = (b * alpha + 255 * inv) / 255;
            }

            int luminance = (r * 299 + g * 587 + b * 114) / 1000;
            pixels[i] = luminance < threshold ? Color.BLACK : Color.WHITE;
        }

        Bitmap mono = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        mono.setPixels(pixels, 0, width, 0, 0, width, height);
        return mono;
    }

    public static final class StatusInfo {
        public final int openResult;
        public final int status;
        public final String text;

        StatusInfo(int openResult, int status, String text) {
            this.openResult = openResult;
            this.status = status;
            this.text = text;
        }
    }

    /**
     * Sesión de impresión. Mantiene el lock durante toda la impresión para
     * evitar accesos concurrentes al servicio nativo.
     */
    public static final class Session implements AutoCloseable {

        private final PrinterManager printer;
        private boolean closed;

        private Session(PrinterManager printer) {
            this.printer = printer;
        }

        public static Session open() throws IOException {
            PRINT_LOCK.lock();
            PrinterManager printer = null;
            try {
                printer = new PrinterManager();
                int open = printer.open();
                int status = printer.getStatus();
                Log.i(TAG, "PrinterManager.open()=" + open + " getStatus()=" + status);
                if (status != PRNSTS_OK) {
                    throw new IOException("Impresora no disponible: " + statusText(status));
                }
                return new Session(printer);
            } catch (IOException e) {
                if (printer != null) {
                    try {
                        printer.close();
                    } catch (Throwable ignored) {
                    }
                }
                PRINT_LOCK.unlock();
                throw e;
            } catch (Throwable t) {
                if (printer != null) {
                    try {
                        printer.close();
                    } catch (Throwable ignored) {
                    }
                }
                PRINT_LOCK.unlock();
                throw new IOException("No se pudo abrir la impresora: " + t.getMessage(), t);
            }
        }

        public void printBitmap(Bitmap bitmap, int feedDots) throws IOException {
            if (closed) {
                throw new IOException("Sesión de impresión cerrada");
            }
            try {
                int status = printer.getStatus();
                if (status != PRNSTS_OK) {
                    throw new IOException("Impresora no disponible: " + statusText(status));
                }

                int r = printer.setupPage(384, -1);
                if (r != 0) {
                    throw new IOException("setupPage()=" + r);
                }
                r = printer.clearPage();
                if (r != 0) {
                    throw new IOException("clearPage()=" + r);
                }
                r = printer.drawBitmap(bitmap, 0, 0);
                if (r != 0) {
                    throw new IOException("drawBitmap()=" + r);
                }
                r = printer.printPage(0);
                if (r != 0) {
                    throw new IOException("printPage()=" + r + " (" + statusText(r) + ")");
                }
                if (feedDots > 0) {
                    int remaining = feedDots;
                    while (remaining > 0) {
                        int chunk = Math.min(64, remaining);
                        printer.paperFeed(chunk);
                        remaining -= chunk;
                    }
                }
            } catch (IOException e) {
                throw e;
            } catch (Throwable t) {
                throw new IOException("Error al imprimir: " + t.getMessage(), t);
            }
        }

        public void feed(int dots) {
            if (!closed && dots > 0) {
                try {
                    int remaining = dots;
                    while (remaining > 0) {
                        int chunk = Math.min(64, remaining);
                        printer.paperFeed(chunk);
                        remaining -= chunk;
                    }
                } catch (Throwable ignored) {
                }
            }
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            try {
                printer.close();
            } catch (Throwable ignored) {
            } finally {
                PRINT_LOCK.unlock();
            }
        }
    }
}
