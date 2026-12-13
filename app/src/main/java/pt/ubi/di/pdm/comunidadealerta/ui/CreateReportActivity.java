package pt.ubi.di.pdm.comunidadealerta.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.chip.ChipGroup;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import pt.ubi.di.pdm.comunidadealerta.R;
import pt.ubi.di.pdm.comunidadealerta.data.local.OccurrenceEntity;
import pt.ubi.di.pdm.comunidadealerta.data.remote.SupabaseClient;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.OccurrenceDto;
import pt.ubi.di.pdm.comunidadealerta.data.repository.OccurrenceRepository;
import pt.ubi.di.pdm.comunidadealerta.util.UiUtils;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class CreateReportActivity extends AppCompatActivity {

    public static final String EXTRA_EDIT_OCCURRENCE_ID = "EDIT_OCCURRENCE_ID";

    private OccurrenceRepository repository;
    private FusedLocationProviderClient fusedLocationClient;

    private TextView tvReportHeader;
    private ImageView ivReportPhoto;
    private View layoutPhotoPlaceholder;
    private TextView tvChangePhotoHint;
    private TextView tvLocationAddress;
    private TextView tvLocationCoords;
    private EditText etTitle;
    private EditText etDescription;
    private ChipGroup chipGroupCategory;
    private Button btnPublish;

    private String capturedPhotoPath = null;
    private String tempPhotoPath = null;
    private boolean hasNewPhoto = false;
    private boolean locationSelectedManually = false;
    private double currentLatitude = 40.2842;
    private double currentLongitude = -7.5028;
    private String currentAddress = "Rua da Escola, Covilhã";
    private String selectedCategory = "Lixo";

    private OccurrenceEntity occurrenceToEdit = null;

    private final ActivityResultLauncher<String> cameraPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            isGranted -> {
                if (isGranted) {
                    launchCameraIntent();
                } else {
                    Toast.makeText(this, "Permissão de câmara necessária para tirar foto", Toast.LENGTH_SHORT).show();
                }
            }
    );

    private final ActivityResultLauncher<Intent> cameraLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    if (tempPhotoPath != null) {
                        File capturedFile = new File(tempPhotoPath);
                        if (capturedFile.exists() && capturedFile.length() > 0) {
                            capturedPhotoPath = tempPhotoPath;
                            ivReportPhoto.setVisibility(View.VISIBLE);
                            layoutPhotoPlaceholder.setVisibility(View.GONE);
                            tvChangePhotoHint.setVisibility(View.VISIBLE);
                            Glide.with(this)
                                    .load(capturedFile)
                                    .placeholder(R.drawable.ic_camera)
                                    .error(R.drawable.ic_camera)
                                    .into(ivReportPhoto);
                            hasNewPhoto = true;
                            return;
                        }
                    }

                    Intent data = result.getData();
                    if (data != null && data.getExtras() != null && data.getExtras().get("data") != null) {
                        Bitmap imageBitmap = (Bitmap) data.getExtras().get("data");
                        ivReportPhoto.setImageBitmap(imageBitmap);
                        ivReportPhoto.setVisibility(View.VISIBLE);
                        layoutPhotoPlaceholder.setVisibility(View.GONE);
                        tvChangePhotoHint.setVisibility(View.VISIBLE);
                        saveBitmapToInternalFiles(imageBitmap);
                        hasNewPhoto = true;
                    } else if (data != null && data.getData() != null) {
                        Uri imageUri = data.getData();
                        ivReportPhoto.setVisibility(View.VISIBLE);
                        layoutPhotoPlaceholder.setVisibility(View.GONE);
                        tvChangePhotoHint.setVisibility(View.VISIBLE);
                        copyUriToInternalFiles(imageUri);
                        if (capturedPhotoPath != null) {
                            Glide.with(this).load(new File(capturedPhotoPath)).into(ivReportPhoto);
                        } else {
                            Glide.with(this).load(imageUri).into(ivReportPhoto);
                        }
                        hasNewPhoto = true;
                    }
                }
            }
    );

    private final ActivityResultLauncher<Intent> selectLocationLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    currentLatitude = result.getData().getDoubleExtra(SelectLocationActivity.EXTRA_LAT, currentLatitude);
                    currentLongitude = result.getData().getDoubleExtra(SelectLocationActivity.EXTRA_LNG, currentLongitude);
                    currentAddress = result.getData().getStringExtra(SelectLocationActivity.EXTRA_ADDRESS);
                    if (currentAddress == null || currentAddress.isEmpty()) {
                        currentAddress = "Local no mapa";
                    }
                    locationSelectedManually = true;
                    updateLocationUI();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_report);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            Insets topInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout());
            int topSafetyPadding = Math.max(topInsets.top, (int) (36 * getResources().getDisplayMetrics().density));
            v.setPadding(0, topSafetyPadding, 0, 0);
            return insets;
        });

        repository = OccurrenceRepository.getInstance(this);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        tvReportHeader = findViewById(R.id.tv_report_header);
        CardView cardTakePhoto = findViewById(R.id.card_take_photo);
        ivReportPhoto = findViewById(R.id.iv_report_photo);
        layoutPhotoPlaceholder = findViewById(R.id.layout_photo_placeholder);
        tvChangePhotoHint = findViewById(R.id.tv_change_photo_hint);

        tvLocationAddress = findViewById(R.id.tv_location_address);
        tvLocationCoords = findViewById(R.id.tv_location_coords);

        etTitle = findViewById(R.id.et_title);
        etDescription = findViewById(R.id.et_description);
        chipGroupCategory = findViewById(R.id.chip_group_create_category);
        btnPublish = findViewById(R.id.btn_publish);
        Button btnSelectOnMap = findViewById(R.id.btn_select_on_map);

        cardTakePhoto.setOnClickListener(v -> openCamera());

        btnSelectOnMap.setOnClickListener(v -> {
            Intent intent = new Intent(this, SelectLocationActivity.class);
            intent.putExtra(SelectLocationActivity.EXTRA_LAT, currentLatitude);
            intent.putExtra(SelectLocationActivity.EXTRA_LNG, currentLongitude);
            selectLocationLauncher.launch(intent);
        });

        chipGroupCategory.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chip_create_traffic) {
                selectedCategory = "Trânsito";
            } else if (checkedId == R.id.chip_create_sign) {
                selectedCategory = "Sinalização";
            } else if (checkedId == R.id.chip_create_vandalism) {
                selectedCategory = "Vandalismo";
            } else if (checkedId == R.id.chip_create_other) {
                selectedCategory = "Outros";
            } else {
                selectedCategory = "Lixo";
            }
        });

        btnPublish.setOnClickListener(v -> publishReport());

        String editOccurrenceId = getIntent().getStringExtra(EXTRA_EDIT_OCCURRENCE_ID);
        if (editOccurrenceId != null && !editOccurrenceId.isEmpty()) {
            setupEditMode(editOccurrenceId);
        } else {
            requestLocation();
        }
    }

    private void setupEditMode(String editOccurrenceId) {
        occurrenceToEdit = repository.getOccurrenceById(editOccurrenceId);
        if (occurrenceToEdit == null) {
            Toast.makeText(this, "Ocorrência não encontrada", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvReportHeader.setText("Editar ocorrência");
        btnPublish.setText("Guardar alterações");

        etTitle.setText(occurrenceToEdit.getTitle());
        etDescription.setText(occurrenceToEdit.getDescription() != null ? occurrenceToEdit.getDescription() : "");

        selectedCategory = occurrenceToEdit.getCategory() != null ? occurrenceToEdit.getCategory() : "Lixo";
        switch (selectedCategory.toLowerCase(Locale.ROOT)) {
            case "trânsito":
                chipGroupCategory.check(R.id.chip_create_traffic);
                break;
            case "sinalização":
                chipGroupCategory.check(R.id.chip_create_sign);
                break;
            case "vandalismo":
                chipGroupCategory.check(R.id.chip_create_vandalism);
                break;
            case "outros":
                chipGroupCategory.check(R.id.chip_create_other);
                break;
            default:
                chipGroupCategory.check(R.id.chip_create_trash);
                break;
        }

        currentLatitude = occurrenceToEdit.getLatitude();
        currentLongitude = occurrenceToEdit.getLongitude();
        currentAddress = occurrenceToEdit.getAddress() != null && !occurrenceToEdit.getAddress().isEmpty()
                ? occurrenceToEdit.getAddress()
                : "Localização guardada";
        updateLocationUI();

        String existingPhoto = occurrenceToEdit.getPhotoPath();
        if (existingPhoto != null && !existingPhoto.isEmpty()) {
            capturedPhotoPath = existingPhoto;
            ivReportPhoto.setVisibility(View.VISIBLE);
            layoutPhotoPlaceholder.setVisibility(View.GONE);
            tvChangePhotoHint.setVisibility(View.VISIBLE);
            if (existingPhoto.startsWith("http")) {
                Glide.with(this)
                        .load(existingPhoto)
                        .placeholder(R.drawable.ic_camera)
                        .error(R.drawable.ic_camera)
                        .into(ivReportPhoto);
            } else {
                File localFile = new File(existingPhoto);
                if (localFile.exists()) {
                    Glide.with(this)
                            .load(localFile)
                            .placeholder(R.drawable.ic_camera)
                            .error(R.drawable.ic_camera)
                            .into(ivReportPhoto);
                }
            }
        }
    }

    private void openCamera() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        } else {
            launchCameraIntent();
        }
    }

    private void launchCameraIntent() {
        try {
            Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            File photoDir = new File(getFilesDir(), "photos");
            if (!photoDir.exists()) {
                photoDir.mkdirs();
            }
            File photoFile = new File(photoDir, "report_" + System.currentTimeMillis() + ".jpg");
            tempPhotoPath = photoFile.getAbsolutePath();
            Uri photoUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    photoFile
            );
            takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, photoUri);
            takePictureIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            cameraLauncher.launch(takePictureIntent);
        } catch (Exception e) {
            Toast.makeText(this, "Erro ao abrir câmara: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void saveBitmapToInternalFiles(Bitmap bitmap) {
        try {
            File photoDir = new File(getFilesDir(), "photos");
            if (!photoDir.exists()) photoDir.mkdirs();
            File imageFile = new File(photoDir, "report_" + System.currentTimeMillis() + ".jpg");
            FileOutputStream out = new FileOutputStream(imageFile);
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
            out.flush();
            out.close();
            capturedPhotoPath = imageFile.getAbsolutePath();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void copyUriToInternalFiles(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in != null) {
                File photoDir = new File(getFilesDir(), "photos");
                if (!photoDir.exists()) photoDir.mkdirs();
                File imageFile = new File(photoDir, "report_" + System.currentTimeMillis() + ".jpg");
                FileOutputStream out = new FileOutputStream(imageFile);
                byte[] buffer = new byte[4096];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                in.close();
                out.flush();
                out.close();
                capturedPhotoPath = imageFile.getAbsolutePath();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 101) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                requestLocation();
            } else {
                Toast.makeText(this, "Permissão de localização negada. Podes escolher o local no mapa.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void requestLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 101);
            updateLocationUI();
            return;
        }

        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                UiUtils.updateUserLocation(location.getLatitude(), location.getLongitude());
                if (!locationSelectedManually) {
                    currentLatitude = location.getLatitude();
                    currentLongitude = location.getLongitude();
                    resolveAddress(location);
                }
            }
            updateLocationUI();
        });
    }

    private void resolveAddress(Location location) {
        double lat = location.getLatitude();
        double lng = location.getLongitude();
        new Thread(() -> {
            String resolved = "Covilhã (GPS)";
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
                if (!locationSelectedManually && !isFinishing() && !isDestroyed()) {
                    currentAddress = finalAddress;
                    updateLocationUI();
                }
            });
        }).start();
    }

    private void updateLocationUI() {
        tvLocationAddress.setText(currentAddress);
        String sourceLabel;
        if (locationSelectedManually) {
            sourceLabel = "Localização escolhida no mapa";
        } else if (occurrenceToEdit != null) {
            sourceLabel = "Localização atual da ocorrência";
        } else {
            sourceLabel = "GPS automático";
        }
        tvLocationCoords.setText(String.format(Locale.getDefault(), "%.4f, %.4f · %s", currentLatitude, currentLongitude, sourceLabel));
    }

    private void publishReport() {
        String title = etTitle.getText().toString().trim();
        String description = etDescription.getText().toString().trim();

        if (title.isEmpty()) {
            Toast.makeText(this, "Por favor introduz o título da ocorrência", Toast.LENGTH_SHORT).show();
            return;
        }

        if (occurrenceToEdit == null && (capturedPhotoPath == null || capturedPhotoPath.isEmpty())) {
            Toast.makeText(this, "A fotografia é obrigatória para registar uma ocorrência", Toast.LENGTH_SHORT).show();
            return;
        }

        btnPublish.setEnabled(false);

        if (occurrenceToEdit != null) {
            saveEditedReport(title, description);
            return;
        }

        btnPublish.setText("A publicar na nuvem...");

        String authorName = repository.getUserName() != null ? repository.getUserName() : "Utilizador";
        String authorEmail = repository.getUserEmail() != null ? repository.getUserEmail() : "";

        OccurrenceEntity newOccurrence = new OccurrenceEntity(
                UUID.randomUUID().toString(),
                title,
                selectedCategory,
                description,
                currentLatitude,
                currentLongitude,
                currentAddress,
                capturedPhotoPath,
                "Ativo",
                1, 0,
                System.currentTimeMillis(),
                authorName,
                authorEmail,
                false
        );

        repository.addOccurrence(newOccurrence);

        OccurrenceDto dto = new OccurrenceDto();
        dto.id = newOccurrence.getId();
        dto.title = newOccurrence.getTitle();
        dto.category = newOccurrence.getCategory();
        dto.description = newOccurrence.getDescription();
        dto.latitude = newOccurrence.getLatitude();
        dto.longitude = newOccurrence.getLongitude();
        dto.address = newOccurrence.getAddress();
        dto.photoUrl = newOccurrence.getPhotoPath();
        dto.status = newOccurrence.getStatus();
        dto.upvotes = newOccurrence.getUpvotes();
        dto.downvotes = newOccurrence.getDownvotes();
        dto.timestamp = newOccurrence.getTimestamp();
        dto.authorName = newOccurrence.getAuthorName();
        dto.authorEmail = newOccurrence.getAuthorId();

        // Se existir foto capturada pela câmara, faz upload para o Supabase Storage Bucket 'photos'
        if (capturedPhotoPath != null && !capturedPhotoPath.startsWith("http")) {
            File photoFile = new File(capturedPhotoPath);
            if (photoFile.exists()) {
                String filename = "photo_" + newOccurrence.getId() + "_" + System.currentTimeMillis() + ".jpg";
                RequestBody requestBody = RequestBody.create(MediaType.parse("image/jpeg"), photoFile);

                SupabaseClient.getApi().uploadPhoto(filename, "image/jpeg", requestBody).enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        if (response.isSuccessful()) {
                            String publicUrl = SupabaseClient.SUPABASE_URL + "storage/v1/object/public/photos/" + filename;
                            newOccurrence.setPhotoPath(publicUrl);
                            dto.photoUrl = publicUrl;
                            repository.updateOccurrence(newOccurrence);
                            sendOccurrenceToSupabase(newOccurrence, dto);
                        } else {
                            Toast.makeText(CreateReportActivity.this, "Guardado offline (erro ao enviar foto: HTTP " + response.code() + ")", Toast.LENGTH_LONG).show();
                            finish();
                        }
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable t) {
                        Toast.makeText(CreateReportActivity.this, "Alerta guardado offline (foto pendente de envio)", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
                return;
            }
        }

        sendOccurrenceToSupabase(newOccurrence, dto);
    }

    private void saveEditedReport(String title, String description) {
        btnPublish.setText("A guardar alterações...");

        occurrenceToEdit.setTitle(title);
        occurrenceToEdit.setDescription(description);
        occurrenceToEdit.setCategory(selectedCategory);
        occurrenceToEdit.setLatitude(currentLatitude);
        occurrenceToEdit.setLongitude(currentLongitude);
        occurrenceToEdit.setAddress(currentAddress);

        if (hasNewPhoto && capturedPhotoPath != null && !capturedPhotoPath.startsWith("http")) {
            File photoFile = new File(capturedPhotoPath);
            if (photoFile.exists()) {
                occurrenceToEdit.setPhotoPath(capturedPhotoPath);
                occurrenceToEdit.setSynced(false);
                repository.updateOccurrence(occurrenceToEdit);

                String filename = "photo_" + occurrenceToEdit.getId() + "_" + System.currentTimeMillis() + ".jpg";
                RequestBody requestBody = RequestBody.create(MediaType.parse("image/jpeg"), photoFile);

                SupabaseClient.getApi().uploadPhoto(filename, "image/jpeg", requestBody).enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        if (response.isSuccessful()) {
                            String publicUrl = SupabaseClient.SUPABASE_URL + "storage/v1/object/public/photos/" + filename;
                            occurrenceToEdit.setPhotoPath(publicUrl);
                            sendEditedOccurrenceToSupabase();
                        } else {
                            Toast.makeText(CreateReportActivity.this, "Alterações guardadas localmente (erro ao enviar foto: HTTP " + response.code() + ")", Toast.LENGTH_LONG).show();
                            finish();
                        }
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable t) {
                        Toast.makeText(CreateReportActivity.this, "Alterações guardadas localmente (foto pendente de envio)", Toast.LENGTH_LONG).show();
                        finish();
                    }
                });
                return;
            }
        }

        sendEditedOccurrenceToSupabase();
    }

    private void sendEditedOccurrenceToSupabase() {
        repository.updateOccurrenceInCloud(occurrenceToEdit, new OccurrenceRepository.ActionCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(CreateReportActivity.this, "Ocorrência atualizada com sucesso!", Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(CreateReportActivity.this, message, Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    private void sendOccurrenceToSupabase(OccurrenceEntity occurrence, OccurrenceDto dto) {
        SupabaseClient.getApi().insertOccurrence(dto).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    occurrence.setSynced(true);
                    repository.updateOccurrence(occurrence);
                    repository.syncInitialVoteForOccurrence(occurrence.getId());
                    Toast.makeText(CreateReportActivity.this, "Alerta publicado com sucesso no Supabase!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(CreateReportActivity.this, "Alerta guardado offline (erro HTTP " + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
                finish();
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(CreateReportActivity.this, "Alerta publicado! (Guardado offline)", Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }
}
