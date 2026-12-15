package cl.boletaprint.urovo;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;

import java.io.File;

/**
 * Servicio en primer plano que mantiene un botón flotante arrastrable sobre
 * e-Boleta y otras apps.
 */
public class OverlayService extends Service {

    public static final String ACTION_START = "cl.boletaprint.urovo.action.START_OVERLAY";
    public static final String ACTION_STOP = "cl.boletaprint.urovo.action.STOP_OVERLAY";

    private static final String CHANNEL_ID = "boletaprint_overlay";
    private static final int NOTIFICATION_ID = 7101;

    private WindowManager windowManager;
    private View overlayView;
    private WindowManager.LayoutParams overlayParams;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile boolean printing;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, buildNotification());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }

        showOverlay();
        return START_STICKY;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager =
                    (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (manager != null) {
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL_ID,
                        "Botón flotante BoletaPrint",
                        NotificationManager.IMPORTANCE_LOW);
                channel.setDescription("Mantiene el botón de impresión sobre e-Boleta");
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent openPending = PendingIntent.getActivity(
                this, 10, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stopIntent = new Intent(this, OverlayService.class).setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(
                this, 11, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        return builder
                .setSmallIcon(R.drawable.ic_stat_print)
                .setContentTitle(getString(R.string.overlay_notification_title))
                .setContentText(getString(R.string.overlay_notification_text))
                .setContentIntent(openPending)
                .setOngoing(true)
                .setShowWhen(false)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel,
                        getString(R.string.overlay_notification_stop), stopPending)
                .build();
    }

    private void showOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            toast(getString(R.string.overlay_permission_needed));
            stopSelf();
            return;
        }
        if (overlayView != null) {
            return;
        }

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (windowManager == null) {
            stopSelf();
            return;
        }

        Point screen = new Point();
        windowManager.getDefaultDisplay().getSize(screen);

        final int size = dp(64);
        int defaultX = Math.max(0, screen.x - size - dp(12));
        int defaultY = dp(240);

        int savedX = AppPrefs.getOverlayX(this);
        int savedY = AppPrefs.getOverlayY(this);

        FrameLayout container = new FrameLayout(this);
        container.setBackgroundResource(R.drawable.bg_overlay_button);
        container.setElevation(dp(8));
        container.setContentDescription("Imprimir el último PDF con Urovo");

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_print);
        icon.setColorFilter(Color.WHITE);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                dp(34), dp(34), Gravity.CENTER);
        container.addView(icon, iconParams);

        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        overlayParams = new WindowManager.LayoutParams(
                size,
                size,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        overlayParams.gravity = Gravity.TOP | Gravity.START;
        overlayParams.x = savedX >= 0 ? savedX : defaultX;
        overlayParams.y = savedY >= 0 ? savedY : defaultY;

        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        final int maxX = Math.max(0, screen.x - size);
        final int maxY = Math.max(0, screen.y - size);

        container.setOnTouchListener(new View.OnTouchListener() {
            private float downRawX;
            private float downRawY;
            private int startX;
            private int startY;
            private boolean moved;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startX = overlayParams.x;
                        startY = overlayParams.y;
                        moved = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        int dx = Math.round(event.getRawX() - downRawX);
                        int dy = Math.round(event.getRawY() - downRawY);
                        if (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop) {
                            moved = true;
                        }
                        overlayParams.x = clamp(startX + dx, 0, maxX);
                        overlayParams.y = clamp(startY + dy, 0, maxY);
                        try {
                            windowManager.updateViewLayout(container, overlayParams);
                        } catch (Throwable ignored) {
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (moved) {
                            AppPrefs.setOverlayPosition(
                                    OverlayService.this, overlayParams.x, overlayParams.y);
                        } else {
                            printLatestPdf();
                        }
                        return true;

                    case MotionEvent.ACTION_CANCEL:
                        return true;
                }
                return false;
            }
        });

        try {
            windowManager.addView(container, overlayParams);
            overlayView = container;
        } catch (Throwable t) {
            toast("No se pudo mostrar el botón flotante: " + t.getMessage());
            stopSelf();
        }
    }

    private void printLatestPdf() {
        if (printing) {
            toast("Ya hay una impresión en curso.");
            return;
        }

        if (!PdfFinder.canReadStorage(this)) {
            toast(getString(R.string.storage_permission_needed));
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            return;
        }

        final File pdf = PdfFinder.findLatestPdf(this);
        if (pdf == null) {
            toast(getString(R.string.no_pdf_found));
            return;
        }

        printing = true;
        toast("Imprimiendo: " + pdf.getName());

        new Thread(new Runnable() {
            @Override
            public void run() {
                PdfPrinter.print(
                        OverlayService.this,
                        Uri.fromFile(pdf),
                        AppPrefs.getThreshold(OverlayService.this),
                        AppPrefs.getEffectiveFeedDots(OverlayService.this),
                        AppPrefs.getEffectiveEndFeedDots(OverlayService.this),
                        null,
                        new PdfPrinter.Callback() {
                            @Override
                            public void onSuccess(int pages, int strips) {
                                finishPrint(getString(R.string.print_ok));
                            }

                            @Override
                            public void onError(String message) {
                                finishPrint("Error: " + message);
                            }

                            @Override
                            public void onCancelled() {
                                finishPrint("Impresión cancelada.");
                            }
                        });
            }
        }, "OverlayPrint").start();
    }

    private void finishPrint(final String message) {
        printing = false;
        handler.post(new Runnable() {
            @Override
            public void run() {
                toast(message);
            }
        });
    }

    private void removeOverlay() {
        if (overlayView != null && windowManager != null) {
            try {
                windowManager.removeView(overlayView);
            } catch (Throwable ignored) {
            }
        }
        overlayView = null;
        overlayParams = null;
    }

    @Override
    public void onDestroy() {
        removeOverlay();
        super.onDestroy();
        stopForeground(true);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
