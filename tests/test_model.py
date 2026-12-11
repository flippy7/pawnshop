"""Правила004 виконуються моделлю з реальною SQLite й підставним сервісом."""
from decimal import Decimal
import pytest
from pawnshop.model.collateral_item import CollateralItem
from pawnshop.model.loan_agreement import LoanAgreement
from pawnshop.model.participants import Borrower
from pawnshop.model.operation_result import FailureReason

def item(key='A1', description='Годинник', value='1000.00'):
    return CollateralItem.submitted(key, description, value)

def test_empty_start_and_crud(model):
    assert model.list_collateral_items().items == ()
    assert model.add_collateral_item(item()).success
    assert model.update_collateral_item('A1', item(description='Новий опис', value='1250.50')).success
    row=model.list_collateral_items().items[0]
    assert (row.id,row.description,row.appraised_value)==('A1','Новий опис',Decimal('1250.50'))
    assert model.delete_collateral_item('A1').success
    assert model.get_collateral_items()==()

@pytest.mark.parametrize('value',['','0','-1','abc','1.001','1.000','1e3','NaN','Infinity',' 10','10,00',None])
def test_invalid_amount_does_not_change(model,value):
    assert model.add_collateral_item(item()).success
    before=model.list_collateral_items().items
    result=model.add_collateral_item(item('BAD',value=value))
    assert result.reason==FailureReason.VALIDATION
    assert model.list_collateral_items().items==before

@pytest.mark.parametrize('key',[None,'','A B','A/B','A\\B','A\u00a0B','\u2007'])
def test_invalid_id(model,key):
    assert model.add_collateral_item(item(key)).reason==FailureReason.VALIDATION
    assert model.list_collateral_items().items==()

@pytest.mark.parametrize('description',[None,'',' ','\t','\u2000'])
def test_blank_description(model,description):
    assert model.add_collateral_item(item(description=description)).reason==FailureReason.VALIDATION

@pytest.mark.parametrize('description',['\u00a0','\u2007','\u202f','\u0085'])
def test_java_nonblank_unicode_description(model,description):
    assert model.add_collateral_item(item(description=description)).success

def test_java_identifier_allows_u0085(model):
    assert model.add_collateral_item(item('A\u0085B')).success

def test_duplicate_immutable_missing(model):
    model.add_collateral_item(item())
    before=model.list_collateral_items().items
    assert not model.add_collateral_item(item(value='1')).success
    assert model.update_collateral_item('A1',item('OTHER')).reason==FailureReason.VALIDATION
    assert model.update_collateral_item('MISSING',item('MISSING')).reason==FailureReason.NOT_FOUND
    assert model.delete_collateral_item('MISSING').reason==FailureReason.NOT_FOUND
    assert model.list_collateral_items().items==before

@pytest.mark.parametrize('status',['Rejected','Redeemed'])
def test_closed_agreement_refuses_all_mutations(model,status):
    model.add_collateral_item(item());before=model.get_collateral_items();model.status=status
    assert model.add_collateral_item(item('X')).reason==FailureReason.FORBIDDEN
    assert model.update_collateral_item('A1',item()).reason==FailureReason.FORBIDDEN
    assert model.delete_collateral_item('A1').reason==FailureReason.FORBIDDEN
    assert model.list_collateral_items().items==before

def test_huge_amount_exact(model):
    value='1234567890123456789012345678901234567890.01'
    assert model.add_collateral_item(item(value=value)).success
    assert format(model.list_collateral_items().items[0].appraised_value,'f')==value

def test_order_unicode(model):
    for key in ['\U00010000','\ue000','A','a','1']:
        assert model.add_collateral_item(item(key)).success
    assert [r.id for r in model.list_collateral_items().items]==['1','A','a','\ue000','\U00010000']

def test_before_context(storage):
    model=LoanAgreement(storage)
    assert model.add_collateral_item(item()).reason==FailureReason.FORBIDDEN
