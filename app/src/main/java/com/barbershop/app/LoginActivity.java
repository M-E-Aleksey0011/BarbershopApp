package com.barbershop.app;

import android.content.Intent;
import android.os.Bundle;
import android.widget.*;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.*;

public class LoginActivity extends AppCompatActivity {
    private boolean creating;
    private Button submit, register;
    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        creating = getIntent().getBooleanExtra("creating", false);
        auth.setLanguageCode("ru");
        setContentView(R.layout.activity_login);
        submit = findViewById(R.id.login);
        register = findViewById(R.id.register);
        if (creating) {
            submit.setText(R.string.create);
            register.setVisibility(android.view.View.GONE);
        }
        register.setOnClickListener(
                v ->
                        startActivity(
                                new Intent(this, LoginActivity.class).putExtra("creating", true)));
        submit.setOnClickListener(v -> authenticate());
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (auth.getCurrentUser() != null) openMenu();
    }

    private void openMenu() {
        Class<?> menu = AdminActivity.isAdmin() ? AdminActivity.class : HomeActivity.class;
        startActivity(
                new Intent(this, menu)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    private void authenticate() {
        EditText email = findViewById(R.id.email);
        EditText password = findViewById(R.id.password);
        String address = email.getText().toString().trim();
        String secret = password.getText().toString();
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
            email.setError("Введите корректный Email");
            return;
        }
        if (secret.isEmpty() || creating && secret.length() < 6) {
            password.setError(creating ? "Минимум 6 символов" : "Введите пароль");
            return;
        }
        submit.setEnabled(false);
        register.setEnabled(false);
        submit.setText(creating ? "Создание аккаунта…" : "Выполняется вход…");
        var request =
                creating
                        ? auth.createUserWithEmailAndPassword(address, secret)
                        : auth.signInWithEmailAndPassword(address, secret);
        request.addOnCompleteListener(
                task -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (task.isSuccessful()) {
                        if (creating)
                            Toast.makeText(
                                            getApplicationContext(),
                                            "Аккаунт успешно создан",
                                            Toast.LENGTH_LONG)
                                    .show();
                        if (getLifecycle()
                                .getCurrentState()
                                .isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) openMenu();
                        return;
                    }
                    submit.setEnabled(true);
                    register.setEnabled(true);
                    submit.setText(creating ? R.string.create : R.string.login);
                    Exception error = task.getException();
                    String message =
                            creating ? "Не удалось создать аккаунт" : "Неверный Email или пароль";
                    if (error instanceof FirebaseAuthUserCollisionException)
                        message = "Этот Email уже зарегистрирован";
                    else if (error instanceof FirebaseAuthWeakPasswordException)
                        message = "Выберите более надёжный пароль";
                    else if (error instanceof FirebaseNetworkException)
                        message = "Проверьте подключение к интернету";
                    else if (error instanceof FirebaseTooManyRequestsException)
                        message = "Слишком много попыток. Попробуйте позже";
                    else if (error instanceof FirebaseAuthInvalidUserException)
                        message = "Аккаунт недоступен";
                    password.setError(message);
                    password.requestFocus();
                });
    }
}
