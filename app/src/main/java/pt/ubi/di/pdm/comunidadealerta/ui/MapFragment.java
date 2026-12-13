package pt.ubi.di.pdm.comunidadealerta.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.RelativeLayout;
import android.widget.TextView;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

import pt.ubi.di.pdm.comunidadealerta.R;
import pt.ubi.di.pdm.comunidadealerta.data.local.OccurrenceEntity;
import pt.ubi.di.pdm.comunidadealerta.data.repository.OccurrenceRepository;
import pt.ubi.di.pdm.comunidadealerta.util.UiUtils;

import java.util.List;

public class MapFragment extends Fragment {

    private MapView mapView;
    private OccurrenceRepository repository;
    private CardView cardPreview;
    private TextView tvPreviewCategory;
    private TextView tvPreviewTitle;
    private TextView tvPreviewAddress;
    private TextView tvPreviewVotes;
    private TextView btnPreviewDetail;

    private String selectedCategory = "Todos";
    private OccurrenceEntity selectedItem;
    private boolean hasCenteredOnUserLocation = false;
    private View fabAddReportRef;
    private View.OnLayoutChangeListener fabLayoutListener;

    private final ActivityResultLauncher<String> locationPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            isGranted -> {
                if (isGranted && isAdded()) {
                    setupMyLocationOverlay();
                    centerOnUserLocationIfNeeded();
                }
            }
    );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // Osmdroid Configuration
        Configuration.getInstance().load(requireContext(), PreferenceManager.getDefaultSharedPreferences(requireContext()));
        Configuration.getInstance().setUserAgentValue(requireContext().getPackageName());
        return inflater.inflate(R.layout.fragment_map, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        repository = OccurrenceRepository.getInstance(requireContext());

        mapView = view.findViewById(R.id.map_view);
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.setBuiltInZoomControls(false);

        cardPreview = view.findViewById(R.id.card_map_preview);
        tvPreviewCategory = view.findViewById(R.id.tv_preview_category);
        tvPreviewTitle = view.findViewById(R.id.tv_preview_title);
        tvPreviewAddress = view.findViewById(R.id.tv_preview_address);
        tvPreviewVotes = view.findViewById(R.id.tv_preview_votes);
        btnPreviewDetail = view.findViewById(R.id.btn_preview_detail);
        ImageButton btnPreviewClose = view.findViewById(R.id.btn_preview_close);
        btnPreviewClose.setOnClickListener(v -> hidePreviewCard());

        FloatingActionButton fabMyLocation = view.findViewById(R.id.fab_my_location);
        FloatingActionButton fabZoomIn = view.findViewById(R.id.fab_zoom_in);
        FloatingActionButton fabZoomOut = view.findViewById(R.id.fab_zoom_out);
        View mapControls = view.findViewById(R.id.layout_map_controls);
        fabAddReportRef = requireActivity().findViewById(R.id.fab_add_report);

        // Posicionar os botões (+, -, GPS) e o cartão exatamente acima e alinhados com o FAB '+' em qualquer ecrã
        Runnable alignWithAddFab = () -> alignMapControlsWithFab(view, mapControls, fabAddReportRef);
        fabLayoutListener = (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> alignWithAddFab.run();
        view.addOnLayoutChangeListener(fabLayoutListener);
        if (fabAddReportRef != null) {
            fabAddReportRef.addOnLayoutChangeListener(fabLayoutListener);
        }
        view.post(alignWithAddFab);

        setupMyLocationOverlay();

        fabMyLocation.setOnClickListener(v -> zoomToMyLocation());
        fabZoomIn.setOnClickListener(v -> mapView.getController().zoomIn());
        fabZoomOut.setOnClickListener(v -> mapView.getController().zoomOut());

        // Centrar na localização real do utilizador (ou Covilhã como fallback temporário até obter GPS)
        Double cachedLat = UiUtils.getLastUserLat();
        Double cachedLng = UiUtils.getLastUserLng();
        if (cachedLat != null && cachedLng != null) {
            mapView.getController().setZoom(16.0);
            mapView.getController().setCenter(new GeoPoint(cachedLat, cachedLng));
            hasCenteredOnUserLocation = true;
        } else {
            GeoPoint fallbackPoint = new GeoPoint(40.2842, -7.5028);
            mapView.getController().setZoom(15.5);
            mapView.getController().setCenter(fallbackPoint);
            centerOnUserLocationIfNeeded();
        }

        ChipGroup chipGroup = view.findViewById(R.id.map_chip_group);
        chipGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.map_chip_traffic) {
                selectedCategory = "Trânsito";
            } else if (checkedId == R.id.map_chip_trash) {
                selectedCategory = "Lixo";
            } else if (checkedId == R.id.map_chip_sign) {
                selectedCategory = "Sinalização";
            } else if (checkedId == R.id.map_chip_vandalism) {
                selectedCategory = "Vandalismo";
            } else if (checkedId == R.id.map_chip_other) {
                selectedCategory = "Outros";
            } else {
                selectedCategory = "Todos";
            }
            loadMarkers();
        });

        btnPreviewDetail.setOnClickListener(v -> {
            if (selectedItem != null) {
                Intent intent = new Intent(requireContext(), OccurrenceDetailActivity.class);
                intent.putExtra("OCCURRENCE_ID", selectedItem.getId());
                startActivity(intent);
            }
        });

        loadMarkers();
    }

    private MyLocationNewOverlay locationOverlay;

    private void setupMyLocationOverlay() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            return;
        }
        if (locationOverlay != null) {
            locationOverlay.enableMyLocation();
            return;
        }

        locationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(requireContext()), mapView);
        locationOverlay.enableMyLocation();
        locationOverlay.runOnFirstFix(() -> {
            GeoPoint myLoc = locationOverlay.getMyLocation();
            if (myLoc != null) {
                UiUtils.updateUserLocation(myLoc.getLatitude(), myLoc.getLongitude());
                if (isAdded() && !hasCenteredOnUserLocation) {
                    requireActivity().runOnUiThread(() -> {
                        if (isAdded() && mapView != null && !hasCenteredOnUserLocation) {
                            hasCenteredOnUserLocation = true;
                            mapView.getController().setZoom(16.0);
                            mapView.getController().animateTo(myLoc);
                        }
                    });
                }
            }
        });

        Bitmap blueDot = createBlueDotBitmap();
        locationOverlay.setPersonIcon(blueDot);
        locationOverlay.setDirectionIcon(blueDot);
        locationOverlay.setPersonAnchor(0.5f, 0.5f);
        locationOverlay.setDirectionAnchor(0.5f, 0.5f);

        mapView.getOverlays().add(locationOverlay);
    }

    private void centerOnUserLocationIfNeeded() {
        if (!isAdded() || hasCenteredOnUserLocation) return;
        UiUtils.fetchUserLocation(requireContext(), (lat, lng) -> {
            if (isAdded() && mapView != null && !hasCenteredOnUserLocation) {
                hasCenteredOnUserLocation = true;
                mapView.getController().setZoom(16.0);
                mapView.getController().animateTo(new GeoPoint(lat, lng));
            }
        });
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
            hasCenteredOnUserLocation = true;
            mapView.getController().animateTo(myLoc);
            mapView.getController().setZoom(17.5);
            return;
        }

        if (!UiUtils.hasLocationPermission(requireContext())) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            return;
        }

        Double cachedLat = UiUtils.getLastUserLat();
        Double cachedLng = UiUtils.getLastUserLng();
        if (cachedLat != null && cachedLng != null) {
            hasCenteredOnUserLocation = true;
            mapView.getController().animateTo(new GeoPoint(cachedLat, cachedLng));
            mapView.getController().setZoom(17.5);
        }

        UiUtils.fetchUserLocation(requireContext(), (lat, lng) -> {
            if (isAdded() && mapView != null) {
                hasCenteredOnUserLocation = true;
                mapView.getController().animateTo(new GeoPoint(lat, lng));
                mapView.getController().setZoom(17.5);
            }
        });
    }

    private void loadMarkers() {
        repository.fetchRemoteOccurrences(() -> {
            if (isAdded()) {
                renderMarkersOnMap();
            }
        });
        renderMarkersOnMap();
    }

    private void renderMarkersOnMap() {
        if (!isAdded() || mapView == null) return;

        mapView.getOverlays().clear();
        mapView.getOverlays().add(new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                hidePreviewCard();
                return false;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return false;
            }
        }));
        if (locationOverlay != null) {
            mapView.getOverlays().add(locationOverlay);
        }
        hidePreviewCard();

        List<OccurrenceEntity> list = repository.getAllOccurrences(selectedCategory, "", "Mais Recentes");
        for (OccurrenceEntity item : list) {
            Marker marker = new Marker(mapView);
            marker.setPosition(new GeoPoint(item.getLatitude(), item.getLongitude()));
            marker.setTitle(item.getTitle());
            marker.setSnippet(item.getCategory());

            Drawable pinIcon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_location_pin);
            if (pinIcon != null) {
                Drawable tintedPin = DrawableCompat.wrap(pinIcon.mutate());
                DrawableCompat.setTint(tintedPin, getCategoryColor(item.getCategory()));
                marker.setIcon(tintedPin);
            }
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);

            marker.setOnMarkerClickListener((m, mv) -> {
                selectedItem = item;
                showPreviewCard(item);
                return true;
            });

            mapView.getOverlays().add(marker);
        }

        mapView.invalidate();
    }

    private int getCategoryColor(String category) {
        return UiUtils.getCategoryColor(category);
    }

    private void hidePreviewCard() {
        selectedItem = null;
        if (cardPreview != null) {
            cardPreview.setVisibility(View.GONE);
        }
    }

    private void showPreviewCard(OccurrenceEntity item) {
        tvPreviewCategory.setText((item.getCategory() + " · " + item.getStatus()).toUpperCase());
        tvPreviewCategory.setTextColor(UiUtils.getCategoryColor(item.getCategory()));
        tvPreviewTitle.setText(item.getTitle());

        Double userLat = UiUtils.getLastUserLat();
        Double userLng = UiUtils.getLastUserLng();
        if (locationOverlay != null && locationOverlay.getMyLocation() != null) {
            userLat = locationOverlay.getMyLocation().getLatitude();
            userLng = locationOverlay.getMyLocation().getLongitude();
            UiUtils.updateUserLocation(userLat, userLng);
        }

        String address = item.getAddress() != null ? item.getAddress() : "";
        String distance = UiUtils.formatDistance(userLat, userLng, item.getLatitude(), item.getLongitude());
        if (distance != null && !address.isEmpty()) {
            tvPreviewAddress.setText(address + " · " + distance);
        } else if (distance != null) {
            tvPreviewAddress.setText(distance);
        } else {
            tvPreviewAddress.setText(address);
        }

        tvPreviewVotes.setText("▲ " + item.getUpvotes() + "  ▼ " + item.getDownvotes());
        cardPreview.setVisibility(View.VISIBLE);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isHidden() && mapView != null) {
            mapView.onResume();
            if (locationOverlay != null && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                locationOverlay.enableMyLocation();
            }
            UiUtils.fetchUserLocation(requireContext(), (lat, lng) -> {
                if (isAdded() && mapView != null && !hasCenteredOnUserLocation) {
                    hasCenteredOnUserLocation = true;
                    mapView.getController().setZoom(16.0);
                    mapView.getController().animateTo(new GeoPoint(lat, lng));
                }
            });
            loadMarkers();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mapView != null) {
            mapView.onPause();
        }
        if (locationOverlay != null) {
            locationOverlay.disableMyLocation();
        }
    }

    private void alignMapControlsWithFab(View rootView, View mapControls, View fabAddReport) {
        if (!isAdded() || rootView == null || mapControls == null || fabAddReport == null) return;
        if (rootView.getHeight() <= 0 || fabAddReport.getHeight() <= 0) return;

        float density = getResources().getDisplayMetrics().density;
        int gapAboveFab = (int) (12 * density);

        int[] mapLoc = new int[2];
        int[] fabLoc = new int[2];
        rootView.getLocationInWindow(mapLoc);
        fabAddReport.getLocationInWindow(fabLoc);

        int mapBottom = mapLoc[1] + rootView.getHeight();
        int fabTop = fabLoc[1];
        int bottomMargin = Math.max((int) (16 * density), (mapBottom - fabTop) + gapAboveFab);

        if (mapControls.getLayoutParams() instanceof RelativeLayout.LayoutParams) {
            RelativeLayout.LayoutParams lp = (RelativeLayout.LayoutParams) mapControls.getLayoutParams();
            int mapRight = mapLoc[0] + rootView.getWidth();
            int fabCenterX = fabLoc[0] + (fabAddReport.getWidth() / 2);
            int controlsHalfW = mapControls.getWidth() > 0 ? (mapControls.getWidth() / 2) : (int) (24 * density);
            int targetMarginEnd = Math.max((int) (12 * density), (mapRight - fabCenterX) - controlsHalfW);

            boolean changed = false;
            if (lp.bottomMargin != bottomMargin) {
                lp.bottomMargin = bottomMargin;
                changed = true;
            }
            if (lp.getMarginEnd() != targetMarginEnd) {
                lp.setMarginEnd(targetMarginEnd);
                changed = true;
            }
            if (changed) {
                mapControls.setLayoutParams(lp);
            }
        }

        if (cardPreview != null && cardPreview.getLayoutParams() instanceof RelativeLayout.LayoutParams) {
            RelativeLayout.LayoutParams cardLp = (RelativeLayout.LayoutParams) cardPreview.getLayoutParams();
            if (cardLp.bottomMargin != bottomMargin) {
                cardLp.bottomMargin = bottomMargin;
                cardPreview.setLayoutParams(cardLp);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (fabAddReportRef != null && fabLayoutListener != null) {
            fabAddReportRef.removeOnLayoutChangeListener(fabLayoutListener);
        }
        fabAddReportRef = null;
        fabLayoutListener = null;
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (mapView == null || !isAdded()) return;
        if (hidden) {
            mapView.onPause();
            if (locationOverlay != null) {
                locationOverlay.disableMyLocation();
            }
        } else {
            mapView.onResume();
            if (locationOverlay != null && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                locationOverlay.enableMyLocation();
            }
            centerOnUserLocationIfNeeded();
            loadMarkers();
        }
    }
}
