package cl.boletaprint.urovo;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int REQ_STORAGE = 1001;
    private static final int REQ_OVERLAY = 1002;
    private static final int REQ_OPEN_PDF = 1003;

    private static final int PENDING_NONE = 0;
    private static final int PENDING_PRINT_LAST = 1;
    private static final int PENDING_START_OVERLAY = 2;

    private static final String PRINTER_PERMISSION =
            "smartpos.deviceservice.permission.Printer";

    private TextView tvDevice;
    private TextView tvStatus;
    private TextView tvPermissions;
    private TextView tvService;
    private TextView tvLog;
    private TextView tvThreshold;
    private TextView tvFeed;
    private TextView tvEndFeed;
    private SeekBar seekThreshold;
    private SeekBar seekFeed;
    private SeekBar seekEndFeed;
    private CheckBox cbFeed;

    private ExecutorService executor;
    private Handler handler;
    private ProgressDialog progressDialog;
    private boolean statusLoading;
    private int pendingAction = PENDING_NONE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        executor = Executors.newSingleThreadExecutor();
        handler = new Handler(Looper.getMainLooper());

        bindViews();
        setupSettings();
        setupButtons();

        tvDevice.setText(buildDeviceInfo());
        refreshPermissions();
        refreshStatus();
    }

    private void bindViews() {
        tvDevice = findViewById(R.id.tv_device);
        tvStatus = findViewById(R.id.tv_status);
        tvPermissions = findViewById(R.id.tv_permissions);
        tvService = findViewById(R.id.tv_service);
        tvLog = findViewById(R.id.tv_log);
        tvThreshold = findViewById(R.id.tv_threshold);
        tvFeed = findViewById(R.id.tv_feed);
        tvEndFeed = findViewById(R.id.tv_end_feed);
        seekThreshold = findViewById(R.id.seek_threshold);
        seekFeed = findViewById(R.id.seek_feed);
        seekEndFeed = findViewById(R.id.seek_end_feed);
        cbFeed = findViewById(R.id.cb_feed);
    }

    private void setupSettings() {
        int threshold = AppPrefs.getThreshold(this);
        seekThreshold.setMax(150);
        seekThreshold.setProgress(clamp(threshold - 80, 0, 150));
        tvThreshold.setText("Umbral de negro: " + threshold);

        int feed = AppPrefs.getFeedDots(this);
        seekFeed.setMax(80);
        seekFeed.setProgress(clamp(feed, 0, 80));
        tvFeed.setText("Avance de papel: " + feed + " puntos");

        int endFeed = AppPrefs.getEndFeedDots(this);
        seekEndFeed.setMax(400);
        seekEndFeed.setProgress(clamp(endFeed, 0, 400));
        tvEndFeed.setText("Avance final extra: " + endFeed + " puntos");

        cbFeed.setChecked(AppPrefs.isAutoFeed(this));

        seekThreshold.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int value = 80 + progress;
                tvThreshold.setText("Umbral de negro: " + value);
                AppPrefs.setThreshold(MainActivity.this, value);
            }
        });

        seekFeed.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvFeed.setText("Avance de papel: " + progress + " puntos");
                AppPrefs.setFeedDots(MainActivity.this, progress);
            }
        });

        seekEndFeed.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvEndFeed.setText("Avance final extra: " + progress + " puntos");
                AppPrefs.setEndFeedDots(MainActivity.this, progress);
            }
        });

        cbFeed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppPrefs.setAutoFeed(MainActivity.this, cbFeed.isChecked());
            }
        });
    }

    private void setupButtons() {
        Button btnTest = findViewById(R.id.btn_test);
        Button btnPrintLast = findViewById(R.id.btn_print_last);
        Button btnChoosePdf = findViewById(R.id.btn_choose_pdf);
        Button btnTestService = findViewById(R.id.btn_test_service);
        Button btnPrintSettings = findViewById(R.id.btn_print_settings);
        Button btnOverlay = findViewById(R.id.btn_overlay);
        Button btnStopOverlay = findViewById(R.id.btn_stop_overlay);
        Button btnClearLog = findViewById(R.id.btn_clear_log);

        btnTest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                printTestPage();
            }
        });

        btnPrintLast.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                printLatestPdf();
            }
        });

        btnChoosePdf.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choosePdf();
            }
        });

        btnTestService.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAndroidPrintDialog();
            }
        });

        btnPrintSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPrintSettings();
            }
        });

        btnOverlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startOverlayFlow();
            }
        });

        btnStopOverlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopService(new Intent(MainActivity.this, OverlayService.class));
                appendLog("Botón flotante detenido.");
            }
        });

        btnClearLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tvLog.setText("Listo.");
            }
        });
    }

    private String buildDeviceInfo() {
        String version = "?";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable ignored) {
        }
        return "Modelo: " + Build.MODEL
                + "\nFabricante: " + Build.MANUFACTURER
                + "\nAndroid: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"
                + "\nBuild: " + Build.DISPLAY
                + "\nApp: " + getPackageName() + " v" + version
                + "\nSDK: Urovo platform_sdk_v4.1.0326";
    }

    private void refreshPermissions() {
        boolean storage = hasStoragePermission();
        boolean overlay = Settings.canDrawOverlays(this);
        boolean printer = checkSelfPermission(PRINTER_PERMISSION) == PackageManager.PERMISSION_GRANTED;

        tvPermissions.setText(
                "Permiso impresora Urovo: " + (printer ? "OK" : "NO")
                        + "\nAlmacenamiento: " + (storage ? "OK" : "NO")
                        + "\nSuperposición sobre apps: " + (overlay ? "OK" : "NO"));

        boolean serviceDeclared;
        try {
            getPackageManager().getServiceInfo(
                    new ComponentName(this, UrovoPrintService.class), 0);
            serviceDeclared = true;
        } catch (Throwable t) {
            serviceDeclared = false;
        }
        tvService.setText(serviceDeclared
                ? getString(R.string.print_service_hint)
                : "Servicio de impresión no declarado.");
    }

    private void refreshStatus() {
        if (statusLoading) {
            return;
        }
        statusLoading = true;
        tvStatus.setText("Estado de la impresora: consultando…");
        executor.execute(new Runnable() {
            @Override
            public void run() {
                final PrinterHelper.StatusInfo info = PrinterHelper.readStatus();
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        statusLoading = false;
                        tvStatus.setText("Estado de la impresora: " + info.text
                                + "\nopen() = " + info.openResult
                                + ", getStatus() = " + info.status);
                    }
                });
            }
        });
    }

    private void printTestPage() {
        showProgress("Imprimiendo página de prueba…");
        final int threshold = AppPrefs.getThreshold(this);
        final int feed = AppPrefs.getEffectiveFeedDots(this);
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    PrinterHelper.printTestPage(getApplicationContext(), threshold, feed);
                    postSuccess("Página de prueba enviada a la impresora.");
                } catch (Throwable t) {
                    postError("Prueba de impresora", message(t));
                }
            }
        });
    }

    private void printLatestPdf() {
        if (!hasStoragePermission()) {
            pendingAction = PENDING_PRINT_LAST;
            requestStoragePermission();
            return;
        }

        File pdf = PdfFinder.findLatestPdf(this);
        if (pdf == null) {
            Toast.makeText(this, R.string.no_pdf_found, Toast.LENGTH_LONG).show();
            appendLog("No se encontraron PDFs en Descargas/Documentos.");
            return;
        }
        printUri(Uri.fromFile(pdf), pdf.getName());
    }

    private void choosePdf() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        try {
            startActivityForResult(intent, REQ_OPEN_PDF);
        } catch (Throwable t) {
            Toast.makeText(this, "No hay un selector de archivos disponible.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void printUri(final Uri uri, final String label) {
        showProgress("Imprimiendo PDF…");
        final int threshold = AppPrefs.getThreshold(this);
        final int feed = AppPrefs.getEffectiveFeedDots(this);
        final int endFeed = AppPrefs.getEffectiveEndFeedDots(this);

        executor.execute(new Runnable() {
            @Override
            public void run() {
                PdfPrinter.print(
                        getApplicationContext(),
                        uri,
                        threshold,
                        feed,
                        endFeed,
                        null,
                        new PdfPrinter.Callback() {
                            @Override
                            public void onSuccess(int pages, int strips) {
                                postSuccess("Impresión enviada: " + label
                                        + " (" + pages + " página(s))");
                            }

                            @Override
                            public void onError(final String error) {
                                postError("Error al imprimir PDF", error);
                            }

                            @Override
                            public void onCancelled() {
                                postMessage("Impresión cancelada.");
                            }
                        });
            }
        });
    }

    private void openAndroidPrintDialog() {
        try {
            PrintAttributes attributes = new PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setResolution(new PrintAttributes.Resolution(
                            "203dpi", "203 dpi", 203, 203))
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build();

            PrintManager printManager = (PrintManager) getSystemService(PRINT_SERVICE);
            if (printManager == null) {
                Toast.makeText(this, "PrintManager no disponible", Toast.LENGTH_LONG).show();
                return;
            }
            printManager.print(
                    "BoletaPrint - Prueba",
                    new TestPrintAdapter(this, attributes),
                    attributes);
            appendLog("Diálogo de impresión abierto. Elige “Urovo 58 mm”.");
        } catch (Throwable t) {
            postError("Diálogo de impresión", message(t));
        }
    }

    private void openPrintSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_PRINT_SETTINGS));
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Throwable ignored) {
                Toast.makeText(this, "No se pudieron abrir los ajustes.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void startOverlayFlow() {
        if (!Settings.canDrawOverlays(this)) {
            pendingAction = PENDING_START_OVERLAY;
            requestOverlayPermission();
            return;
        }
        if (!hasStoragePermission()) {
            pendingAction = PENDING_START_OVERLAY;
            requestStoragePermission();
            return;
        }
        startOverlayService();
    }

    private void startOverlayService() {
        Intent intent = new Intent(this, OverlayService.class)
                .setAction(OverlayService.ACTION_START);
        startForegroundService(intent);
        appendLog("Botón flotante activado. Arrastra el botón rojo para moverlo.");
        Toast.makeText(this, "Botón flotante activado.", Toast.LENGTH_SHORT).show();
    }

    private void requestOverlayPermission() {
        try {
            Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, REQ_OVERLAY);
        } catch (Throwable t) {
            pendingAction = PENDING_NONE;
            Toast.makeText(this, getString(R.string.overlay_permission_needed),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void requestStoragePermission() {
        requestPermissions(new String[]{
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
        }, REQ_STORAGE);
    }

    private boolean hasStoragePermission() {
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_OVERLAY) {
            if (Settings.canDrawOverlays(this)) {
                if (hasStoragePermission()) {
                    startOverlayService();
                } else {
                    pendingAction = PENDING_START_OVERLAY;
                    requestStoragePermission();
                }
            } else {
                pendingAction = PENDING_NONE;
                appendLog("Permiso de superposición no concedido.");
            }
            refreshPermissions();
            return;
        }

        if (requestCode == REQ_OPEN_PDF) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                Uri uri = data.getData();
                try {
                    getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Throwable ignored) {
                }
                printUri(uri, "PDF seleccionado");
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQ_STORAGE) {
            boolean granted = hasStoragePermission();
            refreshPermissions();
            if (granted) {
                appendLog("Permiso de almacenamiento concedido.");
                if (pendingAction == PENDING_PRINT_LAST) {
                    pendingAction = PENDING_NONE;
                    printLatestPdf();
                } else if (pendingAction == PENDING_START_OVERLAY) {
                    pendingAction = PENDING_NONE;
                    startOverlayFlow();
                }
            } else {
                pendingAction = PENDING_NONE;
                appendLog("Permiso de almacenamiento denegado.");
                Toast.makeText(this, R.string.storage_permission_needed,
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPermissions();
        refreshStatus();
    }

    private void showProgress(String message) {
        dismissProgress();
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage(message);
        progressDialog.setCancelable(false);
        progressDialog.show();
    }

    private void dismissProgress() {
        if (progressDialog != null) {
            try {
                progressDialog.dismiss();
            } catch (Throwable ignored) {
            }
            progressDialog = null;
        }
    }

    private void postSuccess(final String message) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                dismissProgress();
                appendLog(message);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                refreshStatus();
            }
        });
    }

    private void postError(final String title, final String error) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                dismissProgress();
                appendLog("ERROR: " + error);
                if (!isFinishing()) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(title)
                            .setMessage(error)
                            .setPositiveButton("Cerrar", null)
                            .show();
                }
            }
        });
    }

    private void postMessage(final String message) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                dismissProgress();
                appendLog(message);
            }
        });
    }

    private void appendLog(String message) {
        String time = new SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                .format(new Date());
        String current = tvLog.getText() == null ? "" : tvLog.getText().toString();
        if ("Listo.".equals(current)) {
            current = "";
        }
        String text = current + "\n[" + time + "] " + message;
        if (text.length() > 12000) {
            text = text.substring(text.length() - 12000);
        }
        tvLog.setText(text.trim());
    }

    private static String message(Throwable t) {
        String msg = t.getMessage();
        if (msg == null || msg.trim().isEmpty()) {
            msg = t.getClass().getSimpleName();
        }
        return msg;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    protected void onDestroy() {
        dismissProgress();
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
        }
        if (executor != null) {
            executor.shutdown();
        }
        super.onDestroy();
    }

    private abstract static class SimpleSeekListener implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar seekBar) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
        }
    }
}
