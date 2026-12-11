package pawnshop.view;

import pawnshop.model.OperationResult;
import java.util.Map;

/** Єдине місце перетворення предметного результату на HTTP та DTO. */
public final class PawnshopWebView {
    public record Item(String id,String description,String appraisedValue) {}
    public ApiResponse list(OperationResult result) {
        if(!result.success()) return message(result,200);
        var items=result.items().stream().map(i->new Item(i.getId(),i.getDescription(),i.getAppraisedValue().toPlainString())).toList();
        return new ApiResponse(200,Map.of("success",true,"items",items,"message",result.message()));
    }
    public ApiResponse added(OperationResult result) { return message(result,201); }
    public ApiResponse updated(OperationResult result) { return message(result,200); }
    public ApiResponse deleted(OperationResult result) { return message(result,200); }
    private ApiResponse message(OperationResult result,int successStatus) {
        int status=result.success()?successStatus:switch(result.reason()) {
            case VALIDATION -> 400;
            case NOT_FOUND -> 404;
            case FORBIDDEN -> 409;
            case STORAGE_ERROR -> 500;
        };
        return new ApiResponse(status,Map.of("success",result.success(),"message",result.message()));
    }
}
