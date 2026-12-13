package pt.ubi.di.pdm.comunidadealerta.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

import pt.ubi.di.pdm.comunidadealerta.R;
import pt.ubi.di.pdm.comunidadealerta.util.UiUtils;

import java.util.List;
import java.util.Locale;

public class SelectLocationActivity extends AppCompatActivity {

    public static final String EXTRA_LAT = "EXTRA_LAT";
    public static final String EXTRA_LNG = "EXTRA_LNG";
    public static final String EXTRA_ADDRESS = "EXTRA_ADDRESS";

    private MapView mapView;
    private TextView tvAddress;
    private TextView tvCoords;

    private double currentLat = 40.2842;
    private double currentLng = -7.5028;
    private String currentAddress = "Rua da Escola, Covilhã";

    private final Handler geocoderHandler = new Handler(Looper.getMainLooper());
    private Runnable geocoderRunnable;

    private final ActivityResultLauncher<String> locationPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            isGranted -> {
                if (isGranted) {
                    setupMyLocationOverlay();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Configuration.getInstance().load(this, PreferenceManager.getDefaultSharedPreferences(this));
        Configuration.getInstance().setUserAgentValue(getPackageName());
        setContentView(R.layout.activity_select_location);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            Insets topInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout());
            int topSafetyPadding = Math.max(topInsets.top, (int) (36 * getResources().getDisplayMetrics().density));
            v.setPadding(0, topSafetyPadding, 0, 0);
            return insets;
        });

        if (getIntent().hasExtra(EXTRA_LAT)) {
            currentLat = getIntent().getDoubleExtra(EXTRA_LAT, 40.2842);
            currentLng = getIntent().getDoubleExtra(EXTRA_LNG, -7.5028);
        }

        ImageButton btnBack = findViewById(R.id.btn_back_location);
        tvAddress = findViewById(R.id.tv_selected_address);
        tvCoords = findViewById(R.id.tv_selected_coords);
        Button btnConfirm = findViewById(R.id.btn_confirm_location);

        mapView = findViewById(R.id.map_select);
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);

        FloatingActionButton fabMyLocation = findViewById(R.id.fab_select_my_location);
        setupMyLocationOverlay();
        fabMyLocation.setOnClickListener(v -> zoomToMyLocation());

        GeoPoint startPoint = new GeoPoint(currentLat, currentLng);
        mapView.getController().setZoom(17.5);
        mapView.getController().setCenter(startPoint);

        btnBack.setOnClickListener(v -> finish());

        btnConfirm.setOnClickListener(v -> {
            Intent result = new Intent();
            result.putExtra(EXTRA_LAT, currentLat);
            result.putExtra(EXTRA_LNG, currentLng);
            result.putExtra(EXTRA_ADDRESS, currentAddress);
            setResult(RESULT_OK, result);
            finish();
        });

        mapView.addMapListener(new MapListener() {
            @Override
            public boolean onScroll(ScrollEvent event) {
                updateLocationFromCenter();
                return true;
            }

            @Override
            public boolean onZoom(ZoomEvent event) {
                updateLocationFromCenter();
                return true;
            }
        });

        updateLocationFromCenter();
    }

    private MyLocationNewOverlay locationOverlay;

    private void setupMyLocationOverlay() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            return;
        }
        if (locationOverlay != null) {
            locationOverlay.enableMyLocation();
            return;
        }

        locationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(this), mapView);
        locationOverlay.enableMyLocation();

        Bitmap blueDot = createBlueDotBitmap();
        locationOverlay.setPersonIcon(blueDot);
        locationOverlay.setDirectionIcon(blueDot);
        locationOverlay.setPersonAnchor(0.5f, 0.5f);
        locationOverlay.setDirectionAnchor(0.5f, 0.5f);

        mapView.getOverlays().add(locationOverlay);
    }

    private Bitmap createBlueDotBitmap() {
        float density = getResources().getDisplayMetrics().density;
        int size = (int) (20 * density);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, strokePaint);

        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setColor(Color.parseColor("#2196F3"));
        fillPaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(size / 2f, size / 2f, (size / 2f) - (3 * density), fillPaint);

        return bitmap;
    }

    private void zoomToMyLocation() {
        if (locationOverlay != null && locationOverlay.getMyLocation() != null) {
            GeoPoint myLoc = locationOverlay.getMyLocation();
            UiUtils.updateUserLocation(myLoc.getLatitude(), myLoc.getLongitude());
            mapView.getController().animateTo(myLoc);
            mapView.getController().setZoom(17.5);
            return;
        }
        if (!UiUtils.hasLocationPermission(this)) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            return;
        }
        Double cachedLat = UiUtils.getLastUserLat();
        Double cachedLng = UiUtils.getLastUserLng();
        if (cachedLat != null && cachedLng != null) {
            mapView.getController().animateTo(new GeoPoint(cachedLat, cachedLng));
            mapView.getController().setZoom(17.5);
        }
        UiUtils.fetchUserLocation(this, (lat, lng) -> {
            if (!isFinishing() && !isDestroyed() && mapView != null) {
                mapView.getController().animateTo(new GeoPoint(lat, lng));
                mapView.getController().setZoom(17.5);
            }
        });
    }

    private void updateLocationFromCenter() {
        GeoPoint center = (GeoPoint) mapView.getMapCenter();
        if (center != null) {
            currentLat = center.getLatitude();
            currentLng = center.getLongitude();
            tvCoords.setText(String.format(Locale.getDefault(), "%.4f, %.4f", currentLat, currentLng));

            if (geocoderRunnable != null) {
                geocoderHandler.removeCallbacks(geocoderRunnable);
            }
            final double latSnapshot = currentLat;
            final double lngSnapshot = currentLng;
            geocoderRunnable = () -> resolveAddress(latSnapshot, lngSnapshot);
            geocoderHandler.postDelayed(geocoderRunnable, 450);
        }
    }

    private void resolveAddress(double lat, double lng) {
        new Thread(() -> {
            String resolved = "Localização no Mapa";
            try {
                Geocoder geocoder = new Geocoder(this, Locale.getDefault());
                List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
                if (addresses != null && !addresses.isEmpty()) {
                    Address addr = addresses.get(0);
                    String thoroughfare = addr.getThoroughfare();
                    String locality = addr.getLocality();
                    if (thoroughfare != null) {
                        resolved = thoroughfare + (locality != null ? ", " + locality : "");
                    } else if (locality != null) {
                        resolved = locality;
                    }
                }
            } catch (Exception ignored) {
            }

            final String finalAddress = resolved;
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    currentAddress = finalAddress;
                    tvAddress.setText(currentAddress);
                }
            });
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
        if (locationOverlay != null && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationOverlay.enableMyLocation();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        mapView.onPause();
        if (locationOverlay != null) {
            locationOverlay.disableMyLocation();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (geocoderRunnable != null) {
            geocoderHandler.removeCallbacks(geocoderRunnable);
        }
    }
}
