"""Явний доказ DIP: клас-ціле працює без SQLite."""
import sqlite3
from conftest import FakeStorage
from pawnshop.model.loan_agreement import LoanAgreement
from pawnshop.model.participants import Borrower
from pawnshop.model.collateral_item import CollateralItem

def test_model_without_sqlite(monkeypatch):
    def forbidden(*args,**kwargs):raise AssertionError('SQLite не повинен відкриватися')
    monkeypatch.setattr(sqlite3,'connect',forbidden)
    fake=FakeStorage();model=LoanAgreement(fake)
    model.initialize_for_web('WEB-1',Borrower('B','Позичальник'))
    assert model.add_collateral_item(CollateralItem.submitted('A','Річ','10.50')).success
    assert not model.add_collateral_item(CollateralItem.submitted('A','Дубль','1')).success
    assert model.update_collateral_item('A',CollateralItem.submitted('A','Змінено','20')).success
    assert model.delete_collateral_item('A').success
    assert fake.rows=={}
