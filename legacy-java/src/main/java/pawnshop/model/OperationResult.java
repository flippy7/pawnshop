package pawnshop.model;

import java.util.List;

/** Результат моделі: повідомлення й дані без кодів вебпротоколу. */
public record OperationResult(boolean success, FailureReason reason, String message, List<CollateralItem> items) {
    public OperationResult { items=List.copyOf(items); }
    public static OperationResult ok(String message,List<CollateralItem> items) {
        return new OperationResult(true,null,message,items);
    }
    public static OperationResult failed(FailureReason reason,String message) {
        return new OperationResult(false,reason,message,List.of());
    }
}
