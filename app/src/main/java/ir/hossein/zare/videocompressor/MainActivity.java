package ir.hossein.zare.videocompressor;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Log;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.DefaultEncoderFactory;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.ProgressHolder;
import androidx.media3.transformer.Transformer;
import androidx.media3.transformer.VideoEncoderSettings;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Video compressor using Media3 Transformer 1.2.1. */
public class MainActivity extends Activity {
    private static final String TAG = "VideoCompressor";
    private static final int PICK_VIDEO = 42;
    private static final int LEGACY_STORAGE_PERMISSION = 43;
    private static final int GREEN = 0xff276749;
    private static final int BROWN = 0xff76543b;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Uri selected;
    private TextView status;
    private Button compress;
    private Button cancel;

    private volatile boolean jobActive;
    private volatile boolean cancelRequested;
    private volatile Transformer transformer;

    private File temporaryOutput;
    private long sourceBytes;

    private final Runnable progressPoll = new Runnable() {
        @Override
        public void run() {
            if (!jobActive || cancelRequested) return;

            Transformer current = transformer;
            if (current != null) {
                ProgressHolder holder = new ProgressHolder();
                try {
                    int state = current.getProgress(holder);
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        int percent = Math.max(0, Math.min(99, holder.progress));
                        status.setText("در حال فشرده‌سازی… " + percent + "٪");
                    }
                } catch (RuntimeException ignored) {
                    // Progress reporting is optional.
                }
            }

            mainHandler.postDelayed(this, 500);
        }
    };

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        showLogin();
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        view.setPadding(20, 18, 20, 18);
        return view;
    }

    private Button button(String value, int color) {
        Button view = new Button(this);
        view.setText(value);
        view.setTextColor(Color.WHITE);
        view.setBackgroundTintList(ColorStateList.valueOf(color));
        return view;
    }

    private LinearLayout layout() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setGravity(Gravity.CENTER);
        view.setPadding(28, 24, 28, 24);
        view.setBackgroundColor(0xfff6f4f0);
        return view;
    }

    private void showLogin() {
        LinearLayout root = layout();
        root.addView(text("فشرده‌ساز ویدیو", 26, GREEN));
        root.addView(text("مهندس حسین زارع", 22, BROWN));

        Button enter = button("ورود به برنامه", GREEN);
        root.addView(enter);
        enter.setOnClickListener(v -> showMain());

        setContentView(root);
    }

    private void showMain() {
        LinearLayout root = layout();
        root.addView(text("فشرده‌سازی آفلاین ویدیو", 24, GREEN));

        Button choose = button("انتخاب ویدیو", BROWN);
        root.addView(choose);

        status = text("هنوز ویدیویی انتخاب نشده است", 16, 0xff444444);
        root.addView(status);

        compress = button("فشرده‌سازی", GREEN);
        root.addView(compress);
        compress.setEnabled(false);

        cancel = button("لغو", BROWN);
        root.addView(cancel);
        cancel.setEnabled(false);

        root.addView(text("فایل کوچک‌تر در پوشه Movies ذخیره می‌شود.", 14, BROWN));

        choose.setOnClickListener(v -> {
            if (jobActive) return;

            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.setType("video/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            );
            startActivityForResult(intent, PICK_VIDEO);
        });

        compress.setOnClickListener(v -> requestOrStart());
        cancel.setOnClickListener(v -> cancelJob());

        setContentView(root);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);

        if (request == PICK_VIDEO
                && result == RESULT_OK
                && data != null
                && data.getData() != null) {
            selected = data.getData();

            try {
                int flags = data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
                getContentResolver().takePersistableUriPermission(selected, flags);
            } catch (SecurityException | IllegalArgumentException ignored) {
                // Some document providers do not offer persistable permissions.
            }

            status.setText("ویدیو انتخاب شد: " + displayName(selected));
            compress.setEnabled(true);
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int request,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(request, permissions, grantResults);

        if (request == LEGACY_STORAGE_PERMISSION) {
            if (Build.VERSION.SDK_INT < 29
                    && grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                beginJob();
            } else {
                compress.setEnabled(selected != null);
                status.setText("برای ذخیره در Movies مجوز دسترسی لازم است.");
            }
        }
    }

    private String displayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(
                uri,
                new String[]{OpenableColumns.DISPLAY_NAME},
                null,
                null,
                null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                int column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (column >= 0) {
                    String name = cursor.getString(column);
                    if (name != null) return name;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Could not read display name", e);
        }

        return "ویدیو";
    }

    private void requestOrStart() {
        if (jobActive || selected == null) return;

        if (Build.VERSION.SDK_INT >= 23
                && Build.VERSION.SDK_INT <= 28
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    LEGACY_STORAGE_PERMISSION
            );
            return;
        }

        beginJob();
    }

    private void beginJob() {
        if (jobActive || selected == null) return;

        jobActive = true;
        cancelRequested = false;
        compress.setEnabled(false);
        cancel.setEnabled(true);
        status.setText("آماده‌سازی و بررسی مشخصات ویدیو…");

        final Uri input = selected;

        executor.execute(() -> {
            try {
                SourceInfo info = inspectSource(input);
                sourceBytes = info.bytes;
                int videoBitrate = chooseVideoBitrate(info);

                if (cancelRequested) throw new IOException("لغو شد");

                temporaryOutput = File.createTempFile(
                        "video_export_",
                        ".mp4",
                        getCacheDir()
                );

                runOnUiThread(() -> {
                    if (cancelRequested) {
                        finishCancelled();
                        return;
                    }

                    status.setText("در حال فشرده‌سازی… ۰٪");
                    startTransformer(input, videoBitrate, temporaryOutput);
                    mainHandler.post(progressPoll);
                });
            } catch (Exception e) {
                Log.e(TAG, "Could not prepare export", e);
                runOnUiThread(() ->
                        finishFailure("آماده‌سازی ناموفق بود: " + safeMessage(e))
                );
            }
        });
    }

    private static final class SourceInfo {
        long bytes;
        long durationMs;
        long bitrate;
        int width;
        int height;
    }

    private SourceInfo inspectSource(Uri uri) {
        SourceInfo info = new SourceInfo();

        try (Cursor cursor = getContentResolver().query(
                uri,
                new String[]{OpenableColumns.SIZE},
                null,
                null,
                null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (index >= 0 && !cursor.isNull(index)) {
                    info.bytes = Math.max(0, cursor.getLong(index));
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Input size unavailable", e);
        }

        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(this, uri);
            info.durationMs = parsePositive(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            );
            info.bitrate = parsePositive(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            );
            info.width = (int) parsePositive(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            );
            info.height = (int) parsePositive(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            );
        } catch (Exception e) {
            Log.w(TAG, "Media metadata incomplete; using conservative fallback", e);
        } finally {
            try {
                retriever.release();
            } catch (RuntimeException ignored) {
                // Nothing to release further.
            }
        }

        return info;
    }

    private static long parsePositive(String value) {
        if (value == null) return 0;

        try {
            long parsed = Long.parseLong(value);
            return parsed > 0 ? parsed : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private int chooseVideoBitrate(SourceInfo info) {
        long estimatedVideo = 0;

        // Use measured aggregate bitrate, subtracting an approximate audio allowance.
        if (info.bitrate > 0) {
            estimatedVideo = Math.max(0, info.bitrate - 128_000L);
        }

        // Estimate bitrate from file size and duration if container bitrate is missing.
        if (estimatedVideo <= 0 && info.bytes > 0 && info.durationMs > 0) {
            long total = (info.bytes * 8_000L) / info.durationMs;
            estimatedVideo = Math.max(0, total - 128_000L);
        }

        // Fallback for incomplete metadata.
        if (estimatedVideo <= 0) {
            long pixels = (long) Math.max(1, info.width) * Math.max(1, info.height);
            estimatedVideo = info.width > 0 && info.height > 0
                    ? Math.max(500_000L, pixels * 4L)
                    : 2_000_000L;
        }

        // Target 82.5% of the estimated source video bitrate.
        long target = Math.round(estimatedVideo * 0.825d);
        target = Math.max(300_000L, Math.min(20_000_000L, target));

        return (int) target;
    }

    private void startTransformer(Uri input, int videoBitrate, File output) {
        try {
            VideoEncoderSettings videoSettings =
                    new VideoEncoderSettings.Builder()
                            .setBitrate(videoBitrate)
                            .build();

            DefaultEncoderFactory encoderFactory =
                    new DefaultEncoderFactory.Builder(this)
                            .setRequestedVideoEncoderSettings(videoSettings)
                            .build();

            Transformer.Listener listener = new Transformer.Listener() {
                @Override
                public void onCompleted(Composition composition, ExportResult result) {
                    mainHandler.removeCallbacks(progressPoll);
                    executor.execute(() -> publishIfSmaller(output));
                }

                @Override
                public void onError(
                        Composition composition,
                        ExportResult result,
                        ExportException error
                ) {
                    mainHandler.removeCallbacks(progressPoll);
                    Log.e(TAG, "Transformer export failed", error);
                    runOnUiThread(() ->
                            finishFailure("خطا در فشرده‌سازی: " + safeMessage(error))
                    );
                }
            };

            Transformer current = new Transformer.Builder(this)
                    .setEncoderFactory(encoderFactory)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(listener)
                    .build();

            transformer = current;
            current.start(MediaItem.fromUri(input), output.getAbsolutePath());
        } catch (Exception e) {
            Log.e(TAG, "Could not start transformer", e);
            finishFailure("شروع فشرده‌سازی ناموفق بود: " + safeMessage(e));
        }
    }

    private void publishIfSmaller(File output) {
        try {
            if (cancelRequested) {
                deleteQuietly(output);
                runOnUiThread(this::finishCancelled);
                return;
            }

            long compressed = output.length();
            long original = sourceBytes;

            if (original <= 0) original = querySize(selected);
            if (compressed <= 0) throw new IOException("فایل خروجی خالی است");

            if (original > 0 && compressed >= original) {
                deleteQuietly(output);
                runOnUiThread(() ->
                        finishFailure("حجم خروجی کمتر نشد؛ فایل اصلی حفظ شد و خروجی ذخیره نشد.")
                );
                return;
            }

            if (Build.VERSION.SDK_INT >= 29) {
                publishMediaStore(output);
            } else {
                publishLegacy(output);
            }

            deleteQuietly(output);

            final long before = original;
            final long after = compressed;

            runOnUiThread(() -> {
                String saving = before > 0
                        ? String.format(
                                Locale.US,
                                " (کاهش %.1f٪)",
                                (1d - (double) after / before) * 100d
                        )
                        : "";

                finishSuccess(
                        "فشرده‌سازی کامل شد؛ خروجی در Movies/VideoCompressor ذخیره شد"
                                + saving
                                + "."
                );
            });
        } catch (Exception e) {
            Log.e(TAG, "Could not publish output", e);
            deleteQuietly(output);
            runOnUiThread(() ->
                    finishFailure("ذخیرهٔ خروجی ناموفق بود: " + safeMessage(e))
            );
        }
    }

    private long querySize(Uri uri) {
        if (uri == null) return 0;

        try (Cursor cursor = getContentResolver().query(
                uri,
                new String[]{OpenableColumns.SIZE},
                null,
                null,
                null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (index >= 0 && !cursor.isNull(index)) {
                    return Math.max(0, cursor.getLong(index));
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Could not query source size", e);
        }

        return 0;
    }

    private void publishMediaStore(File source) throws IOException {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Video.Media.DISPLAY_NAME, uniqueName());
        values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        values.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/VideoCompressor");
        values.put(MediaStore.Video.Media.IS_PENDING, 1);

        Uri destination = getContentResolver().insert(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                values
        );

        if (destination == null) {
            throw new IOException("ساخت فایل در MediaStore ناموفق بود");
        }

        boolean committed = false;

        try {
            copy(source, destination);

            ContentValues done = new ContentValues();
            done.put(MediaStore.Video.Media.IS_PENDING, 0);

            if (getContentResolver().update(destination, done, null, null) < 1) {
                throw new IOException("ثبت نهایی فایل ناموفق بود");
            }

            committed = true;
        } finally {
            if (!committed) {
                getContentResolver().delete(destination, null, null);
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void publishLegacy(File source) throws IOException {
        File movies = android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_MOVIES
        );
        File folder = new File(movies, "VideoCompressor");

        if (!folder.exists() && !folder.mkdirs() && !folder.isDirectory()) {
            throw new IOException("ساخت پوشه Movies ناموفق بود");
        }

        File destination = new File(folder, uniqueName());

        try {
            if (!destination.createNewFile()) {
                throw new IOException("نام فایل خروجی تکراری است");
            }

            try (InputStream input = new FileInputStream(source);
                 OutputStream output = new FileOutputStream(destination)) {
                byte[] buffer = new byte[64 * 1024];
                int count;

                while ((count = input.read(buffer)) != -1) {
                    if (cancelRequested) throw new IOException("لغو شد");
                    output.write(buffer, 0, count);
                }

                output.flush();
            }

            android.media.MediaScannerConnection.scanFile(
                    this,
                    new String[]{destination.getAbsolutePath()},
                    new String[]{"video/mp4"},
                    null
            );
        } catch (IOException e) {
            // Remove only the incomplete file created by this operation.
            if (destination.exists()) deleteQuietly(destination);
            throw e;
        }
    }

    private static String uniqueName() {
        return "compressed_"
                + System.currentTimeMillis()
                + "_"
                + java.util.UUID.randomUUID().toString().substring(0, 8)
                + ".mp4";
    }

    private void copy(File source, Uri destination) throws IOException {
        try (InputStream input = new FileInputStream(source);
             OutputStream output = getContentResolver().openOutputStream(destination, "w")) {
            if (output == null) throw new IOException("بازکردن فایل مقصد ممکن نشد");

            byte[] buffer = new byte[64 * 1024];
            int count;

            while ((count = input.read(buffer)) != -1) {
                if (cancelRequested) throw new IOException("لغو شد");
                output.write(buffer, 0, count);
            }

            output.flush();
        }
    }

    private void cancelJob() {
        if (!jobActive) return;

        cancelRequested = true;
        cancel.setEnabled(false);
        status.setText("در حال لغو…");

        Transformer current = transformer;
        if (current != null) {
            try {
                current.cancel();
            } catch (RuntimeException e) {
                Log.w(TAG, "Transformer cancellation", e);
            }
        }

        executor.execute(() -> {
            File temp = temporaryOutput;
            if (temp != null && !temp.exists()) {
                runOnUiThread(this::finishCancelled);
            }
        });
    }

    private void finishSuccess(String message) {
        clearJob();
        status.setText(message);
        compress.setEnabled(selected != null);
    }

    private void finishFailure(String message) {
        clearJob();
        status.setText(message);
        compress.setEnabled(selected != null);
    }

    private void finishCancelled() {
        deleteQuietly(temporaryOutput);
        clearJob();
        status.setText("فشرده‌سازی لغو شد؛ خروجی موقت پاک شد.");
        compress.setEnabled(selected != null);
    }

    private void clearJob() {
        mainHandler.removeCallbacks(progressPoll);
        transformer = null;
        jobActive = false;
        cancelRequested = false;
        cancel.setEnabled(false);
        temporaryOutput = null;
    }

    private static void deleteQuietly(File file) {
        if (file != null && file.exists() && !file.delete()) {
            Log.w(TAG, "Could not delete temporary file: " + file);
        }
    }

    private static String safeMessage(Throwable error) {
        String message = error == null ? null : error.getMessage();
        return message == null || message.trim().isEmpty()
                ? "خطای نامشخص"
                : message;
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacks(progressPoll);

        if (isFinishing()) {
            Transformer current = transformer;
            if (current != null) {
                try {
                    current.cancel();
                } catch (RuntimeException ignored) {
                    // Activity is finishing.
                }
            }
            
            executor.shutdown();
        }

        super.onDestroy();
    }
}
