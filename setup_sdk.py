# 直接用 Python(OpenSSL)从 Google 仓库下载并部署 Android SDK 组件,绕过 sdkmanager 的网络问题
import urllib.request, ssl, xml.etree.ElementTree as ET, zipfile, os, shutil, sys

BASE = r"D:\04资料与文件\Documents\deepseek-harness\default-workspace\class-timetable\sdk"
REPO = "https://dl.google.com/android/repository/"
ctx = ssl.create_default_context()

def fetch(url, dest=None):
    with urllib.request.urlopen(url, context=ctx, timeout=180) as r:
        if dest is None:
            return r.read()
        total = 0
        with open(dest, "wb") as f:
            while True:
                b = r.read(1 << 16)
                if not b:
                    break
                f.write(b)
                total += len(b)
        print("downloaded", os.path.basename(dest), total, "bytes", flush=True)

def find_url(root, pkgpath, host=None):
    for p in root.findall("remotePackage"):
        if p.get("path") == pkgpath:
            for ar in p.findall("archives/archive"):
                ho = ar.find("host-os")
                if host is None:
                    if ho is None:
                        return REPO + ar.find("complete/url").text
                else:
                    if ho is not None and ho.text == host:
                        return REPO + ar.find("complete/url").text
    raise RuntimeError("package not found: " + pkgpath)

print("fetching repository manifest...", flush=True)
root = ET.fromstring(fetch(REPO + "repository2-3.xml"))

jobs = [
    ("platforms;android-34", None, os.path.join(BASE, "platforms", "android-34")),
    ("build-tools;34.0.0", "windows", os.path.join(BASE, "build-tools", "34.0.0")),
]

for pkg, host, target in jobs:
    if os.path.isdir(target) and os.listdir(target):
        print("skip existing", target, flush=True)
        continue
    url = find_url(root, pkg, host)
    print(pkg, "->", url, flush=True)
    zp = os.path.join(BASE, os.path.basename(url))
    fetch(url, zp)
    tmp = os.path.join(BASE, "_extract")
    if os.path.isdir(tmp):
        shutil.rmtree(tmp)
    os.makedirs(tmp)
    with zipfile.ZipFile(zp) as z:
        z.extractall(tmp)
    tops = os.listdir(tmp)
    if len(tops) != 1:
        raise RuntimeError("unexpected zip layout: %s" % tops)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    shutil.move(os.path.join(tmp, tops[0]), target)
    shutil.rmtree(tmp)
    os.remove(zp)
    print("installed", target, flush=True)

# 验证关键工具
checks = [
    os.path.join(BASE, "platforms", "android-34", "android.jar"),
    os.path.join(BASE, "build-tools", "34.0.0", "aapt2.exe"),
    os.path.join(BASE, "build-tools", "34.0.0", "d8.bat"),
    os.path.join(BASE, "build-tools", "34.0.0", "zipalign.exe"),
    os.path.join(BASE, "build-tools", "34.0.0", "apksigner.bat"),
]
for c in checks:
    if not os.path.exists(c):
        print("MISSING:", c)
        sys.exit(1)
print("SDK_SETUP_OK", flush=True)
