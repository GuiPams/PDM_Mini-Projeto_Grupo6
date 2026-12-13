package pt.ubi.di.pdm.comunidadealerta.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {OccurrenceEntity.class, CommentEntity.class, VoteEntity.class, UserEntity.class}, version = 5, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "comunidade_alerta_db";
    private static volatile AppDatabase INSTANCE;

    public abstract OccurrenceDao occurrenceDao();
    public abstract CommentDao commentDao();
    public abstract VoteDao voteDao();
    public abstract UserDao userDao();

    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AppDatabase.class,
                            DATABASE_NAME
                    ).allowMainThreadQueries() // Para PDM / protótipo simples
                     .fallbackToDestructiveMigration()
                     .build();
                }
            }
        }
        return INSTANCE;
    }
}
