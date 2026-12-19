"""Offline preflight for a TermKite source release. Python 3.11+. No network or git changes."""
import argparse
import hashlib
import json
import posixpath
import re
import subprocess
import sys
import zipfile
from pathlib import Path
from urllib.parse import unquote, urlsplit
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "build"))
import deps
from source import SAMPLES, UNPACKED, members

FONT_SHA = "bec638e50ddd1c642f7fb8a31033e9bdf291f4af56275330126fae9a4e8e51c6"
BINARY = set(".onnx .png .jpg .jpeg .gif .webp .ico .woff2 .mp4 .pdf .docx .xlsx .pptx .xls".split())
SENSITIVE = re.compile(
    r"-----BEGIN (?:ENCRYPTED |RSA |EC |OPENSSH |DSA )?PRIVATE KEY-----"
    r"|(?:github_pat_|gh[pousr]_|sk-(?:proj-)?)[A-Za-z0-9_-]{24,}"
    r"|AKIA[0-9A-Z]{16}|(?:[a-z]:[/\\]+Users[/\\]+|/(?:Users|home)/)[a-z0-9_.-]+"
    r"|https?://[^\s/@:]+:[^\s/@]+@|(?:\b(?:password|passwd|api[_-]?key)\s*=\s*['\"][^'\"]{8,}['\"])",
    re.IGNORECASE,
)
PRIVATE_IP = re.compile(r"(?<![.\d])(?:192\.168|10\.\d{1,3}|172\.(?:1[6-9]|2\d|3[0-1]))\.\d{1,3}\.\d{1,3}\b")


def check(ok, message):
    if not ok:
        raise ValueError(message)


def digest(file):
    with file.open("rb") as data:
        return hashlib.file_digest(data, "sha256").hexdigest()


def text(path):
    return (ROOT / path).read_text(encoding="utf-8-sig")


def scan(files):
    paths = set(files)
    for key in files:
        paths.update(p.as_posix() for p in Path(key).parents)
    links = 0
    for key, file in files.items():
        if file.suffix.lower() in {".xlsx", ".docx", ".pptx"}:
            with zipfile.ZipFile(file) as z:
                check(z.testzip() is None, key)
                for node in ElementTree.fromstring(z.read("docProps/core.xml")):
                    if node.tag.split("}")[-1] in {"creator", "lastModifiedBy"}:
                        check(node.text in {None, "", "python-docx", "openpyxl", "TermKite"},
                              f"Check fixture author metadata in {key}")
        if key in SAMPLES:
            check(digest(file) == SAMPLES[key], 'Edited demonstration library: ' + key)
            continue
        if file.suffix.lower() in BINARY:
            continue
        data = text(key)
        check("\0" not in data, f"Unexpected binary: {key}")
        if (key.startswith("notices/") and not key.startswith("notices/00-")) or key.startswith("portable/public/notices/"):
            continue  # Preserve upstream notices verbatim, including their upstream relative links.
        for number, line in enumerate(data.splitlines(), 1):
            if key in ("ui/src/Tools.vue", "portable/src/Tools.vue") and 'placeholder="例如 ' in line:
                line = line.replace('placeholder="例如 192.168.' '1.8"', "")
            check(not SENSITIVE.search(line) and not PRIVATE_IP.search(line),
                  f"Check potential private value: {key}:{number}")
        if file.suffix.lower() != ".md":
            continue
        for item in re.findall(r"\]\(\s*([^\s)]+)", data):
            target = urlsplit(item.strip("<>"))
            if target.scheme:
                check(target.scheme in ("https", "http", "mailto"), f"Unexpected URL in {key}")
                continue
            if not target.path:
                continue
            path = posixpath.normpath(posixpath.join(posixpath.dirname(key), unquote(target.path)))
            check(not target.netloc and path in paths, f"Broken link {key} -> {path}")
            links += 1
    print(f"Checked {len(files)} source files, {links} local Markdown links and Office authors.")


def version_checks(files):
    version = UNPACKED.removeprefix("TermKite-")
    manifest = ElementTree.parse(ROOT / "android/AndroidManifest.xml").getroot()
    check(manifest.get("{http://schemas.android.com/apk/res/android}versionName") == version,
          "Android version")
    check(f"VER='{version}'" in text("build/build.py"), "Builder version")
    for name in ("ui/package.json", "ui/package-lock.json"):
        check(json.loads(text(name))["version"] == version, name)
    for name in ("README.md", "README.en.md", "CHANGELOG.md", "docs/构建.md", "docs/测试报告.md",
                 "notices/00-第三方声明.md", f"docs/releases/v{version}.md"):
        check(name in files and version in text(name), f"Missing version in {name}")
    check(text("LICENSE") == text("notices/Shelf-MIT.txt"), "MIT notice")
    summary = text("notices/00-第三方声明.md")
    references = set(re.findall(r"[\w.-]+(?:-LICENSE(?:\.zentus)?|-NOTICE|-COPYING|-MIT|_INFO)\.txt"
                                r"|RapidOCR-MODEL_LICENSES\.md", summary, flags=re.ASCII))
    references.update(f"win-{base}-{part}.txt" for base in ("pdf", "pdfio", "fontbox", "logging")
                      for part in ("LICENSE", "NOTICE"))
    for name in references:
        check("notices/" + name in files, f"Missing notice {name}")
    for name in ("det", "rec"):
        check(digest(files[f"assets/models/{name}.onnx"]) in summary, f"OCR model {name}")
    check(digest(files["ui/src/prints/lakeside.woff2"]) == FONT_SHA, "Unexpected font")
    check(digest(files["test/fixtures/电脑/第五次解答.docx"]) in text("docs/测试报告.md"), "Demo draft")
    lock = json.loads(text("build/dependencies.lock.json"))
    check(set(deps.ARTIFACTS) == set(lock), "Dependency list mismatch")
    for name, info in lock.items():
        check(info["url"] == deps.resolve(name, deps.ARTIFACTS[name])
              and re.fullmatch("[0-9a-f]{64}", info["sha256"]), name)
    for name, item in json.loads(text("ui/package-lock.json"))["packages"].items():
        if name:
            check(item["resolved"].startswith("https://registry.npmjs.org/") and item["integrity"], name)
    check(manifest.get("{http://schemas.android.com/apk/res/android}versionCode") == '11002', 'Android build number')
    check("WIN_VER=VER+'.fix.1'" in text('build/build.py'), 'Windows build')
    portable = json.loads(text('portable/package.json'))['version']
    lock = json.loads(text('portable/package-lock.json'))
    check(portable == '1.1.0-portable.1' and portable == lock['version'], 'Portable version')
    for name, item in lock['packages'].items():
        if name:
            check(item['resolved'].startswith('https://registry.npmjs.org/') and item['integrity'], name)
    for n in ('det', 'rec'):
        check(digest(files['portable/public/engine/'+n+'.onnx']) == digest(files['assets/models/'+n+'.onnx']), n)
    check(digest(files['portable/src/prints/lakeside.woff2']) == FONT_SHA, 'Portable font')
    check(text('LICENSE') == text('portable/LICENSE') == text('portable/public/notices/Shelf-MIT.txt'), 'Portable license')
    for key in SAMPLES:
        check(key in files, 'Missing sample: '+key)
    print(f"Checked {version}, Windows fix.1 and {portable}, licenses, models, font, samples and lock files.")


def check_zip(files):
    path = ROOT / "release" / (UNPACKED + "-repository.zip")
    with zipfile.ZipFile(path) as z:
        names = {UNPACKED + "/" + name: f for name, f in files.items()}
        check(len(z.namelist()) == len(names) and set(z.namelist()) == set(names), "Source ZIP paths")
        for key, file in names.items():
            check(z.read(key) == file.read_bytes(), f"Archive drift: {key}")
    print(path.name, digest(path))


def check_git(files):
    def git(*args):
        return subprocess.check_output(["git", *args], cwd=ROOT)

    check(Path(git("rev-parse", "--show-toplevel").decode().strip()).resolve() == ROOT,
          "Run this only in the dedicated TermKite repository")
    tracked = git("ls-files", "-z").decode().split("\0")[:-1]
    check(len(tracked) == len(files) and set(tracked) == set(files),
          "Git index differs from the export list. Review staged files.")
    check(not git("diff", "--name-only", "-z"), "Unstaged modifications")
    check(not git("ls-files", "--others", "--exclude-standard", "-z"), "Untracked files")
    subprocess.run(["git", "diff", "--cached", "--check"], cwd=ROOT, check=True)
    print(f"Git index agrees with {len(files)} exported paths.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--zip", action="store_true", help="Compare with the exported source ZIP")
    parser.add_argument("--git", action="store_true", help="Compare with the index of a clean checkout")
    args = parser.parse_args()
    files = {name.split("/", 1)[1]: file for file, name in members()}
    check(len(files) == len({key.casefold() for key in files}), "Case-insensitive filename collision")
    scan(files)
    version_checks(files)
    if args.zip:
        check_zip(files)
    if args.git:
        check_git(files)


if __name__ == "__main__":
    main()
