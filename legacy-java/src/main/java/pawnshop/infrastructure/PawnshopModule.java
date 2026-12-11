package pawnshop.infrastructure;

import pawnshop.model.*;

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.io.IOException;

/** Складання сховища та володіння єдиним з'єднанням у межах запуску. */
public final class PawnshopModule extends AbstractModule implements AutoCloseable {
    private Connection connection;

    @Override protected void configure() {
        bind(ICollateralItemStorage.class).to(SqliteCollateralItemStorage.class).in(Singleton.class);
        bind(WebServer.class).to(JavalinWebServer.class).in(Singleton.class);
    }

    @Provides @Singleton
    Connection provideConnection() {
        try {
            Path path = Path.of("target", "pawnshop.db").toAbsolutePath();
            Files.createDirectories(path.getParent());
            connection = DriverManager.getConnection("jdbc:sqlite:" + path);
            return connection;
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Відкриття SQLite не вдалося", e);
        }
    }

    @Override public synchronized void close() throws SQLException {
        if (connection != null && !connection.isClosed()) connection.close();
    }
}
