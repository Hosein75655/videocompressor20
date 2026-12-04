package ir.hossein.zare.videocompressor;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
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
import androidx.media3.transformer.Transformer;
import androidx.media3.transformer.VideoEncoderSettings;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private final int green = 0xff276749, brown = 0xff76543b;
    private Uri selected;
    private TextView status;
    private Button compress;
    private Uri pendingUri;
    private File pendingTemp;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        showLogin();
    }

    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(20, 18, 20, 18);
        return t;
    }

    private Button button(String s, int color) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextColor(0xffffffff);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
        return b;
    }

    private LinearLayout layout() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(28, 24, 28, 24);
        l.setBackgroundColor(0xfff6f4f0);
        return l;
    }

    private void showLogin() {
        LinearLayout l = layout();
        l.addView(text("فشرده‌ساز زارع", 26, green));
        l.addView(text("مهندس حسین زارع", 22, brown));
        Button go = button("ورود به برنامه", green);
        l.addView(go);
        go.setOnClickListener(v -> showMain());
        setContentView(l);
    }

    private void showMain() {
        LinearLayout l = layout();
        l.addView(text("فشرده‌سازی آفلاین ویدیو", 24, green));
        Button choose = button("انتخاب ویدیو", brown);
        l.addView(choose);
        status = text("هنوز ویدیویی انتخاب نشده است", 16, 0xff444444);
        l.addView(status);
        compress = button("فشرده‌سازی ویدیو", green);
        l.addView(compress);
        compress.setEnabled(false);
        l.addView(text("فایل فشرده در پوشه Movies ذخیره می‌شود.", 14, brown));

        choose.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("video/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, 42);
        });

        compress.setOnClickListener(v -> startCompression());
        setContentView(l);
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == 42 && result == RESULT_OK && data != null) {
            selected = data.getData();
            if (selected != null) {
                getContentResolver().takePersistableUriPermission(selected, data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION);
                status.setText("ویدیو انتخاب شد: " + displayName(selected));
                compress.setEnabled(true);
            }
        }
    }

    private String displayName(Uri u) {
        try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (n >= 0) return c.getString(n);
            }
        } catch (Exception ignored) {}
        return "ویدیو";
    }

    private void startCompression() {
        if (selected == null) return;
        try {
            compress.setEnabled(false);
            status.setText("در حال فشرده‌سازی واقعی ویدیو…");

            long size = 0;
            try (Cursor c = getContentResolver().query(selected, null, null, null, null)) {
                if (c != null && c.moveToFirst()) {
                    int ix = c.getColumnIndex(OpenableColumns.SIZE);
                    if (ix >= 0) size = c.getLong(ix);
                }
            } catch (Exception ignored) {}

            long target = Math.max(500_000L, Math.min(4_000_000L, size > 0 ? size / 30 : 1_500_000L));

            Transformer.Listener listener = new Transformer.Listener() {
                @Override
                public void onCompleted(Composition composition, ExportResult result) {
                    runOnUiThread(() -> {
                        try {
                            if (pendingUri != null && pendingTemp != null && pendingTemp.exists()) {
                                try (InputStream in = new FileInputStream(pendingTemp);
                                     OutputStream out = getContentResolver().openOutputStream(pendingUri)) {
                                    if (out != null) {
                                        byte[] buf = new byte[65536];
                                        int n;
                                        while ((n = in.read(buf)) != -1) {
                                            out.write(buf, 0, n);
                                        }
                                    }
                                }
                                pendingTemp.delete();
                            }
                            compress.setEnabled(true);
                            status.setText("فشرده‌سازی کامل شد! ذخیره در Movies/VideoCompressor");
                        } catch (Exception copyError) {
                            compress.setEnabled(true);
                            status.setText("خطا در ذخیره فایل خروجی: " + copyError.getMessage());
                        }
                    });
                }

                @Override
                public void onError(Composition composition, ExportResult result, ExportException error) {
                    runOnUiThread(() -> {
                        compress.setEnabled(true);
                        status.setText("خطا در پردازش ویدیو: " + error.getMessage());
                    });
                }
            };

            VideoEncoderSettings settings = new VideoEncoderSettings.Builder().setBitrate((int) target).build();
            DefaultEncoderFactory enc = new DefaultEncoderFactory.Builder(this).setRequestedVideoEncoderSettings(settings).build();
            
            Transformer transformer = new Transformer.Builder(this)
                    .setEncoderFactory(enc)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(listener)
                    .build();

            String outPath = makeOutput();
            transformer.start(MediaItem.fromUri(selected), outPath);

        } catch (Exception e) {
            compress.setEnabled(true);
            status.setText("امکان شروع فشرده‌سازی نیست: " + e.getMessage());
        }
    }

    private String makeOutput() throws Exception {
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Video.Media.DISPLAY_NAME, "compressed_" + System.currentTimeMillis() + ".mp4");
            cv.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            cv.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/VideoCompressor");
            pendingUri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv);
            if (pendingUri == null) throw new IOException("ساخت فایل در گالری ناموفق بود");
            
            pendingTemp = new File(getCacheDir(), "export_" + System.currentTimeMillis() + ".mp4");
            return pendingTemp.getAbsolutePath();
        } else {
            File dir = new File(getExternalFilesDir(null), "VideoCompressor");
            if (!dir.exists()) dir.mkdirs();
            return new File(dir, "compressed_" + System.currentTimeMillis() + ".mp4").getAbsolutePath();
        }
    }
}
