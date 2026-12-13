package pt.ubi.di.pdm.comunidadealerta.data.local;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface OccurrenceDao {

    @Query("SELECT * FROM occurrences ORDER BY timestamp DESC")
    List<OccurrenceEntity> getAllOccurrences();

    @Query("SELECT * FROM occurrences WHERE category = :category ORDER BY timestamp DESC")
    List<OccurrenceEntity> getOccurrencesByCategory(String category);

    @Query("SELECT * FROM occurrences WHERE id = :id LIMIT 1")
    OccurrenceEntity getOccurrenceById(String id);

    @Query("SELECT * FROM occurrences WHERE isSynced = 0 ORDER BY timestamp DESC")
    List<OccurrenceEntity> getUnsyncedOccurrences();

    @Query("SELECT * FROM occurrences WHERE authorId = :authorId ORDER BY timestamp DESC")
    List<OccurrenceEntity> getOccurrencesByAuthor(String authorId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(OccurrenceEntity occurrence);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<OccurrenceEntity> occurrences);

    @Update
    void update(OccurrenceEntity occurrence);

    @Delete
    void delete(OccurrenceEntity occurrence);
}
