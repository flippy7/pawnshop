package pawnshop;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.math.RoundingMode;
import java.util.*;

/** Формує автономний HTML із прочитаних речей і публікує лише завершений файл. */
public class CollateralHtmlReport {
    public void writeReport(List<CollateralItem> savedItems, Path reportPath) throws IOException {
        List<CollateralItem> sorted = new ArrayList<>(savedItems);
        sorted.sort((a, b) -> Arrays.compare(a.getId().codePoints().toArray(), b.getId().codePoints().toArray()));
        StringBuilder html = new StringBuilder("""
                <!doctype html>
                <html lang="uk"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
                <title>Збережені заставні речі</title>
                <style>body{font-family:system-ui,sans-serif;max-width:1000px;margin:3rem auto;padding:0 1rem;color:#172b36;background:#f7fafb}table{border-collapse:collapse;width:100%;background:white}th,td{padding:1rem;text-align:left;border:1px solid #b8cbd3}th{background:#dcebf0}td:last-child{white-space:nowrap}</style>
                </head><body><h1>Збережені заставні речі</h1>
                <table><thead><tr><th>Ідентифікатор</th><th>Опис</th><th>Оцінка</th></tr></thead><tbody>
                """);
        for (CollateralItem item : sorted) {
            html.append("<tr><td>").append(escape(item.getId())).append("</td><td>")
                    .append(escape(item.getDescription())).append("</td><td>")
                    .append(item.getAppraisedValue().setScale(2, RoundingMode.UNNECESSARY).toPlainString())
                    .append(" грн</td></tr>\n");
        }
        html.append("</tbody></table>\n");
        if (sorted.isEmpty()) html.append("<p>Збережених заставних речей немає</p>\n");
        html.append("</body></html>\n");
        Path target = reportPath.toAbsolutePath(); Path temporary = null;
        IOException failure = null;
        try {
            Files.createDirectories(target.getParent());
            temporary = Files.createTempFile(target.getParent(), ".collateral-", ".tmp");
            writeContent(temporary, html.toString());
            publish(temporary, target);
        } catch (IOException e) {
            failure = new IOException("Публікація HTML-звіту не вдалася; підтверджені дані SQLite збережені", e);
            throw failure;
        } finally {
            if (temporary != null) try { Files.deleteIfExists(temporary); }
            catch (IOException cleanup) { if (failure != null) failure.addSuppressed(cleanup); else throw cleanup; }
        }
    }
    private String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
    // Пакетні операції дозволяють відтворювати файлові збої без зміни публічного API.
    void writeContent(Path temporary, String content) throws IOException {
        Files.writeString(temporary, content, StandardCharsets.UTF_8);
    }
    void publish(Path temporary, Path target) throws IOException {
        Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }
}
