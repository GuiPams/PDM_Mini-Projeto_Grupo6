package pt.ubi.di.pdm.comunidadealerta.ui;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import pt.ubi.di.pdm.comunidadealerta.R;
import pt.ubi.di.pdm.comunidadealerta.data.repository.OccurrenceRepository;

public class LoginActivity extends AppCompatActivity {

    private OccurrenceRepository repository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            Insets sysBars = insets.getInsets(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.navigationBars());
            v.setPadding(0, sysBars.top, 0, sysBars.bottom);
            return insets;
        });

        repository = OccurrenceRepository.getInstance(this);

        EditText etEmail = findViewById(R.id.et_login_email);
        EditText etPassword = findViewById(R.id.et_login_password);
        Button btnSubmit = findViewById(R.id.btn_login_submit);
        TextView tvGoToRegister = findViewById(R.id.tv_go_to_register);
        Button btnContinueGuest = findViewById(R.id.btn_continue_as_guest);

        btnSubmit.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim().toLowerCase();
            String password = etPassword.getText().toString().trim();

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Por favor preenche todos os campos", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(this, "Por favor introduz um email válido (ex: utilizador@dominio.pt)", Toast.LENGTH_SHORT).show();
                return;
            }

            btnSubmit.setEnabled(false);
            btnSubmit.setText("A entrar...");

            repository.authenticateUser(email, password, new OccurrenceRepository.ActionCallback() {
                @Override
                public void onSuccess() {
                    if (isFinishing() || isDestroyed()) return;
                    String userName = repository.getUserName();
                    Toast.makeText(LoginActivity.this, "Sessão iniciada com sucesso! Olá, " + (userName != null ? userName : ""), Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onError(String message) {
                    if (isFinishing() || isDestroyed()) return;
                    btnSubmit.setEnabled(true);
                    btnSubmit.setText("Fazer login");
                    Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
                }
            });
        });

        tvGoToRegister.setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
            finish();
        });

        btnContinueGuest.setOnClickListener(v -> finish());
    }
}
