package cl.boletaprint.urovo;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Environment;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Busca el PDF más reciente descargado por e-Boleta.
 */
public final class PdfFinder {

    private PdfFinder() {
    }

    public static boolean canReadStorage(Context context) {
        return context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static File findLatestPdf(Context context) {
        if (!canReadStorage(context)) {
            return null;
        }

        List<File> pdfs = new ArrayList<>();
        List<File> roots = new ArrayList<>();

        try {
            roots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS));
            roots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS));
        } catch (Throwable ignored) {
        }

        // Rutas clásicas de Android 8.1.
        roots.add(new File("/sdcard/Download"));
        roots.add(new File("/sdcard/Documents"));
        roots.add(new File("/storage/emulated/0/Download"));
        roots.add(new File("/storage/emulated/0/Documents"));

        for (File root : roots) {
            collect(root, pdfs, 0);
        }

        if (pdfs.isEmpty()) {
            return null;
        }

        Collections.sort(pdfs, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(b.lastModified(), a.lastModified());
            }
        });

        // e-Boleta usa nombres como boleta39_folio... o prueba_boleta...
        // Preferimos esos archivos frente a otros PDF genéricos.
        for (File file : pdfs) {
            if (file.getName().toLowerCase(Locale.ROOT).contains("boleta")) {
                return file;
            }
        }
        return pdfs.get(0);
    }

    private static void collect(File dir, List<File> out, int depth) {
        if (dir == null || depth > 2 || !dir.exists() || !dir.isDirectory()) {
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.isDirectory()) {
                collect(file, out, depth + 1);
            } else if (file.isFile()
                    && file.length() > 100
                    && file.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
                if (!out.contains(file)) {
                    out.add(file);
                }
            }
        }
    }
}
