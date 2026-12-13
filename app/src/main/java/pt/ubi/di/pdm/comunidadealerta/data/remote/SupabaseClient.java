package pt.ubi.di.pdm.comunidadealerta.data.remote;

import android.util.Log;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import pt.ubi.di.pdm.comunidadealerta.BuildConfig;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class SupabaseClient {

    private static final String TAG = "SupabaseClient";

    // Credenciais carregadas a partir de local.properties via BuildConfig (nunca hardcoded no repositório)
    public static final String SUPABASE_URL = BuildConfig.SUPABASE_URL;
    public static final String SUPABASE_ANON_KEY = BuildConfig.SUPABASE_ANON_KEY;

    private static Retrofit retrofit = null;

    public static SupabaseApi getApi() {
        if (retrofit == null) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);

            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(chain -> {
                        Request original = chain.request();
                        Request.Builder builder = original.newBuilder();
                        if (SUPABASE_ANON_KEY != null && !SUPABASE_ANON_KEY.isEmpty()) {
                            builder.header("apikey", SUPABASE_ANON_KEY);
                            // Chaves novas (sb_publishable_...) não são JWTs e não devem ir no header Authorization: Bearer
                            if (SUPABASE_ANON_KEY.startsWith("eyJ")) {
                                builder.header("Authorization", "Bearer " + SUPABASE_ANON_KEY);
                            }
                        }
                        return chain.proceed(builder.build());
                    })
                    .addInterceptor(logging)
                    .build();

            String baseUrl;
            if (SUPABASE_URL == null || SUPABASE_URL.trim().isEmpty()) {
                Log.e(TAG, "SUPABASE_URL não configurado em local.properties! Consulta o README.md.");
                baseUrl = "https://localhost/";
            } else {
                baseUrl = SUPABASE_URL.endsWith("/") ? SUPABASE_URL : SUPABASE_URL + "/";
            }

            retrofit = new Retrofit.Builder()
                    .baseUrl(baseUrl)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit.create(SupabaseApi.class);
    }
}
