package pt.ubi.di.pdm.comunidadealerta.data.local;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface VoteDao {

    @Query("SELECT * FROM votes WHERE userId = :userId AND occurrenceId = :occurrenceId LIMIT 1")
    VoteEntity getVote(String userId, String occurrenceId);

    @Query("SELECT * FROM votes WHERE userId = :userId")
    List<VoteEntity> getUserVotes(String userId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(VoteEntity vote);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<VoteEntity> votes);

    @Delete
    void delete(VoteEntity vote);

    @Query("DELETE FROM votes WHERE userId = :userId AND occurrenceId = :occurrenceId")
    void deleteVote(String userId, String occurrenceId);

    @Query("DELETE FROM votes WHERE occurrenceId = :occurrenceId")
    void deleteVotesForOccurrence(String occurrenceId);

    @Query("DELETE FROM votes WHERE userId = :userId")
    void deleteVotesForUser(String userId);
}
