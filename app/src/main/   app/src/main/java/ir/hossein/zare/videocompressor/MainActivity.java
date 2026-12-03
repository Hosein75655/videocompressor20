package ir.hossein.zare.videocompressor;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private LinearLayout rootLayout;
    private static final int PICK_VIDEO = 101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        showLoginScreen();
    }

    private void showLoginScreen() {
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setGravity(Gravity.CENTER);
        rootLayout.setBackgroundColor(Color.parseColor("#1B3B2B")); // تم سبز تیره مهندس زارع
        rootLayout.setPadding(40, 40, 40, 40);

        TextView title = new TextView(this);
        title.setText("مهندس حسین زارع");
        title.setTextSize(26);
        title.setTextColor(Color.parseColor("#D7CCC8"));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 50);

        Button loginBtn = new Button(this);
        loginBtn.setText("ورود به برنامه");
        loginBtn.setTextSize(18);
        loginBtn.setTextColor(Color.WHITE);
        
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(24);
        shape.setColor(Color.parseColor("#4E342E")); // قهوه‌ای شیک
        loginBtn.setBackground(shape);
        loginBtn.setPadding(30, 20, 30, 20);

        loginBtn.setOnClickListener(v -> showMainScreen());

        rootLayout.addView(title);
        rootLayout.addView(loginBtn);
        setContentView(rootLayout);
    }

    private void showMainScreen() {
        rootLayout.removeAllViews();
        rootLayout.setBackgroundColor(Color.parseColor("#2E1C14")); // تم قهوه‌ای

        TextView appTitle = new TextView(this);
        appTitle.setText("فشرده‌ساز هوشمند ویدیو");
        appTitle.setTextSize(22);
        appTitle.setTextColor(Color.parseColor("#A5D6A7"));
        appTitle.setGravity(Gravity.CENTER);
        appTitle.setPadding(0, 0, 0, 40);

        Button pickBtn = new Button(this);
        pickBtn.setText("انتخاب ویدیو از حافظه");
        pickBtn.setTextSize(16);
        pickBtn.setTextColor(Color.WHITE);
        
        GradientDrawable btnShape = new GradientDrawable();
        btnShape.setCornerRadius(20);
        btnShape.setColor(Color.parseColor("#2E7D32"));
        pickBtn.setBackground(btnShape);
        pickBtn.setPadding(20, 15, 20, 15);

        pickBtn.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("video/*");
            startActivityForResult(intent, PICK_VIDEO);
        });

        rootLayout.addView(appTitle);
        rootLayout.addView(pickBtn);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_VIDEO && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            Toast.makeText(this, "ویدیو انتخاب شد! پردازش آفلاین آغاز گردید.", Toast.LENGTH_LONG).show();
        }
    }
}
