package com.example.yournextjob;

import android.location.Address;
import android.location.Geocoder;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MapActivity extends AppCompatActivity implements OnMapReadyCallback {

    private Button btnBackFromMap;
    private EditText etSearchAddress;
    private Button btnSearchAddress;

    private GoogleMap googleMap;
    private Marker searchResultMarker;
    private final List<Marker> savedMarkers = new ArrayList<>();

    private FirebaseFirestore db;
    private FirebaseUser currentUser;
    private ListenerRegistration locationsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map);
        ScreenInsets.apply(this);

        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        btnBackFromMap = findViewById(R.id.btnBackFromMap);
        etSearchAddress = findViewById(R.id.etSearchAddress);
        btnSearchAddress = findViewById(R.id.btnSearchAddress);

        btnBackFromMap.setOnClickListener(v -> finish());
        btnSearchAddress.setOnClickListener(v -> searchAddressWithGeocoder());

        // Trigger search when pressing Enter/Search on the soft keyboard
        etSearchAddress.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                searchAddressWithGeocoder();
                return true;
            }
            return false;
        });

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.mapFragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        } else {
            Toast.makeText(this, "Error: Map fragment failed to load", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        this.googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);

        // Center initial camera view on Beer Sheva
        LatLng defaultLocation = new LatLng(31.2518, 34.7913);
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, 11f));

        // Listen for map clicks and, after confirmation, save Lat/Lng to Firestore
        googleMap.setOnMapClickListener(this::handleMapClick);

        // Load existing saved job and business locations from Firestore
        loadLocationsFromFirestore();
    }

    private void searchAddressWithGeocoder() {
        String addressQuery = etSearchAddress.getText().toString().trim();
        if (TextUtils.isEmpty(addressQuery)) {
            etSearchAddress.setError("Enter an address");
            return;
        }

        if (googleMap == null) {
            Toast.makeText(this, "Map is not ready. Check Google Play Services & API Key.", Toast.LENGTH_LONG).show();
            return;
        }

        if (!Geocoder.isPresent()) {
            Toast.makeText(this, "Geocoder service is not available on this emulator.", Toast.LENGTH_LONG).show();
            return;
        }

        Toast.makeText(this, "Searching for: " + addressQuery, Toast.LENGTH_SHORT).show();
        Geocoder geocoder = new Geocoder(this, Locale.getDefault());

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocationName(addressQuery, 1, new Geocoder.GeocodeListener() {
                @Override
                public void onGeocode(@NonNull List<Address> addresses) {
                    runOnUiThread(() -> handleGeocodeResult(addresses, addressQuery));
                }

                @Override
                public void onError(String errorMessage) {
                    runOnUiThread(() ->
                            Toast.makeText(MapActivity.this, "Search error: " + errorMessage, Toast.LENGTH_LONG).show());
                }
            });
        } else {
            new Thread(() -> {
                try {
                    @SuppressWarnings("deprecation")
                    List<Address> addresses = geocoder.getFromLocationName(addressQuery, 1);
                    runOnUiThread(() -> handleGeocodeResult(addresses, addressQuery));
                } catch (IOException e) {
                    runOnUiThread(() ->
                            Toast.makeText(MapActivity.this, "Geocoder error: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            }).start();
        }
    }

    private void handleGeocodeResult(List<Address> addresses, String queryLabel) {
        if (addresses == null || addresses.isEmpty()) {
            Toast.makeText(this, "Address not found: " + queryLabel, Toast.LENGTH_SHORT).show();
            return;
        }

        Address location = addresses.get(0);
        LatLng targetLatLng = new LatLng(location.getLatitude(), location.getLongitude());

        if (searchResultMarker != null) {
            searchResultMarker.remove();
        }

        searchResultMarker = googleMap.addMarker(new MarkerOptions()
                .position(targetLatLng)
                .title(queryLabel)
                .snippet("Searched Location")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)));

        if (searchResultMarker != null) {
            searchResultMarker.showInfoWindow();
        }

        googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(targetLatLng, 15f));
        Toast.makeText(this, String.format(Locale.US, "Moved to %.4f, %.4f",
                targetLatLng.latitude, targetLatLng.longitude), Toast.LENGTH_SHORT).show();
    }

    private void handleMapClick(LatLng latLng) {
        // Every user sees saved locations, so don't save one from an accidental tap
        new AlertDialog.Builder(this)
                .setMessage("Save this point as a job location?")
                .setPositiveButton("Save", (dialog, which) -> saveJobLocation(latLng))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void saveJobLocation(LatLng latLng) {
        Map<String, Object> locationData = new HashMap<>();
        locationData.put("title", "Job Location");
        locationData.put("latitude", latLng.latitude);
        locationData.put("longitude", latLng.longitude);
        locationData.put("userId", currentUser != null ? currentUser.getUid() : "");
        locationData.put("timestamp", System.currentTimeMillis());

        // Save coordinates (Lat/Lng) to Firestore "JobLocations" collection
        db.collection("JobLocations").add(locationData)
                .addOnSuccessListener(docRef ->
                        Toast.makeText(this, "Location saved to map!", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to save location: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (locationsListener != null) {
            locationsListener.remove();
        }
    }

    private void loadLocationsFromFirestore() {
        locationsListener = db.collection("JobLocations").addSnapshotListener((value, error) -> {
            if (error != null || googleMap == null) {
                return;
            }

            for (Marker marker : savedMarkers) {
                marker.remove();
            }
            savedMarkers.clear();

            if (value != null) {
                for (QueryDocumentSnapshot doc : value) {
                    Double lat = doc.getDouble("latitude");
                    Double lng = doc.getDouble("longitude");
                    String title = doc.getString("title");

                    if (lat != null && lng != null) {
                        LatLng pos = new LatLng(lat, lng);
                        String snippet = String.format(Locale.US, "Lat: %.4f, Lng: %.4f", lat, lng);

                        Marker marker = googleMap.addMarker(new MarkerOptions()
                                .position(pos)
                                .title(title != null ? title : "Saved Job Location")
                                .snippet(snippet)
                                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));

                        if (marker != null) {
                            savedMarkers.add(marker);
                        }
                    }
                }
            }
        });
    }
}