package org.ucsiUni.core.service;

import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.SchemaInstaller;

/** Wires the database, schema installer and demo data for the application. */
public class AppContext {

    private final Database database;
    private final SchemaInstaller schemaInstaller;

    public AppContext(Database database) {
        this.database = database;
        this.schemaInstaller = new SchemaInstaller(database);
    }

    public void prepare() {
        schemaInstaller.installIfNeeded();
    }

    public Database getDatabase() {
        return database;
    }

    public SchemaInstaller getSchemaInstaller() {
        return schemaInstaller;
    }
}
