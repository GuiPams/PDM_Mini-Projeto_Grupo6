package pt.ubi.di.pdm.comunidadealerta.util;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class UiUtils {

    public interface LocationCallback {
        void onLocation(double lat, double lng);
    }

    private static Double lastUserLat = null;
    private static Double lastUserLng = null;

    public static void updateUserLocation(double lat, double lng) {
        lastUserLat = lat;
        lastUserLng = lng;
    }

    public static Double getLastUserLat() {
        return lastUserLat;
    }

    public static Double getLastUserLng() {
        return lastUserLng;
    }

    public static boolean hasLocationPermission(Context context) {
        if (context == null) return false;
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    public static void fetchUserLocation(Context context, LocationCallback callback) {
        if (context == null || !hasLocationPermission(context)) {
            return;
        }
        FusedLocationProviderClient client = LocationServices.getFusedLocationProviderClient(context.getApplicationContext());
        client.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) {
                updateUserLocation(location.getLatitude(), location.getLongitude());
                if (callback != null) {
                    callback.onLocation(location.getLatitude(), location.getLongitude());
                }
            } else {
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                        .addOnSuccessListener(currentLoc -> {
                            if (currentLoc != null) {
                                updateUserLocation(currentLoc.getLatitude(), currentLoc.getLongitude());
                                if (callback != null) {
                                    callback.onLocation(currentLoc.getLatitude(), currentLoc.getLongitude());
                                }
                            }
                        });
            }
        });
    }

    public static String formatDistanceFromUser(double targetLat, double targetLng) {
        return formatDistance(lastUserLat, lastUserLng, targetLat, targetLng);
    }

    public static String formatDistance(Double userLat, Double userLng, double targetLat, double targetLng) {
        if (userLat == null || userLng == null) {
            return null;
        }
        float[] results = new float[1];
        Location.distanceBetween(userLat, userLng, targetLat, targetLng, results);
        float meters = results[0];
        if (meters < 10f) {
            return "< 10 m";
        } else if (meters < 1000f) {
            return Math.round(meters) + " m";
        } else {
            return String.format(Locale.getDefault(), "%.1f km", meters / 1000f);
        }
    }

    public static String formatDate(long timestamp) {
        if (timestamp <= 0) return "";
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy, HH:mm", Locale.getDefault());
        return sdf.format(new Date(timestamp));
    }

    public static String getTimeAgo(long timestamp) {
        long diffMillis = System.currentTimeMillis() - timestamp;
        long minutes = diffMillis / (60 * 1000);
        if (minutes < 1) return "Agora mesmo";
        if (minutes < 60) return "Há " + minutes + " min";
        long hours = minutes / 60;
        if (hours < 24) return "Há " + hours + " h";
        long days = hours / 24;
        return days == 1 ? "Há 1 dia" : "Há " + days + " dias";
    }

    public static int getCategoryColor(String category) {
        if (category == null) return Color.parseColor("#D32F2F");
        switch (category.toLowerCase(Locale.ROOT)) {
            case "trânsito":
                return Color.parseColor("#F57C00");
            case "sinalização":
                return Color.parseColor("#1976D2");
            case "vandalismo":
                return Color.parseColor("#7B1FA2");
            case "outros":
                return Color.parseColor("#009688");
            case "lixo":
            default:
                return Color.parseColor("#D32F2F");
        }
    }

    public static int getCategoryBackgroundColor(String category) {
        if (category == null) return Color.parseColor("#FFEBEE");
        switch (category.toLowerCase(Locale.ROOT)) {
            case "trânsito":
                return Color.parseColor("#FFF3E0");
            case "sinalização":
                return Color.parseColor("#E3F2FD");
            case "vandalismo":
                return Color.parseColor("#F3E5F5");
            case "outros":
                return Color.parseColor("#E0F2F1");
            case "lixo":
            default:
                return Color.parseColor("#FFEBEE");
        }
    }

    public static void styleCategoryTag(TextView tv, String category) {
        if (tv == null) return;
        String label = (category != null && !category.trim().isEmpty()) ? category.toUpperCase(Locale.ROOT) : "OUTRO";
        tv.setText(label);
        tv.setTextColor(getCategoryColor(category));
        tv.setBackgroundColor(getCategoryBackgroundColor(category));
    }

    public static void styleStatusTag(TextView tv, String status) {
        if (tv == null) return;
        String cleanStatus = (status != null && !status.trim().isEmpty()) ? status : "Ativo";
        tv.setText(cleanStatus.toUpperCase(Locale.ROOT));
        if ("resolvido".equalsIgnoreCase(cleanStatus)) {
            tv.setTextColor(Color.parseColor("#616161"));
            tv.setBackgroundColor(Color.parseColor("#EEEEEE"));
        } else {
            tv.setTextColor(Color.parseColor("#388E3C"));
            tv.setBackgroundColor(Color.parseColor("#E8F5E9"));
        }
    }
}
