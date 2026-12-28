package su.funtime.design.storage.impl

import su.funtime.library.database.provider.impl.SQLiteDatabaseProvider
import su.funtime.design.storage.DesignStorage
import java.nio.file.Path

class SQLiteDesignStorage(file: Path) : DesignStorage({ SQLiteDatabaseProvider(file) })
