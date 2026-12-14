package com.example.myapplication;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.RatingBar;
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
import androidx.lifecycle.ViewModelProvider;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;

public class GamesListActivity extends BaseActivity {

    public static final String EXTRA_USER_UID = "extra_user_uid";

    private static final int MENU_NAME = 1;
    private static final int MENU_SETTINGS = 2;
    private static final int MENU_SIGN_OUT = 3;

    private GamesListViewModel viewModel;
    private LinearLayout llGames, llRate, llOwnerActions, llSearch;
    private TextView tvEmpty, tvOwner, tvAverage, tvTotalHours;
    private EditText etSearch;
    private RatingBar rbRate;
    private Button btnAskAi, btnSearch;
    private ImageView ivProfile;
    private boolean updatingRating = false;

    // Add / update / delete dialog
    private AlertDialog editorDialog;
    private ImageView ivGame;
    private Bitmap selectedBitmap;
    private Uri cameraUri;

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && cameraUri != null) {
                    try {
                        setImage(ImageUtils.loadScaledBitmap(GamesListActivity.this, cameraUri));
                    } catch (IOException | NullPointerException e) {
                        Toast.makeText(GamesListActivity.this, "Could not load image", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    try {
                        setImage(ImageUtils.loadScaledBitmap(GamesListActivity.this, uri));
                    } catch (IOException | NullPointerException e) {
                        Toast.makeText(GamesListActivity.this, "Could not load image", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_games_list);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        viewModel = new ViewModelProvider(this).get(GamesListViewModel.class);
        if (!viewModel.init(getIntent().getStringExtra(EXTRA_USER_UID))) {
            goToAuth();
            return;
        }

        llGames = findViewById(R.id.llGames);
        llRate = findViewById(R.id.llRate);
        llOwnerActions = findViewById(R.id.llOwnerActions);
        llSearch = findViewById(R.id.llSearch);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvOwner = findViewById(R.id.tvOwner);
        tvAverage = findViewById(R.id.tvAverage);
        tvTotalHours = findViewById(R.id.tvTotalHours);
        etSearch = findViewById(R.id.etSearch);
        rbRate = findViewById(R.id.rbRate);
        btnAskAi = findViewById(R.id.btnAskAi);
        btnSearch = findViewById(R.id.btnSearch);
        ivProfile = findViewById(R.id.ivProfile);
        Button btnAddEdit = findViewById(R.id.btnAddEdit);
        Button btnAll = findViewById(R.id.btnAll);
        Button btnMore = findViewById(R.id.btnMore);
        Button btnLess = findViewById(R.id.btnLess);
        Button btnP1 = findViewById(R.id.btnP1);
        Button btnP2 = findViewById(R.id.btnP2);
        Button btnP3 = findViewById(R.id.btnP3);

        if (viewModel.isOwnList()) {
            llOwnerActions.setVisibility(View.VISIBLE);
            llSearch.setVisibility(View.VISIBLE);
        } else {
            llRate.setVisibility(View.VISIBLE);
        }

        viewModel.getViewer().observe(this, user -> {
            if (user == null) {
                return;
            }
            Bitmap bitmap = ImageUtils.base64ToBitmap(user.getImageBase64());
            if (bitmap != null) {
                ivProfile.setImageBitmap(bitmap);
            }
        });
        viewModel.getOwner().observe(this, user -> {
            if (user == null) {
                return;
            }
            if (viewModel.isOwnList()) {
                tvOwner.setText("My Games");
            } else {
                tvOwner.setText(user.getUsername() + "'s Games");
            }
        });
        viewModel.getGames().observe(this, this::showGames);
        viewModel.getTotalHours().observe(this, total ->
                tvTotalHours.setText("Total hours to finish all games: " + String.format(Locale.US, "%.1f", total)));
        viewModel.getRating().observe(this, summary -> {
            if (summary.getCount() == 0) {
                tvAverage.setText("Not rated yet");
            } else {
                tvAverage.setText("Average rating: " + String.format(Locale.US, "%.1f", summary.getAverage())
                        + " / 5 (" + summary.getCount() + " ratings)");
            }
            updatingRating = true;
            rbRate.setRating(summary.getMyRating());
            updatingRating = false;
        });
        viewModel.getAiLoading().observe(this, loading -> {
            btnAskAi.setEnabled(!loading);
            btnAskAi.setText(loading ? "Thinking..." : "What should I play?");
        });
        viewModel.getAiAnswer().observe(this, event -> {
            String answer = event.getContentIfNotHandled();
            if (answer != null) {
                new AlertDialog.Builder(GamesListActivity.this)
                        .setTitle("Gemini suggests")
                        .setMessage(answer)
                        .setPositiveButton("OK", null)
                        .show();
            }
        });
        viewModel.getSearching().observe(this, searching -> btnSearch.setEnabled(!searching));
        viewModel.getSearchResults().observe(this, event -> {
            ArrayList<Users> users = event.getContentIfNotHandled();
            if (users != null) {
                showSearchResults(users);
            }
        });
        viewModel.getEditorDone().observe(this, event -> {
            if (event.getContentIfNotHandled() != null && editorDialog != null) {
                editorDialog.dismiss();
            }
        });
        viewModel.getMessage().observe(this, event -> {
            String text = event.getContentIfNotHandled();
            if (text != null) {
                Toast.makeText(GamesListActivity.this, text, Toast.LENGTH_SHORT).show();
            }
        });

        ivProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showProfileMenu(view);
            }
        });

        rbRate.setOnRatingBarChangeListener(new RatingBar.OnRatingBarChangeListener() {
            @Override
            public void onRatingChanged(RatingBar ratingBar, float rating, boolean fromUser) {
                if (fromUser && !updatingRating) {
                    viewModel.rate((int) rating);
                }
            }
        });

        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                viewModel.searchUsers(etSearch.getText().toString());
            }
        });
        btnAddEdit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showEditorDialog();
            }
        });
        btnAskAi.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                viewModel.askAiWhatToPlay();
            }
        });
        btnAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                viewModel.setFilter(GamesListViewModel.FILTER_ALL);
            }
        });
        btnMore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                viewModel.setFilter(GamesListViewModel.FILTER_MORE);
            }
        });
        btnLess.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                viewModel.setFilter(GamesListViewModel.FILTER_LESS);
            }
        });
        btnP1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                viewModel.setFilter(GamesListViewModel.FILTER_P1);
            }
        });
        btnP2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                viewModel.setFilter(GamesListViewModel.FILTER_P2);
            }
        });
        btnP3.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                viewModel.setFilter(GamesListViewModel.FILTER_P3);
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        viewModel.startListening();
    }

    @Override
    protected void onStop() {
        super.onStop();
        viewModel.stopListening();
    }

    private void showProfileMenu(View anchor) {
        Users user = viewModel.getViewer().getValue();
        String displayName = user == null || user.getUsername() == null
                ? "My profile"
                : user.getFirstName() + " " + user.getLastName() + " (@" + user.getUsername() + ")";
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, MENU_NAME, 0, displayName).setEnabled(false);
        popup.getMenu().add(0, MENU_SETTINGS, 1, "Profile settings");
        popup.getMenu().add(0, MENU_SIGN_OUT, 2, "Sign out");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == MENU_SETTINGS) {
                Intent intent = new Intent(GamesListActivity.this, ProfileSetupActivity.class);
                intent.putExtra(ProfileSetupActivity.EXTRA_EDIT, true);
                startActivity(intent);
            } else if (item.getItemId() == MENU_SIGN_OUT) {
                viewModel.signOut();
                goToAuth();
            }
            return true;
        });
        popup.show();
    }

    private void showSearchResults(ArrayList<Users> users) {
        if (users.size() == 1) {
            openUserList(users.get(0).getUid());
            return;
        }
        String[] labels = new String[users.size()];
        for (int i = 0; i < users.size(); i++) {
            Users user = users.get(i);
            labels[i] = user.getUsername() + " (" + user.getFirstName() + " " + user.getLastName() + ")";
        }
        new AlertDialog.Builder(this)
                .setTitle("Select a user")
                .setItems(labels, (dialog, which) -> openUserList(users.get(which).getUid()))
                .show();
    }

    // The same screen is used for another user, with his details
    private void openUserList(String uid) {
        Intent intent = new Intent(this, GamesListActivity.class);
        intent.putExtra(EXTRA_USER_UID, uid);
        startActivity(intent);
    }

    private void goToAuth() {
        Intent intent = new Intent(this, AuthActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void showGames(ArrayList<Games> games) {
        llGames.removeAllViews();
        tvEmpty.setVisibility(games.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (Games game : games) {
            View item = inflater.inflate(R.layout.item_game, llGames, false);
            ImageView ivItem = item.findViewById(R.id.ivItem);
            TextView tvItemName = item.findViewById(R.id.tvItemName);
            TextView tvItemPriority = item.findViewById(R.id.tvItemPriority);
            TextView tvItemHours = item.findViewById(R.id.tvItemHours);
            tvItemName.setText(game.getName());
            tvItemPriority.setText("Priority: " + game.getPriority());
            tvItemHours.setText("Hours to finish: " + game.getHours());
            Bitmap bitmap = ImageUtils.base64ToBitmap(game.getImageBase64());
            if (bitmap != null) {
                ivItem.setImageBitmap(bitmap);
            } else {
                ivItem.setImageResource(android.R.drawable.ic_menu_gallery);
            }
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    Intent intent = new Intent(GamesListActivity.this, GameDetailsActivity.class);
                    intent.putExtra(GameDetailsActivity.EXTRA_GAME_NAME, game.getName());
                    startActivity(intent);
                }
            });
            llGames.addView(item);
        }
    }

    private void showEditorDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_game_editor, null);
        ivGame = view.findViewById(R.id.ivGame);
        EditText etName = view.findViewById(R.id.etName);
        EditText etPriority = view.findViewById(R.id.etPriority);
        EditText etHours = view.findViewById(R.id.etHours);
        Button btnAdd = view.findViewById(R.id.btnAdd);
        Button btnUpdate = view.findViewById(R.id.btnUpdate);
        Button btnDelete = view.findViewById(R.id.btnDelete);
        Button btnClose = view.findViewById(R.id.btnClose);
        selectedBitmap = null;

        editorDialog = new AlertDialog.Builder(this).setView(view).create();

        ivGame.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(GamesListActivity.this)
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

        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String image = selectedBitmap == null ? "" : ImageUtils.bitmapToBase64(selectedBitmap);
                viewModel.addGame(
                        etName.getText().toString().trim(),
                        etPriority.getText().toString().trim(),
                        etHours.getText().toString().trim(),
                        image);
            }
        });

        btnUpdate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String image = selectedBitmap == null ? null : ImageUtils.bitmapToBase64(selectedBitmap);
                viewModel.updateGame(
                        etName.getText().toString().trim(),
                        etPriority.getText().toString().trim(),
                        etHours.getText().toString().trim(),
                        image);
            }
        });

        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                viewModel.deleteGame(etName.getText().toString().trim());
            }
        });

        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editorDialog.dismiss();
            }
        });

        editorDialog.show();
    }

    private void setImage(Bitmap bitmap) {
        selectedBitmap = ImageUtils.scaleDown(bitmap, 480);
        if (ivGame != null) {
            ivGame.setImageBitmap(selectedBitmap);
        }
    }

    private Uri createCameraUri() {
        File dir = new File(getCacheDir(), "images");
        dir.mkdirs();
        File file = new File(dir, "photo_" + System.currentTimeMillis() + ".jpg");
        return FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
    }
}
