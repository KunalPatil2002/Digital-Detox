package com.example.reboost;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ProfileActivity extends AppCompatActivity {

    private static final String TAG = "ProfileActivity";
    private EditText etUserName;
    private TextView tvUserEmail, tvFocusingSince;
    private Button btnSaveProfile, btnLogout, btnMonitorChild;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private String userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        etUserName = findViewById(R.id.etUserName);
        tvUserEmail = findViewById(R.id.tvUserEmail);
        tvFocusingSince = findViewById(R.id.tvFocusingSince);
        btnSaveProfile = findViewById(R.id.btnSaveProfile);
        btnLogout = findViewById(R.id.btnLogout);
        btnMonitorChild = findViewById(R.id.btnMonitorChild);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        FirebaseUser user = mAuth.getCurrentUser();

        if (user != null) {
            userId = user.getUid();
            tvUserEmail.setText(user.getEmail());

            long creationTimestamp = user.getMetadata().getCreationTimestamp();
            SimpleDateFormat sdf = new SimpleDateFormat("MMM, yyyy", Locale.getDefault());
            String dateString = sdf.format(new Date(creationTimestamp));
            tvFocusingSince.setText("Focusing Since " + dateString);

            fetchUserData();
        }

        btnSaveProfile.setOnClickListener(v -> saveProfile());
        btnLogout.setOnClickListener(v -> logoutUser());
        btnMonitorChild.setOnClickListener(v -> {
            startActivity(new Intent(this, ParentDashboardActivity.class));
        });
    }

    private void fetchUserData() {
        db.collection("users").document(userId).get().addOnSuccessListener(documentSnapshot -> {
            if (documentSnapshot.exists()) {
                String name = documentSnapshot.getString("name");
                String role = documentSnapshot.getString("role");
                if (name != null) etUserName.setText(name);
                
                if ("parent".equalsIgnoreCase(role)) {
                    btnMonitorChild.setVisibility(View.VISIBLE);
                } else {
                    btnMonitorChild.setVisibility(View.GONE);
                }
            }
        });
    }

    private void saveProfile() {
        String newName = etUserName.getText().toString().trim();
        if (newName.isEmpty()) {
            Toast.makeText(this, "Name cannot be empty", Toast.LENGTH_SHORT).show();
            return;
        }
        db.collection("users").document(userId).update("name", newName)
                .addOnSuccessListener(aVoid -> Toast.makeText(this, "Profile updated", Toast.LENGTH_SHORT).show());
    }

    private void logoutUser() {
        // 1. Sign out from Firebase
        mAuth.signOut();

        // 2. IMPORTANT: Clear the cached role so the next user isn't misidentified
        SharedPreferences prefs = getSharedPreferences("APP_PREF", MODE_PRIVATE);
        prefs.edit().remove("user_role").apply();

        // 3. Sign out from Google
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken("221761757598-l9dl5s3os4ubo3pnckqbipsvk6b0qoh7.apps.googleusercontent.com")
                .requestEmail()
                .build();
        GoogleSignInClient mGoogleSignInClient = GoogleSignIn.getClient(this, gso);
        mGoogleSignInClient.signOut().addOnCompleteListener(this, task -> {
            Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }
}
