package pawnshop.model;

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
    /** Повертає незалежні об'єкти, зокрема всередині поточної транзакції; або відмовляє повністю. */
    List<CollateralItem> findAllCollateralItems();
    /** Перевіряє наявність за точним ключем. */
    boolean existsById(String id);
    /** Вставляє нову оцінену річ у поточній транзакції, без перезаписування дубля. */
    void insertCollateralItem(CollateralItem item);
    /** Змінює лише опис і оцінку; false означає відсутній ключ. */
    boolean updateCollateralItem(CollateralItem item);
    /** Видаляє точний ключ; false означає відсутній запис. */
    boolean deleteCollateralItem(String id);
}
