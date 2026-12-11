"""Ручне складання, той самий екземпляр моделі та ресурси."""
from pawnshop.infrastructure.pawnshop_module import PawnshopModule
from pawnshop.controller.pawnshop_controller import PawnshopController
from pawnshop.view.pawnshop_web_view import PawnshopWebView
from pawnshop.model.participants import Borrower

def test_constructor_injection_and_no_singleton(tmp_path):
    module=PawnshopModule(tmp_path/'composition.db')
    try:
        module.storage.initialize();model=module.create_model();other=module.create_model()
        assert model is not other and model.storage is other.storage is module.storage
        model.initialize_for_web('WEB-1',Borrower('B','Позичальник'))
        controller=PawnshopController(model,PawnshopWebView())
        assert controller.model is model
        assert controller.add('A','Річ','10').status==201
        assert len(model.get_collateral_items())==1
    finally:module.close()
