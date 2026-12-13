package pt.ubi.di.pdm.comunidadealerta.util;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;

import pt.ubi.di.pdm.comunidadealerta.R;
import pt.ubi.di.pdm.comunidadealerta.ui.LoginActivity;
import pt.ubi.di.pdm.comunidadealerta.ui.RegisterActivity;

public class AuthUtils {

    public static void showAuthPromptDialog(Context context, String message) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_auth_prompt, null);
        dialog.setContentView(view);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        ImageButton btnClose = view.findViewById(R.id.btn_dialog_close);
        TextView tvMessage = view.findViewById(R.id.tv_dialog_message);
        Button btnLogin = view.findViewById(R.id.btn_dialog_login);
        Button btnRegister = view.findViewById(R.id.btn_dialog_register);

        if (message != null && !message.isEmpty()) {
            tvMessage.setText(message);
        }

        btnClose.setOnClickListener(v -> dialog.dismiss());

        btnLogin.setOnClickListener(v -> {
            dialog.dismiss();
            context.startActivity(new Intent(context, LoginActivity.class));
        });

        btnRegister.setOnClickListener(v -> {
            dialog.dismiss();
            context.startActivity(new Intent(context, RegisterActivity.class));
        });

        dialog.show();
    }
}
