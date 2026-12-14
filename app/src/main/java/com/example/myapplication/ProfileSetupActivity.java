package com.example.myapplication;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.io.File;
import java.io.IOException;
import java.util.Calendar;
import java.util.Locale;

public class ProfileSetupActivity extends BaseActivity {

    public static final String EXTRA_EDIT = "extra_edit";

    private final UserDAO userDAO = new UserDAO();
    private FirebaseUser firebaseUser;
    private Users existingUser;
    private ImageView ivProfile;
    private TextView tvTitle;
    private EditText etFirstName, etLastName, etUsername, etBirthday;
    private Button btnSave;
    private Bitmap selectedBitmap;
    private Uri cameraUri;
    private boolean editMode;

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && cameraUri != null) {
                    try {
                        setImage(ImageUtils.loadScaledBitmap(ProfileSetupActivity.this, cameraUri));
                    } catch (IOException | NullPointerException e) {
                        Toast.makeText(ProfileSetupActivity.this, "Could not load image", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    try {
                        setImage(ImageUtils.loadScaledBitmap(ProfileSetupActivity.this, uri));
                    } catch (IOException | NullPointerException e) {
                        Toast.makeText(ProfileSetupActivity.this, "Could not load image", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_profile_setup);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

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

        userDAO.readUser(firebaseUser.getUid(), new IUserCallback() {
            @Override
            public void onUserReceived(Users user) {
                existingUser = user;
                if (user == null) {
                    return;
                }
                fillIfEmpty(etFirstName, user.getFirstName());
                fillIfEmpty(etLastName, user.getLastName());
                fillIfEmpty(etUsername, user.getUsername());
                fillIfEmpty(etBirthday, user.getBirthday());
                if (selectedBitmap == null) {
                    Bitmap bitmap = ImageUtils.base64ToBitmap(user.getImageBase64());
                    if (bitmap != null) {
                        ivProfile.setImageBitmap(bitmap);
                    }
                }
            }
        });

        ivProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                new AlertDialog.Builder(ProfileSetupActivity.this)
                        .setTitle("Add a picture")
                        .setItems(new String[]{"Camera", "Gallery"}, (dialog, which) -> {
                            if (which == 0) {
                                cameraUri = createCameraUri();
                                cameraLauncher.launch(cameraUri);
                            } else {
                                galleryLauncher.launch("image/*");
                            }
                        })
                        .show();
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
                    image = ImageUtils.bitmapToBase64(selectedBitmap);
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
        userDAO.checkUsernameFree(user.getUsernameLower(), user.getUid(), new IUserCallback() {
            @Override
            public void onOperationComplete(boolean free, String message) {
                if (!free) {
                    btnSave.setEnabled(true);
                    Toast.makeText(ProfileSetupActivity.this, message, Toast.LENGTH_SHORT).show();
                    return;
                }
                userDAO.createUser(user, new IUserCallback() {
                    @Override
                    public void onOperationComplete(boolean success, String saveMessage) {
                        btnSave.setEnabled(true);
                        Toast.makeText(ProfileSetupActivity.this, saveMessage, Toast.LENGTH_SHORT).show();
                        if (success) {
                            openNextScreen();
                        }
                    }
                });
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

    private void setImage(Bitmap bitmap) {
        selectedBitmap = ImageUtils.scaleDown(bitmap, 320);
        ivProfile.setImageBitmap(selectedBitmap);
    }

    private Uri createCameraUri() {
        File dir = new File(getCacheDir(), "images");
        dir.mkdirs();
        File file = new File(dir, "profile_" + System.currentTimeMillis() + ".jpg");
        return FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
    }
}
