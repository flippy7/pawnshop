package pawnshop;

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Незмінні сценарні аргументи одного договору; старі залежності передаються вручну. */
public final class AgreementModule extends AbstractModule {
    private final String id;
    private final Borrower borrower;
    private final CollateralItem item;
    private final BigDecimal principal;
    private final BigDecimal repaymentAmount;
    private final LocalDate dueDate;
    private final IStolenItemCheck checkService;

    public AgreementModule(String id, Borrower borrower, CollateralItem item, BigDecimal principal,
            BigDecimal repaymentAmount, LocalDate dueDate, IStolenItemCheck checkService) {
        this.id = id; this.borrower = borrower; this.item = item; this.principal = principal;
        this.repaymentAmount = repaymentAmount; this.dueDate = dueDate; this.checkService = checkService;
    }

    @Provides
    LoanAgreement provideLoanAgreement(ICollateralItemStorage storage) {
        return new LoanAgreement(id, borrower, item, principal, repaymentAmount, dueDate, checkService, storage);
    }
}
