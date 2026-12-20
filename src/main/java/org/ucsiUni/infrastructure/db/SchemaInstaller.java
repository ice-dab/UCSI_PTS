package org.ucsiUni.infrastructure.db;

import org.ucsiUni.shared.AppException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Applies db/schema.sql (one statement per ';', no DELIMITER) via JDBC.
 * Source decision: classpath resource "/db/schema.sql" first (bundled by Maven
 * resources), falling back to ./db/schema.sql in the working directory so a
 * source checkout can also run without packaging.
 */
public class SchemaInstaller {

    private final Database database;

    public SchemaInstaller(Database database) {
        this.database = database;
    }

    public void installIfNeeded() {
        String sql = readSchemaSql();
        List<String> statements = splitStatements(sql);
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement()) {
            for (String sqlStatement : statements) {
                if (!sqlStatement.isBlank()) {
                    statement.execute(sqlStatement);
                }
            }
        } catch (SQLException e) {
            throw new AppException("Cannot create the database tables. "
                    + "Check the database user permissions.", e);
        }
    }

    String readSchemaSql() {
        try (InputStream in = getClass().getResourceAsStream("/db/schema.sql")) {
            if (in != null) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new AppException("Cannot read the bundled schema file.", e);
        }
        Path fallback = Path.of("db", "schema.sql");
        try {
            if (Files.isRegularFile(fallback)) {
                return Files.readString(fallback, StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new AppException("Cannot read " + fallback + ".", e);
        }
        throw new AppException("Schema file db/schema.sql was not found on the classpath "
                + "or in the working directory.");
    }

    static List<String> splitStatements(String sql) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;
        boolean inLineComment = false;
        boolean inBlockComment = false;
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            char next = i + 1 < sql.length() ? sql.charAt(i + 1) : '\0';
            if (inLineComment) {
                if (c == '\n') {
                    inLineComment = false;
                    current.append(c);
                }
                continue;
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false;
                    i++;
                }
                continue;
            }
            if (!inSingleQuote && !inDoubleQuote && c == '-' && next == '-') {
                inLineComment = true;
                i++;
                continue;
            }
            if (!inSingleQuote && !inDoubleQuote && c == '/' && next == '*') {
                inBlockComment = true;
                i++;
                continue;
            }
            if (c == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote;
            } else if (c == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote;
            }
            if (c == ';' && !inSingleQuote && !inDoubleQuote) {
                String statement = current.toString().trim();
                if (!statement.isEmpty()) {
                    statements.add(statement);
                }
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        String tail = current.toString().trim();
        if (!tail.isEmpty()) {
            statements.add(tail);
        }
        return statements;
    }
}
