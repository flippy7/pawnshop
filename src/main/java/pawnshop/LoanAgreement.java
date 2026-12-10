package pawnshop;

import com.google.inject.Inject;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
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
    /** Незмінні сценарні значення; наявні предметні залежності задає складальник. */
    public record Parameters(String id, Borrower borrower, CollateralItem item, BigDecimal principal,
                             BigDecimal repaymentAmount, LocalDate dueDate, IStolenItemCheck checkService) {}

    /** Guice викликає цей конструктор і впроваджує реалізацію інтерфейсу сховища. */
    @Inject
    public LoanAgreement(Parameters parameters, ICollateralItemStorage storage) {
        this(parameters.id(), parameters.borrower(), parameters.item(), parameters.principal(),
                parameters.repaymentAmount(), parameters.dueDate(), parameters.checkService(), storage);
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
    public void saveCollateralItem() { storage.saveCollateralItem(item); }
    public void prepare() {
        if (!status.equals("Draft")) throw new IllegalStateException("Договір " + id + ": оформлення; стан " + status + "; Оформлення дозволено лише з Draft");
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
}
