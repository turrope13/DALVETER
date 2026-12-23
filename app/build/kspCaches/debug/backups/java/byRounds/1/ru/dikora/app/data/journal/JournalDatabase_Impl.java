package ru.dikora.app.data.journal;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class JournalDatabase_Impl extends JournalDatabase {
  private volatile JournalDao _journalDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(1) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `journal_outings` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `title` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `place` TEXT, `note` TEXT, `status` TEXT NOT NULL, `pausedAt` INTEGER, `completedAt` INTEGER, `finalComment` TEXT, `updatedAt` INTEGER NOT NULL, `openSlot` TEXT, PRIMARY KEY(`id`))");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_outings_startedAt` ON `journal_outings` (`startedAt`)");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_journal_outings_openSlot` ON `journal_outings` (`openSlot`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `journal_events` (`id` TEXT NOT NULL, `outingId` TEXT NOT NULL, `type` TEXT NOT NULL, `title` TEXT NOT NULL, `occurredAt` INTEGER NOT NULL, `comment` TEXT, `fishSpecies` TEXT, `fishCount` INTEGER, `fishWeight` REAL, `fishLength` REAL, `lure` TEXT, `tackle` TEXT, `animalSpecies` TEXT, `huntOutcome` TEXT, `placeName` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`outingId`) REFERENCES `journal_outings`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_events_outingId` ON `journal_events` (`outingId`)");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_events_occurredAt` ON `journal_events` (`occurredAt`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `journal_photos` (`id` TEXT NOT NULL, `outingId` TEXT NOT NULL, `eventId` TEXT, `localFileName` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`outingId`) REFERENCES `journal_outings`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`eventId`) REFERENCES `journal_events`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_photos_outingId` ON `journal_photos` (`outingId`)");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_photos_eventId` ON `journal_photos` (`eventId`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'f2b959cd05d71505174a78c94ed30c96')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `journal_outings`");
        db.execSQL("DROP TABLE IF EXISTS `journal_events`");
        db.execSQL("DROP TABLE IF EXISTS `journal_photos`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        db.execSQL("PRAGMA foreign_keys = ON");
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsJournalOutings = new HashMap<String, TableInfo.Column>(12);
        _columnsJournalOutings.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalOutings.put("kind", new TableInfo.Column("kind", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalOutings.put("title", new TableInfo.Column("title", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalOutings.put("startedAt", new TableInfo.Column("startedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalOutings.put("place", new TableInfo.Column("place", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalOutings.put("note", new TableInfo.Column("note", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalOutings.put("status", new TableInfo.Column("status", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalOutings.put("pausedAt", new TableInfo.Column("pausedAt", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalOutings.put("completedAt", new TableInfo.Column("completedAt", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalOutings.put("finalComment", new TableInfo.Column("finalComment", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalOutings.put("updatedAt", new TableInfo.Column("updatedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalOutings.put("openSlot", new TableInfo.Column("openSlot", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysJournalOutings = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesJournalOutings = new HashSet<TableInfo.Index>(2);
        _indicesJournalOutings.add(new TableInfo.Index("index_journal_outings_startedAt", false, Arrays.asList("startedAt"), Arrays.asList("ASC")));
        _indicesJournalOutings.add(new TableInfo.Index("index_journal_outings_openSlot", true, Arrays.asList("openSlot"), Arrays.asList("ASC")));
        final TableInfo _infoJournalOutings = new TableInfo("journal_outings", _columnsJournalOutings, _foreignKeysJournalOutings, _indicesJournalOutings);
        final TableInfo _existingJournalOutings = TableInfo.read(db, "journal_outings");
        if (!_infoJournalOutings.equals(_existingJournalOutings)) {
          return new RoomOpenHelper.ValidationResult(false, "journal_outings(ru.dikora.app.data.journal.OutingEntity).\n"
                  + " Expected:\n" + _infoJournalOutings + "\n"
                  + " Found:\n" + _existingJournalOutings);
        }
        final HashMap<String, TableInfo.Column> _columnsJournalEvents = new HashMap<String, TableInfo.Column>(15);
        _columnsJournalEvents.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("outingId", new TableInfo.Column("outingId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("type", new TableInfo.Column("type", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("title", new TableInfo.Column("title", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("occurredAt", new TableInfo.Column("occurredAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("comment", new TableInfo.Column("comment", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("fishSpecies", new TableInfo.Column("fishSpecies", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("fishCount", new TableInfo.Column("fishCount", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("fishWeight", new TableInfo.Column("fishWeight", "REAL", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("fishLength", new TableInfo.Column("fishLength", "REAL", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("lure", new TableInfo.Column("lure", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("tackle", new TableInfo.Column("tackle", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("animalSpecies", new TableInfo.Column("animalSpecies", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("huntOutcome", new TableInfo.Column("huntOutcome", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalEvents.put("placeName", new TableInfo.Column("placeName", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysJournalEvents = new HashSet<TableInfo.ForeignKey>(1);
        _foreignKeysJournalEvents.add(new TableInfo.ForeignKey("journal_outings", "CASCADE", "NO ACTION", Arrays.asList("outingId"), Arrays.asList("id")));
        final HashSet<TableInfo.Index> _indicesJournalEvents = new HashSet<TableInfo.Index>(2);
        _indicesJournalEvents.add(new TableInfo.Index("index_journal_events_outingId", false, Arrays.asList("outingId"), Arrays.asList("ASC")));
        _indicesJournalEvents.add(new TableInfo.Index("index_journal_events_occurredAt", false, Arrays.asList("occurredAt"), Arrays.asList("ASC")));
        final TableInfo _infoJournalEvents = new TableInfo("journal_events", _columnsJournalEvents, _foreignKeysJournalEvents, _indicesJournalEvents);
        final TableInfo _existingJournalEvents = TableInfo.read(db, "journal_events");
        if (!_infoJournalEvents.equals(_existingJournalEvents)) {
          return new RoomOpenHelper.ValidationResult(false, "journal_events(ru.dikora.app.data.journal.JournalEventEntity).\n"
                  + " Expected:\n" + _infoJournalEvents + "\n"
                  + " Found:\n" + _existingJournalEvents);
        }
        final HashMap<String, TableInfo.Column> _columnsJournalPhotos = new HashMap<String, TableInfo.Column>(6);
        _columnsJournalPhotos.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalPhotos.put("outingId", new TableInfo.Column("outingId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalPhotos.put("eventId", new TableInfo.Column("eventId", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalPhotos.put("localFileName", new TableInfo.Column("localFileName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalPhotos.put("mimeType", new TableInfo.Column("mimeType", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsJournalPhotos.put("addedAt", new TableInfo.Column("addedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysJournalPhotos = new HashSet<TableInfo.ForeignKey>(2);
        _foreignKeysJournalPhotos.add(new TableInfo.ForeignKey("journal_outings", "CASCADE", "NO ACTION", Arrays.asList("outingId"), Arrays.asList("id")));
        _foreignKeysJournalPhotos.add(new TableInfo.ForeignKey("journal_events", "CASCADE", "NO ACTION", Arrays.asList("eventId"), Arrays.asList("id")));
        final HashSet<TableInfo.Index> _indicesJournalPhotos = new HashSet<TableInfo.Index>(2);
        _indicesJournalPhotos.add(new TableInfo.Index("index_journal_photos_outingId", false, Arrays.asList("outingId"), Arrays.asList("ASC")));
        _indicesJournalPhotos.add(new TableInfo.Index("index_journal_photos_eventId", false, Arrays.asList("eventId"), Arrays.asList("ASC")));
        final TableInfo _infoJournalPhotos = new TableInfo("journal_photos", _columnsJournalPhotos, _foreignKeysJournalPhotos, _indicesJournalPhotos);
        final TableInfo _existingJournalPhotos = TableInfo.read(db, "journal_photos");
        if (!_infoJournalPhotos.equals(_existingJournalPhotos)) {
          return new RoomOpenHelper.ValidationResult(false, "journal_photos(ru.dikora.app.data.journal.JournalPhotoEntity).\n"
                  + " Expected:\n" + _infoJournalPhotos + "\n"
                  + " Found:\n" + _existingJournalPhotos);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "f2b959cd05d71505174a78c94ed30c96", "1d3c4e307708d87cbc1f5978c6ae3fcd");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "journal_outings","journal_events","journal_photos");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    final boolean _supportsDeferForeignKeys = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP;
    try {
      if (!_supportsDeferForeignKeys) {
        _db.execSQL("PRAGMA foreign_keys = FALSE");
      }
      super.beginTransaction();
      if (_supportsDeferForeignKeys) {
        _db.execSQL("PRAGMA defer_foreign_keys = TRUE");
      }
      _db.execSQL("DELETE FROM `journal_outings`");
      _db.execSQL("DELETE FROM `journal_events`");
      _db.execSQL("DELETE FROM `journal_photos`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      if (!_supportsDeferForeignKeys) {
        _db.execSQL("PRAGMA foreign_keys = TRUE");
      }
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(JournalDao.class, JournalDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public JournalDao journalDao() {
    if (_journalDao != null) {
      return _journalDao;
    } else {
      synchronized(this) {
        if(_journalDao == null) {
          _journalDao = new JournalDao_Impl(this);
        }
        return _journalDao;
      }
    }
  }
}
