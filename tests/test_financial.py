"""Збережені фінансові методи, ролі й українські повідомлення Java004."""
from decimal import Decimal
from datetime import date
import pytest
from pawnshop.model.participants import Borrower,Appraiser,Cashier,StolenItemCheckService
from pawnshop.model.collateral_item import CollateralItem
from pawnshop.model.loan_agreement import LoanAgreement

def agreement(storage,stolen=False):
    borrower=Borrower('B','Олена');item=CollateralItem('FIN','Годинник');item.set_appraised_value(Decimal('1000'))
    return LoanAgreement(storage,id='L-FIN',borrower=borrower,item=item,principal=Decimal('800'),repayment_amount=Decimal('840'),due_date=date(2026,12,15),check_service=StolenItemCheckService({'FIN'} if stolen else set()))

def test_financial_lifecycle_and_output(storage,capsys):
    a=agreement(storage);cashier=Cashier('C','Касир',Appraiser('AP','Оцінювач'))
    a.borrower.submit_item(a.item);cashier.appraise_item(a.item);cashier.prepare_agreement(a);cashier.issue_funds(a)
    with pytest.raises(ValueError,match='Платіж менше належної суми'):cashier.redeem_item(a,Decimal('839'))
    assert a.status=='Active'
    a.borrower.request_extension(cashier,a,date(2027,1,15));a.borrower.request_redemption(cashier,a,Decimal('840'))
    assert a.status=='Redeemed'
    with pytest.raises(RuntimeError):a.extend(date(2027,2,15))
    output=capsys.readouterr().out
    assert output==('Позичальник B: подано річ FIN\nОцінювання речі FIN: 1000.00 грн\n'
        'Локальна перевірка речі FIN: викрадення не виявлено\nДоговір L-FIN: оформлено, Ready\n'
        'Договір L-FIN: видано 800.00 грн, Active\nДоговір L-FIN: продовжено до 2027-01-15\n'
        'Договір L-FIN: запропоновано 840.00 грн, належить 840.00 грн; погашення виконано\n'
        'Договір L-FIN: повернено річ, Redeemed\n')

def test_stolen_rejected_and_failure_unchanged(storage):
    a=agreement(storage,True)
    with pytest.raises(RuntimeError,match='Річ викрадена'):a.prepare()
    assert a.status=='Rejected'
    with pytest.raises(RuntimeError):a.activate()
    assert a.status=='Rejected'

@pytest.mark.parametrize('payment',[None,Decimal('0'),Decimal('-1'),Decimal('840.001'),Decimal('839.99')])
def test_invalid_redemption(storage,payment):
    a=agreement(storage);a.prepare();a.activate()
    with pytest.raises(ValueError):a.redeem(payment)
    assert a.status=='Active'

def test_financial_zero_trailing_precision_allowed(storage):
    a=agreement(storage);a.prepare();a.activate();a.redeem(Decimal('840.000'))
    assert a.status=='Redeemed'

@pytest.mark.parametrize('new_date',[None,date(2026,12,15),date(2026,12,14)])
def test_invalid_extension(storage,new_date):
    a=agreement(storage);a.prepare();a.activate()
    with pytest.raises(ValueError):a.extend(new_date)
    assert a.due_date==date(2026,12,15)

def test_roles_and_missing_dependencies(storage):
    assert Borrower('B','Олена').get_role()=='Позичальник'
    assert Appraiser('A','Оцінювач').get_role()=='Оцінювач'
    assert Cashier('C','Касир',Appraiser('A','Оцінювач')).get_role()=='Касир'
    with pytest.raises(ValueError):Cashier('C','Касир',None)
    with pytest.raises(ValueError):Borrower('', 'Олена')
    with pytest.raises(ValueError):Borrower('B',' ')
    with pytest.raises(ValueError):StolenItemCheckService(None)
    model=LoanAgreement(storage)
    with pytest.raises(RuntimeError):model.prepare()
    with pytest.raises(RuntimeError):model.save_collateral_item()

def test_financial_constructor_invalid(storage):
    a=agreement(storage)
    with pytest.raises(ValueError,match='Частки копійки'):
        LoanAgreement(storage,id='BAD',borrower=a.borrower,item=a.item,principal=Decimal('800.001'),repayment_amount=Decimal('840'),due_date=date(2026,12,15),check_service=a.check_service)
    with pytest.raises(ValueError,match='Некоректні суми'):
        LoanAgreement(storage,id='BAD',borrower=a.borrower,item=a.item,principal=Decimal('1001'),repayment_amount=Decimal('1040'),due_date=date(2026,12,15),check_service=a.check_service)

def test_save_financial_item_delegates(storage):
    a=agreement(storage)
    storage.save_collateral_items(a.save_collateral_item)
    assert storage.exists_by_id('FIN')
