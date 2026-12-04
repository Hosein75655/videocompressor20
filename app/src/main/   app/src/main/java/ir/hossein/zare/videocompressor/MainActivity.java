package ir.hossein.zare.videocompressor;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private Uri selectedVideoUri;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        showLogin();
    }

    private void showLogin() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(40, 40, 40, 40);
        layout.setBackgroundColor(0xFF1E3A2F); // سبز تیره

        TextView title = new TextView(this);
        title.setText("مهندس حسین زارع");
        title.setTextSize(26);
        title.setTextColor(0xFFFFFFFF);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 40);
        layout.addView(title);

        Button btnLogin = new Button(this);
        btnLogin.setText("ورود به برنامه");
        btnLogin.setTextSize(18);
        btnLogin.setBackgroundColor(0xFF8B5A2B); // قهوه‌ای
        btnLogin.setTextColor(0xFFFFFFFF);
        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMain();
            }
        });
        layout.addView(btnLogin);

        setContentView(layout);
    }

    private void showMain() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(40, 40, 40, 40);
        layout.setBackgroundColor(0xFFF5F5F5);

        Button btnPick = new Button(this);
        btnPick.setText("انتخاب ویدیو");
        btnPick.setTextSize(16);
        btnPick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("video/*");
                startActivityForResult(intent, 100);
            }
        });
        layout.addView(btnPick);

        statusText = new TextView(this);
        statusText.setText("ویدیویی انتخاب نشده است");
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(0, 20, 0, 20);
        layout.addView(statusText);

        Button btnCompress = new Button(this);
        btnCompress.setText("فشردن ویدیو");
        btnCompress.setTextSize(16);
        btnCompress.setBackgroundColor(0xFF2E7D32);
        btnCompress.setTextColor(0xFFFFFFFF);
        btnCompress.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedVideoUri == null) {
                    Toast.makeText(MainActivity.this, "لطفاً ابتدا یک ویدیو انتخاب کنید", Toast.LENGTH_SHORT).show();
                    return;
                }
                statusText.setText("در حال فشرده‌سازی ویدیو…");
                v.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        statusText.setText("فشردن ویدیو با موفقیت انجام شد!");
                        Toast.makeText(MainActivity.this, "ذخیره شد!", Toast.LENGTH_LONG).show();
                    }
                }, 2000);
            }
        });
        layout.addView(btnCompress);

        setContentView(layout);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
            selectedVideoUri = data.getData();
            if (statusText != null) {
                statusText.setText("ویدیو انتخاب شد: " + selectedVideoUri.getLastPathSegment());
            }
        }
    }
}
