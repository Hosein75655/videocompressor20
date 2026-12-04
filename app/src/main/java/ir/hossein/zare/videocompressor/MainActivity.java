package ir.hossein.zare.videocompressor;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.DefaultEncoderFactory;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.ProgressHolder;
import androidx.media3.transformer.Transformer;
import androidx.media3.transformer.VideoEncoderSettings;

import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int PICK_VIDEO_REQUEST = 1001;
    private Uri selectedVideoUri = null;
    private TextView txtStatus;
    private TextView txtVideoInfo;
    private Button btnCompress;
    private ProgressBar progressBar;
    private Transformer transformer;

    // متغیرهای نگه‌داری اطلاعات ویدیوی اصلی
    private long originalBitrate = 0;
    private long originalDurationMs = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // رنگ‌بندی طبق درخواست: سبز و قهوه‌ای
        final int COLOR_BG = Color.parseColor("#F5F5DC"); // بژ/کرم روشن
        final int COLOR_BROWN = Color.parseColor("#5C4033"); // قهوه‌ای شیک
        final int COLOR_GREEN = Color.parseColor("#2E7D32"); // سبز استاندارد

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(50, 50, 50, 50);
        root.setBackgroundColor(COLOR_BG);

        TextView txtBrand = new TextView(this);
        txtBrand.setText("مهندس حسین زارع");
        txtBrand.setTextSize(24);
        txtBrand.setTextColor(COLOR_BROWN);
        txtBrand.setTypeface(null, Typeface.BOLD);
        txtBrand.setGravity(Gravity.CENTER);
        root.addView(txtBrand);

        TextView txtTitle = new TextView(this);
        txtTitle.setText("فشرده‌ساز حرفه‌ای ویدیو");
        txtTitle.setTextSize(17);
        txtTitle.setTextColor(COLOR_GREEN);
        txtTitle.setGravity(Gravity.CENTER);
        txtTitle.setPadding(0, 10, 0, 40);
        root.addView(txtTitle);

        Button btnSelect = new Button(this);
        btnSelect.setText("📁 انتخاب ویدیو از حافظه");
        btnSelect.setBackgroundColor(COLOR_BROWN);
        btnSelect.setTextColor(Color.WHITE);
        btnSelect.setTextSize(16);
        root.addView(btnSelect);

        txtVideoInfo = new TextView(this);
        txtVideoInfo.setText("هنوز ویدیویی انتخاب نشده است");
        txtVideoInfo.setTextColor(Color.DKGRAY);
        txtVideoInfo.setGravity(Gravity.CENTER);
        txtVideoInfo.setPadding(0, 20, 0, 20);
        root.addView(txtVideoInfo);

        btnCompress = new Button(this);
        btnCompress.setText("⚡ فشرده‌سازی هوشمند (کاهش ۵۰٪)");
        btnCompress.setBackgroundColor(COLOR_GREEN);
        btnCompress.setTextColor(Color.WHITE);
        btnCompress.setTextSize(16);
        btnCompress.setEnabled(false);
        root.addView(btnCompress);

        progressBar = new ProgressBar(this);
        progressBar.setVisibility(View.GONE);
        progressBar.setPadding(0, 30, 0, 0);
        root.addView(progressBar);

        txtStatus = new TextView(this);
        txtStatus.setText("");
        txtStatus.setTextColor(COLOR_BROWN);
        txtStatus.setGravity(Gravity.CENTER);
        txtStatus.setPadding(0, 20, 0, 0);
        root.addView(txtStatus);

        setContentView(root);

        btnSelect.setOnClickListener(v -> openVideoPicker());
        btnCompress.setOnClickListener(v -> startSmartCompression());
    }

    private void openVideoPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        startActivityForResult(intent, PICK_VIDEO_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_VIDEO_REQUEST && resultCode == RESULT_OK && data != null) {
            selectedVideoUri = data.getData();
            if (selectedVideoUri != null) {
                readVideoDetails(selectedVideoUri);
                btnCompress.setEnabled(true);
            }
        }
    }

    // استخراج بیت‌ریت و مدت ویدیوی ورودی
    private void readVideoDetails(Uri uri) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(this, uri);
            String bitrateStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE);
            String durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);

            if (bitrateStr != null) {
                originalBitrate = Long.parseLong(bitrateStr);
            } else {
                originalBitrate = 2_000_000; // پیش‌فرض منطقی ۲ مگابیت
            }

            if (durationStr != null) {
                originalDurationMs = Long.parseLong(durationStr);
            }

            long kbps = originalBitrate / 1000;
            txtVideoInfo.setText("ویدیو انتخاب شد\nبیت‌ریت اصلی: " + kbps + " kbps");
        } catch (Exception e) {
            originalBitrate = 2_000_000;
            txtVideoInfo.setText("ویدیو با موفقیت انتخاب شد");
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {}
        }
    }

    private void startSmartCompression() {
        if (selectedVideoUri == null) return;

        btnCompress.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        txtStatus.setText("در حال فشرده‌سازی هوشمند...");

        try {
            File cacheDir = getCacheDir();
            File tempOutputFile = new File(cacheDir, "compressed_temp.mp4");
            if (tempOutputFile.exists()) {
                tempOutputFile.delete();
            }

            // محاسبه بیت‌ریت هدف: دقیقاً ۵۰ درصد بیت‌ریت ورودی
            // اما کنترل می‌کنیم حداقل 500Kbps و حداکثر 2.5Mbps باشد تا تعادل کیفیت و حجم به هم نخورد
            int targetBitrate = (int) (originalBitrate * 0.50);
            if (targetBitrate < 500_000) targetBitrate = 500_000; 
            if (targetBitrate > 2_500_000) targetBitrate = 2_500_000;

            VideoEncoderSettings encoderSettings = new VideoEncoderSettings.Builder()
                    .setBitrate(targetBitrate)
                    .build();

            DefaultEncoderFactory encoderFactory = new DefaultEncoderFactory.Builder(this)
                    .setRequestedVideoEncoderSettings(encoderSettings)
                    .setEnableFallback(true)
                    .build();

            transformer = new Transformer.Builder(this)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoderFactory)
                    .addListener(new Transformer.Listener() {
                        @Override
                        public void onCompleted(Composition composition, ExportResult exportResult) {
                            runOnUiThread(() -> {
                                progressBar.setVisibility(View.GONE);
                                saveToGallery(tempOutputFile);
                            });
                        }

                        @Override
                        public void onError(Composition composition, ExportResult exportResult, ExportException exportException) {
                            runOnUiThread(() -> {
                                progressBar.setVisibility(View.GONE);
                                btnCompress.setEnabled(true);
                                txtStatus.setText("خطا در پردازش ویدیو: " + exportException.getMessage());
                            });
                        }
                    })
                    .build();

            MediaItem mediaItem = MediaItem.fromUri(selectedVideoUri);
            EditedMediaItem editedMediaItem = new EditedMediaItem.Builder(mediaItem).build();

            transformer.start(editedMediaItem, tempOutputFile.getAbsolutePath());

        } catch (Exception e) {
            progressBar.setVisibility(View.GONE);
            btnCompress.setEnabled(true);
            txtStatus.setText("خطای غیرمنتظره: " + e.getMessage());
        }
    }

    private void saveToGallery(File tempFile) {
        try {
            String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
            String fileName = "ZARE_COMPRESSED_" + timeStamp + ".mp4";

            ContentValues values = new ContentValues();
            values.put(MediaStore.Video.Media.DISPLAY_NAME, fileName);
            values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/VideoCompressor");
            }

            Uri uri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
            if (uri != null) {
                try (OutputStream os = getContentResolver().openOutputStream(uri);
                     FileInputStream is = new FileInputStream(tempFile)) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    while ((bytesRead = is.read(buffer)) != -1) {
                        os.write(buffer, 0, bytesRead);
                    }
                }
                long finalSizeMB = tempFile.length() / (1024 * 1024);
                txtStatus.setText("✅ فشرده شد و در گالری ذخیره گردید.\nحجم نهایی: " + finalSizeMB + " مگابایت");
                Toast.makeText(this, "ویدیو با موفقیت ذخیره شد!", Toast.LENGTH_LONG).show();
            }
            tempFile.delete();
        } catch (Exception e) {
            txtStatus.setText("خطا در ذخیره در گالری: " + e.getMessage());
        } finally {
            btnCompress.setEnabled(true);
        }
    }
}
