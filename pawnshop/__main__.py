"""Складання MVC та локальний запуск; бізнес-сценарії не виконуються."""
import sys
from .infrastructure.pawnshop_module import PawnshopModule
from .model.participants import Borrower
from .controller.pawnshop_controller import PawnshopController
from .view.pawnshop_web_view import PawnshopWebView

def main():
    module=None
    try:
        if len(sys.argv)!=1:raise ValueError('Вебзастосунок запускається без консольних режимів')
        module=PawnshopModule();module.storage.initialize()
        model=module.create_model();model.initialize_for_web('WEB-1',Borrower('WEB-B','Навчальний позичальник'))
        controller=PawnshopController(model,PawnshopWebView())
        module.server.start(controller,8080)
        print('Вебсервер «Ломбард» запущено: http://localhost:8080/',flush=True)
        module.server.await_termination()
    except KeyboardInterrupt:return 0
    except Exception as error:
        print('Не вдалося запустити вебсервер: перевірте базу даних і доступність порту 8080. '+str(error),file=sys.stderr)
        return 1
    finally:
        if module is not None:module.close()
    return 0

if __name__=='__main__':raise SystemExit(main())
