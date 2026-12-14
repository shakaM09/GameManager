package com.example.myapplication;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.MediaController;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;

public class GameDetailsActivity extends BaseActivity {

    public static final String EXTRA_GAME_NAME = "extra_game_name";

    private GameDetailsViewModel viewModel;
    private TextView tvGameName, tvError, tvPlatformsLabel, tvPlatforms, tvDescriptionLabel, tvDescription, tvTrailerLabel;
    private ImageView ivCover;
    private VideoView vvTrailer;
    private ProgressBar progress;
    private Button btnBack;
    private String shownTrailerUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_game_details);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvGameName = findViewById(R.id.tvGameName);
        tvError = findViewById(R.id.tvError);
        tvPlatformsLabel = findViewById(R.id.tvPlatformsLabel);
        tvPlatforms = findViewById(R.id.tvPlatforms);
        tvDescriptionLabel = findViewById(R.id.tvDescriptionLabel);
        tvDescription = findViewById(R.id.tvDescription);
        tvTrailerLabel = findViewById(R.id.tvTrailerLabel);
        ivCover = findViewById(R.id.ivCover);
        vvTrailer = findViewById(R.id.vvTrailer);
        progress = findViewById(R.id.progress);
        btnBack = findViewById(R.id.btnBack);

        String gameName = getIntent().getStringExtra(EXTRA_GAME_NAME);
        tvGameName.setText(gameName);

        viewModel = new ViewModelProvider(this).get(GameDetailsViewModel.class);

        viewModel.getLoading().observe(this, loading -> progress.setVisibility(loading ? View.VISIBLE : View.GONE));
        viewModel.getError().observe(this, error -> {
            if (error != null) {
                tvError.setText(error);
                tvError.setVisibility(View.VISIBLE);
            }
        });
        viewModel.getInfo().observe(this, this::showInfo);

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });

        viewModel.load(gameName);
    }

    private void showInfo(GameInfo info) {
        if (info == null) {
            return;
        }
        if (info.getImageUrl() != null && !info.getImageUrl().isEmpty()) {
            ivCover.setVisibility(View.VISIBLE);
            Glide.with(this).load(info.getImageUrl()).into(ivCover);
        }
        if (info.getPlatforms() != null && !info.getPlatforms().isEmpty()) {
            tvPlatformsLabel.setVisibility(View.VISIBLE);
            tvPlatforms.setText(info.getPlatforms());
        }
        if (info.getDescription() != null && !info.getDescription().isEmpty()) {
            tvDescriptionLabel.setVisibility(View.VISIBLE);
            tvDescription.setText(info.getDescription());
        }
        String trailerUrl = info.getTrailerUrl();
        if (trailerUrl != null && !trailerUrl.isEmpty() && !trailerUrl.equals(shownTrailerUrl)) {
            shownTrailerUrl = trailerUrl;
            tvTrailerLabel.setVisibility(View.VISIBLE);
            vvTrailer.setVisibility(View.VISIBLE);
            MediaController controller = new MediaController(this);
            controller.setAnchorView(vvTrailer);
            vvTrailer.setMediaController(controller);
            vvTrailer.setOnErrorListener((player, what, extra) -> {
                tvTrailerLabel.setVisibility(View.GONE);
                vvTrailer.setVisibility(View.GONE);
                Toast.makeText(GameDetailsActivity.this, "Could not play the trailer", Toast.LENGTH_SHORT).show();
                return true;
            });
            vvTrailer.setVideoURI(Uri.parse(trailerUrl));
        }
    }
}
