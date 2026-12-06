package org.xiaofang_dev.xfxzapp;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;

public class ConnectActivity extends AppCompatActivity {
    private EditText etIp, etToken1, etToken2, etToken3, etToken4;
    private Button btnConnect, btnImport;
    private boolean isEn;

    private final ActivityResultLauncher<Intent> filePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) importFromFile(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        isEn = LangManager.isEn(this);
        setContentView(R.layout.activity_connect);
        
        etIp = findViewById(R.id.etIp);
        etToken1 = findViewById(R.id.etToken1);
        etToken2 = findViewById(R.id.etToken2);
        etToken3 = findViewById(R.id.etToken3);
        etToken4 = findViewById(R.id.etToken4);
        btnConnect = findViewById(R.id.btnConnect);
        btnImport = findViewById(R.id.btnImport);

        etIp.setText(Prefs.getIp(this));
        String savedTokens = Prefs.getToken(this);
        if (savedTokens != null && !savedTokens.isEmpty()) {
            String[] split = savedTokens.split(":");
            if (split.length == 4) {
                etToken1.setText(split[0]);
                etToken2.setText(split[1]);
                etToken3.setText(split[2]);
                etToken4.setText(split[3]);
            }
        }
        
        if (isEn) {
            etIp.setHint("Server IP");
            btnConnect.setText("Connect");
            btnImport.setText("Import");
        } else {
            etIp.setHint("服务器 IP 或地址");
            btnConnect.setText("连接");
            btnImport.setText("导入");
        }

        btnConnect.setOnClickListener(v -> connect());
        btnImport.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("*/*");
            filePickerLauncher.launch(intent);
        });
    }

    private void importFromFile(Uri uri) {
        try {
            InputStream is = getContentResolver().openInputStream(uri);
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            reader.close();
            is.close();

            String content = sb.toString().trim();
            // 简单解析格式：IP 和 4个 Token
            String[] parts = content.split("\n");
            if (parts.length >= 5) {
                etIp.setText(parts[0].trim());
                etToken1.setText(parts[1].trim());
                etToken2.setText(parts[2].trim());
                etToken3.setText(parts[3].trim());
                etToken4.setText(parts[4].trim());
                Toast.makeText(this, isEn ? "Imported" : "导入成功", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, isEn ? "Invalid file format" : "文件格式错误", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, (isEn ? "Import failed: " : "导入失败: ") + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void connect() {
        String ip = etIp.getText().toString().trim();
        String t1 = etToken1.getText().toString().trim();
        String t2 = etToken2.getText().toString().trim();
        String t3 = etToken3.getText().toString().trim();
        String t4 = etToken4.getText().toString().trim();
        
        if (ip.isEmpty() || t1.isEmpty() || t2.isEmpty() || t3.isEmpty() || t4.isEmpty()) {
            Toast.makeText(this, isEn ? "All fields required" : "所有字段都必须填写", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (!ip.startsWith("http")) ip = "http://" + ip;
        String combinedToken = t1 + ":" + t2 + ":" + t3 + ":" + t4;
        
        ApiClient candidate = new ApiClient(ip, combinedToken, Prefs.getUpdateInterval(this));
        String finalIp = ip;
        
        btnConnect.setEnabled(false);
        btnConnect.setText(isEn ? "Connecting..." : "连接中...");

        candidate.fetchStatus(d -> {
            Prefs.saveConnection(this, finalIp, combinedToken);
            Intent i = new Intent(this, ServerActivity.class);
            i.putExtra("ip", finalIp);
            i.putExtra("token", combinedToken);
            startActivity(i);
            finish();
        }, msg -> {
            btnConnect.setEnabled(true);
            btnConnect.setText(isEn ? "Connect" : "连接");
            Toast.makeText(this, (isEn ? "Failed: " : "连接失败: ") + msg, Toast.LENGTH_SHORT).show();
        });
    }
}
