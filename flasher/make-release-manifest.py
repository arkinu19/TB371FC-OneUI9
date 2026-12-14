"""Make TB371FC release parts and tb371fc-flash-v1.json; never uploads anything."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import tempfile
import zipfile

G = 1 << 30
FULL = [f"{name}{i}.xml" for name in ("rawprogram", "patch") for i in range(6)]
XMLS = {
    "oneui_full": FULL,
    "oneui_r5_full": FULL,
    "zui_full": FULL,
    "r7_update": ["rawprogram_r7_update.xml", "patch4.xml"],
    "r7_delta": ["rawprogram_r7_delta.xml", "patch4.xml"],
    "r6_update": ["rawprogram_r6_update.xml", "patch4.xml"],
    "r6_delta": ["rawprogram_r6_delta.xml", "patch4.xml"],
    "kernel_su": ["rawprogram_ksu.xml"],
    "stock_kernel": ["rawprogram_stock.xml", "rawprogram_stock_r93.xml"],
}
DOS = {"CON", "PRN", "AUX", "NUL"} | {f"{p}{n}" for p in ("COM", "LPT") for n in range(1, 10)}

def token(s, n):
    return len(s)<=n and re.fullmatch(r"[A-Za-z0-9](?:[A-Za-z0-9._-]*[A-Za-z0-9])?",s) and ".." not in s and s.split(".")[0].upper() not in DOS

def make(src, out, title, root, kind):
    if not token(src.name,140) or not src.name.endswith(".zip") or not token(root,80):
        raise ValueError("ZIP name/root must be single safe names")
    if title != title.strip() or not 1<=len(title)<=80 or any(
        ord(c)<32 or 127<=ord(c)<=159 or c in "\u061c\u200e\u200f\u202a\u202b\u202c\u202d\u202e\u2066\u2067\u2068\u2069" for c in title
    ):
        raise ValueError("Invalid release title")
    n=src.stat().st_size
    if not 1<=n<=32*G:
        raise ValueError("ZIP must be 32 GiB or smaller")
    with zipfile.ZipFile(src) as z:
        names=set(z.namelist())
        if any(f"{root}/image/{x}" not in names or z.getinfo(f"{root}/image/{x}").file_size>4*1024*1024 for x in XMLS[kind]):
            raise ValueError("Package layout does not match the selected TB371FC profile")
    if out.exists() or not out.parent.is_dir():
        raise ValueError("Choose a new output folder with an existing parent")
    with tempfile.TemporaryDirectory(prefix="tb371fc-release-",dir=out.parent) as tmp:
        stage=Path(tmp)/"ready"
        stage.mkdir()
        parts=[]
        with src.open("rb") as inp:
            for i in range((n+G-1)//G):
                h=hashlib.sha256()
                remain=min(G,n-G*i)
                with (stage/f"{src.name}.{i+1:03d}").open("xb") as w:
                    while remain:
                        b=inp.read(min(1048576,remain))
                        if not b: raise ValueError("ZIP was shortened during splitting")
                        h.update(b)
                        w.write(b)
                        remain-=len(b)
                parts.append(h.hexdigest())
            if inp.read(1):
                raise ValueError("ZIP grew during splitting")
        data={"schema":1,"device":"TB371FC","packages":[
            {"file":src.name,"size":n,"parts":parts,"root":root,"title":title,"model":"TB371FC","kind":kind}
        ]}
        (stage/"tb371fc-flash-v1.json").write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
        if out.exists(): raise ValueError("Output was created by another process")
        stage.rename(out)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("archive",type=Path)
    p.add_argument("--out",required=True,type=Path)
    p.add_argument("--title",required=True)
    p.add_argument("--root",required=True,help="Top-level directory in the ZIP")
    p.add_argument("--kind",required=True,choices=XMLS)
    a=p.parse_args()
    make(a.archive,a.out,a.title,a.root,a.kind)
    print(a.out/"tb371fc-flash-v1.json")

if __name__ == "__main__":
    main()
