"""Тонкий контролер без перевірок, SQL і вебфреймворку."""
from pawnshop.model.collateral_item import CollateralItem

class PawnshopController:
    def __init__(self,model,view):self.model=model;self.view=view
    def list(self):return self.view.list(self.model.list_collateral_items())
    def add(self,id,description,value):return self.view.added(self.model.add_collateral_item(CollateralItem.submitted(id,description,value)))
    def update(self,path_id,body_id,description,value):return self.view.updated(self.model.update_collateral_item(path_id,CollateralItem.submitted(body_id,description,value)))
    def delete(self,id):return self.view.deleted(self.model.delete_collateral_item(id))
