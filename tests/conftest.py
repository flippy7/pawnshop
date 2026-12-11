"""Ізольовані тестові дані; робоча data/ не використовується."""
import sqlite3
import pytest
from pawnshop.infrastructure.sqlite_collateral_item_storage import SqliteCollateralItemStorage
from pawnshop.model.loan_agreement import LoanAgreement
from pawnshop.model.participants import Borrower
from pawnshop.model.contracts import ICollateralItemStorage

class FakeStorage(ICollateralItemStorage):
    """Підставне сховище в пам’яті без будь-яких SQLite-викликів."""
    def __init__(self):self.rows={};self.saving=False;self.read_failure=False
    def initialize(self):pass
    def save_collateral_items(self,actions):
        before=dict(self.rows);self.saving=True
        try:actions()
        except BaseException:
            self.rows=before;raise
        finally:self.saving=False
    def save_collateral_item(self,item):self.rows[item.id]=item
    def find_all_collateral_items(self):
        if self.read_failure:raise RuntimeError('Контроль читання')
        return tuple(self.rows[k] for k in sorted(self.rows))
    def exists_by_id(self,key):return key in self.rows
    def insert_collateral_item(self,item):
        if item.id in self.rows:raise ValueError('Дубль')
        self.rows[item.id]=item
    def update_collateral_item(self,item):
        if item.id not in self.rows:return False
        self.rows[item.id]=item;return True
    def delete_collateral_item(self,key):return self.rows.pop(key,None) is not None

@pytest.fixture(params=['sqlite','fake'])
def storage(request,tmp_path):
    if request.param=='fake':yield FakeStorage();return
    connection=sqlite3.connect(tmp_path/'test.db',isolation_level=None,check_same_thread=False)
    service=SqliteCollateralItemStorage(connection);service.initialize()
    yield service
    connection.close()

@pytest.fixture
def model(storage):
    model=LoanAgreement(storage)
    model.initialize_for_web('WEB-1',Borrower('WEB-B','Навчальний позичальник'))
    return model
