package cl.boletaprint.urovo;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Actividad que aparece al compartir o abrir un PDF. Permite confirmar la
 * impresión directa en la impresora interna.
 */
public class PrintPdfActivity extends Activity {

    private Uri pdfUri;
    private ProgressDialog progressDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_print_pdf);

        pdfUri = extractUri(getIntent());
        if (pdfUri == null) {
            Toast.makeText(this, "No se recibió un PDF", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        TextView nameView = findViewById(R.id.tv_pdf_name);
        Button printButton = findViewById(R.id.btn_print_pdf);
        Button cancelButton = findViewById(R.id.btn_cancel_pdf);

        String name = displayName(pdfUri);
        nameView.setText("PDF: " + name);

        printButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                printPdf();
            }
        });

        cancelButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    private void printPdf() {
        if (progressDialog != null && progressDialog.isShowing()) {
            return;
        }

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage(getString(R.string.printing));
        progressDialog.setCancelable(false);
        progressDialog.show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                PdfPrinter.print(
                        PrintPdfActivity.this,
                        pdfUri,
                        AppPrefs.getThreshold(PrintPdfActivity.this),
                        AppPrefs.getEffectiveFeedDots(PrintPdfActivity.this),
                        AppPrefs.getEffectiveEndFeedDots(PrintPdfActivity.this),
                        null,
                        new PdfPrinter.Callback() {
                            @Override
                            public void onSuccess(int pages, int strips) {
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        dismissProgress();
                                        Toast.makeText(PrintPdfActivity.this,
                                                R.string.print_ok, Toast.LENGTH_LONG).show();
                                        setResult(RESULT_OK);
                                        finish();
                                    }
                                });
                            }

                            @Override
                            public void onError(final String message) {
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        dismissProgress();
                                        new AlertDialog.Builder(PrintPdfActivity.this)
                                                .setTitle("Error de impresión")
                                                .setMessage(message)
                                                .setPositiveButton("Cerrar", null)
                                                .show();
                                    }
                                });
                            }

                            @Override
                            public void onCancelled() {
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        dismissProgress();
                                        finish();
                                    }
                                });
                            }
                        });
            }
        }, "SharePrint").start();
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

    private static Uri extractUri(Intent intent) {
        if (intent == null) {
            return null;
        }
        Uri uri = intent.getData();
        if (uri == null && intent.hasExtra(Intent.EXTRA_STREAM)) {
            Object extra = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (extra instanceof Uri) {
                uri = (Uri) extra;
            }
        }
        if (uri == null && intent.getClipData() != null
                && intent.getClipData().getItemCount() > 0) {
            uri = intent.getClipData().getItemAt(0).getUri();
        }
        return uri;
    }

    private String displayName(Uri uri) {
        String name = null;
        if ("content".equalsIgnoreCase(uri.getScheme())) {
            Cursor cursor = null;
            try {
                cursor = getContentResolver().query(
                        uri, new String[]{OpenableColumns.DISPLAY_NAME},
                        null, null, null);
                if (cursor != null && cursor.moveToFirst()) {
                    int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (index >= 0) {
                        name = cursor.getString(index);
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (cursor != null) {
                    cursor.close();
                }
            }
        }
        if (name == null) {
            name = uri.getLastPathSegment();
        }
        return name == null ? "documento.pdf" : name;
    }

    @Override
    protected void onDestroy() {
        dismissProgress();
        super.onDestroy();
    }
}
