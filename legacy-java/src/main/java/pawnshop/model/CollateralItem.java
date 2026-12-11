package pawnshop.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
/** Дані речі та її оцінка. */
public class CollateralItem {
    private String id;
    private String description;
    private BigDecimal appraisedValue;
    private String submittedValue;
    private CollateralItem() {}
    /** Необроблений вхід форми; усі правила перевіряє клас-ціле, а не контролер. */
    public static CollateralItem submitted(String id, String description, String value) {
        CollateralItem input = new CollateralItem();
        input.id=id; input.description=description; input.submittedValue=value;
        return input;
    }
    public String getSubmittedValue() {
        return submittedValue != null ? submittedValue : appraisedValue == null ? null : appraisedValue.toPlainString();
    }
    public CollateralItem(String id, String description) {
        if (id == null || id.isEmpty() || id.codePoints().anyMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c)))
            throw new IllegalArgumentException("Створення речі; id " + id + "; Некоректний ідентифікатор");
        if (description == null || description.isBlank()) throw new IllegalArgumentException("Річ " + id + ": подання; Опис не задано");
        this.id = id; this.description = description;
    }
    public void setAppraisedValue(BigDecimal value) {
        String shown = "не задано";
        if (value != null) {
            try { shown = value.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " грн"; }
            catch (ArithmeticException e) { shown = value.toPlainString() + " грн (недопустима точність)"; }
        }
        String context = "Річ " + id + ": оцінювання; запропоновано " + shown + "; ";
        if (value == null || value.signum() <= 0) throw new IllegalArgumentException(context + "Оцінка має бути додатною");
        try { value = value.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException e) { throw new IllegalArgumentException(context + "Частки копійки заборонені"); }
        appraisedValue = value;
    }
    public BigDecimal getAppraisedValue() { return appraisedValue; }
    public String getId() { return id; }
    public String getDescription() { return description; }
}
