package pawnshop;

import java.util.List;

/** Предметне сховище застави; не відкриває JDBC доменним об'єктам.
 * Некоректні аргументи дають IllegalArgumentException, інфраструктурні збої —
 * IllegalStateException зі збереженою причиною. */
public interface ICollateralItemStorage {
    /** Перевіряє цілісність і сумісність та створює відсутню таблицю; поза транзакційним кроком. */
    void initialize();
    /** Виконує ненульовий callback синхронно рівно один раз в одній транзакції.
     * Вкладення заборонене. Помилка спричиняє rollback; невизначений commit або
     * невдалий rollback вимагає закриття та окремої перевірки БД без повтору. */
    void saveCollateralItems(Runnable saveActions);
    /** Зберігає валідну оцінену річ лише всередині кроку, без окремого commit. */
    void saveCollateralItem(CollateralItem item);
    /** Повертає всі незалежні об'єкти після завершення кроку або відмовляє повністю. */
    List<CollateralItem> findAllCollateralItems();
}
