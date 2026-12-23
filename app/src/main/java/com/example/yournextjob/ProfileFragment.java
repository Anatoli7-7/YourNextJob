package com.example.yournextjob;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class ProfileFragment extends Fragment {

    private static final int MAX_IMAGE_DIMENSION = 300;

    private ImageView ivProfileImage;
    private Button btnCamera;
    private Button btnGallery;
    private TextView tvProfileEmail;
    private TextView tvStudiedSummary;
    private TextInputEditText etAge;
    private TextInputEditText etExperience;
    private TextInputEditText etSkills;
    private Button btnSaveProfile;
    private Button btnOpenEmployerDashboard;
    private Button btnOpenAiCoach;

    private FirebaseFirestore db;
    private FirebaseUser currentUser;

    // Modern ActivityResultLauncher for taking a picture preview with the camera
    private final ActivityResultLauncher<Void> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), bitmap -> {
                if (bitmap != null) {
                    processAndSaveBitmap(bitmap);
                }
            });

    // Runtime permission launcher for CAMERA permission
    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    cameraLauncher.launch(null);
                } else if (isAdded()) {
                    Toast.makeText(getContext(), "Camera permission is required to take a photo", Toast.LENGTH_SHORT).show();
                }
            });

    // Modern ActivityResultLauncher for picking an image from the gallery
    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    Bitmap bitmap = decodeScaledBitmapFromUri(uri, MAX_IMAGE_DIMENSION);
                    if (bitmap != null) {
                        processAndSaveBitmap(bitmap);
                    } else if (isAdded()) {
                        Toast.makeText(getContext(), "Failed to load selected image", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        ivProfileImage = view.findViewById(R.id.ivProfileImage);
        btnCamera = view.findViewById(R.id.btnCamera);
        btnGallery = view.findViewById(R.id.btnGallery);
        tvProfileEmail = view.findViewById(R.id.tvProfileEmail);
        tvStudiedSummary = view.findViewById(R.id.tvStudiedSummary);
        etAge = view.findViewById(R.id.etAge);
        etExperience = view.findViewById(R.id.etExperience);
        etSkills = view.findViewById(R.id.etSkills);
        btnSaveProfile = view.findViewById(R.id.btnSaveProfile);
        btnOpenEmployerDashboard = view.findViewById(R.id.btnOpenEmployerDashboard);

        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser != null) {
            tvProfileEmail.setText("Email: " + currentUser.getEmail());
            loadUserProfile();
        }

        btnCamera.setOnClickListener(v -> openCameraWithPermissionCheck());
        btnGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        btnSaveProfile.setOnClickListener(v -> saveUserProfile());

        btnOpenEmployerDashboard.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), EmployerDashboardActivity.class);
            startActivity(intent);
        });

        btnOpenAiCoach = view.findViewById(R.id.btnOpenAiCoach);
        btnOpenAiCoach.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), AIHelperActivity.class);
            intent.putExtra("age", etAge.getText() != null ? etAge.getText().toString().trim() : "");
            intent.putExtra("experience", etExperience.getText() != null ? etExperience.getText().toString().trim() : "");
            intent.putExtra("skills", etSkills.getText() != null ? etSkills.getText().toString().trim() : "");
            startActivity(intent);
        });

        return view;
    }

    private void openCameraWithPermissionCheck() {
        if (!isAdded()) {
            return;
        }
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            cameraLauncher.launch(null);
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void processAndSaveBitmap(Bitmap originalBitmap) {
        Bitmap resizedBitmap = resizeBitmap(originalBitmap, MAX_IMAGE_DIMENSION);
        ivProfileImage.setImageBitmap(resizedBitmap);

        if (currentUser == null) {
            Toast.makeText(getContext(), "User not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        String base64Image = bitmapToBase64(resizedBitmap);
        Map<String, Object> imageUpdate = new HashMap<>();
        imageUpdate.put("profileImageBase64", base64Image);

        db.collection("Users").document(currentUser.getUid())
                .set(imageUpdate, SetOptions.merge())
                .addOnSuccessListener(unused -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Profile image updated!", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Failed to save image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private Bitmap resizeBitmap(Bitmap source, int maxDimension) {
        int width = source.getWidth();
        int height = source.getHeight();

        if (width <= maxDimension && height <= maxDimension) {
            return source;
        }

        float ratio = (float) width / (float) height;
        int targetWidth;
        int targetHeight;

        if (width > height) {
            targetWidth = maxDimension;
            targetHeight = Math.round(maxDimension / ratio);
        } else {
            targetHeight = maxDimension;
            targetWidth = Math.round(maxDimension * ratio);
        }

        return Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true);
    }

    private Bitmap decodeScaledBitmapFromUri(Uri uri, int reqSize) {
        if (!isAdded()) {
            return null;
        }
        try {
            // First decode with inJustDecodeBounds=true to check dimensions
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            try (InputStream boundsStream = requireContext().getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(boundsStream, null, options);
            }

            // Calculate inSampleSize to avoid OutOfMemoryError on large gallery photos
            int inSampleSize = 1;
            while ((options.outHeight / inSampleSize) > reqSize * 2
                    || (options.outWidth / inSampleSize) > reqSize * 2) {
                inSampleSize *= 2;
            }

            options.inJustDecodeBounds = false;
            options.inSampleSize = inSampleSize;

            try (InputStream imageStream = requireContext().getContentResolver().openInputStream(uri)) {
                return BitmapFactory.decodeStream(imageStream, null, options);
            }
        } catch (Exception e) {
            return null;
        }
    }

    private String bitmapToBase64(Bitmap bitmap) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 75, outputStream);
        byte[] byteArray = outputStream.toByteArray();
        return Base64.encodeToString(byteArray, Base64.DEFAULT);
    }

    private Bitmap base64ToBitmap(String base64String) {
        try {
            byte[] decodedBytes = Base64.decode(base64String, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
        } catch (Exception e) {
            return null;
        }
    }

    private void loadUserProfile() {
        db.collection("Users").document(currentUser.getUid()).get()
                .addOnSuccessListener(doc -> {
                    if (!isAdded() || !doc.exists()) {
                        return;
                    }

                    String profileImageBase64 = doc.getString("profileImageBase64");
                    if (!TextUtils.isEmpty(profileImageBase64)) {
                        Bitmap savedBitmap = base64ToBitmap(profileImageBase64);
                        if (savedBitmap != null) {
                            ivProfileImage.setImageBitmap(savedBitmap);
                        }
                    }

                    Long age = doc.getLong("age");
                    if (age != null) {
                        etAge.setText(String.valueOf(age));
                    }

                    String experience = doc.getString("experience");
                    if (experience != null) {
                        etExperience.setText(experience);
                    }

                    String skills = doc.getString("skills");
                    if (skills != null) {
                        etSkills.setText(skills);
                    }

                    Long studied = doc.getLong("flashcardsStudied");
                    if (studied != null) {
                        tvStudiedSummary.setText("Flashcards Studied: " + studied);
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Error loading profile: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void saveUserProfile() {
        if (currentUser == null) {
            Toast.makeText(getContext(), "User not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        String ageStr = etAge.getText() != null ? etAge.getText().toString().trim() : "";
        String experience = etExperience.getText() != null ? etExperience.getText().toString().trim() : "";
        String skills = etSkills.getText() != null ? etSkills.getText().toString().trim() : "";

        Map<String, Object> updates = new HashMap<>();
        updates.put("email", currentUser.getEmail());
        updates.put("experience", experience);
        updates.put("skills", skills);

        if (TextUtils.isEmpty(ageStr)) {
            // The save below merges, so a cleared age must be deleted explicitly
            updates.put("age", FieldValue.delete());
        } else {
            try {
                int age = Integer.parseInt(ageStr);
                if (age < 1 || age > 120) {
                    etAge.setError("Invalid age");
                    return;
                }
                updates.put("age", age);
            } catch (NumberFormatException e) {
                etAge.setError("Invalid age");
                return;
            }
        }

        db.collection("Users").document(currentUser.getUid())
                .set(updates, SetOptions.merge())
                .addOnSuccessListener(unused -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Profile saved successfully", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Failed to save profile: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }
}