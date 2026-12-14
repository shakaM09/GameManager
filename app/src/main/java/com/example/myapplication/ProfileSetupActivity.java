package com.example.myapplication;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;


import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Calendar;
import java.util.Locale;

public class ProfileSetupActivity extends BaseActivity {

    public static final String EXTRA_EDIT = "extra_edit";

    private final FirestoreDAO dao = new FirestoreDAO();
    private FirebaseUser firebaseUser;
    private Users existingUser;
    private ImageView ivProfile;
    private TextView tvTitle;
    private EditText etFirstName, etLastName, etUsername, etBirthday;
    private Button btnSave;
    private Bitmap selectedBitmap;
    private boolean editMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setScreen(R.layout.activity_profile_setup);

        firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        if (firebaseUser == null) {
            Intent intent = new Intent(this, AuthActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        editMode = getIntent().getBooleanExtra(EXTRA_EDIT, false);

        tvTitle = findViewById(R.id.tvTitle);
        ivProfile = findViewById(R.id.ivProfile);
        etFirstName = findViewById(R.id.etFirstName);
        etLastName = findViewById(R.id.etLastName);
        etUsername = findViewById(R.id.etUsername);
        etBirthday = findViewById(R.id.etBirthday);
        btnSave = findViewById(R.id.btnSave);

        if (editMode) {
            tvTitle.setText("Profile settings");
            btnSave.setText("Save changes");
        }

        dao.readUser(firebaseUser.getUid(), new IApiCallback<Users>() {
            @Override
            public void onSuccess(Users user) {
                existingUser = user;
                if (user == null) {
                    return;
                }
                fillIfEmpty(etFirstName, user.getFirstName());
                fillIfEmpty(etLastName, user.getLastName());
                fillIfEmpty(etUsername, user.getUsername());
                fillIfEmpty(etBirthday, user.getBirthday());
                if (selectedBitmap == null) {
                    Bitmap bitmap = base64ToBitmap(user.getImageBase64());
                    if (bitmap != null) {
                        ivProfile.setImageBitmap(bitmap);
                    }
                }
            }

            @Override
            public void onFailure(String message) {
            }
        });

        ivProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                pickImage(320, "profile_", bitmap -> {
                    selectedBitmap = bitmap;
                    ivProfile.setImageBitmap(bitmap);
                });
            }
        });

        etBirthday.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Calendar calendar = Calendar.getInstance();
                DatePickerDialog dialog = new DatePickerDialog(ProfileSetupActivity.this,
                        (picker, year, month, day) -> etBirthday.setText(String.format(Locale.US, "%02d/%02d/%04d", day, month + 1, year)),
                        calendar.get(Calendar.YEAR) - 18, calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
                dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
                dialog.show();
            }
        });

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String image = null;
                if (selectedBitmap != null) {
                    image = bitmapToBase64(selectedBitmap);
                } else if (existingUser != null) {
                    image = existingUser.getImageBase64();
                }
                saveProfile(
                        etFirstName.getText().toString().trim(),
                        etLastName.getText().toString().trim(),
                        etUsername.getText().toString().trim(),
                        etBirthday.getText().toString().trim(),
                        image);
            }
        });
    }

    private void saveProfile(String firstName, String lastName, String username, String birthday, String imageBase64) {
        if (firstName.isEmpty() || lastName.isEmpty() || username.isEmpty() || birthday.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!username.matches("[A-Za-z0-9_.]{3,20}")) {
            Toast.makeText(this, "Username must be 3-20 letters, digits, _ or .", Toast.LENGTH_SHORT).show();
            return;
        }
        if (imageBase64 == null || imageBase64.isEmpty()) {
            Toast.makeText(this, "Please add a profile picture", Toast.LENGTH_SHORT).show();
            return;
        }
        btnSave.setEnabled(false);
        Users user = new Users(firebaseUser.getUid(), firebaseUser.getEmail(), firstName, lastName, username, birthday, imageBase64);
        dao.checkUsernameFree(user.getUsernameLower(), user.getUid(), new IApiCallback<String>() {
            @Override
            public void onSuccess(String freeMessage) {
                dao.createUser(user, new IApiCallback<String>() {
                    @Override
                    public void onSuccess(String saveMessage) {
                        btnSave.setEnabled(true);
                        Toast.makeText(ProfileSetupActivity.this, saveMessage, Toast.LENGTH_SHORT).show();
                        openNextScreen();
                    }

                    @Override
                    public void onFailure(String saveMessage) {
                        btnSave.setEnabled(true);
                        Toast.makeText(ProfileSetupActivity.this, saveMessage, Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onFailure(String message) {
                btnSave.setEnabled(true);
                Toast.makeText(ProfileSetupActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openNextScreen() {
        if (editMode) {
            finish();
        } else {
            Intent intent = new Intent(this, GamesListActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        }
    }

    private void fillIfEmpty(EditText editText, String value) {
        if (value != null && editText.getText().toString().isEmpty()) {
            editText.setText(value);
        }
    }
}
