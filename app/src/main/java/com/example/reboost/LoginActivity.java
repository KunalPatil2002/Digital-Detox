package com.example.reboost;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity
        extends AppCompatActivity {

    private static final String TAG =
            "LoginActivity";

    private EditText etEmail,
            etPassword;

    private Button btnLogin,
            btnGoogle;

    private TextView btnRegister;

    private ProgressBar loginProgress;

    private FirebaseAuth mAuth;

    private FirebaseFirestore db;

    private GoogleSignInClient googleSignInClient;

    private static final int RC_SIGN_IN = 100;

    @Override
    protected void onCreate(
            Bundle savedInstanceState
    ) {

        super.onCreate(savedInstanceState);

        setContentView(
                R.layout.activity_login
        );

        mAuth =
                FirebaseAuth.getInstance();

        db =
                FirebaseFirestore.getInstance();

        etEmail =
                findViewById(
                        R.id.etEmail
                );

        etPassword =
                findViewById(
                        R.id.etPassword
                );

        btnLogin =
                findViewById(
                        R.id.btnLogin
                );

        btnGoogle =
                findViewById(
                        R.id.btnGoogle
                );

        btnRegister =
                findViewById(
                        R.id.btnRegister
                );

        loginProgress =
                findViewById(
                        R.id.loginProgress
                );

        String webClientId =
                "221761757598-l9dl5s3os4ubo3pnckqbipsvk6b0qoh7.apps.googleusercontent.com";

        GoogleSignInOptions gso =
                new GoogleSignInOptions.Builder(
                        GoogleSignInOptions.DEFAULT_SIGN_IN
                )

                        .requestIdToken(
                                webClientId
                        )

                        .requestEmail()

                        .build();

        googleSignInClient =
                GoogleSignIn.getClient(
                        this,
                        gso
                );

        btnLogin.setOnClickListener(
                v -> loginUser()
        );

        btnGoogle.setOnClickListener(
                v -> signInWithGoogle()
        );

        btnRegister.setOnClickListener(
                v -> startActivity(
                        new Intent(
                                this,
                                RegisterActivity.class
                        )
                )
        );
    }

    private void loginUser() {

        String email =
                etEmail.getText()
                        .toString()
                        .trim();

        String password =
                etPassword.getText()
                        .toString()
                        .trim();

        if (email.isEmpty()
                || password.isEmpty()) {

            Toast.makeText(
                    this,
                    "Enter all fields",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        showLoading(true);

        mAuth.signInWithEmailAndPassword(
                        email,
                        password
                )

                .addOnCompleteListener(task -> {

                    if (task.isSuccessful()) {

                        // FORCE GLOBAL RULE SYNC
                        sendBroadcast(
                                new Intent(
                                        SyncConstants.ACTION_FORCE_SYNC
                                )
                        );

                        fetchAndCacheRole();

                    } else {

                        showLoading(false);

                        String error =
                                task.getException() != null
                                        ? task.getException()
                                        .getMessage()
                                        : "Unknown Error";

                        Toast.makeText(
                                this,
                                "Login Failed: "
                                        + error,
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    private void fetchAndCacheRole() {

        FirebaseUser user =
                mAuth.getCurrentUser();

        if (user == null) {

            showLoading(false);

            return;
        }

        db.collection("users")
                .document(user.getUid())

                .get()

                .addOnCompleteListener(task -> {

                    showLoading(false);

                    if (task.isSuccessful()
                            && task.getResult() != null) {

                        DocumentSnapshot document =
                                task.getResult();

                        String role =
                                document.exists()
                                        ? document.getString(
                                        "role"
                                )
                                        : null;

                        if (role == null) {

                            Log.d(
                                    TAG,
                                    "No role found for user. Defaulting to selection."
                            );

                            startActivity(
                                    new Intent(
                                            this,
                                            RegisterActivity.class
                                    )
                            );

                            finish();

                            return;
                        }

                        // IMPORTANT:
                        // Save role instantly for services
                        getSharedPreferences(
                                "APP_PREF",
                                MODE_PRIVATE
                        )

                                .edit()

                                .putString(
                                        "user_role",
                                        role.toLowerCase()
                                )

                                .commit();

                        // FORCE SYNC AGAIN AFTER ROLE CACHE
                        sendBroadcast(
                                new Intent(
                                        SyncConstants.ACTION_FORCE_SYNC
                                )
                        );

                        redirectBasedOnRole(role);

                    } else {

                        Log.e(
                                TAG,
                                "Failed to fetch role",
                                task.getException()
                        );

                        Toast.makeText(
                                this,
                                "Sync Error. Please try again.",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    private void redirectBasedOnRole(
            String role
    ) {

        Intent intent;

        if ("parent".equalsIgnoreCase(
                role
        )) {

            intent =
                    new Intent(
                            this,
                            ParentDashboardActivity.class
                    );

        } else if ("child".equalsIgnoreCase(
                role
        )) {

            intent =
                    new Intent(
                            this,
                            ChildDashboardActivity.class
                    );

        } else {

            intent =
                    new Intent(
                            this,
                            MainActivity.class
                    );
        }

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    private void showLoading(
            boolean show
    ) {

        if (loginProgress != null) {

            loginProgress.setVisibility(
                    show
                            ? View.VISIBLE
                            : View.GONE
            );
        }

        btnLogin.setEnabled(!show);

        btnGoogle.setEnabled(!show);
    }

    private void signInWithGoogle() {

        showLoading(true);

        googleSignInClient.signOut()

                .addOnCompleteListener(task -> {

                    Intent signInIntent =
                            googleSignInClient
                                    .getSignInIntent();

                    startActivityForResult(
                            signInIntent,
                            RC_SIGN_IN
                    );
                });
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            @Nullable Intent data
    ) {

        super.onActivityResult(
                requestCode,
                resultCode,
                data
        );

        if (requestCode == RC_SIGN_IN) {

            Task<GoogleSignInAccount> task =
                    GoogleSignIn
                            .getSignedInAccountFromIntent(
                                    data
                            );

            try {

                GoogleSignInAccount account =
                        task.getResult(
                                ApiException.class
                        );

                if (account != null) {

                    firebaseAuthWithGoogle(
                            account.getIdToken()
                    );

                } else {

                    showLoading(false);
                }

            } catch (ApiException e) {

                showLoading(false);

                Log.e(
                        TAG,
                        "Google Sign-In failed!",
                        e
                );

                Toast.makeText(
                        this,
                        "Sign-In Failed",
                        Toast.LENGTH_SHORT
                ).show();
            }
        }
    }

    private void firebaseAuthWithGoogle(
            String idToken
    ) {

        AuthCredential credential =
                GoogleAuthProvider
                        .getCredential(
                                idToken,
                                null
                        );

        mAuth.signInWithCredential(
                        credential
                )

                .addOnCompleteListener(task -> {

                    if (task.isSuccessful()) {

                        // FORCE GLOBAL RULE SYNC
                        sendBroadcast(
                                new Intent(
                                        SyncConstants.ACTION_FORCE_SYNC
                                )
                        );

                        fetchAndCacheRole();

                    } else {

                        showLoading(false);

                        Toast.makeText(
                                this,
                                "Google Sync Failed",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }
}