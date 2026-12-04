package ir.hossein.zare.videocompressor;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private static final int PICK_VIDEO_REQUEST = 1;
    private Uri selectedVideoUri;
    private TextView txtStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // ایجاد ظاهر برنامه با رنگ‌های سبز و قهوه‌ای درخواست شده
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setGravity(android.andoid.view.Gravity?.CENTER ?: android.view.Gravity.CENTER);
        layout.setBackgroundColor(0xFFEFEBE9); // قهوه‌ای بسیار ملایم
        layout.setPadding(40, 40, 40, 40);

        TextView title = new TextView(this);
        title.setText("مهندس حسین زارع");
        title.setTextSize(24);
        title.setTextColor(0xFF2E7D32); // سبز تیره
        title.setGravity(android.view.Gravity.CENTER);
        layout.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("فشرده‌ساز حرفه‌ای ویدیو");
        subtitle.setTextSize(16);
        subtitle.setTextColor(0xFF4E342E); // قهوه‌ای
        subtitle.setGravity(android.view.Gravity.CENTER);
        subtitle.setPadding(0, 10, 0, 40);
        layout.addView(subtitle);

        Button btnSelect = new Button(this);
        btnSelect.setText("انتخاب ویدیو");
        btnSelect.setBackgroundColor(0xFF2E7D32);
        btnSelect.setTextColor(0xFFFFFFFF);
        btnSelect.setOnClickListener(v -> openVideoPicker());
        layout.addView(btnSelect);

        txtStatus = new TextView(this);
        txtStatus.setText("ویدیویی انتخاب نشده است");
        txtStatus.setGravity(android.view.Gravity.CENTER);
        txtStatus.setPadding(0, 20, 0, 20);
        layout.addView(txtStatus);

        Button btnCompress = new Button(this);
        btnCompress.setText("فشردن ویدیو");
        btnCompress.setBackgroundColor(0xFF4E342E);
        btnCompress.setTextColor(0xFFFFFFFF);
        btnCompress.setOnClickListener(v -> {
            if (selectedVideoUri != null) {
                Toast.makeText(this, "شروع پردازش ویدیو...", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "لطفاً ابتدا یک ویدیو انتخاب کنید", Toast.LENGTH_SHORT).show();
            }
        });
        layout.addView(btnCompress);

        setContentView(layout);
    }

    private void openVideoPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        startActivityForResult(Intent.createChooser(intent, "انتخاب ویدیو"), PICK_VIDEO_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_VIDEO_REQUEST && resultCode == RESULT_OK && data != null) {
            selectedVideoUri = data.getData();
            txtStatus.setText("ویدیو انتخاب شد: " + selectedVideoUri.getLastPathSegment());
            Toast.makeText(this, "ویدیو با موفقیت بارگذاری شد", Toast.LENGTH_SHORT).show();
        }
    }
}
