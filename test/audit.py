"""Read-only, independent verifier of a TermKite or Shelf backup. Does not extract any files."""
import hashlib
import json
import re
import sys
import zipfile
from pathlib import Path


def check(value, message):
    if not value:
        raise ValueError(message)


def verify(path):
    with zipfile.ZipFile(path) as z:
        entries = z.namelist()
        check(len(entries) == len(set(entries)), "重复的压缩条目")
        check(z.getinfo('shelf-v1.json').file_size <= 48 * 1024**2, "清单过大")
        manifest = z.read('shelf-v1.json')
        check(z.getinfo('manifest.sha256').file_size == 64 and
              hashlib.sha256(manifest).hexdigest().encode('ascii') == z.read('manifest.sha256'), "清单校验失败")
        data = json.loads(manifest)
        check(data['version'] == 1, "只支持第 1 版备份")
        copies = set(data['files'])
        unavailable = set(data['missing'])
        check(not copies & unavailable, "资料状态矛盾")
        check(len(copies) == len(data['files']), "清单存在重复标识")
        check(set(entries) == {"objects/" + f for f in copies} | {"shelf-v1.json", "manifest.sha256"}, "清单与实际文件不符")
        records = data['records']
        check(copies | unavailable == {r for r in records if re.fullmatch(r'[0-9a-f]{64}', r)}, "文件清单缺少条目")
        check(all(ops and all(op['target'] == k for op in ops) for k, ops in records.items()), "资料变更与目标不符")
        total = 0
        for key in sorted(copies):
            with z.open('objects/' + key) as stream:
                observed = hashlib.file_digest(stream, 'sha256').hexdigest()
            size = z.getinfo('objects/' + key).file_size
            check(observed == key, "文件损坏 " + key)
            check({str(size)} == {op['fields']['size']['val'] for op in records[key] if 'size' in op['fields']}, "大小不符")
            total += size
            print(key, size)
        print(f"已逐份核对 {len(copies)} 份副本，共 {total} 字节，{len(records) - len(copies) - len(unavailable)} 个集合。")
        if unavailable:
            print(f"注意：{len(unavailable)} 份资料只有记录，备份中没有文件本体。")
        return data


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("python test/audit.py <备份.shelf.zip>")
    verify(Path(sys.argv[1]))
