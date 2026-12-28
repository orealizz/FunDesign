package su.funtime.design.storage.impl

import su.funtime.library.database.provider.impl.MySQLDatabaseProvider
import su.funtime.design.storage.DesignStorage

class MySQLDesignStorage(host: String,name: String,user: String,password: String) :
    DesignStorage({ MySQLDatabaseProvider("jdbc:mysql://$host/$name",user,password) })
