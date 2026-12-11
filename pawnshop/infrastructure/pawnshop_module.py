"""Єдиний корінь композиції: явні Constructor Injection та ресурси запуску."""
from pathlib import Path
import sqlite3
from pawnshop.model.loan_agreement import LoanAgreement
from .sqlite_collateral_item_storage import SqliteCollateralItemStorage
from .flask_web_server import FlaskWebServer

class PawnshopModule:
    def __init__(self,database_path=Path('data/pawnshop.db')):
        database_path=Path(database_path);database_path.parent.mkdir(parents=True,exist_ok=True)
        self.connection=sqlite3.connect(database_path,isolation_level=None,check_same_thread=False)
        self.storage=SqliteCollateralItemStorage(self.connection);self.server=FlaskWebServer()
    def create_model(self):return LoanAgreement(self.storage)
    def close(self):
        try:self.server.close()
        finally:self.connection.close()
