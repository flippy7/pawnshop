"""Єдиний адаптер Flask/Werkzeug/JSON: транспорт без предметних правил."""
import json
import socket
from pathlib import Path
from threading import Thread,Event,RLock
from flask import Flask,request,Response
from werkzeug.serving import ThreadedWSGIServer
from .web_server import WebServer

class FlaskWebServer(WebServer):
    class _Server(ThreadedWSGIServer):
        """Внутрішня адаптація Werkzeug: ексклюзивне зайняття порту у Windows."""
        allow_reuse_address=False
        def server_bind(self):
            if hasattr(socket,'SO_EXCLUSIVEADDRUSE'):
                self.socket.setsockopt(socket.SOL_SOCKET,socket.SO_EXCLUSIVEADDRUSE,1)
            super().server_bind()
    def __init__(self):
        self._server=None;self._thread=None;self._stopped=Event();self._lock=RLock();self.app=None
    def start(self,controller,port):
        with self._lock:
            if self._server is not None:raise RuntimeError('Вебсервер уже запущено')
            app=Flask(__name__,static_folder=str(Path(__file__).parents[1]/'public'),static_url_path='')
            self.app=app
            app.add_url_rule('/',view_func=lambda:app.send_static_file('index.html'))
            app.add_url_rule('/api/pawnshop','list',lambda:self._respond(controller.list()),methods=['GET'])
            def add():
                dto=self._read();return self._respond(controller.add(dto.get('id'),dto.get('description'),dto.get('appraisedValue')))
            def update(id):
                dto=self._read();return self._respond(controller.update(id,dto.get('id'),dto.get('description'),dto.get('appraisedValue')))
            app.add_url_rule('/api/pawnshop','add',add,methods=['POST'])
            app.add_url_rule('/api/pawnshop/<id>','update',update,methods=['PUT'])
            app.add_url_rule('/api/pawnshop/<id>','delete',lambda id:self._respond(controller.delete(id)),methods=['DELETE'])
            try:self._server=self._Server('127.0.0.1',port,app)
            except (SystemExit,OSError) as error:raise RuntimeError('Не вдалося запустити вебсервер: порт недоступний') from error
            self._thread=Thread(target=self._server.serve_forever,daemon=True,name='pawnshop-http')
            self._thread.start()
    def _read(self):
        try:
            def invalid_constant(value):raise ValueError('Некоректний JSON')
            dto=json.loads(request.get_data().decode('utf-8-sig'),parse_int=str,parse_float=str,parse_constant=invalid_constant)
            if not isinstance(dto,dict):return {}
            result={}
            for key in ('id','description','appraisedValue'):
                value=dto.get(key)
                if value is None or isinstance(value,str):result[key]=value
                elif isinstance(value,bool):result[key]='true' if value else 'false'
                else:return {}
            return result
        except (ValueError,UnicodeError):return {}
    def _respond(self,response):
        return Response(json.dumps(response.body,ensure_ascii=False,allow_nan=False),status=response.status,content_type='application/json; charset=utf-8')
    def port(self):return -1 if self._server is None else self._server.server_port
    def await_termination(self):self._stopped.wait()
    def close(self):
        with self._lock:
            if self._server is not None:
                self._server.shutdown();self._server.server_close();self._thread.join(timeout=5);self._server=None
            self._stopped.set()
