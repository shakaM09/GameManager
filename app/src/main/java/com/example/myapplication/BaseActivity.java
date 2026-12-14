package com.example.myapplication;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.util.Base64;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.Consumer;

/**
 * Shared base of all screens: edge to edge setup, "no internet" notifications,
 * picking a picture from the camera or the gallery, and bitmap / Base64 helpers.
 */
public abstract class BaseActivity extends AppCompatActivity {

    // ---------------------------------------------------------- screen setup

    protected void setScreen(int layoutRes) {
        EdgeToEdge.enable(this);
        setContentView(layoutRes);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    // ------------------------------------------------------ network watching

    private BroadcastReceiver networkReceiver;
    private boolean lastConnected = true;

    @Override
    @SuppressWarnings("deprecation")
    protected void onStart() {
        super.onStart();
        networkReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                boolean connected = isConnected(context);
                if (Intent.ACTION_AIRPLANE_MODE_CHANGED.equals(intent.getAction())
                        && intent.getBooleanExtra("state", false)) {
                    connected = false;
                }
                if (connected != lastConnected) {
                    lastConnected = connected;
                    showNetworkState(connected);
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        filter.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);
        ContextCompat.registerReceiver(this, networkReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
        lastConnected = isConnected(this);
        if (!lastConnected) {
            showNetworkState(false);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (networkReceiver != null) {
            try {
                unregisterReceiver(networkReceiver);
            } catch (IllegalArgumentException e) {
                // already unregistered
            }
            networkReceiver = null;
        }
    }

    private void showNetworkState(boolean connected) {
        Toast.makeText(this, connected ? "Back online" : "No internet connection", Toast.LENGTH_SHORT).show();
    }

    private static boolean isConnected(Context context) {
        ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) {
            return false;
        }
        Network network = manager.getActiveNetwork();
        if (network == null) {
            return false;
        }
        NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
        return capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    // ------------------------------------------------------- picture picking

    private Uri cameraUri;
    private int imageMaxSize;
    private String imageFilePrefix;
    private Consumer<Bitmap> imageCallback;

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && cameraUri != null) {
                    handlePickedImage(cameraUri);
                }
            });

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    handlePickedImage(uri);
                }
            });

    /** Asks for camera or gallery and delivers the picture scaled down to maxSize pixels. */
    protected void pickImage(int maxSize, String filePrefix, Consumer<Bitmap> callback) {
        imageMaxSize = maxSize;
        imageFilePrefix = filePrefix;
        imageCallback = callback;
        new AlertDialog.Builder(this)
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

    private void handlePickedImage(Uri uri) {
        try {
            Bitmap bitmap = loadScaledBitmap(this, uri);
            imageCallback.accept(scaleDown(bitmap, imageMaxSize));
        } catch (IOException | NullPointerException e) {
            Toast.makeText(this, "Could not load image", Toast.LENGTH_SHORT).show();
        }
    }

    private Uri createCameraUri() {
        File dir = new File(getCacheDir(), "images");
        dir.mkdirs();
        File file = new File(dir, imageFilePrefix + System.currentTimeMillis() + ".jpg");
        return FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
    }

    // ------------------------------------------------------- bitmap helpers

    protected static Bitmap loadScaledBitmap(Context context, Uri uri) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(stream, null, options);
        }
        int sample = 1;
        while (options.outWidth / sample > 1024 || options.outHeight / sample > 1024) {
            sample *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = sample;
        Bitmap bitmap;
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(stream, null, options);
        }
        int rotation = readRotation(context, uri);
        if (bitmap != null && rotation != 0) {
            Matrix matrix = new Matrix();
            matrix.postRotate(rotation);
            bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        }
        return bitmap;
    }

    protected static Bitmap scaleDown(Bitmap source, int max) {
        int width = source.getWidth();
        int height = source.getHeight();
        float ratio = Math.min(1f, (float) max / Math.max(width, height));
        return Bitmap.createScaledBitmap(source, Math.round(width * ratio), Math.round(height * ratio), true);
    }

    protected static String bitmapToBase64(Bitmap bitmap) {
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 70, stream);
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP);
    }

    protected static Bitmap base64ToBitmap(String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            return null;
        }
        try {
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static int readRotation(Context context, Uri uri) {
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            ExifInterface exif = new ExifInterface(stream);
            int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    return 0;
            }
        } catch (IOException | NullPointerException e) {
            return 0;
        }
    }
}
