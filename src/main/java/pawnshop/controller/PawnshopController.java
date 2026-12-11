package pawnshop.controller;

import pawnshop.model.LoanAgreement;
import pawnshop.model.CollateralItem;
import pawnshop.view.ApiResponse;
import pawnshop.view.PawnshopWebView;

/** Лише координація моделі та вигляду; без валідації, сховища чи вебфреймворку. */
public final class PawnshopController {
    private final LoanAgreement model;
    private final PawnshopWebView view;
    public PawnshopController(LoanAgreement model,PawnshopWebView view) {
        this.model=model;this.view=view;
    }
    public ApiResponse list() { return view.list(model.listCollateralItems()); }
    public ApiResponse add(String id,String description,String value) {
        return view.added(model.addCollateralItem(CollateralItem.submitted(id,description,value)));
    }
    public ApiResponse update(String pathId,String bodyId,String description,String value) {
        return view.updated(model.updateCollateralItem(pathId,CollateralItem.submitted(bodyId,description,value)));
    }
    public ApiResponse delete(String id) { return view.deleted(model.deleteCollateralItem(id)); }
}
