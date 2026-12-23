package ru.dikora.app.data.journal;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.collection.ArrayMap;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.room.util.RelationUtil;
import androidx.room.util.StringUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Double;
import java.lang.Exception;
import java.lang.Integer;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.StringBuilder;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class JournalDao_Impl implements JournalDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<OutingEntity> __insertionAdapterOfOutingEntity;

  private final JournalConverters __journalConverters = new JournalConverters();

  private final EntityInsertionAdapter<JournalEventEntity> __insertionAdapterOfJournalEventEntity;

  private final EntityInsertionAdapter<JournalPhotoEntity> __insertionAdapterOfJournalPhotoEntity;

  private final EntityInsertionAdapter<OutingEntity> __insertionAdapterOfOutingEntity_1;

  private final EntityInsertionAdapter<JournalEventEntity> __insertionAdapterOfJournalEventEntity_1;

  private final EntityInsertionAdapter<JournalPhotoEntity> __insertionAdapterOfJournalPhotoEntity_1;

  private final EntityDeletionOrUpdateAdapter<OutingEntity> __updateAdapterOfOutingEntity;

  private final EntityDeletionOrUpdateAdapter<JournalEventEntity> __updateAdapterOfJournalEventEntity;

  private final SharedSQLiteStatement __preparedStmtOfTransitionLegacyOpenOuting;

  private final SharedSQLiteStatement __preparedStmtOfDeleteOuting;

  private final SharedSQLiteStatement __preparedStmtOfDeleteEvent;

  private final SharedSQLiteStatement __preparedStmtOfDeleteAllPhotos;

  private final SharedSQLiteStatement __preparedStmtOfDeleteAllEvents;

  private final SharedSQLiteStatement __preparedStmtOfDeleteAllOutings;

  public JournalDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfOutingEntity = new EntityInsertionAdapter<OutingEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `journal_outings` (`id`,`kind`,`title`,`startedAt`,`place`,`note`,`status`,`pausedAt`,`completedAt`,`finalComment`,`updatedAt`,`openSlot`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final OutingEntity entity) {
        statement.bindString(1, entity.getId());
        final String _tmp = __journalConverters.outingKindToString(entity.getKind());
        statement.bindString(2, _tmp);
        statement.bindString(3, entity.getTitle());
        statement.bindLong(4, entity.getStartedAt());
        if (entity.getPlace() == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.getPlace());
        }
        if (entity.getNote() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getNote());
        }
        final String _tmp_1 = __journalConverters.outingStatusToString(entity.getStatus());
        statement.bindString(7, _tmp_1);
        if (entity.getPausedAt() == null) {
          statement.bindNull(8);
        } else {
          statement.bindLong(8, entity.getPausedAt());
        }
        if (entity.getCompletedAt() == null) {
          statement.bindNull(9);
        } else {
          statement.bindLong(9, entity.getCompletedAt());
        }
        if (entity.getFinalComment() == null) {
          statement.bindNull(10);
        } else {
          statement.bindString(10, entity.getFinalComment());
        }
        statement.bindLong(11, entity.getUpdatedAt());
        if (entity.getOpenSlot() == null) {
          statement.bindNull(12);
        } else {
          statement.bindString(12, entity.getOpenSlot());
        }
      }
    };
    this.__insertionAdapterOfJournalEventEntity = new EntityInsertionAdapter<JournalEventEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `journal_events` (`id`,`outingId`,`type`,`title`,`occurredAt`,`comment`,`fishSpecies`,`fishCount`,`fishWeight`,`fishLength`,`lure`,`tackle`,`animalSpecies`,`huntOutcome`,`placeName`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final JournalEventEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getOutingId());
        final String _tmp = __journalConverters.eventTypeToString(entity.getType());
        statement.bindString(3, _tmp);
        statement.bindString(4, entity.getTitle());
        statement.bindLong(5, entity.getOccurredAt());
        if (entity.getComment() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getComment());
        }
        if (entity.getFishSpecies() == null) {
          statement.bindNull(7);
        } else {
          statement.bindString(7, entity.getFishSpecies());
        }
        if (entity.getFishCount() == null) {
          statement.bindNull(8);
        } else {
          statement.bindLong(8, entity.getFishCount());
        }
        if (entity.getFishWeight() == null) {
          statement.bindNull(9);
        } else {
          statement.bindDouble(9, entity.getFishWeight());
        }
        if (entity.getFishLength() == null) {
          statement.bindNull(10);
        } else {
          statement.bindDouble(10, entity.getFishLength());
        }
        if (entity.getLure() == null) {
          statement.bindNull(11);
        } else {
          statement.bindString(11, entity.getLure());
        }
        if (entity.getTackle() == null) {
          statement.bindNull(12);
        } else {
          statement.bindString(12, entity.getTackle());
        }
        if (entity.getAnimalSpecies() == null) {
          statement.bindNull(13);
        } else {
          statement.bindString(13, entity.getAnimalSpecies());
        }
        final String _tmp_1 = __journalConverters.huntOutcomeToString(entity.getHuntOutcome());
        if (_tmp_1 == null) {
          statement.bindNull(14);
        } else {
          statement.bindString(14, _tmp_1);
        }
        if (entity.getPlaceName() == null) {
          statement.bindNull(15);
        } else {
          statement.bindString(15, entity.getPlaceName());
        }
      }
    };
    this.__insertionAdapterOfJournalPhotoEntity = new EntityInsertionAdapter<JournalPhotoEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `journal_photos` (`id`,`outingId`,`eventId`,`localFileName`,`mimeType`,`addedAt`) VALUES (?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final JournalPhotoEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getOutingId());
        if (entity.getEventId() == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.getEventId());
        }
        statement.bindString(4, entity.getLocalFileName());
        statement.bindString(5, entity.getMimeType());
        statement.bindLong(6, entity.getAddedAt());
      }
    };
    this.__insertionAdapterOfOutingEntity_1 = new EntityInsertionAdapter<OutingEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR IGNORE INTO `journal_outings` (`id`,`kind`,`title`,`startedAt`,`place`,`note`,`status`,`pausedAt`,`completedAt`,`finalComment`,`updatedAt`,`openSlot`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final OutingEntity entity) {
        statement.bindString(1, entity.getId());
        final String _tmp = __journalConverters.outingKindToString(entity.getKind());
        statement.bindString(2, _tmp);
        statement.bindString(3, entity.getTitle());
        statement.bindLong(4, entity.getStartedAt());
        if (entity.getPlace() == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.getPlace());
        }
        if (entity.getNote() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getNote());
        }
        final String _tmp_1 = __journalConverters.outingStatusToString(entity.getStatus());
        statement.bindString(7, _tmp_1);
        if (entity.getPausedAt() == null) {
          statement.bindNull(8);
        } else {
          statement.bindLong(8, entity.getPausedAt());
        }
        if (entity.getCompletedAt() == null) {
          statement.bindNull(9);
        } else {
          statement.bindLong(9, entity.getCompletedAt());
        }
        if (entity.getFinalComment() == null) {
          statement.bindNull(10);
        } else {
          statement.bindString(10, entity.getFinalComment());
        }
        statement.bindLong(11, entity.getUpdatedAt());
        if (entity.getOpenSlot() == null) {
          statement.bindNull(12);
        } else {
          statement.bindString(12, entity.getOpenSlot());
        }
      }
    };
    this.__insertionAdapterOfJournalEventEntity_1 = new EntityInsertionAdapter<JournalEventEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR IGNORE INTO `journal_events` (`id`,`outingId`,`type`,`title`,`occurredAt`,`comment`,`fishSpecies`,`fishCount`,`fishWeight`,`fishLength`,`lure`,`tackle`,`animalSpecies`,`huntOutcome`,`placeName`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final JournalEventEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getOutingId());
        final String _tmp = __journalConverters.eventTypeToString(entity.getType());
        statement.bindString(3, _tmp);
        statement.bindString(4, entity.getTitle());
        statement.bindLong(5, entity.getOccurredAt());
        if (entity.getComment() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getComment());
        }
        if (entity.getFishSpecies() == null) {
          statement.bindNull(7);
        } else {
          statement.bindString(7, entity.getFishSpecies());
        }
        if (entity.getFishCount() == null) {
          statement.bindNull(8);
        } else {
          statement.bindLong(8, entity.getFishCount());
        }
        if (entity.getFishWeight() == null) {
          statement.bindNull(9);
        } else {
          statement.bindDouble(9, entity.getFishWeight());
        }
        if (entity.getFishLength() == null) {
          statement.bindNull(10);
        } else {
          statement.bindDouble(10, entity.getFishLength());
        }
        if (entity.getLure() == null) {
          statement.bindNull(11);
        } else {
          statement.bindString(11, entity.getLure());
        }
        if (entity.getTackle() == null) {
          statement.bindNull(12);
        } else {
          statement.bindString(12, entity.getTackle());
        }
        if (entity.getAnimalSpecies() == null) {
          statement.bindNull(13);
        } else {
          statement.bindString(13, entity.getAnimalSpecies());
        }
        final String _tmp_1 = __journalConverters.huntOutcomeToString(entity.getHuntOutcome());
        if (_tmp_1 == null) {
          statement.bindNull(14);
        } else {
          statement.bindString(14, _tmp_1);
        }
        if (entity.getPlaceName() == null) {
          statement.bindNull(15);
        } else {
          statement.bindString(15, entity.getPlaceName());
        }
      }
    };
    this.__insertionAdapterOfJournalPhotoEntity_1 = new EntityInsertionAdapter<JournalPhotoEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR IGNORE INTO `journal_photos` (`id`,`outingId`,`eventId`,`localFileName`,`mimeType`,`addedAt`) VALUES (?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final JournalPhotoEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getOutingId());
        if (entity.getEventId() == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.getEventId());
        }
        statement.bindString(4, entity.getLocalFileName());
        statement.bindString(5, entity.getMimeType());
        statement.bindLong(6, entity.getAddedAt());
      }
    };
    this.__updateAdapterOfOutingEntity = new EntityDeletionOrUpdateAdapter<OutingEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `journal_outings` SET `id` = ?,`kind` = ?,`title` = ?,`startedAt` = ?,`place` = ?,`note` = ?,`status` = ?,`pausedAt` = ?,`completedAt` = ?,`finalComment` = ?,`updatedAt` = ?,`openSlot` = ? WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final OutingEntity entity) {
        statement.bindString(1, entity.getId());
        final String _tmp = __journalConverters.outingKindToString(entity.getKind());
        statement.bindString(2, _tmp);
        statement.bindString(3, entity.getTitle());
        statement.bindLong(4, entity.getStartedAt());
        if (entity.getPlace() == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.getPlace());
        }
        if (entity.getNote() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getNote());
        }
        final String _tmp_1 = __journalConverters.outingStatusToString(entity.getStatus());
        statement.bindString(7, _tmp_1);
        if (entity.getPausedAt() == null) {
          statement.bindNull(8);
        } else {
          statement.bindLong(8, entity.getPausedAt());
        }
        if (entity.getCompletedAt() == null) {
          statement.bindNull(9);
        } else {
          statement.bindLong(9, entity.getCompletedAt());
        }
        if (entity.getFinalComment() == null) {
          statement.bindNull(10);
        } else {
          statement.bindString(10, entity.getFinalComment());
        }
        statement.bindLong(11, entity.getUpdatedAt());
        if (entity.getOpenSlot() == null) {
          statement.bindNull(12);
        } else {
          statement.bindString(12, entity.getOpenSlot());
        }
        statement.bindString(13, entity.getId());
      }
    };
    this.__updateAdapterOfJournalEventEntity = new EntityDeletionOrUpdateAdapter<JournalEventEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `journal_events` SET `id` = ?,`outingId` = ?,`type` = ?,`title` = ?,`occurredAt` = ?,`comment` = ?,`fishSpecies` = ?,`fishCount` = ?,`fishWeight` = ?,`fishLength` = ?,`lure` = ?,`tackle` = ?,`animalSpecies` = ?,`huntOutcome` = ?,`placeName` = ? WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final JournalEventEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getOutingId());
        final String _tmp = __journalConverters.eventTypeToString(entity.getType());
        statement.bindString(3, _tmp);
        statement.bindString(4, entity.getTitle());
        statement.bindLong(5, entity.getOccurredAt());
        if (entity.getComment() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getComment());
        }
        if (entity.getFishSpecies() == null) {
          statement.bindNull(7);
        } else {
          statement.bindString(7, entity.getFishSpecies());
        }
        if (entity.getFishCount() == null) {
          statement.bindNull(8);
        } else {
          statement.bindLong(8, entity.getFishCount());
        }
        if (entity.getFishWeight() == null) {
          statement.bindNull(9);
        } else {
          statement.bindDouble(9, entity.getFishWeight());
        }
        if (entity.getFishLength() == null) {
          statement.bindNull(10);
        } else {
          statement.bindDouble(10, entity.getFishLength());
        }
        if (entity.getLure() == null) {
          statement.bindNull(11);
        } else {
          statement.bindString(11, entity.getLure());
        }
        if (entity.getTackle() == null) {
          statement.bindNull(12);
        } else {
          statement.bindString(12, entity.getTackle());
        }
        if (entity.getAnimalSpecies() == null) {
          statement.bindNull(13);
        } else {
          statement.bindString(13, entity.getAnimalSpecies());
        }
        final String _tmp_1 = __journalConverters.huntOutcomeToString(entity.getHuntOutcome());
        if (_tmp_1 == null) {
          statement.bindNull(14);
        } else {
          statement.bindString(14, _tmp_1);
        }
        if (entity.getPlaceName() == null) {
          statement.bindNull(15);
        } else {
          statement.bindString(15, entity.getPlaceName());
        }
        statement.bindString(16, entity.getId());
      }
    };
    this.__preparedStmtOfTransitionLegacyOpenOuting = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "\n"
                + "        UPDATE journal_outings\n"
                + "        SET status = ?, pausedAt = ?, updatedAt = ?, openSlot = 'OPEN'\n"
                + "        WHERE id = ? AND status = ? AND updatedAt = ? AND openSlot IS NULL\n"
                + "          AND NOT EXISTS (\n"
                + "              SELECT 1 FROM journal_outings AS other\n"
                + "              WHERE other.id <> ? AND (other.status IN ('ACTIVE', 'PAUSED') OR other.openSlot = 'OPEN')\n"
                + "          )\n"
                + "    ";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteOuting = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM journal_outings WHERE id = ?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteEvent = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM journal_events WHERE id = ?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteAllPhotos = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM journal_photos";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteAllEvents = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM journal_events";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteAllOutings = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM journal_outings";
        return _query;
      }
    };
  }

  @Override
  public Object insertOuting(final OutingEntity outing,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfOutingEntity.insert(outing);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertEvent(final JournalEventEntity event,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfJournalEventEntity.insert(event);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertPhotos(final List<JournalPhotoEntity> photos,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfJournalPhotoEntity.insert(photos);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertOutings(final List<OutingEntity> outings,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfOutingEntity_1.insert(outings);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertEvents(final List<JournalEventEntity> events,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfJournalEventEntity_1.insert(events);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertPhotosOrIgnore(final List<JournalPhotoEntity> photos,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfJournalPhotoEntity_1.insert(photos);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object updateOuting(final OutingEntity outing,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfOutingEntity.handle(outing);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object updateEvent(final JournalEventEntity event,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfJournalEventEntity.handle(event);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object transitionLegacyOpenOuting(final String id, final OutingStatus expectedStatus,
      final long oldUpdatedAt, final OutingStatus targetStatus, final Long pausedAt,
      final long nextUpdatedAt, final Continuation<? super Integer> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfTransitionLegacyOpenOuting.acquire();
        int _argIndex = 1;
        final String _tmp = __journalConverters.outingStatusToString(targetStatus);
        _stmt.bindString(_argIndex, _tmp);
        _argIndex = 2;
        if (pausedAt == null) {
          _stmt.bindNull(_argIndex);
        } else {
          _stmt.bindLong(_argIndex, pausedAt);
        }
        _argIndex = 3;
        _stmt.bindLong(_argIndex, nextUpdatedAt);
        _argIndex = 4;
        _stmt.bindString(_argIndex, id);
        _argIndex = 5;
        final String _tmp_1 = __journalConverters.outingStatusToString(expectedStatus);
        _stmt.bindString(_argIndex, _tmp_1);
        _argIndex = 6;
        _stmt.bindLong(_argIndex, oldUpdatedAt);
        _argIndex = 7;
        _stmt.bindString(_argIndex, id);
        try {
          __db.beginTransaction();
          try {
            final Integer _result = _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return _result;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfTransitionLegacyOpenOuting.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteOuting(final String id, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteOuting.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, id);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteOuting.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteEvent(final String id, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteEvent.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, id);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteEvent.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteAllPhotos(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteAllPhotos.acquire();
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteAllPhotos.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteAllEvents(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteAllEvents.acquire();
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteAllEvents.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteAllOutings(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteAllOutings.acquire();
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteAllOutings.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<OutingEntity>> observeOutings() {
    final String _sql = "SELECT * FROM journal_outings ORDER BY startedAt DESC, id ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"journal_outings"}, new Callable<List<OutingEntity>>() {
      @Override
      @NonNull
      public List<OutingEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfKind = CursorUtil.getColumnIndexOrThrow(_cursor, "kind");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfStartedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "startedAt");
          final int _cursorIndexOfPlace = CursorUtil.getColumnIndexOrThrow(_cursor, "place");
          final int _cursorIndexOfNote = CursorUtil.getColumnIndexOrThrow(_cursor, "note");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfPausedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "pausedAt");
          final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
          final int _cursorIndexOfFinalComment = CursorUtil.getColumnIndexOrThrow(_cursor, "finalComment");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfOpenSlot = CursorUtil.getColumnIndexOrThrow(_cursor, "openSlot");
          final List<OutingEntity> _result = new ArrayList<OutingEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final OutingEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final OutingKind _tmpKind;
            final String _tmp;
            _tmp = _cursor.getString(_cursorIndexOfKind);
            _tmpKind = __journalConverters.stringToOutingKind(_tmp);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final long _tmpStartedAt;
            _tmpStartedAt = _cursor.getLong(_cursorIndexOfStartedAt);
            final String _tmpPlace;
            if (_cursor.isNull(_cursorIndexOfPlace)) {
              _tmpPlace = null;
            } else {
              _tmpPlace = _cursor.getString(_cursorIndexOfPlace);
            }
            final String _tmpNote;
            if (_cursor.isNull(_cursorIndexOfNote)) {
              _tmpNote = null;
            } else {
              _tmpNote = _cursor.getString(_cursorIndexOfNote);
            }
            final OutingStatus _tmpStatus;
            final String _tmp_1;
            _tmp_1 = _cursor.getString(_cursorIndexOfStatus);
            _tmpStatus = __journalConverters.stringToOutingStatus(_tmp_1);
            final Long _tmpPausedAt;
            if (_cursor.isNull(_cursorIndexOfPausedAt)) {
              _tmpPausedAt = null;
            } else {
              _tmpPausedAt = _cursor.getLong(_cursorIndexOfPausedAt);
            }
            final Long _tmpCompletedAt;
            if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
              _tmpCompletedAt = null;
            } else {
              _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
            }
            final String _tmpFinalComment;
            if (_cursor.isNull(_cursorIndexOfFinalComment)) {
              _tmpFinalComment = null;
            } else {
              _tmpFinalComment = _cursor.getString(_cursorIndexOfFinalComment);
            }
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final String _tmpOpenSlot;
            if (_cursor.isNull(_cursorIndexOfOpenSlot)) {
              _tmpOpenSlot = null;
            } else {
              _tmpOpenSlot = _cursor.getString(_cursorIndexOfOpenSlot);
            }
            _item = new OutingEntity(_tmpId,_tmpKind,_tmpTitle,_tmpStartedAt,_tmpPlace,_tmpNote,_tmpStatus,_tmpPausedAt,_tmpCompletedAt,_tmpFinalComment,_tmpUpdatedAt,_tmpOpenSlot);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getAllOutingsForBackup(final Continuation<? super List<OutingEntity>> $completion) {
    final String _sql = "SELECT * FROM journal_outings ORDER BY startedAt DESC, id ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<OutingEntity>>() {
      @Override
      @NonNull
      public List<OutingEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfKind = CursorUtil.getColumnIndexOrThrow(_cursor, "kind");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfStartedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "startedAt");
          final int _cursorIndexOfPlace = CursorUtil.getColumnIndexOrThrow(_cursor, "place");
          final int _cursorIndexOfNote = CursorUtil.getColumnIndexOrThrow(_cursor, "note");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfPausedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "pausedAt");
          final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
          final int _cursorIndexOfFinalComment = CursorUtil.getColumnIndexOrThrow(_cursor, "finalComment");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfOpenSlot = CursorUtil.getColumnIndexOrThrow(_cursor, "openSlot");
          final List<OutingEntity> _result = new ArrayList<OutingEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final OutingEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final OutingKind _tmpKind;
            final String _tmp;
            _tmp = _cursor.getString(_cursorIndexOfKind);
            _tmpKind = __journalConverters.stringToOutingKind(_tmp);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final long _tmpStartedAt;
            _tmpStartedAt = _cursor.getLong(_cursorIndexOfStartedAt);
            final String _tmpPlace;
            if (_cursor.isNull(_cursorIndexOfPlace)) {
              _tmpPlace = null;
            } else {
              _tmpPlace = _cursor.getString(_cursorIndexOfPlace);
            }
            final String _tmpNote;
            if (_cursor.isNull(_cursorIndexOfNote)) {
              _tmpNote = null;
            } else {
              _tmpNote = _cursor.getString(_cursorIndexOfNote);
            }
            final OutingStatus _tmpStatus;
            final String _tmp_1;
            _tmp_1 = _cursor.getString(_cursorIndexOfStatus);
            _tmpStatus = __journalConverters.stringToOutingStatus(_tmp_1);
            final Long _tmpPausedAt;
            if (_cursor.isNull(_cursorIndexOfPausedAt)) {
              _tmpPausedAt = null;
            } else {
              _tmpPausedAt = _cursor.getLong(_cursorIndexOfPausedAt);
            }
            final Long _tmpCompletedAt;
            if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
              _tmpCompletedAt = null;
            } else {
              _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
            }
            final String _tmpFinalComment;
            if (_cursor.isNull(_cursorIndexOfFinalComment)) {
              _tmpFinalComment = null;
            } else {
              _tmpFinalComment = _cursor.getString(_cursorIndexOfFinalComment);
            }
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final String _tmpOpenSlot;
            if (_cursor.isNull(_cursorIndexOfOpenSlot)) {
              _tmpOpenSlot = null;
            } else {
              _tmpOpenSlot = _cursor.getString(_cursorIndexOfOpenSlot);
            }
            _item = new OutingEntity(_tmpId,_tmpKind,_tmpTitle,_tmpStartedAt,_tmpPlace,_tmpNote,_tmpStatus,_tmpPausedAt,_tmpCompletedAt,_tmpFinalComment,_tmpUpdatedAt,_tmpOpenSlot);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getAllEventsForBackup(
      final Continuation<? super List<JournalEventEntity>> $completion) {
    final String _sql = "SELECT * FROM journal_events ORDER BY occurredAt ASC, id ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<JournalEventEntity>>() {
      @Override
      @NonNull
      public List<JournalEventEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfOutingId = CursorUtil.getColumnIndexOrThrow(_cursor, "outingId");
          final int _cursorIndexOfType = CursorUtil.getColumnIndexOrThrow(_cursor, "type");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfOccurredAt = CursorUtil.getColumnIndexOrThrow(_cursor, "occurredAt");
          final int _cursorIndexOfComment = CursorUtil.getColumnIndexOrThrow(_cursor, "comment");
          final int _cursorIndexOfFishSpecies = CursorUtil.getColumnIndexOrThrow(_cursor, "fishSpecies");
          final int _cursorIndexOfFishCount = CursorUtil.getColumnIndexOrThrow(_cursor, "fishCount");
          final int _cursorIndexOfFishWeight = CursorUtil.getColumnIndexOrThrow(_cursor, "fishWeight");
          final int _cursorIndexOfFishLength = CursorUtil.getColumnIndexOrThrow(_cursor, "fishLength");
          final int _cursorIndexOfLure = CursorUtil.getColumnIndexOrThrow(_cursor, "lure");
          final int _cursorIndexOfTackle = CursorUtil.getColumnIndexOrThrow(_cursor, "tackle");
          final int _cursorIndexOfAnimalSpecies = CursorUtil.getColumnIndexOrThrow(_cursor, "animalSpecies");
          final int _cursorIndexOfHuntOutcome = CursorUtil.getColumnIndexOrThrow(_cursor, "huntOutcome");
          final int _cursorIndexOfPlaceName = CursorUtil.getColumnIndexOrThrow(_cursor, "placeName");
          final List<JournalEventEntity> _result = new ArrayList<JournalEventEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final JournalEventEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpOutingId;
            _tmpOutingId = _cursor.getString(_cursorIndexOfOutingId);
            final JournalEventType _tmpType;
            final String _tmp;
            _tmp = _cursor.getString(_cursorIndexOfType);
            _tmpType = __journalConverters.stringToEventType(_tmp);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final long _tmpOccurredAt;
            _tmpOccurredAt = _cursor.getLong(_cursorIndexOfOccurredAt);
            final String _tmpComment;
            if (_cursor.isNull(_cursorIndexOfComment)) {
              _tmpComment = null;
            } else {
              _tmpComment = _cursor.getString(_cursorIndexOfComment);
            }
            final String _tmpFishSpecies;
            if (_cursor.isNull(_cursorIndexOfFishSpecies)) {
              _tmpFishSpecies = null;
            } else {
              _tmpFishSpecies = _cursor.getString(_cursorIndexOfFishSpecies);
            }
            final Integer _tmpFishCount;
            if (_cursor.isNull(_cursorIndexOfFishCount)) {
              _tmpFishCount = null;
            } else {
              _tmpFishCount = _cursor.getInt(_cursorIndexOfFishCount);
            }
            final Double _tmpFishWeight;
            if (_cursor.isNull(_cursorIndexOfFishWeight)) {
              _tmpFishWeight = null;
            } else {
              _tmpFishWeight = _cursor.getDouble(_cursorIndexOfFishWeight);
            }
            final Double _tmpFishLength;
            if (_cursor.isNull(_cursorIndexOfFishLength)) {
              _tmpFishLength = null;
            } else {
              _tmpFishLength = _cursor.getDouble(_cursorIndexOfFishLength);
            }
            final String _tmpLure;
            if (_cursor.isNull(_cursorIndexOfLure)) {
              _tmpLure = null;
            } else {
              _tmpLure = _cursor.getString(_cursorIndexOfLure);
            }
            final String _tmpTackle;
            if (_cursor.isNull(_cursorIndexOfTackle)) {
              _tmpTackle = null;
            } else {
              _tmpTackle = _cursor.getString(_cursorIndexOfTackle);
            }
            final String _tmpAnimalSpecies;
            if (_cursor.isNull(_cursorIndexOfAnimalSpecies)) {
              _tmpAnimalSpecies = null;
            } else {
              _tmpAnimalSpecies = _cursor.getString(_cursorIndexOfAnimalSpecies);
            }
            final HuntOutcome _tmpHuntOutcome;
            final String _tmp_1;
            if (_cursor.isNull(_cursorIndexOfHuntOutcome)) {
              _tmp_1 = null;
            } else {
              _tmp_1 = _cursor.getString(_cursorIndexOfHuntOutcome);
            }
            _tmpHuntOutcome = __journalConverters.stringToHuntOutcome(_tmp_1);
            final String _tmpPlaceName;
            if (_cursor.isNull(_cursorIndexOfPlaceName)) {
              _tmpPlaceName = null;
            } else {
              _tmpPlaceName = _cursor.getString(_cursorIndexOfPlaceName);
            }
            _item = new JournalEventEntity(_tmpId,_tmpOutingId,_tmpType,_tmpTitle,_tmpOccurredAt,_tmpComment,_tmpFishSpecies,_tmpFishCount,_tmpFishWeight,_tmpFishLength,_tmpLure,_tmpTackle,_tmpAnimalSpecies,_tmpHuntOutcome,_tmpPlaceName);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getAllPhotosForBackup(
      final Continuation<? super List<JournalPhotoEntity>> $completion) {
    final String _sql = "SELECT * FROM journal_photos ORDER BY addedAt ASC, id ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<JournalPhotoEntity>>() {
      @Override
      @NonNull
      public List<JournalPhotoEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfOutingId = CursorUtil.getColumnIndexOrThrow(_cursor, "outingId");
          final int _cursorIndexOfEventId = CursorUtil.getColumnIndexOrThrow(_cursor, "eventId");
          final int _cursorIndexOfLocalFileName = CursorUtil.getColumnIndexOrThrow(_cursor, "localFileName");
          final int _cursorIndexOfMimeType = CursorUtil.getColumnIndexOrThrow(_cursor, "mimeType");
          final int _cursorIndexOfAddedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "addedAt");
          final List<JournalPhotoEntity> _result = new ArrayList<JournalPhotoEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final JournalPhotoEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpOutingId;
            _tmpOutingId = _cursor.getString(_cursorIndexOfOutingId);
            final String _tmpEventId;
            if (_cursor.isNull(_cursorIndexOfEventId)) {
              _tmpEventId = null;
            } else {
              _tmpEventId = _cursor.getString(_cursorIndexOfEventId);
            }
            final String _tmpLocalFileName;
            _tmpLocalFileName = _cursor.getString(_cursorIndexOfLocalFileName);
            final String _tmpMimeType;
            _tmpMimeType = _cursor.getString(_cursorIndexOfMimeType);
            final long _tmpAddedAt;
            _tmpAddedAt = _cursor.getLong(_cursorIndexOfAddedAt);
            _item = new JournalPhotoEntity(_tmpId,_tmpOutingId,_tmpEventId,_tmpLocalFileName,_tmpMimeType,_tmpAddedAt);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<OutingEntity> observeOpenOuting() {
    final String _sql = "SELECT * FROM journal_outings WHERE status IN ('ACTIVE', 'PAUSED') LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"journal_outings"}, new Callable<OutingEntity>() {
      @Override
      @Nullable
      public OutingEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfKind = CursorUtil.getColumnIndexOrThrow(_cursor, "kind");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfStartedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "startedAt");
          final int _cursorIndexOfPlace = CursorUtil.getColumnIndexOrThrow(_cursor, "place");
          final int _cursorIndexOfNote = CursorUtil.getColumnIndexOrThrow(_cursor, "note");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfPausedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "pausedAt");
          final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
          final int _cursorIndexOfFinalComment = CursorUtil.getColumnIndexOrThrow(_cursor, "finalComment");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfOpenSlot = CursorUtil.getColumnIndexOrThrow(_cursor, "openSlot");
          final OutingEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final OutingKind _tmpKind;
            final String _tmp;
            _tmp = _cursor.getString(_cursorIndexOfKind);
            _tmpKind = __journalConverters.stringToOutingKind(_tmp);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final long _tmpStartedAt;
            _tmpStartedAt = _cursor.getLong(_cursorIndexOfStartedAt);
            final String _tmpPlace;
            if (_cursor.isNull(_cursorIndexOfPlace)) {
              _tmpPlace = null;
            } else {
              _tmpPlace = _cursor.getString(_cursorIndexOfPlace);
            }
            final String _tmpNote;
            if (_cursor.isNull(_cursorIndexOfNote)) {
              _tmpNote = null;
            } else {
              _tmpNote = _cursor.getString(_cursorIndexOfNote);
            }
            final OutingStatus _tmpStatus;
            final String _tmp_1;
            _tmp_1 = _cursor.getString(_cursorIndexOfStatus);
            _tmpStatus = __journalConverters.stringToOutingStatus(_tmp_1);
            final Long _tmpPausedAt;
            if (_cursor.isNull(_cursorIndexOfPausedAt)) {
              _tmpPausedAt = null;
            } else {
              _tmpPausedAt = _cursor.getLong(_cursorIndexOfPausedAt);
            }
            final Long _tmpCompletedAt;
            if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
              _tmpCompletedAt = null;
            } else {
              _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
            }
            final String _tmpFinalComment;
            if (_cursor.isNull(_cursorIndexOfFinalComment)) {
              _tmpFinalComment = null;
            } else {
              _tmpFinalComment = _cursor.getString(_cursorIndexOfFinalComment);
            }
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final String _tmpOpenSlot;
            if (_cursor.isNull(_cursorIndexOfOpenSlot)) {
              _tmpOpenSlot = null;
            } else {
              _tmpOpenSlot = _cursor.getString(_cursorIndexOfOpenSlot);
            }
            _result = new OutingEntity(_tmpId,_tmpKind,_tmpTitle,_tmpStartedAt,_tmpPlace,_tmpNote,_tmpStatus,_tmpPausedAt,_tmpCompletedAt,_tmpFinalComment,_tmpUpdatedAt,_tmpOpenSlot);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getOpenOuting(final Continuation<? super OutingEntity> $completion) {
    final String _sql = "SELECT * FROM journal_outings WHERE status IN ('ACTIVE', 'PAUSED') LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<OutingEntity>() {
      @Override
      @Nullable
      public OutingEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfKind = CursorUtil.getColumnIndexOrThrow(_cursor, "kind");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfStartedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "startedAt");
          final int _cursorIndexOfPlace = CursorUtil.getColumnIndexOrThrow(_cursor, "place");
          final int _cursorIndexOfNote = CursorUtil.getColumnIndexOrThrow(_cursor, "note");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfPausedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "pausedAt");
          final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
          final int _cursorIndexOfFinalComment = CursorUtil.getColumnIndexOrThrow(_cursor, "finalComment");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfOpenSlot = CursorUtil.getColumnIndexOrThrow(_cursor, "openSlot");
          final OutingEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final OutingKind _tmpKind;
            final String _tmp;
            _tmp = _cursor.getString(_cursorIndexOfKind);
            _tmpKind = __journalConverters.stringToOutingKind(_tmp);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final long _tmpStartedAt;
            _tmpStartedAt = _cursor.getLong(_cursorIndexOfStartedAt);
            final String _tmpPlace;
            if (_cursor.isNull(_cursorIndexOfPlace)) {
              _tmpPlace = null;
            } else {
              _tmpPlace = _cursor.getString(_cursorIndexOfPlace);
            }
            final String _tmpNote;
            if (_cursor.isNull(_cursorIndexOfNote)) {
              _tmpNote = null;
            } else {
              _tmpNote = _cursor.getString(_cursorIndexOfNote);
            }
            final OutingStatus _tmpStatus;
            final String _tmp_1;
            _tmp_1 = _cursor.getString(_cursorIndexOfStatus);
            _tmpStatus = __journalConverters.stringToOutingStatus(_tmp_1);
            final Long _tmpPausedAt;
            if (_cursor.isNull(_cursorIndexOfPausedAt)) {
              _tmpPausedAt = null;
            } else {
              _tmpPausedAt = _cursor.getLong(_cursorIndexOfPausedAt);
            }
            final Long _tmpCompletedAt;
            if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
              _tmpCompletedAt = null;
            } else {
              _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
            }
            final String _tmpFinalComment;
            if (_cursor.isNull(_cursorIndexOfFinalComment)) {
              _tmpFinalComment = null;
            } else {
              _tmpFinalComment = _cursor.getString(_cursorIndexOfFinalComment);
            }
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final String _tmpOpenSlot;
            if (_cursor.isNull(_cursorIndexOfOpenSlot)) {
              _tmpOpenSlot = null;
            } else {
              _tmpOpenSlot = _cursor.getString(_cursorIndexOfOpenSlot);
            }
            _result = new OutingEntity(_tmpId,_tmpKind,_tmpTitle,_tmpStartedAt,_tmpPlace,_tmpNote,_tmpStatus,_tmpPausedAt,_tmpCompletedAt,_tmpFinalComment,_tmpUpdatedAt,_tmpOpenSlot);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getOuting(final String id, final Continuation<? super OutingEntity> $completion) {
    final String _sql = "SELECT * FROM journal_outings WHERE id = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, id);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<OutingEntity>() {
      @Override
      @Nullable
      public OutingEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfKind = CursorUtil.getColumnIndexOrThrow(_cursor, "kind");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfStartedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "startedAt");
          final int _cursorIndexOfPlace = CursorUtil.getColumnIndexOrThrow(_cursor, "place");
          final int _cursorIndexOfNote = CursorUtil.getColumnIndexOrThrow(_cursor, "note");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfPausedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "pausedAt");
          final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
          final int _cursorIndexOfFinalComment = CursorUtil.getColumnIndexOrThrow(_cursor, "finalComment");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfOpenSlot = CursorUtil.getColumnIndexOrThrow(_cursor, "openSlot");
          final OutingEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final OutingKind _tmpKind;
            final String _tmp;
            _tmp = _cursor.getString(_cursorIndexOfKind);
            _tmpKind = __journalConverters.stringToOutingKind(_tmp);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final long _tmpStartedAt;
            _tmpStartedAt = _cursor.getLong(_cursorIndexOfStartedAt);
            final String _tmpPlace;
            if (_cursor.isNull(_cursorIndexOfPlace)) {
              _tmpPlace = null;
            } else {
              _tmpPlace = _cursor.getString(_cursorIndexOfPlace);
            }
            final String _tmpNote;
            if (_cursor.isNull(_cursorIndexOfNote)) {
              _tmpNote = null;
            } else {
              _tmpNote = _cursor.getString(_cursorIndexOfNote);
            }
            final OutingStatus _tmpStatus;
            final String _tmp_1;
            _tmp_1 = _cursor.getString(_cursorIndexOfStatus);
            _tmpStatus = __journalConverters.stringToOutingStatus(_tmp_1);
            final Long _tmpPausedAt;
            if (_cursor.isNull(_cursorIndexOfPausedAt)) {
              _tmpPausedAt = null;
            } else {
              _tmpPausedAt = _cursor.getLong(_cursorIndexOfPausedAt);
            }
            final Long _tmpCompletedAt;
            if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
              _tmpCompletedAt = null;
            } else {
              _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
            }
            final String _tmpFinalComment;
            if (_cursor.isNull(_cursorIndexOfFinalComment)) {
              _tmpFinalComment = null;
            } else {
              _tmpFinalComment = _cursor.getString(_cursorIndexOfFinalComment);
            }
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final String _tmpOpenSlot;
            if (_cursor.isNull(_cursorIndexOfOpenSlot)) {
              _tmpOpenSlot = null;
            } else {
              _tmpOpenSlot = _cursor.getString(_cursorIndexOfOpenSlot);
            }
            _result = new OutingEntity(_tmpId,_tmpKind,_tmpTitle,_tmpStartedAt,_tmpPlace,_tmpNote,_tmpStatus,_tmpPausedAt,_tmpCompletedAt,_tmpFinalComment,_tmpUpdatedAt,_tmpOpenSlot);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<OutingEntity> observeOuting(final String id) {
    final String _sql = "SELECT * FROM journal_outings WHERE id = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, id);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"journal_outings"}, new Callable<OutingEntity>() {
      @Override
      @Nullable
      public OutingEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfKind = CursorUtil.getColumnIndexOrThrow(_cursor, "kind");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfStartedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "startedAt");
          final int _cursorIndexOfPlace = CursorUtil.getColumnIndexOrThrow(_cursor, "place");
          final int _cursorIndexOfNote = CursorUtil.getColumnIndexOrThrow(_cursor, "note");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfPausedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "pausedAt");
          final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
          final int _cursorIndexOfFinalComment = CursorUtil.getColumnIndexOrThrow(_cursor, "finalComment");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfOpenSlot = CursorUtil.getColumnIndexOrThrow(_cursor, "openSlot");
          final OutingEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final OutingKind _tmpKind;
            final String _tmp;
            _tmp = _cursor.getString(_cursorIndexOfKind);
            _tmpKind = __journalConverters.stringToOutingKind(_tmp);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final long _tmpStartedAt;
            _tmpStartedAt = _cursor.getLong(_cursorIndexOfStartedAt);
            final String _tmpPlace;
            if (_cursor.isNull(_cursorIndexOfPlace)) {
              _tmpPlace = null;
            } else {
              _tmpPlace = _cursor.getString(_cursorIndexOfPlace);
            }
            final String _tmpNote;
            if (_cursor.isNull(_cursorIndexOfNote)) {
              _tmpNote = null;
            } else {
              _tmpNote = _cursor.getString(_cursorIndexOfNote);
            }
            final OutingStatus _tmpStatus;
            final String _tmp_1;
            _tmp_1 = _cursor.getString(_cursorIndexOfStatus);
            _tmpStatus = __journalConverters.stringToOutingStatus(_tmp_1);
            final Long _tmpPausedAt;
            if (_cursor.isNull(_cursorIndexOfPausedAt)) {
              _tmpPausedAt = null;
            } else {
              _tmpPausedAt = _cursor.getLong(_cursorIndexOfPausedAt);
            }
            final Long _tmpCompletedAt;
            if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
              _tmpCompletedAt = null;
            } else {
              _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
            }
            final String _tmpFinalComment;
            if (_cursor.isNull(_cursorIndexOfFinalComment)) {
              _tmpFinalComment = null;
            } else {
              _tmpFinalComment = _cursor.getString(_cursorIndexOfFinalComment);
            }
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final String _tmpOpenSlot;
            if (_cursor.isNull(_cursorIndexOfOpenSlot)) {
              _tmpOpenSlot = null;
            } else {
              _tmpOpenSlot = _cursor.getString(_cursorIndexOfOpenSlot);
            }
            _result = new OutingEntity(_tmpId,_tmpKind,_tmpTitle,_tmpStartedAt,_tmpPlace,_tmpNote,_tmpStatus,_tmpPausedAt,_tmpCompletedAt,_tmpFinalComment,_tmpUpdatedAt,_tmpOpenSlot);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<OutingWithEvents> observeOutingWithEvents(final String id) {
    final String _sql = "SELECT * FROM journal_outings WHERE id = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, id);
    return CoroutinesRoom.createFlow(__db, true, new String[] {"journal_photos", "journal_events",
        "journal_outings"}, new Callable<OutingWithEvents>() {
      @Override
      @Nullable
      public OutingWithEvents call() throws Exception {
        __db.beginTransaction();
        try {
          final Cursor _cursor = DBUtil.query(__db, _statement, true, null);
          try {
            final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
            final int _cursorIndexOfKind = CursorUtil.getColumnIndexOrThrow(_cursor, "kind");
            final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
            final int _cursorIndexOfStartedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "startedAt");
            final int _cursorIndexOfPlace = CursorUtil.getColumnIndexOrThrow(_cursor, "place");
            final int _cursorIndexOfNote = CursorUtil.getColumnIndexOrThrow(_cursor, "note");
            final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
            final int _cursorIndexOfPausedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "pausedAt");
            final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
            final int _cursorIndexOfFinalComment = CursorUtil.getColumnIndexOrThrow(_cursor, "finalComment");
            final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
            final int _cursorIndexOfOpenSlot = CursorUtil.getColumnIndexOrThrow(_cursor, "openSlot");
            final ArrayMap<String, ArrayList<JournalEventWithPhotos>> _collectionEvents = new ArrayMap<String, ArrayList<JournalEventWithPhotos>>();
            while (_cursor.moveToNext()) {
              final String _tmpKey;
              _tmpKey = _cursor.getString(_cursorIndexOfId);
              if (!_collectionEvents.containsKey(_tmpKey)) {
                _collectionEvents.put(_tmpKey, new ArrayList<JournalEventWithPhotos>());
              }
            }
            _cursor.moveToPosition(-1);
            __fetchRelationshipjournalEventsAsruDikoraAppDataJournalJournalEventWithPhotos(_collectionEvents);
            final OutingWithEvents _result;
            if (_cursor.moveToFirst()) {
              final OutingEntity _tmpOuting;
              final String _tmpId;
              _tmpId = _cursor.getString(_cursorIndexOfId);
              final OutingKind _tmpKind;
              final String _tmp;
              _tmp = _cursor.getString(_cursorIndexOfKind);
              _tmpKind = __journalConverters.stringToOutingKind(_tmp);
              final String _tmpTitle;
              _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
              final long _tmpStartedAt;
              _tmpStartedAt = _cursor.getLong(_cursorIndexOfStartedAt);
              final String _tmpPlace;
              if (_cursor.isNull(_cursorIndexOfPlace)) {
                _tmpPlace = null;
              } else {
                _tmpPlace = _cursor.getString(_cursorIndexOfPlace);
              }
              final String _tmpNote;
              if (_cursor.isNull(_cursorIndexOfNote)) {
                _tmpNote = null;
              } else {
                _tmpNote = _cursor.getString(_cursorIndexOfNote);
              }
              final OutingStatus _tmpStatus;
              final String _tmp_1;
              _tmp_1 = _cursor.getString(_cursorIndexOfStatus);
              _tmpStatus = __journalConverters.stringToOutingStatus(_tmp_1);
              final Long _tmpPausedAt;
              if (_cursor.isNull(_cursorIndexOfPausedAt)) {
                _tmpPausedAt = null;
              } else {
                _tmpPausedAt = _cursor.getLong(_cursorIndexOfPausedAt);
              }
              final Long _tmpCompletedAt;
              if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
                _tmpCompletedAt = null;
              } else {
                _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
              }
              final String _tmpFinalComment;
              if (_cursor.isNull(_cursorIndexOfFinalComment)) {
                _tmpFinalComment = null;
              } else {
                _tmpFinalComment = _cursor.getString(_cursorIndexOfFinalComment);
              }
              final long _tmpUpdatedAt;
              _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
              final String _tmpOpenSlot;
              if (_cursor.isNull(_cursorIndexOfOpenSlot)) {
                _tmpOpenSlot = null;
              } else {
                _tmpOpenSlot = _cursor.getString(_cursorIndexOfOpenSlot);
              }
              _tmpOuting = new OutingEntity(_tmpId,_tmpKind,_tmpTitle,_tmpStartedAt,_tmpPlace,_tmpNote,_tmpStatus,_tmpPausedAt,_tmpCompletedAt,_tmpFinalComment,_tmpUpdatedAt,_tmpOpenSlot);
              final ArrayList<JournalEventWithPhotos> _tmpEventsCollection;
              final String _tmpKey_1;
              _tmpKey_1 = _cursor.getString(_cursorIndexOfId);
              _tmpEventsCollection = _collectionEvents.get(_tmpKey_1);
              _result = new OutingWithEvents(_tmpOuting,_tmpEventsCollection);
            } else {
              _result = null;
            }
            __db.setTransactionSuccessful();
            return _result;
          } finally {
            _cursor.close();
          }
        } finally {
          __db.endTransaction();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getOutingWithEventsForExport(final String id,
      final Continuation<? super OutingWithEvents> $completion) {
    final String _sql = "SELECT * FROM journal_outings WHERE id = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, id);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, true, _cancellationSignal, new Callable<OutingWithEvents>() {
      @Override
      @Nullable
      public OutingWithEvents call() throws Exception {
        __db.beginTransaction();
        try {
          final Cursor _cursor = DBUtil.query(__db, _statement, true, null);
          try {
            final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
            final int _cursorIndexOfKind = CursorUtil.getColumnIndexOrThrow(_cursor, "kind");
            final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
            final int _cursorIndexOfStartedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "startedAt");
            final int _cursorIndexOfPlace = CursorUtil.getColumnIndexOrThrow(_cursor, "place");
            final int _cursorIndexOfNote = CursorUtil.getColumnIndexOrThrow(_cursor, "note");
            final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
            final int _cursorIndexOfPausedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "pausedAt");
            final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
            final int _cursorIndexOfFinalComment = CursorUtil.getColumnIndexOrThrow(_cursor, "finalComment");
            final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
            final int _cursorIndexOfOpenSlot = CursorUtil.getColumnIndexOrThrow(_cursor, "openSlot");
            final ArrayMap<String, ArrayList<JournalEventWithPhotos>> _collectionEvents = new ArrayMap<String, ArrayList<JournalEventWithPhotos>>();
            while (_cursor.moveToNext()) {
              final String _tmpKey;
              _tmpKey = _cursor.getString(_cursorIndexOfId);
              if (!_collectionEvents.containsKey(_tmpKey)) {
                _collectionEvents.put(_tmpKey, new ArrayList<JournalEventWithPhotos>());
              }
            }
            _cursor.moveToPosition(-1);
            __fetchRelationshipjournalEventsAsruDikoraAppDataJournalJournalEventWithPhotos(_collectionEvents);
            final OutingWithEvents _result;
            if (_cursor.moveToFirst()) {
              final OutingEntity _tmpOuting;
              final String _tmpId;
              _tmpId = _cursor.getString(_cursorIndexOfId);
              final OutingKind _tmpKind;
              final String _tmp;
              _tmp = _cursor.getString(_cursorIndexOfKind);
              _tmpKind = __journalConverters.stringToOutingKind(_tmp);
              final String _tmpTitle;
              _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
              final long _tmpStartedAt;
              _tmpStartedAt = _cursor.getLong(_cursorIndexOfStartedAt);
              final String _tmpPlace;
              if (_cursor.isNull(_cursorIndexOfPlace)) {
                _tmpPlace = null;
              } else {
                _tmpPlace = _cursor.getString(_cursorIndexOfPlace);
              }
              final String _tmpNote;
              if (_cursor.isNull(_cursorIndexOfNote)) {
                _tmpNote = null;
              } else {
                _tmpNote = _cursor.getString(_cursorIndexOfNote);
              }
              final OutingStatus _tmpStatus;
              final String _tmp_1;
              _tmp_1 = _cursor.getString(_cursorIndexOfStatus);
              _tmpStatus = __journalConverters.stringToOutingStatus(_tmp_1);
              final Long _tmpPausedAt;
              if (_cursor.isNull(_cursorIndexOfPausedAt)) {
                _tmpPausedAt = null;
              } else {
                _tmpPausedAt = _cursor.getLong(_cursorIndexOfPausedAt);
              }
              final Long _tmpCompletedAt;
              if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
                _tmpCompletedAt = null;
              } else {
                _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
              }
              final String _tmpFinalComment;
              if (_cursor.isNull(_cursorIndexOfFinalComment)) {
                _tmpFinalComment = null;
              } else {
                _tmpFinalComment = _cursor.getString(_cursorIndexOfFinalComment);
              }
              final long _tmpUpdatedAt;
              _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
              final String _tmpOpenSlot;
              if (_cursor.isNull(_cursorIndexOfOpenSlot)) {
                _tmpOpenSlot = null;
              } else {
                _tmpOpenSlot = _cursor.getString(_cursorIndexOfOpenSlot);
              }
              _tmpOuting = new OutingEntity(_tmpId,_tmpKind,_tmpTitle,_tmpStartedAt,_tmpPlace,_tmpNote,_tmpStatus,_tmpPausedAt,_tmpCompletedAt,_tmpFinalComment,_tmpUpdatedAt,_tmpOpenSlot);
              final ArrayList<JournalEventWithPhotos> _tmpEventsCollection;
              final String _tmpKey_1;
              _tmpKey_1 = _cursor.getString(_cursorIndexOfId);
              _tmpEventsCollection = _collectionEvents.get(_tmpKey_1);
              _result = new OutingWithEvents(_tmpOuting,_tmpEventsCollection);
            } else {
              _result = null;
            }
            __db.setTransactionSuccessful();
            return _result;
          } finally {
            _cursor.close();
            _statement.release();
          }
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object getEvents(final String outingId,
      final Continuation<? super List<JournalEventEntity>> $completion) {
    final String _sql = "SELECT * FROM journal_events WHERE outingId = ? ORDER BY occurredAt DESC, id ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, outingId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<JournalEventEntity>>() {
      @Override
      @NonNull
      public List<JournalEventEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfOutingId = CursorUtil.getColumnIndexOrThrow(_cursor, "outingId");
          final int _cursorIndexOfType = CursorUtil.getColumnIndexOrThrow(_cursor, "type");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfOccurredAt = CursorUtil.getColumnIndexOrThrow(_cursor, "occurredAt");
          final int _cursorIndexOfComment = CursorUtil.getColumnIndexOrThrow(_cursor, "comment");
          final int _cursorIndexOfFishSpecies = CursorUtil.getColumnIndexOrThrow(_cursor, "fishSpecies");
          final int _cursorIndexOfFishCount = CursorUtil.getColumnIndexOrThrow(_cursor, "fishCount");
          final int _cursorIndexOfFishWeight = CursorUtil.getColumnIndexOrThrow(_cursor, "fishWeight");
          final int _cursorIndexOfFishLength = CursorUtil.getColumnIndexOrThrow(_cursor, "fishLength");
          final int _cursorIndexOfLure = CursorUtil.getColumnIndexOrThrow(_cursor, "lure");
          final int _cursorIndexOfTackle = CursorUtil.getColumnIndexOrThrow(_cursor, "tackle");
          final int _cursorIndexOfAnimalSpecies = CursorUtil.getColumnIndexOrThrow(_cursor, "animalSpecies");
          final int _cursorIndexOfHuntOutcome = CursorUtil.getColumnIndexOrThrow(_cursor, "huntOutcome");
          final int _cursorIndexOfPlaceName = CursorUtil.getColumnIndexOrThrow(_cursor, "placeName");
          final List<JournalEventEntity> _result = new ArrayList<JournalEventEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final JournalEventEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpOutingId;
            _tmpOutingId = _cursor.getString(_cursorIndexOfOutingId);
            final JournalEventType _tmpType;
            final String _tmp;
            _tmp = _cursor.getString(_cursorIndexOfType);
            _tmpType = __journalConverters.stringToEventType(_tmp);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final long _tmpOccurredAt;
            _tmpOccurredAt = _cursor.getLong(_cursorIndexOfOccurredAt);
            final String _tmpComment;
            if (_cursor.isNull(_cursorIndexOfComment)) {
              _tmpComment = null;
            } else {
              _tmpComment = _cursor.getString(_cursorIndexOfComment);
            }
            final String _tmpFishSpecies;
            if (_cursor.isNull(_cursorIndexOfFishSpecies)) {
              _tmpFishSpecies = null;
            } else {
              _tmpFishSpecies = _cursor.getString(_cursorIndexOfFishSpecies);
            }
            final Integer _tmpFishCount;
            if (_cursor.isNull(_cursorIndexOfFishCount)) {
              _tmpFishCount = null;
            } else {
              _tmpFishCount = _cursor.getInt(_cursorIndexOfFishCount);
            }
            final Double _tmpFishWeight;
            if (_cursor.isNull(_cursorIndexOfFishWeight)) {
              _tmpFishWeight = null;
            } else {
              _tmpFishWeight = _cursor.getDouble(_cursorIndexOfFishWeight);
            }
            final Double _tmpFishLength;
            if (_cursor.isNull(_cursorIndexOfFishLength)) {
              _tmpFishLength = null;
            } else {
              _tmpFishLength = _cursor.getDouble(_cursorIndexOfFishLength);
            }
            final String _tmpLure;
            if (_cursor.isNull(_cursorIndexOfLure)) {
              _tmpLure = null;
            } else {
              _tmpLure = _cursor.getString(_cursorIndexOfLure);
            }
            final String _tmpTackle;
            if (_cursor.isNull(_cursorIndexOfTackle)) {
              _tmpTackle = null;
            } else {
              _tmpTackle = _cursor.getString(_cursorIndexOfTackle);
            }
            final String _tmpAnimalSpecies;
            if (_cursor.isNull(_cursorIndexOfAnimalSpecies)) {
              _tmpAnimalSpecies = null;
            } else {
              _tmpAnimalSpecies = _cursor.getString(_cursorIndexOfAnimalSpecies);
            }
            final HuntOutcome _tmpHuntOutcome;
            final String _tmp_1;
            if (_cursor.isNull(_cursorIndexOfHuntOutcome)) {
              _tmp_1 = null;
            } else {
              _tmp_1 = _cursor.getString(_cursorIndexOfHuntOutcome);
            }
            _tmpHuntOutcome = __journalConverters.stringToHuntOutcome(_tmp_1);
            final String _tmpPlaceName;
            if (_cursor.isNull(_cursorIndexOfPlaceName)) {
              _tmpPlaceName = null;
            } else {
              _tmpPlaceName = _cursor.getString(_cursorIndexOfPlaceName);
            }
            _item = new JournalEventEntity(_tmpId,_tmpOutingId,_tmpType,_tmpTitle,_tmpOccurredAt,_tmpComment,_tmpFishSpecies,_tmpFishCount,_tmpFishWeight,_tmpFishLength,_tmpLure,_tmpTackle,_tmpAnimalSpecies,_tmpHuntOutcome,_tmpPlaceName);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getAllEventsForAnalytics(
      final Continuation<? super List<JournalEventEntity>> $completion) {
    final String _sql = "SELECT * FROM journal_events ORDER BY occurredAt ASC, id ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<JournalEventEntity>>() {
      @Override
      @NonNull
      public List<JournalEventEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfOutingId = CursorUtil.getColumnIndexOrThrow(_cursor, "outingId");
          final int _cursorIndexOfType = CursorUtil.getColumnIndexOrThrow(_cursor, "type");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfOccurredAt = CursorUtil.getColumnIndexOrThrow(_cursor, "occurredAt");
          final int _cursorIndexOfComment = CursorUtil.getColumnIndexOrThrow(_cursor, "comment");
          final int _cursorIndexOfFishSpecies = CursorUtil.getColumnIndexOrThrow(_cursor, "fishSpecies");
          final int _cursorIndexOfFishCount = CursorUtil.getColumnIndexOrThrow(_cursor, "fishCount");
          final int _cursorIndexOfFishWeight = CursorUtil.getColumnIndexOrThrow(_cursor, "fishWeight");
          final int _cursorIndexOfFishLength = CursorUtil.getColumnIndexOrThrow(_cursor, "fishLength");
          final int _cursorIndexOfLure = CursorUtil.getColumnIndexOrThrow(_cursor, "lure");
          final int _cursorIndexOfTackle = CursorUtil.getColumnIndexOrThrow(_cursor, "tackle");
          final int _cursorIndexOfAnimalSpecies = CursorUtil.getColumnIndexOrThrow(_cursor, "animalSpecies");
          final int _cursorIndexOfHuntOutcome = CursorUtil.getColumnIndexOrThrow(_cursor, "huntOutcome");
          final int _cursorIndexOfPlaceName = CursorUtil.getColumnIndexOrThrow(_cursor, "placeName");
          final List<JournalEventEntity> _result = new ArrayList<JournalEventEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final JournalEventEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpOutingId;
            _tmpOutingId = _cursor.getString(_cursorIndexOfOutingId);
            final JournalEventType _tmpType;
            final String _tmp;
            _tmp = _cursor.getString(_cursorIndexOfType);
            _tmpType = __journalConverters.stringToEventType(_tmp);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final long _tmpOccurredAt;
            _tmpOccurredAt = _cursor.getLong(_cursorIndexOfOccurredAt);
            final String _tmpComment;
            if (_cursor.isNull(_cursorIndexOfComment)) {
              _tmpComment = null;
            } else {
              _tmpComment = _cursor.getString(_cursorIndexOfComment);
            }
            final String _tmpFishSpecies;
            if (_cursor.isNull(_cursorIndexOfFishSpecies)) {
              _tmpFishSpecies = null;
            } else {
              _tmpFishSpecies = _cursor.getString(_cursorIndexOfFishSpecies);
            }
            final Integer _tmpFishCount;
            if (_cursor.isNull(_cursorIndexOfFishCount)) {
              _tmpFishCount = null;
            } else {
              _tmpFishCount = _cursor.getInt(_cursorIndexOfFishCount);
            }
            final Double _tmpFishWeight;
            if (_cursor.isNull(_cursorIndexOfFishWeight)) {
              _tmpFishWeight = null;
            } else {
              _tmpFishWeight = _cursor.getDouble(_cursorIndexOfFishWeight);
            }
            final Double _tmpFishLength;
            if (_cursor.isNull(_cursorIndexOfFishLength)) {
              _tmpFishLength = null;
            } else {
              _tmpFishLength = _cursor.getDouble(_cursorIndexOfFishLength);
            }
            final String _tmpLure;
            if (_cursor.isNull(_cursorIndexOfLure)) {
              _tmpLure = null;
            } else {
              _tmpLure = _cursor.getString(_cursorIndexOfLure);
            }
            final String _tmpTackle;
            if (_cursor.isNull(_cursorIndexOfTackle)) {
              _tmpTackle = null;
            } else {
              _tmpTackle = _cursor.getString(_cursorIndexOfTackle);
            }
            final String _tmpAnimalSpecies;
            if (_cursor.isNull(_cursorIndexOfAnimalSpecies)) {
              _tmpAnimalSpecies = null;
            } else {
              _tmpAnimalSpecies = _cursor.getString(_cursorIndexOfAnimalSpecies);
            }
            final HuntOutcome _tmpHuntOutcome;
            final String _tmp_1;
            if (_cursor.isNull(_cursorIndexOfHuntOutcome)) {
              _tmp_1 = null;
            } else {
              _tmp_1 = _cursor.getString(_cursorIndexOfHuntOutcome);
            }
            _tmpHuntOutcome = __journalConverters.stringToHuntOutcome(_tmp_1);
            final String _tmpPlaceName;
            if (_cursor.isNull(_cursorIndexOfPlaceName)) {
              _tmpPlaceName = null;
            } else {
              _tmpPlaceName = _cursor.getString(_cursorIndexOfPlaceName);
            }
            _item = new JournalEventEntity(_tmpId,_tmpOutingId,_tmpType,_tmpTitle,_tmpOccurredAt,_tmpComment,_tmpFishSpecies,_tmpFishCount,_tmpFishWeight,_tmpFishLength,_tmpLure,_tmpTackle,_tmpAnimalSpecies,_tmpHuntOutcome,_tmpPlaceName);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<JournalEventEntity>> observeAllEventsForAnalytics() {
    final String _sql = "SELECT * FROM journal_events ORDER BY occurredAt ASC, id ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"journal_events"}, new Callable<List<JournalEventEntity>>() {
      @Override
      @NonNull
      public List<JournalEventEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfOutingId = CursorUtil.getColumnIndexOrThrow(_cursor, "outingId");
          final int _cursorIndexOfType = CursorUtil.getColumnIndexOrThrow(_cursor, "type");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfOccurredAt = CursorUtil.getColumnIndexOrThrow(_cursor, "occurredAt");
          final int _cursorIndexOfComment = CursorUtil.getColumnIndexOrThrow(_cursor, "comment");
          final int _cursorIndexOfFishSpecies = CursorUtil.getColumnIndexOrThrow(_cursor, "fishSpecies");
          final int _cursorIndexOfFishCount = CursorUtil.getColumnIndexOrThrow(_cursor, "fishCount");
          final int _cursorIndexOfFishWeight = CursorUtil.getColumnIndexOrThrow(_cursor, "fishWeight");
          final int _cursorIndexOfFishLength = CursorUtil.getColumnIndexOrThrow(_cursor, "fishLength");
          final int _cursorIndexOfLure = CursorUtil.getColumnIndexOrThrow(_cursor, "lure");
          final int _cursorIndexOfTackle = CursorUtil.getColumnIndexOrThrow(_cursor, "tackle");
          final int _cursorIndexOfAnimalSpecies = CursorUtil.getColumnIndexOrThrow(_cursor, "animalSpecies");
          final int _cursorIndexOfHuntOutcome = CursorUtil.getColumnIndexOrThrow(_cursor, "huntOutcome");
          final int _cursorIndexOfPlaceName = CursorUtil.getColumnIndexOrThrow(_cursor, "placeName");
          final List<JournalEventEntity> _result = new ArrayList<JournalEventEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final JournalEventEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpOutingId;
            _tmpOutingId = _cursor.getString(_cursorIndexOfOutingId);
            final JournalEventType _tmpType;
            final String _tmp;
            _tmp = _cursor.getString(_cursorIndexOfType);
            _tmpType = __journalConverters.stringToEventType(_tmp);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final long _tmpOccurredAt;
            _tmpOccurredAt = _cursor.getLong(_cursorIndexOfOccurredAt);
            final String _tmpComment;
            if (_cursor.isNull(_cursorIndexOfComment)) {
              _tmpComment = null;
            } else {
              _tmpComment = _cursor.getString(_cursorIndexOfComment);
            }
            final String _tmpFishSpecies;
            if (_cursor.isNull(_cursorIndexOfFishSpecies)) {
              _tmpFishSpecies = null;
            } else {
              _tmpFishSpecies = _cursor.getString(_cursorIndexOfFishSpecies);
            }
            final Integer _tmpFishCount;
            if (_cursor.isNull(_cursorIndexOfFishCount)) {
              _tmpFishCount = null;
            } else {
              _tmpFishCount = _cursor.getInt(_cursorIndexOfFishCount);
            }
            final Double _tmpFishWeight;
            if (_cursor.isNull(_cursorIndexOfFishWeight)) {
              _tmpFishWeight = null;
            } else {
              _tmpFishWeight = _cursor.getDouble(_cursorIndexOfFishWeight);
            }
            final Double _tmpFishLength;
            if (_cursor.isNull(_cursorIndexOfFishLength)) {
              _tmpFishLength = null;
            } else {
              _tmpFishLength = _cursor.getDouble(_cursorIndexOfFishLength);
            }
            final String _tmpLure;
            if (_cursor.isNull(_cursorIndexOfLure)) {
              _tmpLure = null;
            } else {
              _tmpLure = _cursor.getString(_cursorIndexOfLure);
            }
            final String _tmpTackle;
            if (_cursor.isNull(_cursorIndexOfTackle)) {
              _tmpTackle = null;
            } else {
              _tmpTackle = _cursor.getString(_cursorIndexOfTackle);
            }
            final String _tmpAnimalSpecies;
            if (_cursor.isNull(_cursorIndexOfAnimalSpecies)) {
              _tmpAnimalSpecies = null;
            } else {
              _tmpAnimalSpecies = _cursor.getString(_cursorIndexOfAnimalSpecies);
            }
            final HuntOutcome _tmpHuntOutcome;
            final String _tmp_1;
            if (_cursor.isNull(_cursorIndexOfHuntOutcome)) {
              _tmp_1 = null;
            } else {
              _tmp_1 = _cursor.getString(_cursorIndexOfHuntOutcome);
            }
            _tmpHuntOutcome = __journalConverters.stringToHuntOutcome(_tmp_1);
            final String _tmpPlaceName;
            if (_cursor.isNull(_cursorIndexOfPlaceName)) {
              _tmpPlaceName = null;
            } else {
              _tmpPlaceName = _cursor.getString(_cursorIndexOfPlaceName);
            }
            _item = new JournalEventEntity(_tmpId,_tmpOutingId,_tmpType,_tmpTitle,_tmpOccurredAt,_tmpComment,_tmpFishSpecies,_tmpFishCount,_tmpFishWeight,_tmpFishLength,_tmpLure,_tmpTackle,_tmpAnimalSpecies,_tmpHuntOutcome,_tmpPlaceName);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getEvent(final String id,
      final Continuation<? super JournalEventEntity> $completion) {
    final String _sql = "SELECT * FROM journal_events WHERE id = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, id);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<JournalEventEntity>() {
      @Override
      @Nullable
      public JournalEventEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfOutingId = CursorUtil.getColumnIndexOrThrow(_cursor, "outingId");
          final int _cursorIndexOfType = CursorUtil.getColumnIndexOrThrow(_cursor, "type");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfOccurredAt = CursorUtil.getColumnIndexOrThrow(_cursor, "occurredAt");
          final int _cursorIndexOfComment = CursorUtil.getColumnIndexOrThrow(_cursor, "comment");
          final int _cursorIndexOfFishSpecies = CursorUtil.getColumnIndexOrThrow(_cursor, "fishSpecies");
          final int _cursorIndexOfFishCount = CursorUtil.getColumnIndexOrThrow(_cursor, "fishCount");
          final int _cursorIndexOfFishWeight = CursorUtil.getColumnIndexOrThrow(_cursor, "fishWeight");
          final int _cursorIndexOfFishLength = CursorUtil.getColumnIndexOrThrow(_cursor, "fishLength");
          final int _cursorIndexOfLure = CursorUtil.getColumnIndexOrThrow(_cursor, "lure");
          final int _cursorIndexOfTackle = CursorUtil.getColumnIndexOrThrow(_cursor, "tackle");
          final int _cursorIndexOfAnimalSpecies = CursorUtil.getColumnIndexOrThrow(_cursor, "animalSpecies");
          final int _cursorIndexOfHuntOutcome = CursorUtil.getColumnIndexOrThrow(_cursor, "huntOutcome");
          final int _cursorIndexOfPlaceName = CursorUtil.getColumnIndexOrThrow(_cursor, "placeName");
          final JournalEventEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpOutingId;
            _tmpOutingId = _cursor.getString(_cursorIndexOfOutingId);
            final JournalEventType _tmpType;
            final String _tmp;
            _tmp = _cursor.getString(_cursorIndexOfType);
            _tmpType = __journalConverters.stringToEventType(_tmp);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final long _tmpOccurredAt;
            _tmpOccurredAt = _cursor.getLong(_cursorIndexOfOccurredAt);
            final String _tmpComment;
            if (_cursor.isNull(_cursorIndexOfComment)) {
              _tmpComment = null;
            } else {
              _tmpComment = _cursor.getString(_cursorIndexOfComment);
            }
            final String _tmpFishSpecies;
            if (_cursor.isNull(_cursorIndexOfFishSpecies)) {
              _tmpFishSpecies = null;
            } else {
              _tmpFishSpecies = _cursor.getString(_cursorIndexOfFishSpecies);
            }
            final Integer _tmpFishCount;
            if (_cursor.isNull(_cursorIndexOfFishCount)) {
              _tmpFishCount = null;
            } else {
              _tmpFishCount = _cursor.getInt(_cursorIndexOfFishCount);
            }
            final Double _tmpFishWeight;
            if (_cursor.isNull(_cursorIndexOfFishWeight)) {
              _tmpFishWeight = null;
            } else {
              _tmpFishWeight = _cursor.getDouble(_cursorIndexOfFishWeight);
            }
            final Double _tmpFishLength;
            if (_cursor.isNull(_cursorIndexOfFishLength)) {
              _tmpFishLength = null;
            } else {
              _tmpFishLength = _cursor.getDouble(_cursorIndexOfFishLength);
            }
            final String _tmpLure;
            if (_cursor.isNull(_cursorIndexOfLure)) {
              _tmpLure = null;
            } else {
              _tmpLure = _cursor.getString(_cursorIndexOfLure);
            }
            final String _tmpTackle;
            if (_cursor.isNull(_cursorIndexOfTackle)) {
              _tmpTackle = null;
            } else {
              _tmpTackle = _cursor.getString(_cursorIndexOfTackle);
            }
            final String _tmpAnimalSpecies;
            if (_cursor.isNull(_cursorIndexOfAnimalSpecies)) {
              _tmpAnimalSpecies = null;
            } else {
              _tmpAnimalSpecies = _cursor.getString(_cursorIndexOfAnimalSpecies);
            }
            final HuntOutcome _tmpHuntOutcome;
            final String _tmp_1;
            if (_cursor.isNull(_cursorIndexOfHuntOutcome)) {
              _tmp_1 = null;
            } else {
              _tmp_1 = _cursor.getString(_cursorIndexOfHuntOutcome);
            }
            _tmpHuntOutcome = __journalConverters.stringToHuntOutcome(_tmp_1);
            final String _tmpPlaceName;
            if (_cursor.isNull(_cursorIndexOfPlaceName)) {
              _tmpPlaceName = null;
            } else {
              _tmpPlaceName = _cursor.getString(_cursorIndexOfPlaceName);
            }
            _result = new JournalEventEntity(_tmpId,_tmpOutingId,_tmpType,_tmpTitle,_tmpOccurredAt,_tmpComment,_tmpFishSpecies,_tmpFishCount,_tmpFishWeight,_tmpFishLength,_tmpLure,_tmpTackle,_tmpAnimalSpecies,_tmpHuntOutcome,_tmpPlaceName);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object countPhotoReferences(final String name,
      final Continuation<? super Integer> $completion) {
    final String _sql = "SELECT COUNT(*) FROM journal_photos WHERE localFileName = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, name);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Integer _result;
          if (_cursor.moveToFirst()) {
            final int _tmp;
            _tmp = _cursor.getInt(0);
            _result = _tmp;
          } else {
            _result = 0;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getEventPhotos(final String eventId,
      final Continuation<? super List<JournalPhotoEntity>> $completion) {
    final String _sql = "SELECT * FROM journal_photos WHERE eventId = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, eventId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<JournalPhotoEntity>>() {
      @Override
      @NonNull
      public List<JournalPhotoEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfOutingId = CursorUtil.getColumnIndexOrThrow(_cursor, "outingId");
          final int _cursorIndexOfEventId = CursorUtil.getColumnIndexOrThrow(_cursor, "eventId");
          final int _cursorIndexOfLocalFileName = CursorUtil.getColumnIndexOrThrow(_cursor, "localFileName");
          final int _cursorIndexOfMimeType = CursorUtil.getColumnIndexOrThrow(_cursor, "mimeType");
          final int _cursorIndexOfAddedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "addedAt");
          final List<JournalPhotoEntity> _result = new ArrayList<JournalPhotoEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final JournalPhotoEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpOutingId;
            _tmpOutingId = _cursor.getString(_cursorIndexOfOutingId);
            final String _tmpEventId;
            if (_cursor.isNull(_cursorIndexOfEventId)) {
              _tmpEventId = null;
            } else {
              _tmpEventId = _cursor.getString(_cursorIndexOfEventId);
            }
            final String _tmpLocalFileName;
            _tmpLocalFileName = _cursor.getString(_cursorIndexOfLocalFileName);
            final String _tmpMimeType;
            _tmpMimeType = _cursor.getString(_cursorIndexOfMimeType);
            final long _tmpAddedAt;
            _tmpAddedAt = _cursor.getLong(_cursorIndexOfAddedAt);
            _item = new JournalPhotoEntity(_tmpId,_tmpOutingId,_tmpEventId,_tmpLocalFileName,_tmpMimeType,_tmpAddedAt);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getOutingPhotos(final String outingId,
      final Continuation<? super List<JournalPhotoEntity>> $completion) {
    final String _sql = "SELECT * FROM journal_photos WHERE outingId = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, outingId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<JournalPhotoEntity>>() {
      @Override
      @NonNull
      public List<JournalPhotoEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfOutingId = CursorUtil.getColumnIndexOrThrow(_cursor, "outingId");
          final int _cursorIndexOfEventId = CursorUtil.getColumnIndexOrThrow(_cursor, "eventId");
          final int _cursorIndexOfLocalFileName = CursorUtil.getColumnIndexOrThrow(_cursor, "localFileName");
          final int _cursorIndexOfMimeType = CursorUtil.getColumnIndexOrThrow(_cursor, "mimeType");
          final int _cursorIndexOfAddedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "addedAt");
          final List<JournalPhotoEntity> _result = new ArrayList<JournalPhotoEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final JournalPhotoEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpOutingId;
            _tmpOutingId = _cursor.getString(_cursorIndexOfOutingId);
            final String _tmpEventId;
            if (_cursor.isNull(_cursorIndexOfEventId)) {
              _tmpEventId = null;
            } else {
              _tmpEventId = _cursor.getString(_cursorIndexOfEventId);
            }
            final String _tmpLocalFileName;
            _tmpLocalFileName = _cursor.getString(_cursorIndexOfLocalFileName);
            final String _tmpMimeType;
            _tmpMimeType = _cursor.getString(_cursorIndexOfMimeType);
            final long _tmpAddedAt;
            _tmpAddedAt = _cursor.getLong(_cursorIndexOfAddedAt);
            _item = new JournalPhotoEntity(_tmpId,_tmpOutingId,_tmpEventId,_tmpLocalFileName,_tmpMimeType,_tmpAddedAt);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }

  private void __fetchRelationshipjournalPhotosAsruDikoraAppDataJournalJournalPhotoEntity(
      @NonNull final ArrayMap<String, ArrayList<JournalPhotoEntity>> _map) {
    final Set<String> __mapKeySet = _map.keySet();
    if (__mapKeySet.isEmpty()) {
      return;
    }
    if (_map.size() > RoomDatabase.MAX_BIND_PARAMETER_CNT) {
      RelationUtil.recursiveFetchArrayMap(_map, true, (map) -> {
        __fetchRelationshipjournalPhotosAsruDikoraAppDataJournalJournalPhotoEntity(map);
        return Unit.INSTANCE;
      });
      return;
    }
    final StringBuilder _stringBuilder = StringUtil.newStringBuilder();
    _stringBuilder.append("SELECT `id`,`outingId`,`eventId`,`localFileName`,`mimeType`,`addedAt` FROM `journal_photos` WHERE `eventId` IN (");
    final int _inputSize = __mapKeySet.size();
    StringUtil.appendPlaceholders(_stringBuilder, _inputSize);
    _stringBuilder.append(")");
    final String _sql = _stringBuilder.toString();
    final int _argCount = 0 + _inputSize;
    final RoomSQLiteQuery _stmt = RoomSQLiteQuery.acquire(_sql, _argCount);
    int _argIndex = 1;
    for (String _item : __mapKeySet) {
      _stmt.bindString(_argIndex, _item);
      _argIndex++;
    }
    final Cursor _cursor = DBUtil.query(__db, _stmt, false, null);
    try {
      final int _itemKeyIndex = CursorUtil.getColumnIndex(_cursor, "eventId");
      if (_itemKeyIndex == -1) {
        return;
      }
      final int _cursorIndexOfId = 0;
      final int _cursorIndexOfOutingId = 1;
      final int _cursorIndexOfEventId = 2;
      final int _cursorIndexOfLocalFileName = 3;
      final int _cursorIndexOfMimeType = 4;
      final int _cursorIndexOfAddedAt = 5;
      while (_cursor.moveToNext()) {
        final String _tmpKey;
        if (_cursor.isNull(_itemKeyIndex)) {
          _tmpKey = null;
        } else {
          _tmpKey = _cursor.getString(_itemKeyIndex);
        }
        if (_tmpKey != null) {
          final ArrayList<JournalPhotoEntity> _tmpRelation = _map.get(_tmpKey);
          if (_tmpRelation != null) {
            final JournalPhotoEntity _item_1;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpOutingId;
            _tmpOutingId = _cursor.getString(_cursorIndexOfOutingId);
            final String _tmpEventId;
            if (_cursor.isNull(_cursorIndexOfEventId)) {
              _tmpEventId = null;
            } else {
              _tmpEventId = _cursor.getString(_cursorIndexOfEventId);
            }
            final String _tmpLocalFileName;
            _tmpLocalFileName = _cursor.getString(_cursorIndexOfLocalFileName);
            final String _tmpMimeType;
            _tmpMimeType = _cursor.getString(_cursorIndexOfMimeType);
            final long _tmpAddedAt;
            _tmpAddedAt = _cursor.getLong(_cursorIndexOfAddedAt);
            _item_1 = new JournalPhotoEntity(_tmpId,_tmpOutingId,_tmpEventId,_tmpLocalFileName,_tmpMimeType,_tmpAddedAt);
            _tmpRelation.add(_item_1);
          }
        }
      }
    } finally {
      _cursor.close();
    }
  }

  private void __fetchRelationshipjournalEventsAsruDikoraAppDataJournalJournalEventWithPhotos(
      @NonNull final ArrayMap<String, ArrayList<JournalEventWithPhotos>> _map) {
    final Set<String> __mapKeySet = _map.keySet();
    if (__mapKeySet.isEmpty()) {
      return;
    }
    if (_map.size() > RoomDatabase.MAX_BIND_PARAMETER_CNT) {
      RelationUtil.recursiveFetchArrayMap(_map, true, (map) -> {
        __fetchRelationshipjournalEventsAsruDikoraAppDataJournalJournalEventWithPhotos(map);
        return Unit.INSTANCE;
      });
      return;
    }
    final StringBuilder _stringBuilder = StringUtil.newStringBuilder();
    _stringBuilder.append("SELECT `id`,`outingId`,`type`,`title`,`occurredAt`,`comment`,`fishSpecies`,`fishCount`,`fishWeight`,`fishLength`,`lure`,`tackle`,`animalSpecies`,`huntOutcome`,`placeName` FROM `journal_events` WHERE `outingId` IN (");
    final int _inputSize = __mapKeySet.size();
    StringUtil.appendPlaceholders(_stringBuilder, _inputSize);
    _stringBuilder.append(")");
    final String _sql = _stringBuilder.toString();
    final int _argCount = 0 + _inputSize;
    final RoomSQLiteQuery _stmt = RoomSQLiteQuery.acquire(_sql, _argCount);
    int _argIndex = 1;
    for (String _item : __mapKeySet) {
      _stmt.bindString(_argIndex, _item);
      _argIndex++;
    }
    final Cursor _cursor = DBUtil.query(__db, _stmt, true, null);
    try {
      final int _itemKeyIndex = CursorUtil.getColumnIndex(_cursor, "outingId");
      if (_itemKeyIndex == -1) {
        return;
      }
      final int _cursorIndexOfId = 0;
      final int _cursorIndexOfOutingId = 1;
      final int _cursorIndexOfType = 2;
      final int _cursorIndexOfTitle = 3;
      final int _cursorIndexOfOccurredAt = 4;
      final int _cursorIndexOfComment = 5;
      final int _cursorIndexOfFishSpecies = 6;
      final int _cursorIndexOfFishCount = 7;
      final int _cursorIndexOfFishWeight = 8;
      final int _cursorIndexOfFishLength = 9;
      final int _cursorIndexOfLure = 10;
      final int _cursorIndexOfTackle = 11;
      final int _cursorIndexOfAnimalSpecies = 12;
      final int _cursorIndexOfHuntOutcome = 13;
      final int _cursorIndexOfPlaceName = 14;
      final ArrayMap<String, ArrayList<JournalPhotoEntity>> _collectionPhotos = new ArrayMap<String, ArrayList<JournalPhotoEntity>>();
      while (_cursor.moveToNext()) {
        final String _tmpKey;
        _tmpKey = _cursor.getString(_cursorIndexOfId);
        if (!_collectionPhotos.containsKey(_tmpKey)) {
          _collectionPhotos.put(_tmpKey, new ArrayList<JournalPhotoEntity>());
        }
      }
      _cursor.moveToPosition(-1);
      __fetchRelationshipjournalPhotosAsruDikoraAppDataJournalJournalPhotoEntity(_collectionPhotos);
      while (_cursor.moveToNext()) {
        final String _tmpKey_1;
        _tmpKey_1 = _cursor.getString(_itemKeyIndex);
        final ArrayList<JournalEventWithPhotos> _tmpRelation = _map.get(_tmpKey_1);
        if (_tmpRelation != null) {
          final JournalEventWithPhotos _item_1;
          final JournalEventEntity _tmpEvent;
          final String _tmpId;
          _tmpId = _cursor.getString(_cursorIndexOfId);
          final String _tmpOutingId;
          _tmpOutingId = _cursor.getString(_cursorIndexOfOutingId);
          final JournalEventType _tmpType;
          final String _tmp;
          _tmp = _cursor.getString(_cursorIndexOfType);
          _tmpType = __journalConverters.stringToEventType(_tmp);
          final String _tmpTitle;
          _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
          final long _tmpOccurredAt;
          _tmpOccurredAt = _cursor.getLong(_cursorIndexOfOccurredAt);
          final String _tmpComment;
          if (_cursor.isNull(_cursorIndexOfComment)) {
            _tmpComment = null;
          } else {
            _tmpComment = _cursor.getString(_cursorIndexOfComment);
          }
          final String _tmpFishSpecies;
          if (_cursor.isNull(_cursorIndexOfFishSpecies)) {
            _tmpFishSpecies = null;
          } else {
            _tmpFishSpecies = _cursor.getString(_cursorIndexOfFishSpecies);
          }
          final Integer _tmpFishCount;
          if (_cursor.isNull(_cursorIndexOfFishCount)) {
            _tmpFishCount = null;
          } else {
            _tmpFishCount = _cursor.getInt(_cursorIndexOfFishCount);
          }
          final Double _tmpFishWeight;
          if (_cursor.isNull(_cursorIndexOfFishWeight)) {
            _tmpFishWeight = null;
          } else {
            _tmpFishWeight = _cursor.getDouble(_cursorIndexOfFishWeight);
          }
          final Double _tmpFishLength;
          if (_cursor.isNull(_cursorIndexOfFishLength)) {
            _tmpFishLength = null;
          } else {
            _tmpFishLength = _cursor.getDouble(_cursorIndexOfFishLength);
          }
          final String _tmpLure;
          if (_cursor.isNull(_cursorIndexOfLure)) {
            _tmpLure = null;
          } else {
            _tmpLure = _cursor.getString(_cursorIndexOfLure);
          }
          final String _tmpTackle;
          if (_cursor.isNull(_cursorIndexOfTackle)) {
            _tmpTackle = null;
          } else {
            _tmpTackle = _cursor.getString(_cursorIndexOfTackle);
          }
          final String _tmpAnimalSpecies;
          if (_cursor.isNull(_cursorIndexOfAnimalSpecies)) {
            _tmpAnimalSpecies = null;
          } else {
            _tmpAnimalSpecies = _cursor.getString(_cursorIndexOfAnimalSpecies);
          }
          final HuntOutcome _tmpHuntOutcome;
          final String _tmp_1;
          if (_cursor.isNull(_cursorIndexOfHuntOutcome)) {
            _tmp_1 = null;
          } else {
            _tmp_1 = _cursor.getString(_cursorIndexOfHuntOutcome);
          }
          _tmpHuntOutcome = __journalConverters.stringToHuntOutcome(_tmp_1);
          final String _tmpPlaceName;
          if (_cursor.isNull(_cursorIndexOfPlaceName)) {
            _tmpPlaceName = null;
          } else {
            _tmpPlaceName = _cursor.getString(_cursorIndexOfPlaceName);
          }
          _tmpEvent = new JournalEventEntity(_tmpId,_tmpOutingId,_tmpType,_tmpTitle,_tmpOccurredAt,_tmpComment,_tmpFishSpecies,_tmpFishCount,_tmpFishWeight,_tmpFishLength,_tmpLure,_tmpTackle,_tmpAnimalSpecies,_tmpHuntOutcome,_tmpPlaceName);
          final ArrayList<JournalPhotoEntity> _tmpPhotosCollection;
          final String _tmpKey_2;
          _tmpKey_2 = _cursor.getString(_cursorIndexOfId);
          _tmpPhotosCollection = _collectionPhotos.get(_tmpKey_2);
          _item_1 = new JournalEventWithPhotos(_tmpEvent,_tmpPhotosCollection);
          _tmpRelation.add(_item_1);
        }
      }
    } finally {
      _cursor.close();
    }
  }
}
