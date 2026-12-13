package pt.ubi.di.pdm.comunidadealerta.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface CommentDao {

    @Query("SELECT * FROM comments WHERE occurrenceId = :occurrenceId ORDER BY timestamp DESC")
    List<CommentEntity> getCommentsForOccurrence(String occurrenceId);

    @Query("SELECT * FROM comments WHERE isSynced = 0")
    List<CommentEntity> getUnsyncedComments();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(CommentEntity comment);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<CommentEntity> comments);

    @Query("DELETE FROM comments WHERE occurrenceId = :occurrenceId")
    void deleteCommentsForOccurrence(String occurrenceId);
}
