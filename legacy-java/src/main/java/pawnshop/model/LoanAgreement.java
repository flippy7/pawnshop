package pawnshop.model;

import com.google.inject.Inject;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
/** Правила договору та зміни стану; без фінансового друку. */
public class LoanAgreement {
    private String id;
    private Borrower borrower;
    private CollateralItem item;
    private IStolenItemCheck checkService;
    private BigDecimal principal;
    private BigDecimal repaymentAmount;
    private LocalDate dueDate;
    private String status;
    private final ICollateralItemStorage storage;
    private List<CollateralItem> collateralItems = List.of();

    /** Порожня робоча чернетка: Guice передає лише абстракцію сховища. */
    @Inject
    public LoanAgreement(ICollateralItemStorage storage) {
        this.storage = Objects.requireNonNull(storage, "Сховище не задано");
        status = "Draft";
    }

    public LoanAgreement(String id, Borrower borrower, CollateralItem item, BigDecimal principal,
                         BigDecimal repaymentAmount, LocalDate dueDate, IStolenItemCheck checkService,
                         ICollateralItemStorage storage) {
        String[] shownAmounts = new String[2];
        BigDecimal[] amounts = {principal, repaymentAmount};
        for (int i = 0; i < amounts.length; i++) {
            if (amounts[i] == null) shownAmounts[i] = "не задано";
            else {
                try { shownAmounts[i] = amounts[i].setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " грн"; }
                catch (ArithmeticException e) { shownAmounts[i] = amounts[i].toPlainString() + " грн (недопустима точність)"; }
            }
        }
        String context = "Договір " + (id == null ? "не задано" : id)
                + "; Річ " + (item == null ? "не задано" : item.getId())
                + "; створення; позика " + shownAmounts[0] + "; належна сума " + shownAmounts[1]
                + "; строк " + (dueDate == null ? "не задано" : dueDate) + "; ";
        if (id == null || id.isEmpty() || id.codePoints().anyMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c)))
            throw new IllegalArgumentException(context + "Некоректний ідентифікатор");
        if (borrower == null || item == null || checkService == null || storage == null) throw new IllegalArgumentException(context + "Залежності договору не задано");
        if (principal == null || repaymentAmount == null || item.getAppraisedValue() == null)
            throw new IllegalArgumentException(context + "Суми або оцінку не задано");
        try {
            principal = principal.setScale(2, RoundingMode.UNNECESSARY);
            repaymentAmount = repaymentAmount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) { throw new IllegalArgumentException(context + "Частки копійки заборонені"); }
        if (principal.signum() <= 0 || principal.compareTo(item.getAppraisedValue()) > 0 || repaymentAmount.compareTo(principal) < 0)
            throw new IllegalArgumentException(context + "Некоректні суми договору");
        if (dueDate == null || !dueDate.isAfter(LocalDate.of(2026, 11, 15))) throw new IllegalArgumentException(context + "Некоректний початковий строк");
        this.id = id; this.borrower = borrower; this.item = item; this.checkService = checkService;
        this.principal = principal; this.repaymentAmount = repaymentAmount; this.dueDate = dueDate; status = "Draft";
        this.storage = storage;
    }
    /** Делегує власну річ рівно один раз; бізнес-стан не змінюється. */
    public void saveCollateralItem() {
        if (item == null) throw new IllegalStateException("Основну річ фінансового договору не задано");
        storage.saveCollateralItem(item);
    }
    public void prepare() {
        if (!status.equals("Draft")) throw new IllegalStateException("Договір " + id + ": оформлення; стан " + status + "; Оформлення дозволено лише з Draft");
        if (item == null || checkService == null) throw new IllegalStateException("Фінансовий договір ще не має основної речі та перевірки");
        boolean stolen = checkService.isStolen(item);
        status = stolen ? "Rejected" : "Ready";
        if (stolen) throw new IllegalStateException("Річ викрадена; договір Rejected; Договір " + id + "; Річ " + item.getId() + "; оформлення; стан " + status);
    }
    public void activate() {
        if (!status.equals("Ready")) throw new IllegalStateException("Договір " + id + ": видача; стан " + status + "; позика " + principal + " грн; Видача дозволена лише з Ready");
        status = "Active";
    }
    public void redeem(BigDecimal payment) {
        String shown = "не задано";
        if (payment != null) {
            try { shown = payment.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " грн"; }
            catch (ArithmeticException e) { shown = payment.toPlainString() + " грн (недопустима точність)"; }
        }
        String context = "Договір " + id + ": викуп; стан " + status + "; платіж " + shown
                + "; належить " + repaymentAmount + " грн; ";
        if (!status.equals("Active")) throw new IllegalStateException(context + "Викуп дозволено лише з Active");
        if (payment == null || payment.signum() <= 0) throw new IllegalArgumentException(context + "Платіж має бути додатним");
        try { payment = payment.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException e) { throw new IllegalArgumentException(context + "Частки копійки заборонені"); }
        if (payment.compareTo(repaymentAmount) < 0) throw new IllegalArgumentException(context + "Платіж менше належної суми");
        status = "Redeemed";
    }
    public void extend(LocalDate newDueDate) {
        String context = "Договір " + id + ": продовження; стан " + status
                + "; запитано " + (newDueDate == null ? "не задано" : newDueDate)
                + "; поточний строк " + dueDate + "; ";
        if (!status.equals("Active")) throw new IllegalStateException(context + "Продовження дозволено лише з Active");
        if (newDueDate == null || !newDueDate.isAfter(dueDate)) throw new IllegalArgumentException(context + "Новий строк має бути пізнішим");
        dueDate = newDueDate;
    }
    // Погоджена деталізація атрибутів, відсутня серед операцій UML №1.
    String getId() { return id; }
    BigDecimal getPrincipal() { return principal; }
    BigDecimal getRepaymentAmount() { return repaymentAmount; }
    LocalDate getDueDate() { return dueDate; }

    /** Початковий стан задає Main після отримання об’єкта з Injector, без автозаписів. */
    public synchronized void initializeForWeb(String id, Borrower borrower) {
        if (id == null || id.isBlank() || borrower == null) throw new IllegalArgumentException("Контекст договору не задано");
        List<CollateralItem> saved = storage.findAllCollateralItems();
        this.id=id; this.borrower=borrower; status="Draft";
        collateralItems=List.copyOf(saved);
    }

    public synchronized List<CollateralItem> getCollateralItems() { return List.copyOf(collateralItems); }

    public synchronized OperationResult listCollateralItems() {
        try {
            collateralItems=List.copyOf(storage.findAllCollateralItems());
            return OperationResult.ok("Список заставних речей отримано.",collateralItems);
        } catch (RuntimeException e) { return storageFailure(); }
    }

    public synchronized OperationResult addCollateralItem(CollateralItem input) {
        return change(() -> {
            CollateralItem item=validate(input);
            return () -> {
                if (storage.existsById(item.getId())) throw refusal(FailureReason.VALIDATION,
                        "Річ з ідентифікатором «"+item.getId()+"» уже існує. Вкажіть інший ID.");
                storage.insertCollateralItem(item);
            };
        },"Заставну річ успішно додано.");
    }

    public synchronized OperationResult updateCollateralItem(String pathId, CollateralItem input) {
        return change(() -> {
            validateId(pathId); CollateralItem item=validate(input);
            if (!pathId.equals(item.getId())) throw refusal(FailureReason.VALIDATION,
                    "Ідентифікатор речі не можна змінювати: ID у запиті має збігатися з обраним рядком.");
            return () -> {
                if (!storage.existsById(pathId) || !storage.updateCollateralItem(item)) throw notFound(pathId);
            };
        },"Дані заставної речі успішно змінено.");
    }

    public synchronized OperationResult deleteCollateralItem(String id) {
        return change(() -> {
            validateId(id);
            return () -> { if (!storage.deleteCollateralItem(id)) throw notFound(id); };
        },"Заставну річ успішно видалено.");
    }

    private OperationResult change(Supplier<Runnable> validatedAction, String message) {
        try {
            if (id == null || borrower == null || Set.of("Rejected","Redeemed").contains(status))
                throw refusal(FailureReason.FORBIDDEN,"Зміни заборонені: договір не налаштований, відхилений або завершений.");
            Runnable action=validatedAction.get();
            AtomicReference<List<CollateralItem>> next=new AtomicReference<>();
            storage.saveCollateralItems(() -> {
                action.run();
                next.set(storage.findAllCollateralItems());
            });
            collateralItems=List.copyOf(next.get());
            return OperationResult.ok(message,collateralItems);
        } catch (RuleFailure e) { return OperationResult.failed(e.reason,e.getMessage()); }
        catch (RuntimeException e) { return storageFailure(); }
    }

    private CollateralItem validate(CollateralItem input) {
        if (input == null) throw refusal(FailureReason.VALIDATION,"Заповніть ID, опис та оцінку заставної речі.");
        validateId(input.getId());
        if (input.getDescription() == null || input.getDescription().isBlank())
            throw refusal(FailureReason.VALIDATION,"Опис заставної речі є обов’язковим.");
        String value=input.getSubmittedValue();
        if (value == null || !value.matches("[0-9]+(\\.[0-9]{1,2})?"))
            throw refusal(FailureReason.VALIDATION,"Оцінка має бути додатним числом із максимум двома знаками після крапки.");
        try {
            BigDecimal amount=new BigDecimal(value);
            if (amount.signum() <= 0) throw new IllegalArgumentException();
            CollateralItem valid=new CollateralItem(input.getId(),input.getDescription());
            valid.setAppraisedValue(amount); return valid;
        } catch (IllegalArgumentException e) {
            throw refusal(FailureReason.VALIDATION,"Оцінка має бути додатним числом із максимум двома знаками після крапки.");
        }
    }
    private void validateId(String id) {
        if (id == null || id.isEmpty() || id.indexOf('/') >= 0 || id.indexOf('\\') >= 0
                || id.codePoints().anyMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c)))
            throw refusal(FailureReason.VALIDATION,"ID є обов’язковим і не може містити пробілів або роздільників шляху.");
    }
    private RuleFailure notFound(String id) { return refusal(FailureReason.NOT_FOUND,"Заставну річ «"+id+"» не знайдено."); }
    private RuleFailure refusal(FailureReason reason,String message) { return new RuleFailure(reason,message); }
    private OperationResult storageFailure() {
        return OperationResult.failed(FailureReason.STORAGE_ERROR,"Помилка сховища. Операцію не підтверджено; перевірте стан бази даних.");
    }
    private static final class RuleFailure extends RuntimeException {
        final FailureReason reason;
        RuleFailure(FailureReason reason,String message) { super(message);this.reason=reason; }
    }
}
