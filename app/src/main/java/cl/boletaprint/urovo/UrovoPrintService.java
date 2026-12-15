package cl.boletaprint.urovo;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.print.PrintAttributes;
import android.print.PrintJobId;
import android.print.PrinterCapabilitiesInfo;
import android.print.PrinterId;
import android.print.PrinterInfo;
import android.printservice.PrintDocument;
import android.printservice.PrintJob;
import android.printservice.PrintService;
import android.printservice.PrinterDiscoverySession;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Servicio de impresión de Android. Publica "Urovo 58 mm" y convierte el PDF
 * que entrega el spooler en una impresión por el SDK de Urovo.
 *
 * Importante: los métodos de PrintJob (start, complete, fail, cancel,
 * setProgress, getDocument) deben llamarse en el hilo principal. El
 * renderizado y la impresión se hacen en un hilo aparte.
 */
public class UrovoPrintService extends PrintService {

    private static final String TAG = "UrovoPrintService";
    private static final String PRINTER_LOCAL_ID = "urovo_58mm";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<PrintJobId, AtomicBoolean> cancelFlags = new ConcurrentHashMap<>();

    private PrinterDiscoverySession discoverySession;

    @Override
    protected PrinterDiscoverySession onCreatePrinterDiscoverySession() {
        discoverySession = new PrinterDiscoverySession() {
            @Override
            public void onStartPrinterDiscovery(List<PrinterId> priorityList) {
                addOurPrinter(this);
            }

            @Override
            public void onStopPrinterDiscovery() {
                // No hay descubrimiento dinámico.
            }

            @Override
            public void onValidatePrinters(List<PrinterId> printerIds) {
                addOurPrinter(this);
            }

            @Override
            public void onStartPrinterStateTracking(PrinterId printerId) {
                // El estado real se consulta al imprimir.
            }

            @Override
            public void onStopPrinterStateTracking(PrinterId printerId) {
                // Nada que hacer.
            }

            @Override
            public void onDestroy() {
                // Nada que hacer.
            }
        };
        return discoverySession;
    }

    private void addOurPrinter(PrinterDiscoverySession session) {
        try {
            PrinterId id = generatePrinterId(PRINTER_LOCAL_ID);
            for (PrinterInfo info : session.getPrinters()) {
                if (id.equals(info.getId())) {
                    return;
                }
            }
            session.addPrinters(Collections.singletonList(buildPrinter(id)));
        } catch (Throwable t) {
            Log.e(TAG, "No se pudo publicar la impresora", t);
        }
    }

    private PrinterInfo buildPrinter(PrinterId id) {
        PrintAttributes.MediaSize media = new PrintAttributes.MediaSize(
                "urovo_58x297", "Urovo 58 mm", 2286, 11693);
        PrintAttributes.Resolution resolution = new PrintAttributes.Resolution(
                "urovo_203dpi", "203 dpi", 203, 203);

        PrinterCapabilitiesInfo capabilities = new PrinterCapabilitiesInfo.Builder(id)
                .addMediaSize(media, true)
                .addResolution(resolution, true)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .setColorModes(
                        PrintAttributes.COLOR_MODE_MONOCHROME,
                        PrintAttributes.COLOR_MODE_MONOCHROME)
                .setDuplexModes(
                        PrintAttributes.DUPLEX_MODE_NONE,
                        PrintAttributes.DUPLEX_MODE_NONE)
                .build();

        return new PrinterInfo.Builder(id, "Urovo 58 mm", PrinterInfo.STATUS_IDLE)
                .setDescription("Impresora térmica interna 58 mm / 203 dpi")
                .setCapabilities(capabilities)
                .setIconResourceId(R.drawable.ic_print)
                .build();
    }

    @Override
    protected void onPrintJobQueued(final PrintJob printJob) {
        // Este callback normalmente ya viene en el hilo principal, pero
        // lo forzamos para cumplir el contrato de PrintJob.
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                startJob(printJob);
            }
        });
    }

    private void startJob(PrintJob printJob) {
        try {
            if (!printJob.start()) {
                Log.w(TAG, "PrintJob.start() devolvió false");
                return;
            }

            PrintDocument document = printJob.getDocument();
            if (document == null) {
                printJob.fail("El spooler no entregó el documento");
                return;
            }

            ParcelFileDescriptor data = document.getData();
            if (data == null) {
                printJob.fail("El documento no tiene datos");
                return;
            }

            printJob.setProgress(0.05f);
            printJob.setStatus("Preparando PDF…");

            AtomicBoolean cancelled = new AtomicBoolean(false);
            cancelFlags.put(printJob.getId(), cancelled);

            final ParcelFileDescriptor jobData = data;
            final AtomicBoolean jobCancelled = cancelled;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    processJob(printJob, jobData, jobCancelled);
                }
            }, "UrovoPrintJob").start();
        } catch (Throwable t) {
            Log.e(TAG, "No se pudo iniciar el trabajo", t);
            try {
                printJob.fail("No se pudo iniciar: " + t.getMessage());
            } catch (Throwable ignored) {
            }
        }
    }

    private void processJob(final PrintJob printJob,
                            ParcelFileDescriptor data,
                            final AtomicBoolean cancelled) {
        File cache = null;
        try {
            cache = new File(getCacheDir(), "spool_" + System.nanoTime() + ".pdf");
            try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(data);
                 OutputStream out = new FileOutputStream(cache)) {
                byte[] buffer = new byte[16 * 1024];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                out.flush();
            }

            final File finalCache = cache;
            PdfPrinter.print(
                    this,
                    Uri.fromFile(finalCache),
                    AppPrefs.getThreshold(this),
                    AppPrefs.getEffectiveFeedDots(this),
                    AppPrefs.getEffectiveEndFeedDots(this),
                    new PdfPrinter.CancelCheck() {
                        @Override
                        public boolean isCancelled() {
                            return cancelled.get();
                        }
                    },
                    new PdfPrinter.Callback() {
                        @Override
                        public void onSuccess(final int pages, final int strips) {
                            mainHandler.post(new Runnable() {
                                @Override
                                public void run() {
                                    cancelFlags.remove(printJob.getId());
                                    if (cancelled.get()) {
                                        return;
                                    }
                                    try {
                                        printJob.setProgress(1.0f);
                                        printJob.complete();
                                        Log.i(TAG, "Trabajo completado: " + pages
                                                + " página(s), " + strips + " tira(s)");
                                    } catch (Throwable t) {
                                        Log.e(TAG, "complete()", t);
                                    }
                                }
                            });
                        }

                        @Override
                        public void onError(final String message) {
                            mainHandler.post(new Runnable() {
                                @Override
                                public void run() {
                                    cancelFlags.remove(printJob.getId());
                                    if (cancelled.get()) {
                                        return;
                                    }
                                    try {
                                        printJob.fail("No se pudo imprimir: " + message);
                                    } catch (Throwable t) {
                                        Log.e(TAG, "fail()", t);
                                    }
                                }
                            });
                        }

                        @Override
                        public void onCancelled() {
                            mainHandler.post(new Runnable() {
                                @Override
                                public void run() {
                                    cancelFlags.remove(printJob.getId());
                                }
                            });
                        }
                    });
        } catch (Throwable t) {
            Log.e(TAG, "Error procesando trabajo", t);
            final String error = t.getMessage() == null
                    ? t.getClass().getSimpleName() : t.getMessage();
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    cancelFlags.remove(printJob.getId());
                    if (cancelled.get()) {
                        return;
                    }
                    try {
                        printJob.fail("Error: " + error);
                    } catch (Throwable ignored) {
                    }
                }
            });
        } finally {
            if (cache != null && cache.exists()) {
                //noinspection ResultOfMethodCallIgnored
                cache.delete();
            }
        }
    }

    @Override
    protected void onRequestCancelPrintJob(PrintJob printJob) {
        AtomicBoolean flag = cancelFlags.get(printJob.getId());
        if (flag != null) {
            flag.set(true);
        }
        try {
            printJob.cancel();
        } catch (Throwable t) {
            Log.e(TAG, "cancel()", t);
        }
    }

    @Override
    protected void onDisconnected() {
        discoverySession = null;
        cancelFlags.clear();
    }
}
