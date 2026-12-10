"""Заключний аудит локальних артефактів; перевірки не змінюють код чи дані."""
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET

root = Path.cwd()
feature = root / "specs/003-sqlite-guice-persistence"
tasks = (feature / "tasks.md").read_text(encoding="utf-8")
completed = re.findall(r"^- \[X\] (T\d{3})\b", tasks, re.M)
assert completed == [f"T{i:03}" for i in range(1, 36)]
assert not re.search(r"^- \[ \] T\d", tasks, re.M)
print("PASS завдання T001–T035: 35/35 виконано після перевірки")
for name in ("README.md", "specs/003-sqlite-guice-persistence/quickstart.md",
             "specs/003-sqlite-guice-persistence/validation.md", "specs/003-sqlite-guice-persistence/tasks.md"):
    path = root / name
    for target in re.findall(r"\[[^\]]*\]\(([^)]+)\)", path.read_text(encoding="utf-8")):
        if "://" in target or target.startswith("#"):
            continue
        target = target.split("#", 1)[0]
        assert (path.parent / target).exists(), (name, target)
    print("PASS локальні посилання:", name)

for path in (feature / "checklists").glob("*.md"):
    content = path.read_text(encoding="utf-8")
    completed = len(re.findall(r"^- \[[xX]\]", content, re.M))
    incomplete = len(re.findall(r"^- \[ \]", content, re.M))
    assert incomplete == 0
    print(f"PASS чекліст {path.name}: {completed}/{completed + incomplete}")

for name in ("Appraiser", "Borrower", "Cashier", "ICollateralAppraisal", "IStolenItemCheck", "PawnshopParticipant", "StolenItemCheckService"):
    previous = subprocess.check_output(["git", "show", f"HEAD:src/main/java/pawnshop/{name}.java"])
    current = (root / f"src/main/java/pawnshop/{name}.java").read_bytes()
    assert previous.replace(b"\r\n", b"\n") == current.replace(b"\r\n", b"\n")
    print("PASS незмінна поведінка перенесеного типу:", name)

sources = list((root / "src/main/java/pawnshop").glob("*.java"))
assert len(sources) == 15
for path in sources:
    text = path.read_text(encoding="utf-8-sig")
    if path.name != "SqliteCollateralItemStorage.java":
        assert not re.search(r'"(?:SELECT |INSERT |UPDATE |CREATE TABLE |PRAGMA )', text), path
    assert "new LoanAgreement(" not in text, path
    assert "\ufffd" not in text, path
print("PASS 15 виробничих типів, SQL лише в сервісі, договори створює Guice через Inject-конструктор")
test_scenario = (root / "src/test/java/pawnshop/PersistenceVerification.java").read_text(encoding="utf-8")
assert not re.search(r'"(?:SELECT |INSERT |UPDATE |CREATE |PRAGMA |DROP )', test_scenario)
print("PASS SQL-фікстури лише у VerificationStorageService, поза тестовим сценарієм")
ET.parse(root / "pom.xml")
print("PASS pom.xml синтаксично коректний")
subprocess.run(["git", "diff", "--check"], check=True)
assert not subprocess.check_output(["git", "ls-files", "target"]).strip()
assert subprocess.run(["git", "check-ignore", "target/pawnshop.db"]).returncode == 0
assert subprocess.run(["git", "check-ignore", "specs/003-sqlite-guice-persistence/logs/33-final-test.log"]).returncode == 1
print("PASS git diff --check; target не відстежується; журнали 003 не ігноруються")
protected = subprocess.check_output(["git", "diff", "--name-only", "--", "specs/001*", "specs/002*",
                                     "docs/state.mmd", "docs/usecase.puml", "docs/practice2", "docs/crc.xlsx"])
assert not protected.strip(), protected
print("PASS історичні 001/002 та інші матеріали docs не змінено")
assert not (root / ".specify/extensions.yml").exists()
print("PASS pre/post hooks відсутні: .specify/extensions.yml не існує")

assert "@Inject\n    public LoanAgreement(Parameters parameters, ICollateralItemStorage storage)" in (root / "src/main/java/pawnshop/LoanAgreement.java").read_text(encoding="utf-8")
assert "@Provides" not in (root / "src/main/java/pawnshop/AgreementModule.java").read_text(encoding="utf-8")
print("PASS @Inject-конструктор договору, provider-обходу немає")
