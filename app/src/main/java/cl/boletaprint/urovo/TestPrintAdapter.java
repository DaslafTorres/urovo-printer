package cl.boletaprint.urovo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.pdf.PrintedPdfDocument;

import java.io.FileOutputStream;

/**
 * Genera un PDF de prueba y lo entrega al PrintManager. Sirve para validar el
 * camino completo: diálogo de Android → PrintService → impresora Urovo.
 */
public class TestPrintAdapter extends PrintDocumentAdapter {

    private final Context context;
    private PrintAttributes attributes;

    public TestPrintAdapter(Context context, PrintAttributes attributes) {
        this.context = context.getApplicationContext();
        this.attributes = attributes;
    }

    @Override
    public void onLayout(PrintAttributes oldAttributes,
                         PrintAttributes newAttributes,
                         CancellationSignal cancellationSignal,
                         LayoutResultCallback callback,
                         Bundle extras) {
        if (cancellationSignal.isCanceled()) {
            callback.onLayoutCancelled();
            return;
        }

        attributes = newAttributes != null ? newAttributes : oldAttributes;
        if (attributes == null) {
            attributes = new PrintAttributes.Builder().build();
        }

        PrintDocumentInfo info = new PrintDocumentInfo.Builder("prueba_boletaprint.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build();
        callback.onLayoutFinished(info, true);
    }

    @Override
    public void onWrite(PageRange[] pages,
                        ParcelFileDescriptor destination,
                        CancellationSignal cancellationSignal,
                        WriteResultCallback callback) {
        if (cancellationSignal.isCanceled()) {
            callback.onWriteCancelled();
            return;
        }

        PrintedPdfDocument document = new PrintedPdfDocument(context, attributes);
        try {
            PdfDocument.Page page = document.startPage(0);
            drawPage(page.getCanvas(), page.getInfo().getContentRect());
            document.finishPage(page);

            FileOutputStream output = new FileOutputStream(destination.getFileDescriptor());
            document.writeTo(output);
            output.flush();

            callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
        } catch (Throwable t) {
            callback.onWriteFailed("No se pudo generar el PDF de prueba: " + t.getMessage());
        } finally {
            document.close();
        }
    }

    private void drawPage(Canvas canvas, Rect content) {
        Paint paint = new Paint();
        paint.setColor(Color.BLACK);
        paint.setAntiAlias(true);

        int left = content.left + 30;
        int top = content.top + 50;
        int width = content.width() - 60;

        paint.setTextSize(22);
        paint.setFakeBoldText(true);
        canvas.drawText("BoletaPrint Urovo", left, top, paint);
        paint.setFakeBoldText(false);

        paint.setTextSize(14);
        top += 34;
        canvas.drawText("Prueba del servicio de impresión de Android", left, top, paint);

        paint.setStrokeWidth(2);
        top += 16;
        canvas.drawLine(left, top, left + width, top, paint);

        paint.setTextSize(13);
        top += 32;
        canvas.drawText("1. Esta hoja se genera como PDF.", left, top, paint);
        top += 24;
        canvas.drawText("2. El PrintService la recibe y la convierte a 384 px.", left, top, paint);
        top += 24;
        canvas.drawText("3. La impresora interna la imprime a 203 dpi.", left, top, paint);
        top += 36;

        paint.setTextSize(16);
        paint.setFakeBoldText(true);
        canvas.drawText("Si ves esta página, el camino completo funciona.", left, top, paint);
        paint.setFakeBoldText(false);

        top += 32;
        paint.setTextSize(13);
        canvas.drawText("Acentos: áéíóú ÁÉÍÓÚ ñ Ñ ¿? ¡!", left, top, paint);
        top += 24;
        canvas.drawText("Números: 0123456789", left, top, paint);
        top += 24;
        canvas.drawText("Fecha: " + new java.util.Date(), left, top, paint);
    }
}
