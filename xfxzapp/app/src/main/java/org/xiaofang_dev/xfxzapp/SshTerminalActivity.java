package org.xiaofang_dev.xfxzapp;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.jcraft.jsch.ChannelShell;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;

import java.io.InputStream;
import java.io.OutputStream;

public class SshTerminalActivity extends AppCompatActivity {
    private TextView tvOutput;
    private EditText etInput;
    private ScrollView scrollView;
    private Session session;
    private ChannelShell channel;
    private OutputStream out;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ssh_terminal);

        tvOutput = findViewById(R.id.tvTerminalOutput);
        etInput = findViewById(R.id.etTerminalInput);
        scrollView = findViewById(R.id.terminalScroll);

        etInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                String cmd = etInput.getText().toString();
                etInput.setText("");
                if (out != null) {
                    try {
                        out.write((cmd + "\n").getBytes());
                        out.flush();
                    } catch (Exception ignored) {}
                }
                return true;
            }
            return false;
        });

        connectSsh();
    }

    private void connectSsh() {
        new Thread(() -> {
            try {
                JSch jsch = new JSch();
                String host = getIntent().getStringExtra("host");
                int port = getIntent().getIntExtra("port", 2222);
                String user = getIntent().getStringExtra("user");
                String pass = getIntent().getStringExtra("pass");

                session = jsch.getSession(user, host, port);
                session.setPassword(pass);
                session.setConfig("StrictHostKeyChecking", "no");
                session.connect(10000);

                channel = (ChannelShell) session.openChannel("shell");
                InputStream in = channel.getInputStream();
                out = channel.getOutputStream();
                channel.connect();

                byte[] buffer = new byte[1024];
                int len;
                while ((len = in.read(buffer)) != -1) {
                    String text = new String(buffer, 0, len);
                    main.post(() -> {
                        tvOutput.append(text);
                        scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
                    });
                }
            } catch (Exception e) {
                main.post(() -> Toast.makeText(this, "SSH连接失败: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (channel != null) channel.disconnect();
        if (session != null) session.disconnect();
    }
}
