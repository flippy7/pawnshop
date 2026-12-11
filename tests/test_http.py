"""Справжні HTTP, статичні файли та порівняння з49 відповідями Java-еталона."""
from pathlib import Path
import json
from urllib.request import Request,urlopen
from urllib.error import HTTPError
import pytest
from pawnshop.infrastructure.flask_web_server import FlaskWebServer
from pawnshop.controller.pawnshop_controller import PawnshopController
from pawnshop.view.pawnshop_web_view import PawnshopWebView

@pytest.fixture
def server(model):
    server=FlaskWebServer();server.start(PawnshopController(model,PawnshopWebView()),0)
    yield server
    server.close()

def call(server,method='GET',path='/api/pawnshop',body=None):
    if isinstance(body,dict):body=json.dumps(body,ensure_ascii=False)
    data=None if body is None else body.encode('utf-8')
    request=Request(f'http://127.0.0.1:{server.port()}{path}',data=data,method=method,headers={'Content-Type':'application/json'})
    try:response=urlopen(request,timeout=5)
    except HTTPError as error:response=error
    with response:return response.status,json.loads(response.read().decode('utf-8'))

def test_java_reference_49_cases(server):
    cases=json.loads((Path(__file__).parent/'fixtures/java-http-reference.json').read_text(encoding='utf-8'))
    assert len(cases)==49
    for i,case in enumerate(cases):
        request=case['request']
        status,body=call(server,request['method'],request['path'],request.get('body'))
        assert (status,body)==(case['status'],case['body']),f'Java/Python розбіжність кейс{i}: {request}'

@pytest.mark.parametrize('filename',['index.html','script.js','style.css'])
def test_static_bytes(server,filename):
    path='/' if filename=='index.html' else '/'+filename
    with urlopen(f'http://127.0.0.1:{server.port()}{path}',timeout=5) as response:
        assert response.read()==(Path('pawnshop/public')/filename).read_bytes()

def test_forbidden_is_409(server,model):
    model.status='Redeemed'
    for method,path,body in [('POST','/api/pawnshop',{'id':'X','description':'Річ','appraisedValue':'10'}),('PUT','/api/pawnshop/X',{'id':'X','description':'Річ','appraisedValue':'10'}),('DELETE','/api/pawnshop/X',None)]:
        status,response=call(server,method,path,body)
        assert status==409 and not response['success']

def test_get_storage_failure_is_500(server,model,monkeypatch):
    def fail():raise RuntimeError('Контроль читання')
    monkeypatch.setattr(model.storage,'find_all_collateral_items',fail)
    assert call(server)[0]==500
    assert call(server,'POST',body={'id':'X','description':'Річ','appraisedValue':'10'})[0]==500

def test_occupied_port_and_shutdown(server):
    second=FlaskWebServer()
    with pytest.raises(RuntimeError):second.start(None,server.port())
    second.close()

def test_restart_keeps_database(tmp_path):
    from pawnshop.infrastructure.pawnshop_module import PawnshopModule
    from pawnshop.model.participants import Borrower
    database=tmp_path/'restart.db'
    for i in range(2):
        module=PawnshopModule(database)
        try:
            module.storage.initialize();model=module.create_model();model.initialize_for_web('WEB-1',Borrower('B','Позичальник'))
            module.server.start(PawnshopController(model,PawnshopWebView()),0)
            if i==0:assert call(module.server,'POST',body={'id':'KEEP','description':'Річ','appraisedValue':'12.50'})[0]==201
            else:assert call(module.server)[1]['items']==[{'id':'KEEP','description':'Річ','appraisedValue':'12.50'}]
        finally:module.close()
