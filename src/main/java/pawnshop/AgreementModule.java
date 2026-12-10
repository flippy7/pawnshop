package pawnshop;

import com.google.inject.AbstractModule;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Незмінні сценарні аргументи одного договору; старі залежності передаються вручну. */
public final class AgreementModule extends AbstractModule {
    private final LoanAgreement.Parameters parameters;

    public AgreementModule(String id, Borrower borrower, CollateralItem item, BigDecimal principal,
            BigDecimal repaymentAmount, LocalDate dueDate, IStolenItemCheck checkService) {
        parameters = new LoanAgreement.Parameters(id, borrower, item, principal, repaymentAmount, dueDate, checkService);
    }

    @Override protected void configure() {
        bind(LoanAgreement.Parameters.class).toInstance(parameters);
        bind(LoanAgreement.class);
    }
}
