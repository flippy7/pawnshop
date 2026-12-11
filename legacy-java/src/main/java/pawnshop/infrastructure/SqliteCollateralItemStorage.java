package pawnshop.infrastructure;

import pawnshop.model.*;

import com.google.inject.Inject;
import java.sql.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Єдиний виробничий власник SQL, перевірок схеми та меж транзакції. */
public final class SqliteCollateralItemStorage implements ICollateralItemStorage {
    private final Connection connection;
    private boolean initialized;
    private boolean saving;
    private boolean unusable;

    @Inject public SqliteCollateralItemStorage(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
    }
    private void idle() {
        if (saving || unusable) throw new IllegalStateException("Операція сховища недоступна під час кроку або після непідтвердженого результату");
    }
    private void ready() {
        if (!initialized || unusable) throw new IllegalStateException("Сховище не ініціалізоване або закрите після збою");
    }
    @Override public void initialize() {
        idle(); initialized = false;
        try {
            if (!connection.getAutoCommit()) throw new SQLException("Ініціалізація потребує auto-commit");
            try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("PRAGMA integrity_check")) {
                if (!r.next() || !"ok".equals(r.getString(1)) || r.next()) throw new SQLException("Порушено фізичну цілісність SQLite");
            }
            boolean exists;
            try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("SELECT type FROM sqlite_schema WHERE name='collateral_items' COLLATE NOCASE")) {
                exists = r.next();
                if (exists && !"table".equals(r.getString(1))) throw new SQLException("collateral_items не є таблицею");
            }
            if (exists) validateSchema();
            else try (Statement s = connection.createStatement()) {
                s.executeUpdate("CREATE TABLE collateral_items(id TEXT NOT NULL PRIMARY KEY COLLATE BINARY, description TEXT NOT NULL, appraised_value TEXT NOT NULL)");
            }
            initialized = true;
        } catch (SQLException e) { throw new IllegalStateException("Ініціалізація SQLite: пошкоджене або несумісне сховище; автоматичний ремонт не виконується", e); }
    }
    private void validateSchema() throws SQLException {
        Set<String> names = new HashSet<>();
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("PRAGMA table_xinfo('collateral_items')")) {
            while (r.next()) {
                String name = r.getString("name"); names.add(name);
                if (!Set.of("id", "description", "appraised_value").contains(name)
                        || !"TEXT".equalsIgnoreCase(r.getString("type")) || r.getInt("notnull") != 1
                        || r.getInt("hidden") != 0 || r.getInt("pk") != (name.equals("id") ? 1 : 0))
                    throw new SQLException("Несумісні колонки collateral_items");
            }
        }
        if (names.size() != 3) throw new SQLException("Неповна схема collateral_items");
        String primaryIndex = null;
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("PRAGMA index_list('collateral_items')")) {
            while (r.next()) if ("pk".equals(r.getString("origin"))) primaryIndex = r.getString("name");
        }
        if (primaryIndex == null) throw new SQLException("Відсутній PRIMARY KEY");
        int keys = 0;
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("PRAGMA index_xinfo('" + primaryIndex.replace("'", "''") + "')")) {
            while (r.next()) if (r.getInt("key") == 1) {
                keys++;
                if (!"id".equals(r.getString("name")) || !"BINARY".equalsIgnoreCase(r.getString("coll")))
                    throw new SQLException("PRIMARY KEY потребує точного BINARY id");
            }
        }
        if (keys != 1) throw new SQLException("Несумісний PRIMARY KEY");
    }
    @Override public void saveCollateralItems(Runnable saveActions) {
        ready(); idle();
        if (saveActions == null) throw new IllegalArgumentException("Дії збереження не задано");
        boolean started = false, committing = false, confirmed = false;
        saving = true;
        try {
            if (!connection.getAutoCommit()) throw new IllegalStateException("З'єднання вже має сторонню транзакцію");
            connection.setAutoCommit(false); started = true;
            saveActions.run();
            committing = true; connection.commit(); confirmed = true;
        } catch (SQLException | RuntimeException | Error primary) {
            boolean uncertain = committing;
            if (started && !confirmed) {
                try { connection.rollback(); } catch (SQLException rollback) { primary.addSuppressed(rollback); uncertain = true; }
            }
            if (uncertain) {
                unusable = true;
                try { connection.close(); } catch (SQLException close) { primary.addSuppressed(close); }
                throw new IllegalStateException("Етап " + (committing ? "commit" : "збереження/rollback")
                        + ": непідтверджений результат збереження/скасування; потрібна окрема перевірка БД перед ручним повтором", primary);
            }
            if (started) try { connection.setAutoCommit(true); } catch (SQLException cleanup) {
                primary.addSuppressed(cleanup); unusable = true;
                try { connection.close(); } catch (SQLException close) { primary.addSuppressed(close); }
            }
            if (primary instanceof RuntimeException runtime) throw runtime;
            if (primary instanceof Error error) throw error;
            throw new IllegalStateException("Крок збереження SQLite не виконано", primary);
        } finally { saving = false; }
        try { connection.setAutoCommit(true); }
        catch (SQLException e) {
            unusable = true;
            try { connection.close(); } catch (SQLException close) { e.addSuppressed(close); }
            throw new IllegalStateException("Очищення після підтвердженого commit не вдалося; дані збережені", e);
        }
    }
    @Override public void saveCollateralItem(CollateralItem item) {
        ready();
        if (!saving) throw new IllegalStateException("Одиничний запис дозволено лише всередині кроку збереження");
        if (item == null) throw new IllegalArgumentException("Річ не задано");
        CollateralItem validated = new CollateralItem(item.getId(), item.getDescription());
        validated.setAppraisedValue(item.getAppraisedValue());
        try (PreparedStatement s = connection.prepareStatement("INSERT INTO collateral_items(id,description,appraised_value) VALUES(?,?,?) ON CONFLICT(id) DO UPDATE SET description=excluded.description,appraised_value=excluded.appraised_value")) {
            s.setString(1, validated.getId()); s.setString(2, validated.getDescription());
            s.setString(3, validated.getAppraisedValue().setScale(2, RoundingMode.UNNECESSARY).toPlainString()); s.executeUpdate();
        } catch (SQLException e) { throw new IllegalStateException("Запис заставної речі " + item.getId() + " не вдався", e); }
    }
    @Override public List<CollateralItem> findAllCollateralItems() {
        ready(); List<CollateralItem> result = new ArrayList<>();
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("SELECT id,description,appraised_value FROM collateral_items ORDER BY id COLLATE BINARY")) {
            while (r.next()) {
                CollateralItem item = new CollateralItem(r.getString(1), r.getString(2));
                item.setAppraisedValue(new BigDecimal(r.getString(3))); result.add(item);
            }
            return result;
        } catch (SQLException | IllegalArgumentException | NullPointerException e) {
            throw new IllegalStateException("Повне читання заставних речей SQLite не вдалося; підтверджені дані не скасовано", e);
        }
    }

    @Override public boolean existsById(String id) {
        ready();
        try (PreparedStatement s=connection.prepareStatement("SELECT 1 FROM collateral_items WHERE id=?")) {
            s.setString(1,id); try (ResultSet rows=s.executeQuery()) { return rows.next(); }
        } catch (SQLException e) { throw new IllegalStateException("Перевірка наявності застави не вдалася",e); }
    }
    private void writing() {
        ready(); if (!saving) throw new IllegalStateException("Запис дозволений лише у транзакційному кроці");
    }
    @Override public void insertCollateralItem(CollateralItem item) {
        writing();
        try (PreparedStatement s=connection.prepareStatement("INSERT INTO collateral_items(id,description,appraised_value) VALUES(?,?,?)")) {
            s.setString(1,item.getId());s.setString(2,item.getDescription());
            s.setString(3,item.getAppraisedValue().setScale(2,RoundingMode.UNNECESSARY).toPlainString());s.executeUpdate();
        } catch (SQLException e) { throw new IllegalStateException("Додавання заставної речі не вдалося",e); }
    }
    @Override public boolean updateCollateralItem(CollateralItem item) {
        writing();
        try (PreparedStatement s=connection.prepareStatement("UPDATE collateral_items SET description=?,appraised_value=? WHERE id=?")) {
            s.setString(1,item.getDescription());s.setString(2,item.getAppraisedValue().setScale(2,RoundingMode.UNNECESSARY).toPlainString());
            s.setString(3,item.getId());return s.executeUpdate()==1;
        } catch (SQLException e) { throw new IllegalStateException("Виправлення заставної речі не вдалося",e); }
    }
    @Override public boolean deleteCollateralItem(String id) {
        writing();
        try (PreparedStatement s=connection.prepareStatement("DELETE FROM collateral_items WHERE id=?")) {
            s.setString(1,id);return s.executeUpdate()==1;
        } catch (SQLException e) { throw new IllegalStateException("Видалення заставної речі не вдалося",e); }
    }
}
