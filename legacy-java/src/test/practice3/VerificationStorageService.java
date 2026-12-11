package pawnshop;

import java.sql.*;
import java.nio.file.Path;
import java.lang.reflect.*;
import java.util.*;

/** Ізольовані SQL-фікстури й контрольовані збої JDBC. */
final class VerificationStorageService {
    private static final List<String> INCOMPATIBLE_SCHEMAS = List.of(
            "CREATE VIEW collateral_items AS SELECT 'x' AS id",
            "CREATE TABLE collateral_items(id TEXT NOT NULL PRIMARY KEY,description TEXT NOT NULL)",
            "CREATE TABLE collateral_items(id TEXT NOT NULL PRIMARY KEY,description TEXT NOT NULL,appraised_value TEXT NOT NULL,extra TEXT)",
            "CREATE TABLE collateral_items(id TEXT NOT NULL PRIMARY KEY,description TEXT NOT NULL,appraised_value REAL NOT NULL)",
            "CREATE TABLE collateral_items(id TEXT NOT NULL PRIMARY KEY,description TEXT,appraised_value TEXT NOT NULL)",
            "CREATE TABLE collateral_items(id TEXT NOT NULL,description TEXT NOT NULL PRIMARY KEY,appraised_value TEXT NOT NULL)",
            "CREATE TABLE collateral_items(id TEXT NOT NULL PRIMARY KEY COLLATE NOCASE,description TEXT NOT NULL,appraised_value TEXT NOT NULL)");
    static int incompatibleSchemaCount() { return INCOMPATIBLE_SCHEMAS.size(); }
    static void prepareIncompatible(Connection c, int index) throws SQLException {
        String ddl = INCOMPATIBLE_SCHEMAS.get(index);
        execute(c, ddl);
        if (!ddl.contains("VIEW")) execute(c, ddl.contains("appraised_value")
                ? "INSERT INTO collateral_items(id,description,appraised_value) VALUES('old','Старий','1.00')"
                : "INSERT INTO collateral_items(id,description) VALUES('old','Старий')");
    }
    static void corruptValue(Connection c) throws SQLException {
        execute(c, "UPDATE collateral_items SET appraised_value='840.005' WHERE id='foreign'");
    }
    static void removeThirdFailure(Connection c) throws SQLException { execute(c, "DROP TRIGGER fail_third"); }
    static void lockRows(Connection c) throws SQLException { execute(c, "UPDATE collateral_items SET description=description"); }
    static void createForeignTable(Connection c) throws SQLException { execute(c, "CREATE TABLE foreign_table(value TEXT)"); }
    static void reorderTable(Connection c) throws SQLException {
        execute(c, "DROP TABLE collateral_items");
        execute(c, "CREATE TABLE collateral_items(appraised_value TEXT NOT NULL,description TEXT NOT NULL,id TEXT NOT NULL PRIMARY KEY COLLATE BINARY)");
    }
    static Connection open(Path path) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + path.toAbsolutePath());
    }
    static void execute(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement()) { s.execute(sql); }
    }
    static List<String> snapshot(Connection c) throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT id,description,appraised_value FROM collateral_items ORDER BY id")) {
            while (r.next()) rows.add(r.getString(1) + "|" + r.getString(2) + "|" + r.getString(3));
        }
        return rows;
    }
    static String schema(Connection c) throws SQLException {
        StringBuilder result = new StringBuilder();
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT type,name,sql FROM sqlite_schema ORDER BY name")) {
            while (r.next()) result.append(r.getString(1)).append(r.getString(2)).append(r.getString(3));
        }
        return result.toString();
    }
    static void failThird(Connection c) throws SQLException {
        execute(c, "CREATE TRIGGER fail_third BEFORE INSERT ON collateral_items WHEN NEW.id='fail' BEGIN SELECT RAISE(ABORT,'контроль третього запису'); END");
    }
    static final class Faults implements InvocationHandler {
        final Connection real;
        boolean commitBefore, commitAfter, rollback, close, read;
        int commits, rollbacks, autoTrue, closes;
        Faults(Connection real) { this.real = real; }
        Connection connection() {
            return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[]{Connection.class}, this);
        }
        @Override public Object invoke(Object proxy, Method m, Object[] args) throws Throwable {
            String name = m.getName();
            if (name.equals("setAutoCommit") && Boolean.TRUE.equals(args[0])) autoTrue++;
            if (name.equals("commit")) {
                commits++;
                if (commitBefore) throw new SQLException("Контроль commit до підтвердження");
                if (commitAfter) { real.commit(); throw new SQLException("Контроль commit після підтвердження"); }
            }
            if (name.equals("rollback")) { rollbacks++; if (rollback) throw new SQLException("Контроль rollback"); }
            if (name.equals("close")) { closes++; real.close(); if (close) throw new SQLException("Контроль close"); return null; }
            if (name.equals("createStatement") && read) throw new SQLException("Контроль читання");
            try { return m.invoke(real, args); } catch (InvocationTargetException e) { throw e.getCause(); }
        }
    }
}
